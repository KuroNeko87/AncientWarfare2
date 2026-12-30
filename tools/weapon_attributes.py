#!/usr/bin/env python3
"""Tells Better Combat how the weapons are swung. Usage: weapon_attributes.py <port checkout>

Better Combat reads data/<mod>/weapon_attributes/<item>.json itself; without that mod nobody looks at these files.
"""
import json
import pathlib
import sys

OUT = pathlib.Path(sys.argv[1]) / "src/main/resources/data/ancientwarfarenpc/weapon_attributes"
TIERS = ("wooden", "stone", "iron", "golden", "diamond")
# weapon: (preset, changes). Longer weapons state their reach themselves, as an attribute of the item, and Better Combat uses that.
KINDS = {
    # The spear preset needs both hands, but most soldiers carry a shield next to it. The trident preset is the same thrust with one hand.
    "spear": ("trident", {"category": "spear"}),
    "halberd": ("halberd", {}),
    "lance": ("lance", {}),
    "cleaver": ("axe", {}),
}
SINGLE = {
    "obsidian_spear": KINDS["spear"], "ice_spear": KINDS["spear"],
    "giant_club": ("hammer", {}),
    "macuahuitl": ("mace", {}),  # cuts and blows, no thrust
    "sickle": ("sickle", {}), "pitchfork": ("spear", {}), "scythe": ("scythe", {}), "death_scythe": ("scythe", {}),
}

OUT.mkdir(parents=True, exist_ok=True)
for old in OUT.glob("*.json"): old.unlink()
for name, (preset, changes) in {**{f"{t}_{k}": v for t in TIERS for k, v in KINDS.items()}, **SINGLE}.items():
    # The rest reach as far as a sword, as in 1.12.2, whatever the preset adds or takes away.
    value = {"parent": f"bettercombat:{preset}", "attributes": {"range_bonus": 0, **changes}}
    (OUT / f"{name}.json").write_text(json.dumps(value, indent=2) + "\n", "utf-8")
