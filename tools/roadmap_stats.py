#!/usr/bin/env python3
"""Writes the numbers into docs/MASTER_ROADMAP.md from the records they belong to.

usage: roadmap_stats.py          write
       roadmap_stats.py --check  exit code 1 if the numbers are old or something has no milestone
"""
import collections, csv, datetime, pathlib, re, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
MILESTONES = "M0 M1 M2 M2b M2c M2d M2e M3a M3b M4 M5 M6a M6b M7 R0 R1 R2 R3 N0".split()
read = lambda p: (ROOT / p).read_text("utf-8")
problems = []


def table(items, head): return "\n".join(["| " + " | ".join(head) + " |", "|" + "---|" * len(head), *("| " + " | ".join(map(str, r)) + " |" for r in items)])


# settings
settings = list(csv.DictReader(read("docs/config-map.csv").splitlines()))
problems += [f"setting {r['legacy_key']} has no milestone" for r in settings if r["milestone"] not in MILESTONES]
states = collections.Counter(r["status"] for r in settings)
unknown = set(states) - {"ported", "replaced", "inactive in 1.12.2", "pending"}
problems += [f"setting state {u}" for u in unknown]
open_by = collections.Counter(r["milestone"] for r in settings if r["status"] == "pending")

# backlog
work = re.findall(r"^\| (W-\d+) \| (\S+) \| (\w+) \|", read("docs/BACKLOG.md"), re.M)
problems += [f"{i} belongs to {m}" for i, m, _ in work if m not in MILESTONES]
problems += [f"{i} appears twice" for i, n in collections.Counter(i for i, _, _ in work).items() if n > 1]

# parity
parity, section = collections.defaultdict(collections.Counter), ""
for line in read("docs/parity.md").splitlines():
    if line.startswith("## "): section = line[3:]
    cells = [c.strip() for c in line.strip("|").split("|")]
    if section in ("Core", "Structures", "NPCs") and len(cells) > 2 and cells[0] not in ("Feature", "---"): state = cells[1]
    elif section.startswith("Behaviour this fork added") and len(cells) == 3 and cells[0] not in ("Fork feature", "---"): state = cells[2]; 
    else: continue
    low = state.lower()
    kind = "missing" if low.startswith("not started") or "not started" in low else "partly" if "partly" in low or "not compared" in low or re.match(r"\d+ of", low) else "ported" if low.startswith("ported") or low.startswith("new") or low.startswith("replaced") or low.startswith("converter ported") else None
    if not kind: problems.append(f"parity state not understood: {cells[0]}: {state}"); continue
    parity["Tweaked's own changes" if section.startswith("Behaviour") else section][kind] += 1

# templates
inventory = read("docs/structure-inventory.md")
level = lambda n: re.search(rf"^\| {n}\. [^|]+\| ([\d,]+)", inventory, re.M)[1]
placed = re.search(r"^\| Placed .*?\| ([^|]+) \|", read("docs/TEST_MATRIX.md"), re.M)
played = re.search(r"^\| Played .*?\| ([^|]+) \|", read("docs/TEST_MATRIX.md"), re.M)

# compatibility
jars = collections.Counter(r["status"] or "not assessed" for r in csv.DictReader(read("docs/compat-matrix.csv").splitlines()))
tests = sum(len(re.findall(r"^\t@GameTest\b", p.read_text("utf-8"), re.M)) for p in (ROOT / "src/gametest").rglob("*.java"))
issues = collections.Counter(re.findall(r"^\| BUG-\S+ \| \w+ \| (\w+) \|", read("docs/ISSUE_REGISTER.md"), re.M))

done = states["ported"] + states["replaced"] + states["inactive in 1.12.2"]
text = "\n\n".join([
    "**Old templates.** Four different questions, never to be mixed up:",
    table([["Converted: the file is read without an error", level(1) + " of 1,471"], ["Functionally complete: everything of Ancient Warfare in it exists and works, judged by a list", level(4) + " of 1,471"],
           ["Placed by script, compared with the file and taken back. Nobody has walked through them", placed[1]], ["Played", played[1]]], ["Question", "Templates"]),
    "**Features** (rows of [parity.md](parity.md), which are of very different size):",
    table([[s, c["ported"], c["partly"], c["missing"], sum(c.values())] for s, c in parity.items()] + [["Automation, Vehicles", 0, 0, "all", "not listed one by one yet"]], ["Module", "Ported", "Partly", "Not started", "Rows"]),
    f"**Settings of 1.12.2:** {done} of {len(settings)} settled ({states['ported']} ported, {states['replaced']} replaced by datapack features, {states['inactive in 1.12.2']} were already switched off in the old code), {states['pending']} open. Every open one has its milestone:",
    table([[m, open_by[m]] for m in MILESTONES if open_by[m]], ["Milestone", "Open settings"]),
    f"**Compatibility:** {sum(jars.values())} jars in [compat-matrix.csv](compat-matrix.csv): 621 active in the reference pack, the rest disabled there or test tools. Many states have no test behind them yet beyond starting together.",
    table([[k, v] for k, v in jars.most_common()], ["State", "Jars"]),
    "**Work items:** " + ", ".join(f"{v} {k}" for k, v in sorted(collections.Counter(s for _, _, s in work).items())) + f". **Defects:** " + (", ".join(f"{v} {k}" for k, v in sorted(issues.items())) or "none recorded") + f". **Automated game tests:** {tests}.",
])
path = ROOT / "docs/MASTER_ROADMAP.md"
old = path.read_text("utf-8")
new = re.sub(r"(<!-- stats:begin[^\n]*\n).*?(<!-- stats:end -->)", lambda m: m[1] + "\n" + text + "\n\n" + m[2], old, flags=re.S)
if "--check" in sys.argv:
    if new != old: problems.append("the numbers in MASTER_ROADMAP.md are old: run tools/roadmap_stats.py")
else: path.write_text(new, "utf-8", newline="\n")
print("\n".join(problems) or "Everything has a milestone and the numbers are current.")
sys.exit(bool(problems))
