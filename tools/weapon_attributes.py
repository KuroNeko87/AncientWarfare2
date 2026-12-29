#!/usr/bin/env python3
"""Tells Better Combat how the weapons are swung. Usage: weapon_attributes.py <port checkout>

Better Combat reads data/<mod>/weapon_attributes/<item>.json itself; without that mod nobody looks at these files.
"""
import json
import pathlib
import sys

OUT = pathlib.Path(sys.argv[1]) / "src/main/resources/data/ancientwarfarenpc/weapon_attributes"
TIERS = ("wooden", "stone", "iron", "golden", "diamond")
# weapon: (preset, what a player reaches with it (AncientWarfareNpc), range of the preset, changes)
KINDS = {
    # The spear preset needs both hands, but most soldiers carry a shield next to it. The trident preset is the same thrust with one hand.
    "spear": ("trident", 4.2, 2.75, {"category": "spear"}),
    "halberd": ("halberd", 4.5, 3.5, {}),
    "lance": ("lance", 5.5, 3.5, {}),
    "cleaver": ("axe", 3.0, 2.5, {}),
}
SINGLE = {
    "obsidian_spear": KINDS["spear"], "ice_spear": KINDS["spear"],
    "giant_club": ("hammer", 4.2, 2.75, {}),
    "macuahuitl": ("mace", 3.0, 2.5, {}),  # cuts and blows, no thrust
    "sickle": ("sickle", 3.0, 2.5, {}),
    "pitchfork": ("spear", 3.0, 3.5, {}),
    "scythe": ("scythe", 3.0, 3.5, {}), "death_scythe": ("scythe", 3.0, 3.5, {}),
}

OUT.mkdir(parents=True, exist_ok=True)
for old in OUT.glob("*.json"): old.unlink()
for name, (preset, reach, standard, changes) in {**{f"{t}_{k}": v for t in TIERS for k, v in KINDS.items()}, **SINGLE}.items():
    # Better Combat gives a sword 2.5 where the game gives 3, so half a block less keeps the lengths in proportion.
    value = {"parent": f"bettercombat:{preset}", "attributes": {"attack_range": max(round(reach - 0.5, 2), standard), **changes}}
    (OUT / f"{name}.json").write_text(json.dumps(value, indent=2) + "\n", "utf-8")
