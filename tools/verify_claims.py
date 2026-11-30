#!/usr/bin/env python3
"""verify_claims — mechanical claim checker for agent-delivered texts.

AGENTS.md §7 (界面/功能名词纪律, user ruling 2026-11-30): any operation
guide / acceptance text delivered to the user must come with this checker's
report. Delivering with unresolved FAILs is not allowed.

Verified claim carriers (each maps to an implementation source of truth):
- 「...」quoted UI copy      -> exact full value in app_zh.arb OR messages_zh.properties
- `camelCaseKey` i18n keys  -> key in app_zh.arb
- `dotted.key` i18n keys    -> key in messages_zh.properties
- `path/file.ext:NN`        -> file exists (repo-wide) and has >= NN lines
- /api/v1/... paths         -> appears in backend java sources after stripping
                               {placeholders} from both sides

Usage: python3 -I tools/verify_claims.py <text.md> [more.md ...]
Exit 0 = all PASS, 1 = at least one FAIL. Print the report and attach it.
"""
import os
import re
import sys

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ARB = os.path.join(REPO, "Mobile/mobile_app/lib/l10n/app_zh.arb")
PROPS = os.path.join(REPO, "smart-livestock-server/src/main/resources/messages_zh.properties")
JAVA_ROOT = os.path.join(REPO, "smart-livestock-server/src/main/java")
APP_LIB = os.path.join(REPO, "Mobile/mobile_app/lib")
IGNORE_DIRS = {".git", "build", "node_modules", "downloads", ".gradle", ".dart_tool", ".agents"}
FILE_EXTS = {".dart", ".java", ".properties", ".py", ".md", ".yaml", ".yml"}

ARB_VAL_RE = re.compile(r'^\s*"([A-Za-z0-9_]+)":\s*"((?:[^"\\]|\\.)*)"')


def load_arb():
    vals, keys = {}, set()
    with open(ARB, encoding="utf-8") as fh:
        for line in fh:
            m = ARB_VAL_RE.match(line)
            if m and not m.group(1).startswith("@"):
                keys.add(m.group(1))
                vals[m.group(1)] = m.group(2).replace("\\n", "\n").replace('\\"', '"')
    return vals, keys


def load_props():
    keys, vals = set(), {}
    with open(PROPS, encoding="utf-8", errors="replace") as fh:
        for line in fh:
            line = line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            k, v = line.split("=", 1)
            keys.add(k.strip())
            vals[k.strip()] = v.strip()
    return keys, vals


def walk_sources(root):
    for base, dirs, files in os.walk(root):
        dirs[:] = [d for d in dirs if d not in IGNORE_DIRS]
        for fn in files:
            yield os.path.join(base, fn)


class JavaIndex:
    """Lazily-built per-file index of backend java sources.

    Spring splits a path across class-level (@RequestMapping
    "/api/v1/farms/{farmId}/fence-validation") and method-level
    ("/sessions") annotations, so a full literal match never works.
    Instead: a path passes when ONE file contains every non-placeholder
    segment in order. Order-aware containment keeps cross-file false
    positives (e.g. a generic word like "exports" elsewhere) out.
    """

    def __init__(self):
        self._files = None

    def _files_map(self):
        if self._files is None:
            self._files = {}
            for path in walk_sources(JAVA_ROOT):
                if path.endswith(".java"):
                    with open(path, encoding="utf-8", errors="ignore") as fh:
                        self._files[path] = re.sub(r"\{[^}]*\}", "", fh.read())
        return self._files

    def contains_path(self, needle):
        """True when some java file contains all needle segments in order."""
        segments = [s for s in needle.split("/") if s]
        if not segments:
            return False
        for blob in self._files_map().values():
            pos = 0
            for seg in segments:
                pos = blob.find(seg, pos)
                if pos < 0:
                    break
                pos += len(seg)
            else:
                return True
        return False


def find_file(basename):
    for root, dirs, files in os.walk(REPO):
        dirs[:] = [d for d in dirs if d not in IGNORE_DIRS]
        if basename in files:
            return os.path.join(root, basename)
    return None


def main(paths):
    arb_vals, arb_keys = load_arb()
    props_keys, props_vals = load_props()
    java = JavaIndex()
    value_index = {}
    for k, v in list(arb_vals.items()) + list(props_vals.items()):
        value_index.setdefault(v, []).append(k)

    results = []
    seen = set()

    def add(claim, status, detail):
        if claim not in seen:
            seen.add(claim)
            results.append((claim, status, detail))

    for path in paths:
        text = open(path, encoding="utf-8").read()

        for s in sorted(set(re.findall(r"「([^」]+)」", text))):
            if s in value_index:
                add(s, "PASS", "正本全值命中: " + ",".join(value_index[s][:3]))
            else:
                subs = [k for k, v in list(arb_vals.items()) + list(props_vals.items()) if s in v][:3]
                add(s, "FAIL", "正本无全值" + (f"；仅为子串（含于 {subs}），不得引用" if subs else "；实现中不存在"))

        for k in sorted(set(re.findall(r"`([a-zA-Z][A-Za-z0-9_.]{3,})`", text))):
            if "." in k:
                if k in props_keys:
                    add(k, "PASS", "messages_zh.properties 键存在")
                else:
                    add(k, "FAIL", "properties 无此键")
            elif re.match(r"^[a-z]+([A-Z][a-z0-9]+)+$", k):
                if k in arb_keys:
                    add(k, "PASS", "arb 键存在")
                else:
                    add(k, "FAIL", "arb 无此键")

        for f, n in sorted(set(re.findall(r"`([a-zA-Z0-9_/-]+\.(?:dart|java|properties|py|yaml|yml)):(\d+)`", text))):
            base = f.split("/")[-1]
            hit = find_file(base)
            if not hit:
                add(f"{f}:{n}", "FAIL", "仓库内未找到该文件")
                continue
            total = len(open(hit, encoding="utf-8", errors="ignore").read().splitlines())
            ok = total >= int(n)
            add(f"{f}:{n}", "PASS" if ok else "FAIL",
                f"{os.path.relpath(hit, REPO)} 共 {total} 行" + ("" if ok else f"，第 {n} 行不存在"))

        for p in sorted(set(re.findall(r"(/api/v1/[A-Za-z0-9_{}/.-]+)", text))):
            needle = re.sub(r"\{[^}]*\}", "", p.split("?")[0]).rstrip("/")
            hit = java.contains_path(needle) if needle else False
            add(p, "PASS" if hit else "FAIL",
                "Controller " + ("命中（分段有序，同文件）" if hit else "未命中"))

    for claim, status, detail in results:
        print(f"{status:4} | {claim[:56]:56} | {detail[:78]}")
    fails = sum(1 for _, st, _ in results if st == "FAIL")
    print(f"\n== {len(results) - fails} PASS / {fails} FAIL ==")
    sys.exit(1 if fails else 0)


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(2)
    main(sys.argv[1:])
