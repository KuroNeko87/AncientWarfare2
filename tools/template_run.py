#!/usr/bin/env python3
"""Turns the raw result of "/awtest templates <namespace> <first>" into docs/template-run.csv and says what it means.

usage: template_run.py <templates.csv of the server> <port checkout> [--update]
--update: buildings that are not in the raw result keep the row they have.
If a building was run more than once, the last run counts.
"""
import collections, csv, pathlib, re, sys

rows = {}
for r in csv.DictReader(open(sys.argv[1], encoding="utf-8")): rows[r["building"].split(":", 1)[1]] = r
out = pathlib.Path(sys.argv[2]) / "docs/template-run.csv"
count = collections.Counter()
lines = {r[0]: r for r in list(csv.reader(open(out, encoding="utf-8")))[1:]} if "--update" in sys.argv else {}
with open(out, "w", encoding="utf-8", newline="") as f:
    w = csv.writer(f, lineterminator="\n")
    w.writerow(["building", "size", "over_time", "blocks", "creatures", "placed", "taken_back", "remarks"])
    for name, r in sorted(rows.items()):
        t = r["result"].replace("minecraft:", "").replace("Block{", "").replace("}", "")
        failed = t.startswith("FAILED") or t.startswith("too high")
        lost = re.search(r"(\d+) blocks are not there", t)
        share = int(lost[1]) / max(1, int(r["blocks"])) if lost else 0
        placed = "no" if failed else "complete" if not lost else "nearly" if share < 0.01 else "partly"
        back = "no" if failed else "partly" if "not as before" in t or "left" in t else "complete"
        lines[name] = ([name, r["size"], r["over_time"], r["blocks"], r["creatures"], placed, back, "" if t == "ok" else t])
    for name, r in sorted(lines.items()):
        count["placed " + r[5]] += 1; count["taken back " + r[6]] += 1; count["over time"] += r[2] == "true"
        w.writerow(r)
print(len(lines), dict(count))
