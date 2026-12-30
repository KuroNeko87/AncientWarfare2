#!/usr/bin/env python3
"""Deterministic 1.12.2 -> 1.20.1 converter for work sites, their upgrades, machine parts, and what crop farms know.

usage: convert_automation_data.py <1.12.2 checkout> <port checkout>
"""
import json, pathlib, shutil, sys

old = pathlib.Path(sys.argv[1]) / "src/main/resources/assets/ancientwarfare"
res = pathlib.Path(sys.argv[2]) / "src/main/resources"
NS = "ancientwarfareautomation"
data, assets, core = res / f"data/{NS}", res / f"assets/{NS}", res / "assets/ancientwarfare"
def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=1, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")
def copy(a, b): b.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(a, b)
def read(path): return json.loads(path.read_text("utf-8"))
lang = {}
for line in (old / "lang/en_US.lang").read_text("utf-8-sig").splitlines():
    if "=" in line: k, v = line.split("=", 1); lang[k.strip()] = v.strip()
text = {}

# ---- machine parts: one item with damage values in 1.12.2, nine items here, because tags cannot tell components apart
PARTS = [f"{m}_{p}" for p in ("gear", "bearings", "shaft") for m in ("wooden", "iron", "steel")]
for i, n in enumerate(PARTS):
    copy(old / f"textures/items/automation/{n}.png", core / f"textures/item/automation/{n}.png")
    write(core / f"models/item/{n}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"ancientwarfare:item/automation/{n}"}})
    text[f"item.ancientwarfare.{n}"] = lang[f"item.component.{i}.name"].replace("Set Set", "Set")
for p, group in (("gear", "gears"), ("bearings", "bearings"), ("shaft", "shafts")):
    for m, material in (("wooden", "wood"), ("iron", "iron"), ("steel", "steel")):
        write(res / f"data/forge/tags/items/{group}/{material}.json", {"values": [f"ancientwarfare:{m}_{p}"]})

ORE = {"INGOTIRON": "forge:ingots/iron", "INGOTSTEEL": "forge:ingots/steel", "STICKWOOD": "forge:rods/wooden", "PLANKWOOD": "minecraft:planks", "CHEST": "forge:chests/wooden", "GEARWOOD": "forge:gears/wood",
       "STRING": "forge:string", "FENCEWOOD": "forge:fences/wooden", "OBSIDIAN": "forge:obsidian", "DYEGRAY": "forge:dyes/gray", "ENDERPEARL": "forge:ender_pearls"}
LOADERS = [f"{NS}:chunk_loader_simple", f"{NS}:chunk_loader_deluxe"]
def part(o):
    n = o["item"]
    if n in LOADERS: return {"item": n}
    if n == "minecraft:stonebrick" and o["data"] == 0: return {"item": "minecraft:stone_bricks"}
    if n == "#PAPER": return {"item": "minecraft:paper"}
    if n.startswith("#"): return {"tag": ORE[n[1:]]}
    if o.get("type") == "ancientwarfare:item_nbt_relaxed":
        if n != "minecraft:enchanted_book" or ",id:35s" not in o["nbt"]: raise SystemExit(f"unknown {o}")
        return {"type": "neoforge:components", "items": n, "components": {"minecraft:stored_enchantments": {"levels": {"minecraft:fortune": int(o["nbt"].split("lvl:")[1][0])}}}}
    if n.startswith("minecraft:") and n.split("_")[-1].split(":")[-1] in ("pickaxe", "axe", "shovel", "hoe", "apple", "sword", "rod"): return {"item": n}
    raise SystemExit(f"unmapped item {n}")
def recipe(file, name, result, gated=True):
    r = read(old / f"{'research_recipes' if gated else 'recipes'}/{file}.json")
    head = {"type": "ancientwarfare:research_shaped", "research": f"ancientwarfare:{r['research']}"} if gated else {"type": "minecraft:crafting_shaped", "category": "misc"}
    write(res / f"data/ancientwarfare/recipes/{name}.json", {**head, "pattern": r["pattern"], "key": {k: part(v) for k, v in r["key"].items()}, "result": result})
for n in PARTS: recipe(f"automation/{n}", f"automation/{n}", {"item": f"ancientwarfare:{n}"}, False)
recipe("npc/work_order", "npc/work_order", {"item": "ancientwarfarenpc:work_order"})

# ---- work sites
SITES = ["crop_farm", "tree_farm", "fruit_farm", "animal_farm", "fish_farm", "quarry"]
TURN = {"north": 0, "east": 90, "south": 180, "west": 270}
for site in SITES:
    t = {k: f"{NS}:block/{v.split('/')[-1]}" for k, v in read(old / f"blockstates/automation/{site}.json")["defaults"]["textures"].items()}
    idle = f"{site}_rear_inactive"
    for f in [v.split("/")[-1] for v in t.values()] + [idle]:
        copy(old / f"textures/blocks/automation/{f}.png", assets / f"textures/block/{f}.png")
        meta = old / f"textures/blocks/automation/{f}.png.mcmeta"
        if meta.exists(): write(assets / f"textures/block/{f}.png.mcmeta", read(meta))
    write(assets / f"models/block/{site}.json", {"parent": "minecraft:block/cube", "textures": {**t, "south": f"{NS}:block/{idle}"}})
    write(assets / f"models/block/{site}_active.json", {"parent": "minecraft:block/cube", "textures": t})
    write(assets / f"models/item/{site}.json", {"parent": f"{NS}:block/{site}"})
    write(assets / f"blockstates/{site}.json", {"variants": {f"active={a},facing={d}": {"model": f"{NS}:block/{site}{'_active' if a == 'true' else ''}", **({"y": y} if y else {})} for a in ("false", "true") for d, y in TURN.items()}})
    write(data / f"loot_tables/blocks/{site}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:{site}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    text[f"block.{NS}.{site}"] = lang[f"tile.{site}.name"]
    recipe(f"automation/worksite/{site}", f"automation/{site}", {"item": f"{NS}:{site}"})
p = res / "data/minecraft/tags/blocks/mineable/axe.json"
write(p, {"values": sorted(set(read(p)["values"]) | {f"{NS}:{s}" for s in SITES})})

# ---- chunk loaders
for site in [l.split(":")[1] for l in LOADERS]:
    t = {k: f"{NS}:block/{v.split('/')[-1]}" for k, v in read(old / f"blockstates/automation/{site}.json")["defaults"]["textures"].items()}
    for f in t.values(): copy(old / f"textures/blocks/automation/{f.split('/')[-1]}.png", assets / f"textures/block/{f.split('/')[-1]}.png")
    write(assets / f"models/block/{site}.json", {"parent": "minecraft:block/cube_bottom_top", "textures": t})
    write(assets / f"models/item/{site}.json", {"parent": f"{NS}:block/{site}"})
    write(assets / f"blockstates/{site}.json", {"variants": {"": {"model": f"{NS}:block/{site}"}}})
    write(data / f"loot_tables/blocks/{site}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:{site}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    text[f"block.{NS}.{site}"] = lang[f"tile.{site}.name"]
    recipe(f"automation/{site}", f"automation/{site}", {"item": f"{NS}:{site}"})
p = res / "data/minecraft/tags/blocks/mineable/pickaxe.json"
write(p, {"values": sorted(set(read(p)["values"]) | set(LOADERS))})

# ---- upgrades. The order is that of the damage values
UPGRADES = "size_medium size_large quarry_medium quarry_large enchanted_tools_1 enchanted_tools_2 tool_quality_1 tool_quality_2 tool_quality_3 basic_chunk_loader quarry_chunk_loader".split()
PICTURES = "bounds_medium bounds_large quarry_medium quarry_large enchanted_tools_1 enchanted_tools_2 quality_tools_1 quality_tools_2 quality_tools_3 chunkloader_basic chunkloader_quarry".split()
for i, (n, picture) in enumerate(zip(UPGRADES, PICTURES)):
    copy(old / f"textures/items/automation/upgrade_{picture}.png", assets / f"textures/item/upgrade_{n}.png")
    write(assets / f"models/item/worksite_upgrade_{n}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/upgrade_{n}"}})
    text[f"item.{NS}.worksite_upgrade.{n}"] = lang[f"item.worksite_upgrade.{i}.name"]
    recipe(f"automation/worksite/upgrade/{n}", f"automation/upgrade_{n}", {"item": f"{NS}:worksite_upgrade", "nbt": {"upgrade": n}})
write(assets / "models/item/worksite_upgrade.json", {"parent": f"{NS}:item/worksite_upgrade_size_medium", "overrides": [{"predicate": {f"{NS}:upgrade": i / 100}, "model": f"{NS}:item/worksite_upgrade_{n}"} for i, n in enumerate(UPGRADES)]})

# ---- what crop farms know beyond ordinary crops
RENAMED = {"minecraft:reeds": "minecraft:sugar_cane", "minecraft:grass": "minecraft:grass_block", "minecraft:grass_path": "minecraft:dirt_path"}
KIND = {"keep_bottom": "keep_bottom", "mature_defined": "ripe", "break_only": "take", "tall": "tall"}
def farming(block, file=None, **o):
    block = RENAMED.get(block, block) if isinstance(block, str) else block
    write(data / f"aw_farming/{file or block.strip('#').split(':')[1]}.json", {"kind": o.pop("kind"), "block": block, **o})
for c in read(old / "registry/crop_farm/crop_blocks.json")["crops"]:
    more = {"ripe": {k: str(v) for k, v in c["mature"].items()}} if "mature" in c else {"height": c["properties"]["height"]} if c["type"] == "tall" else {}
    farming(c["crop"], kind=KIND[c["type"]], **more)
for s in read(old / "registry/crop_farm/soil_blocks.json")["soils"]: farming(s["name"], kind="soil")
farming("minecraft:red_sand", kind="soil")  # was the same block as sand
for s in read(old / "registry/crop_farm/tillable_blocks.json")["tillable_mapping"]: farming(s["tillable"], kind="soil", tilled=RENAMED.get(s["tilled"], s["tilled"]))
farming("minecraft:torchflower", kind="take")  # newer than 1.12.2: this crop turns into another block when it is ripe
# ---- trees and fruit
MORE_LEAVES = {"oak": ["azalea", "flowering_azalea"]}  # newer than 1.12.2; they grow on oak logs
for t in read(old / "registry/tree_farm/tree_scanners.json")["tree_scanners"]:
    kind = t["trunk"]["properties"]["variant"]
    if t["leaf"]["properties"]["variant"] != kind: raise SystemExit(f"unknown tree {t}")
    leaves = [f"minecraft:{k}_leaves" for k in [kind, *MORE_LEAVES.get(kind, [])]]
    farming(f"minecraft:{kind}_log", f"tree/{kind}", kind="tree", leaves=leaves if len(leaves) > 1 else leaves[0], leaf_distance=t["max_leaf_distance"], search=t["next_block_search"])
# Newer than 1.12.2, or known there by their material only.
farming("minecraft:cherry_log", "tree/cherry", kind="tree", leaves="minecraft:cherry_leaves", leaf_distance=6, search="all_up_or_level")
farming(["minecraft:mangrove_log", "minecraft:mangrove_roots"], "tree/mangrove", kind="tree", leaves="minecraft:mangrove_leaves", leaf_distance=6, search="all_around")
for k in ("crimson", "warped"): farming(f"minecraft:{k}_stem", f"tree/{k}", kind="tree", leaves=[f"minecraft:{'nether' if k == 'crimson' else k}_wart_block", "minecraft:shroomlight"], leaf_distance=4, search="all_around")
farming("minecraft:mushroom_stem", "tree/mushroom", kind="tree", leaves=["minecraft:red_mushroom_block", "minecraft:brown_mushroom_block"], leaf_distance=4, search="all_around")
SOIL = {"minecraft:dirt": ["minecraft:dirt", "minecraft:coarse_dirt", "minecraft:podzol", "minecraft:rooted_dirt", "minecraft:moss_block", "minecraft:mud"], "minecraft:grass": ["minecraft:grass_block"]}
soils = [b for s in read(old / "registry/tree_farm/tree_soil_blocks.json")["soils"] for b in SOIL.get(s["name"], [s["name"]])]
farming(soils + ["minecraft:crimson_nylium", "minecraft:warped_nylium"], "tree/soil", kind="tree_soil")
farming("minecraft:sweet_berry_bush", "fruit/sweet_berries", kind="fruit", ripe={"age": "3"}, picked={"age": "1"})
farming(["minecraft:cave_vines", "minecraft:cave_vines_plant"], "fruit/glow_berries", kind="fruit", ripe={"berries": "true"}, picked={"berries": "false"})
# ---- crops of other mods that are more than a crop in stages. Everything else of theirs needs no file
def others(mod, file, block, **o): farming([f"{mod}:{b}" for b in block] if isinstance(block, list) else f"{mod}:{block}", f"{mod}/{file}", conditions=[{"type": "neoforge:mod_loaded", "modid": mod}], **o)
others("farmersdelight", "budding_tomatoes", "budding_tomatoes", kind="grow")
others("farmersdelight", "tomatoes", "tomatoes", kind="pick", height=3, ripe={"age": "3"}, picked={"age": "0"}, drop="farmersdelight:tomato", drop_most=2)
others("farmersdelight", "rice", "rice", kind="grow", in_water=True)
others("farmersdelight", "rich_soil", "rich_soil", kind="soil", tilled="farmersdelight:rich_soil_farmland")
others("farm_and_charm", "tomatoes", ["tomato_crop", "tomato_crop_body"], kind="pick", height=4, ripe={"age": "4"}, picked={"age": "1"}, drop="farm_and_charm:tomato", drop_most=2)
others("farm_and_charm", "fertilized_soil", "fertilized_soil", kind="soil", tilled="farm_and_charm:fertilized_farmland")
# Their wood is worked out from the whole tree by their own mod; block by block it would be lost. The tree farm asks that mod instead.
write(data / "tags/blocks/not_felled.json", {"values": [{"id": f"#dynamictrees:{t}", "required": False} for t in ("branches", "stripped_branches")]})
write(data / "tags/items/saplings.json", {"values": [s["sapling"]["name"] for s in read(old / "registry/tree_farm/saplings.json")["saplings"]]})
write(data / "tags/blocks/gourds.json", {"values": []}); write(data / "tags/items/plants.json", {"values": []})

# ---- animals: what counts as which, so that those of other mods are kept like the game's own. `c:` tags are filled by those mods
OVERHAUL = "dragnlivestock"  # Livestock Overhaul: replaces the game's animals; its mooshrooms are in no common tag
KINDS = {"cows": ("cow", ["cow", "mooshroom"], ["o_mooshroom", "moobloom"]), "sheep": ("sheep", ["sheep"], []), "chickens": ("chicken", ["chicken"], []), "pigs": ("pig", ["pig"], [])}
for kind, (common, ours, theirs) in KINDS.items():
    write(data / f"tags/entity_types/livestock/{kind}.json", {"values": [f"minecraft:{a}" for a in ours] + [{"id": f"#c:{common}", "required": False}] + [{"id": f"{OVERHAUL}:{a}", "required": False} for a in theirs]})
write(data / "tags/items/animal_food.json", {"values": [{"id": f"#{OVERHAUL}:o_{k}_eats", "required": False} for k in ("cow", "sheep", "chicken", "pig")]})
EGGS = ["", "ameraucana_", "cream_legbar_", "marans_", "olive_egger_", "sussex_silkie_", "ayam_cemani_", "orpington_", "polish_", "wyandotte_", "brahma_"]
write(data / "tags/items/animal_goods.json", {"values": [{"id": f"{OVERHAUL}:{e}egg", "required": False} for e in EGGS]})  # not the fertilized ones, which hatch

# ---- the work order
npc = res / "assets/ancientwarfarenpc"
copy(old / "textures/items/npc/work_order.png", npc / "textures/item/work_order.png")
write(npc / "models/item/work_order.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "ancientwarfarenpc:item/work_order"}})

more = json.loads((pathlib.Path(__file__).parent / "lang_automation_en_us.json").read_text("utf-8"))
write(assets / "lang/en_us.json", {**text, **more})
print(f"{len(PARTS)} parts, {len(SITES)} work sites, {len(UPGRADES)} upgrades, {len(list((data / 'aw_farming').rglob('*.json')))} farming files")
