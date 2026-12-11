#!/usr/bin/env python3
"""Issue quality gate for bug reports.

Runs from a scheduled pipeline. For every open bug issue created on/after
ISSUE_GATE_SINCE, checks the required sections of the bug template and, when
some are missing, adds status::need-info, leaves a comment and (by default)
closes the issue so it can be reopened after the reporter fills the fields.

Environment:
  CI_API_V4_URL, CI_PROJECT_ID  provided by GitLab
  ISSUE_GATE_TOKEN              project access token with api scope
  ISSUE_GATE_SINCE              optional ISO timestamp; older issues are skipped
  ISSUE_GATE_CLOSE              "1" to close flagged issues (default "1")
"""

import http.client
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

API = os.environ["CI_API_V4_URL"].rstrip("/")
PROJECT = os.environ["CI_PROJECT_ID"]
TOKEN = os.environ["ISSUE_GATE_TOKEN"]
SINCE = os.environ.get("ISSUE_GATE_SINCE", "").strip()
CLOSE = os.environ.get("ISSUE_GATE_CLOSE", "1") == "1"
MARKER = "<!-- issue-quality-gate -->"

REQUIRED = [
    "环境与构建号",
    "账号角色",
    "数据前置",
    "复现步骤",
    "预期结果",
    "实际结果",
    "截图或录屏",
]

PLACEHOLDER_LINE = re.compile(r"^\s*[-*]?\s*[^：:]{1,40}[：:]\s*$")
ORDER_ONLY = re.compile(r"^\s*\d+[.、)]\s*$")


def api(method, path, data=None):
    url = API + "/projects/" + PROJECT + path
    body = json.dumps(data).encode("utf-8") if data is not None else None
    last_error = None
    for attempt in range(3):
        req = urllib.request.Request(url, data=body, method=method)
        req.add_header("PRIVATE-TOKEN", TOKEN)
        if body is not None:
            req.add_header("Content-Type", "application/json")
        try:
            with urllib.request.urlopen(req, timeout=30) as resp:
                raw = resp.read()
                return json.loads(raw) if raw else None
        except urllib.error.HTTPError:
            raise
        except (http.client.IncompleteRead, ConnectionError, TimeoutError, OSError) as exc:
            last_error = exc
            if attempt < 2:
                time.sleep(2)
    raise last_error


def sections(description):
    """Split markdown by level-2 headings into {heading: body}."""
    out = {}
    current = None
    for line in (description or "").splitlines():
        if line.startswith("## "):
            current = line[3:].strip()
            out[current] = []
        elif current is not None:
            out[current].append(line)
    return {key: "\n".join(value).strip() for key, value in out.items()}


def is_filled(text):
    if not text:
        return False
    cleaned = text
    while "<!--" in cleaned and "-->" in cleaned:
        start = cleaned.index("<!--")
        end = cleaned.index("-->", start) + 3
        cleaned = cleaned[:start] + cleaned[end:]
    cleaned = cleaned.replace("（如已知）", "").replace("(如已知)", "")
    for line in cleaned.splitlines():
        value = line.strip().lstrip("-*").strip()
        value = value.replace("[ ]", "").replace("[x]", "").strip()
        if not value or value in {"-", "无", "N/A", "n/a"}:
            continue
        if ORDER_ONLY.match(value):
            continue
        if PLACEHOLDER_LINE.match(value):
            continue
        return True
    return False


def missing_fields(issue):
    if "type::bug" not in (issue.get("labels") or []):
        return []
    section_map = sections(issue.get("description") or "")
    return [name for name in REQUIRED if not is_filled(section_map.get(name, ""))]


def already_flagged(notes):
    return any(MARKER in (note.get("body") or "") for note in notes)


def main():
    page = 1
    flagged = 0
    while True:
        query = urllib.parse.urlencode({"state": "opened", "per_page": 20, "page": page})
        issues = api("GET", "/issues?" + query)
        if not issues:
            break
        for issue in issues:
            iid = issue["iid"]
            created = (issue.get("created_at") or "").replace("T", " ").replace("Z", "")
            if SINCE and created < SINCE.replace("T", " ").replace("Z", ""):
                continue
            missing = missing_fields(issue)
            if not missing:
                continue
            notes = api("GET", "/issues/{}/notes?per_page=100".format(iid))
            if already_flagged(notes):
                continue
            body = (
                MARKER + "\n"
                "本议题缺少缺陷模板必填信息，已自动退回。\n\n"
                "缺少字段：\n" + "\n".join("- " + name for name in missing) + "\n\n"
                "请按 `.gitlab/issue_templates/Bug.md` 补齐后重新打开本议题。"
            )
            api("POST", "/issues/{}/notes".format(iid), {"body": body})
            labels = set(issue.get("labels") or [])
            labels.add("status::need-info")
            payload = {"labels": ",".join(sorted(labels))}
            if CLOSE:
                payload["state_event"] = "close"
            api("PUT", "/issues/{}".format(iid), payload)
            flagged += 1
            print("flagged #{}: missing {}".format(iid, ", ".join(missing)))
        page += 1
    print("issue-quality-gate done: flagged={}".format(flagged))


if __name__ == "__main__":
    main()
