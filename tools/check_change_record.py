#!/usr/bin/env python3
"""Lists commits that changed the mod but not CHANGES.md, unless CHANGES.md names them. Run inside the repository. Exit code 1 if there are any.

usage: check_change_record.py [first commit]   default: the commit that introduced CHANGES.md
"""
import subprocess, sys


def git(*a): return subprocess.run(["git", *a], capture_output=True, text=True, check=True).stdout.split("\n")


start = sys.argv[1] if len(sys.argv) > 1 else next(l for l in reversed(git("log", "--diff-filter=A", "--format=%H", "--", "CHANGES.md")) if l)
late = []
record = open("CHANGES.md", encoding="utf-8").read()
for commit in filter(None, git("rev-list", "--no-merges", f"{start}..HEAD")):
    files = git("diff-tree", "--no-commit-id", "--name-only", "-r", commit)
    if any(f.startswith("src/main/") for f in files) and "CHANGES.md" not in files and commit[:9] not in record: late.append(git("show", "-s", "--format=%h %s", commit)[0])
print("\n".join(late) or "Every change to the mod is recorded.")
sys.exit(bool(late))
