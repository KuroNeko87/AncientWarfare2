#!/usr/bin/env python3
"""Ranks every Ancient Warfare block and creature in the old templates and counts what each missing one holds back.

usage: structure_inventory.py <1.12.2 checkout> <convert report csv> <port checkout>
Counts come from the templates themselves; whether a template still waits for something comes from the converter's report.
Importance and dependencies are judged by hand below.
"""
import collections
import csv
import pathlib
import re
import sys

# name: state, importance 1-5, what it is for, what it needs
#   ported: does its job; partial: is there, but something it did is missing (said in the last column); missing: left out
KNOWN = {
    "advanced_spawner": ("ported", 5, "Garrisons, monsters, bosses", ""), "gate_proxy": ("ported", 4, "The solid part of gates", ""), "aw_gate": ("ported", 4, "Gates and drawbridges", ""),
    "faction npcs": ("partial", 5, "Recorded people outside spawners", "Bard songs and siege engines"), "faction.trader": ("ported", 3, "Trade", ""),
    "vehicle": ("missing", 3, "Catapults, ballistae, rams and boats standing in castles and harbours", "Vehicles module: models, ammunition, crews, claims"), "missile": ("missing", 1, "Shots frozen in flight", "Vehicles module"),
    "windmill_blade": ("missing", 1, "One windmill", "Torque network"), "windmill_generator": ("missing", 2, "One windmill", "Torque network"), "hand_cranked_generator": ("missing", 1, "Workshops", "Torque network"),
    "stirling_generator": ("missing", 1, "Workshops", "Torque network"), "auto_crafting": ("missing", 2, "Workshops", "Automation and research"), "statue": ("missing", 2, "Posed figures", "Statue renderer; the poses are in the templates"),
    "structure_scanner_block": ("ported", 1, "Tool its builder forgot. Left out on purpose and noted in the report", ""), "sound_block": ("ported", 2, "Bells, drums and ambience", ""),
    "stake": ("partial", 1, "Burning at the stake", "The figure on it is not shown"), "drafting_station": ("ported", 3, "Survival construction", ""), "advanced_loot_chest": ("ported", 5, "Treasure", ""), "loot_basket": ("ported", 4, "Treasure", ""),
    "urn": ("ported", 4, "Treasure and traps", ""), "gravestone": ("ported", 3, "Decoration and traps", ""), "wooden_coffin": ("ported", 3, "Treasure and traps", ""), "stone_coffin": ("ported", 3, "Treasure and traps", ""),
    "protection_flag": ("ported", 4, "Taking a building over", ""),
}

old, report, port = map(pathlib.Path, sys.argv[1:4])
uses, where = collections.Counter(), collections.defaultdict(set)


def cells(text):
    count = collections.Counter()
    for m in re.finditer(r"^layer:\s*(\d+)(?:-(\d+))?(.*?)^:endlayer", text, re.M | re.S):
        layers = int(m[2]) - int(m[1]) + 1 if m[2] else 1
        for row in m[3].split("\n"):
            row = row.strip()
            if not row or row[0] == "#": continue
            times = 1
            if "x" in row: a, row = row.split("x", 1); times = int(a)
            for p in row.split(","):
                if "|" in p: i, n = p.split("|"); count[int(i)] += int(n) * times * layers
                elif p.strip(): count[int(p)] += times * layers
    return count


for f in sorted((old / "src/main/resources/assets/ancientwarfare/template").rglob("*.aws")):
    t = f.read_text("latin-1"); count = cells(t); name = f.stem
    for r in re.findall(r"^rule:(.*?)^:endrule", t, re.M | re.S):
        b = re.search(r'blockName:"ancientwarfare(\w*):([^"]+)"', r)
        if b: uses[b[2]] += count[int(re.search(r"^number=(-?\d+)", r, re.M)[1])]; where[b[2]].add(f)
    for r in re.findall(r"^entity:(.*?)^:endentity", t, re.M | re.S):
        plugin = re.search(r"^plugin=(\w+)", r, re.M)[1]; m = re.search(r'mobID:"ancientwarfare\w*:([^"]+)"', r)
        key = "aw_gate" if plugin == "awGate" else m[1] if m else None
        if key and key.startswith("faction.") and key != "faction.trader": key = "faction npcs"
        if key: uses[key] += 1; where[key].add(f)

