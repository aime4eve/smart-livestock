import os, re, sys

# MR gates (2026-12-28): the non-author maintainer approval requirement was
# removed by the maintainer's ruling — automated CI checks are the operative
# gate and the merge button stays manual. Gate 1: conventional title.
# GATE_TOKEN / the GitLab API are no longer read.

fails = []
title = os.environ.get("CI_MERGE_REQUEST_TITLE", "")
if not re.match(r"^(feat|fix|docs|style|refactor|perf|test|chore|build|ci|revert)(\(.+\))?!?: .+", title):
    fails.append(f"MR title not conventional: {title!r}")

if fails:
    print("MR GATES FAILED:")
    for f in fails: print(" -", f)
    sys.exit(1)
print("MR gates passed")
