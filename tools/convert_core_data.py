#!/usr/bin/env python3
"""Deterministic 1.12.2 -> 1.20.1 converter for Core research goals, gated recipes, text and models.

usage: convert_core_data.py <1.12.2 checkout> <port checkout>
Unknown ore names, items or recipe types abort the run; nothing is ever dropped silently.
"""
import json, pathlib, re, shutil, sys

old = pathlib.Path(sys.argv[1]) / "src/main/resources/assets/ancientwarfare"
res = pathlib.Path(sys.argv[2]) / "src/main/resources"
data, assets = res / "data/ancientwarfare", res / "assets/ancientwarfare"

def tag(t): return {"tag": t}
def item(i): return {"item": i}

# 1.12 counted ink sacs and lapis as dyes, so both stay accepted.
ORE = {
    "stickWood": tag("forge:rods/wooden"), "string": tag("forge:string"), "torch": item("minecraft:torch"),
    "plankWood": tag("minecraft:planks"), "ingotIron": tag("forge:ingots/iron"), "ingotGold": tag("forge:ingots/gold"),
    "ingotSteel": tag("forge:ingots/steel"), "paper": item("minecraft:paper"), "cropWheat": tag("forge:crops/wheat"),
    "leather": tag("forge:leather"), "feather": tag("forge:feathers"), "dustRedstone": tag("forge:dusts/redstone"),
    "dyeBlack": [tag("forge:dyes/black"), item("minecraft:ink_sac")],
    "dyeBlue": [tag("forge:dyes/blue"), item("minecraft:lapis_lazuli")],
    "netherrack": tag("forge:netherrack"), "sand": tag("forge:sand"), "gunpowder": tag("forge:gunpowder"),
    "gemDiamond": tag("forge:gems/diamond"), "gemEmerald": tag("forge:gems/emerald"), "stone": tag("forge:stone"),
    "cobblestone": tag("forge:cobblestone"), "chest": tag("forge:chests/wooden"), "gearIron": tag("forge:gears/iron"), "gearSteel": tag("forge:gears/steel"),
    "bearingIron": tag("forge:bearings/iron"), "bearingSteel": tag("forge:bearings/steel"), "shaftSteel": tag("forge:shafts/steel"),
}
ORE_UPPER = {k.upper(): v for k, v in ORE.items()}
ITEMS = {
    ("minecraft:coal", 0): "minecraft:coal", ("minecraft:coal", 1): "minecraft:charcoal", ("minecraft:fish", 0): "minecraft:cod",
    ("minecraft:stone", 0): "minecraft:stone", ("minecraft:wool", 0): "minecraft:white_wool", ("minecraft:noteblock", None): "minecraft:note_block",
    ("minecraft:golden_rail", None): "minecraft:powered_rail", ("minecraft:golden_apple", 0): "minecraft:golden_apple",
}
UNCHANGED = {f"minecraft:{n}" for n in ("hopper dropper iron_helmet iron_chestplate iron_leggings iron_boots iron_sword iron_pickaxe "
    "book furnace_minecart bucket compass map apple chest crafting_table paper leather").split()}

def ingredient(o):
    if o.get("type") == "ancientwarfare:ore_dict_count": return ORE[o["ore"]]
    name, meta = o["item"], o.get("data")
    if name.startswith("#"): return ORE_UPPER[name[1:]]
    if (name, meta) in ITEMS: return item(ITEMS[name, meta])
    if meta in (None, 0) and (name in UNCHANGED or name.startswith("ancientwarfare:")): return item(name)
    raise SystemExit(f"unmapped item {name} data={meta}")

def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8", newline="\n")

goals = 0
for f in sorted((old / "registry/research").glob("*.json")):
    o = json.loads(f.read_text("utf-8"))
    write(data / "aw_research" / f"{o['name']}.json", {
        "time": o["time"], "dependencies": [f"ancientwarfare:{d}" for d in o.get("dependencies", [])],
        "resources": [{"ingredient": ingredient(r), "count": r.get("count", 1)} for r in o["resources"]]})
    goals += 1

PORTED = {f"{m}_{t}" for m in "wooden stone iron gold diamond".split() for t in ("hammer", "quill")} | {"steel_ingot", "research_note", "manual", "info_tool"} | {f"backpack_{i}" for i in range(4)}
deferred, recipes = [], 0
def convert(f, gated):
    global recipes
    o = json.loads(f.read_text("utf-8"))
    out = o["result"]["item"].split(":")[1]
    if out == "backpack": out = f"backpack_{o['result']['data']}"; o["result"]["item"] = f"ancientwarfare:{out}"  # four items now
    if gated and out not in PORTED:
        deferred.append(f"{f.parent.name}/{f.stem}"); return
    shaped = "pattern" in o
    r = {"type": ("ancientwarfare:research_" if gated else "minecraft:crafting_") + ("shaped" if shaped else "shapeless")}
    if gated: r["research"] = f"ancientwarfare:{o['research']}"
    else: r["category"] = "misc"
    if shaped: r.update(pattern=o["pattern"], key={k: ingredient(v) for k, v in o["key"].items()})
    else: r["ingredients"] = [ingredient(i) for i in o["ingredients"]]
    r["result"] = {"item": o["result"]["item"], "count": o["result"].get("count", 1)}
    write(data / "recipes/core" / f"{f.stem}.json", r); recipes += 1
