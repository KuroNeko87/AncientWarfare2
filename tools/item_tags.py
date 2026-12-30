#!/usr/bin/env python3
"""Tells Minecraft and other mods what the weapons, shields and tools are. Usage: item_tags.py <port checkout>

Up to 1.20.1 the kind of an item followed from its class. Since 1.21 enchantments, and other mods, ask for tags.
"""
import json, pathlib, sys

data = pathlib.Path(sys.argv[1]) / "src/main/resources/data"
N = "ancientwarfarenpc:"
weapons = [f"{N}{t}_{k}" for t in ("wooden", "stone", "iron", "golden", "diamond") for k in ("spear", "halberd", "lance", "cleaver")]
weapons += [N + w for w in ("obsidian_spear", "ice_spear", "giant_club", "macuahuitl", "sickle", "pitchfork", "scythe", "death_scythe")]
batons = [f"{N}{t}_command_baton" for t in ("wooden", "stone", "iron", "gold", "diamond")]
shields = [f"{N}{t}_shield" for t in ("wooden", "stone", "iron", "gold", "diamond")]
shields += [f"{N}shield_{s}" for s in ("witchbane_1", "witchbane_2", "buffloka", "tribal_1", "tribal_2", *(f"round_{i}" for i in range(1, 7)))]
tools = [f"ancientwarfare:{t}_{k}" for t in ("wooden", "stone", "iron", "gold", "diamond") for k in ("hammer", "quill")]


def write(path, values):
    f = data / path; f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(json.dumps({"values": values}, indent=1) + "\n", "utf-8", newline="\n")


write("minecraft/tags/item/swords.json", weapons + batons)
write("minecraft/tags/item/enchantable/durability.json", shields + tools)
write("c/tags/item/tools/melee_weapon.json", weapons)
write("c/tags/item/tools/shield.json", shields)