rows = list(csv.DictReader(report.open(encoding="utf-8")))
waiting = {r["file"]: int(r["waiting_for_port"] or 0) for r in rows}
root = old / "src/main/resources/assets/ancientwarfare/template"
rel = {k: {str(f.relative_to(root)).replace("\\", "/") for f in v} for k, v in where.items()}
state = {k: KNOWN.get(k, ("ported", 2, "Furniture and decoration", "")) for k in uses}
gaps = collections.defaultdict(set)
for k, files in rel.items():
    if state[k][0] != "ported":
        for f in files: gaps[f].add(k)
items_only = [f for f, n in waiting.items() if n and not any(state[k][0] == "missing" for k in gaps.get(f, ()))]
only = {k: sum(gaps.get(f) == {k} for f in files) for k, files in rel.items()}
total = len(rows)
converted = sum(r["status"] == "converted" for r in rows)
covered = sum(int(r["uncovered"] or 0) == 0 for r in rows)
nothing_waiting = sum(n == 0 for n in waiting.values())
complete = sum(n == 0 and f not in gaps for f, n in waiting.items())
substituted = sum(int(r["replaced"] or 0) + int(r["fallback"] or 0) + int(r["removed"] or 0) > 0 for r in rows)

out = ["# Ancient Warfare content in the old templates", "",
       f"Made by `tools/structure_inventory.py` from all {total:,} templates and the converter's report. Do not edit by hand.", "",
       "## How far the buildings are", "",
       "Converting a file says nothing about whether the building does its job, so the two are counted apart.", "",
       "| Level | Templates | |", "|---|---|---|",
       f"| 1. Converts without an error | {converted:,} of {total:,} | The file can be placed |",
       f"| 2. Nothing from other mods is left without a rule | {covered:,} | Replacements exist; {substituted:,} templates contain at least one |",
       f"| 3. Nothing of Ancient Warfare's own is left out | {nothing_waiting:,} | Blocks, creatures and items all exist |",
       f"| 4. Everything of Ancient Warfare's own also works | {complete:,} | No feature in the table below is partial or missing |", "",
       f"{len(items_only):,} templates are held at level 2 only by items in chests or hands, not by a block or creature.", "",
       "Level 4 is judged from the table and only looks at what stands in the building itself. Bards and siege engineers that come out of spawners are not counted, although they lack the same features. An offer of a trader is closed while one of its items does not exist. If that is an item of Ancient Warfare, the building stays below level 3; if it is one of another mod, only the converter's report says so.",
       "",
       "It is not a play test: a script has placed every building and taken it back (template-run.csv), but only about 20 were looked at.", "",
       "## Ranked by what is still missing", "",
       "*Alone* counts the templates in which this is the only gap, which is how many reach level 4 when it is done (as far as blocks and creatures go).", "",
       "| Content | State | Uses | Templates | Alone | Importance (1-5) | For | Still needed |", "|---|---|---|---|---|---|---|---|"]
order = {"missing": 0, "partial": 0, "ported": 1}
for k in sorted(uses, key=lambda k: (order[state[k][0]], -only[k] if order[state[k][0]] == 0 else 0, -state[k][1] * len(rel[k]))):
    s = state[k]
    out.append(f"| `{k}` | {s[0]} | {uses[k]:,} | {len(rel[k]):,} | {only[k] if s[0] != 'ported' else ''} | {s[1]} | {s[2]} | {s[3]} |")
(port / "docs/structure-inventory.md").write_text("\n".join(out) + "\n", encoding="utf-8", newline="\n")
print("\n".join(out[8:14])); print("\n".join(out[24:36]))
