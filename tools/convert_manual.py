#!/usr/bin/env python3
"""Converts the pages of the 1.12.2 manual to assets/ancientwarfare/aw_manual/<language>/<chapter>.json.

usage: convert_manual.py <1.12.2 checkout> <port checkout>
The text is unchanged. Items get today's names; an item this tool does not know stops it. Pictures: pack_manual_images.py.
"""
import json, pathlib, re, shutil, sys

old = pathlib.Path(sys.argv[1]) / "src/main/resources/assets/ancientwarfare"
out = pathlib.Path(sys.argv[2]) / "src/main/resources/assets/ancientwarfare"
UPGRADES = "size_medium size_large quarry_medium quarry_large enchanted_tools_1 enchanted_tools_2 tool_quality_1 tool_quality_2 tool_quality_3 basic_chunk_loader quarry_chunk_loader".split()
PARTS = {"torque_shaft": "light medium heavy", "torque_junction": "light medium heavy", "torque_distributor": "light medium heavy", "warehouse_storage": "small medium large"}
SLIPS = {"古代战争结构：大门生成器": "ancientwarfarestructure:gate_spawner"}  # a name that was translated by mistake
TODAY = {"ancientwarfarestructure:gate_spawner": "ancientwarfarestructure:gate_single_wood", "ancientwarfarestructure:structure_builder_world_gen": "ancientwarfarestructure:structure_builder"}
# Pictures that the texts name otherwise than the files are called.
PICTURES = {"cannon1": "cannons1"}
have = {f.stem.lower() for f in (old / "registry/manual/images").iterdir()}


def item(e):
    name, data = SLIPS.get(e["name"], e["name"]), e.get("data")
    name = TODAY.get(name, name); path = name.split(":")[1]
    if path == "npc_spawner": return {"id": name, "components": {"ancientwarfarenpc:npc_kind": re.search(r'npcType:"(\w+)"', e["nbt"])[1]}}
    if path == "worksite_upgrade": return {"id": name, "components": {"ancientwarfareautomation:site_upgrade": UPGRADES[data]}}
    if path in PARTS: return {"id": f"{name}_{PARTS[path].split()[data]}"}
    if data and path != "diamond_hammer" or "nbt" in e: raise SystemExit(f"unmapped item {e}")
    return {"id": name}


def element(e):
    kind = e["content_type"]
    if kind == "text": return {"type": "text", "text": e["text"]}
    if kind == "heading": return {"type": "heading", "text": e["text"], "level": e["level"]}
    if kind == "toc_list": return {"type": "chapters", "chapters": [{"text": i["text"], "chapter": i["category_link"]} for i in e["items"]]}
    if kind == "item":
        seen = []
        for i in map(item, e.get("items", [e])):
            if i not in seen: seen.append(i)
        return {"type": "items", "items": seen}
    if kind == "image":
        stem = pathlib.PurePosixPath(e["path"]).stem.lower(); stem = PICTURES.get(stem, stem)
        if stem not in have: raise SystemExit(f"no picture {e['path']}")
        return {"type": "image", "texture": f"ancientwarfare:textures/gui/manual/{stem}.png", "width": e["width"], "height": e["height"]}
    raise SystemExit(f"unknown content {kind}")


for f in sorted((old / "registry/manual").glob("*/*.json")):
    d = json.loads(f.read_text("utf-8-sig"), strict=False)  # the Chinese ones have line breaks inside their strings
    to = out / "aw_manual" / f.parent.name / f"{d['category']}.json"; to.parent.mkdir(parents=True, exist_ok=True)
    to.write_text(json.dumps({"content": [element(e) for e in d["content"]]}, indent=1, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")
(out / "textures/gui").mkdir(parents=True, exist_ok=True); shutil.copyfile(old / "textures/gui/manual.png", out / "textures/gui/manual.png")