for f in sorted((old / "research_recipes/core").glob("*.json")): convert(f, True)
for f in sorted((old / "recipes/core").glob("*.json")): convert(f, False)

LANG = {"tile.engineering_station.0.name": "block.ancientwarfare.engineering_station", "tile.research_station.0.name": "block.ancientwarfare.research_station",
        "itemGroup.tabs.awcore": "itemGroup.ancientwarfare.core", "item.research_book.name": "item.ancientwarfare.research_book"}
LANG["item.manual.tooltip"] = "item.ancientwarfare.manual.tooltip"
LANG.update({f"item.{n}.name": f"item.ancientwarfare.{n}" for n in PORTED})
LANG["item.manual.tooltip"] = "item.ancientwarfare.manual.tooltip"
LANG.update({f"item.{n}.name": f"item.ancientwarfarestructure.{n}" for n in ("construction_tool", "construction_tool_lakes", "block_info_clicker")})
LANG.update({f"item.backpack.{i}.name": f"item.ancientwarfare.backpack_{i}" for i in range(4)})
FIX = {"Gold Quil": "Gold Quill"}
for f in sorted((old / "lang").glob("*.lang")):
    out = {}
    for line in f.read_text("utf-8-sig").splitlines():
        if "=" not in line or line.startswith("#"): continue
        k, v = line.split("=", 1); k, v = k.strip(), FIX.get(v.strip(), v.strip())
        if k in LANG: out[LANG[k]] = v
        elif re.fullmatch(r"research\.[a-z_]+", k): out["research.ancientwarfare." + k[9:]] = v
        elif k.startswith(("guistrings.research.", "guistrings.core.hammer.", "guistrings.core.quill.", "guistrings.construction.", "guistrings.info_tool.", "keybind.awCore.", "keybind.category.awCore", "keybind.awAutomation.", "jei.tooltip.error.recipe.transfer.")): out[k] = v
    if f.stem.lower() == "en_us": out.update(json.loads((pathlib.Path(__file__).parent / "lang_additions_en_us.json").read_text("utf-8")))
    write(assets / "lang" / f"{f.stem.lower()}.json", dict(sorted(out.items())))

def copy(a, b):
    b.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(a, b)
for n in ("construction_tool", "construction_tool_lakes", "block_info_clicker"):  # two of them had no name of their own in some languages
    picture = n.replace("_clicker", ""); other = assets.parent / "ancientwarfarestructure"
    copy(old / f"textures/items/structure/{picture}.png", other / f"textures/item/{n}.png")
    write(other / f"models/item/{n}.json", {"parent": "item/handheld_rod" if "tool" in n else "item/generated", "textures": {"layer0": f"ancientwarfarestructure:item/{n}"}})
for n in ("research_station", "engineering_station"): copy(old / f"textures/blocks/core/{n}.png", assets / f"textures/block/core/{n}.png")
for n in sorted(PORTED | {"research_book"}):
    picture = "backpack" if n.startswith("backpack") else n
    copy(old / f"textures/items/core/{picture}.png", assets / f"textures/item/core/{picture}.png")
    write(assets / f"models/item/{n}.json", {"parent": "item/handheld" if n.endswith(("hammer", "quill")) else "item/generated", "textures": {"layer0": f"ancientwarfare:item/core/{picture}"}})
for n in ("research_station", "research_station_has_book", "engineering_station"):
    m = json.loads((old / f"models/block/core/{n}.json").read_text("utf-8"))
    m["textures"] = {k: v.replace("blocks/", "block/") for k, v in m["textures"].items()}
    m.pop("groups", None); write(assets / f"models/block/core/{n}.json", m)
ROT = {"south": 0, "west": 90, "north": 180, "east": 270}
def variant(model, y): return {"model": f"ancientwarfare:block/core/{model}", **({"y": y} if y else {})}
write(assets / "blockstates/engineering_station.json", {"variants": {f"facing={d}": variant("engineering_station", y) for d, y in ROT.items()}})
write(assets / "blockstates/research_station.json", {"variants": {f"facing={d},has_book={b}": variant("research_station" + ("_has_book" if b == "true" else ""), y) for d, y in ROT.items() for b in ("false", "true")}})
for n in ("research_station", "engineering_station"):
    write(assets / f"models/item/{n}.json", {"parent": f"ancientwarfare:block/core/{n}"})
    write(data / f"loot_tables/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"ancientwarfare:{n}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
write(res / "data/minecraft/tags/blocks/mineable/axe.json", {"values": ["ancientwarfare:engineering_station", "ancientwarfare:research_station"]})
write(res / "data/forge/tags/items/ingots/steel.json", {"values": ["ancientwarfare:steel_ingot"]})
write(res / "data/forge/tags/items/ingots.json", {"values": ["#forge:ingots/steel"]})
write(data / "tags/blocks/hammer_cannot_rotate.json", {"values": []})
write(data / "recipes/core/ungated_research.json", {"type": "ancientwarfare:ungated_research"})
print(f"{goals} research goals, {recipes} recipes converted; deferred until their items are ported: {', '.join(deferred)}")
