#!/usr/bin/env python3
"""Deterministic 1.12.2 -> 1.20.1 converter for work sites, their upgrades, machine parts, and what crop farms know.

usage: convert_automation_data.py <1.12.2 checkout> <port checkout>
"""
import json, math, pathlib, shutil, sys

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

ORE = {"INGOTIRON": "forge:ingots/iron", "INGOTSTEEL": "forge:ingots/steel", "STICKWOOD": "forge:rods/wooden", "PLANKWOOD": "minecraft:planks", "CHEST": "forge:chests/wooden", "WORKBENCH": "forge:player_workstations/crafting_tables", "STRING": "forge:string", "FENCEWOOD": "forge:fences/wooden", "PANEGLASS": "forge:glass_panes", "OBSIDIAN": "forge:obsidian", "DYEGRAY": "forge:dyes/gray", "DYELIGHTGRAY": "forge:dyes/light_gray", "ENDERPEARL": "forge:ender_pearls",
       **{f"{old}{m}": f"forge:{new}/{m.lower()}" for old, new in (("GEAR", "gears"), ("SHAFT", "shafts")) for m in ("WOOD", "IRON", "STEEL")}}
LOADERS = [f"{NS}:chunk_loader_simple", f"{NS}:chunk_loader_deluxe"]
def part(o):
    n = o["item"]
    if n in LOADERS or n == "ancientwarfarenpc:routing_order": return {"item": n}
    if n == "minecraft:stonebrick" and o["data"] == 0: return {"item": "minecraft:stone_bricks"}
    if n == "minecraft:wool" and o["data"] == 0: return {"item": "minecraft:white_wool"}
    if n == "minecraft:sign": return {"tag": "minecraft:signs"}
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
for n in ("work_order", "routing_order"): recipe(f"npc/{n}", f"npc/{n}", {"item": f"ancientwarfarenpc:{n}"})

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

# ---- torque machines. Their models were turned and moved by code; here each part that moves by itself is a file of its own
TIERS = ["light", "medium", "heavy"]
def normal(p):
    """From the corners, as the old code did after loading; those in the files are not reliable."""
    a, b = ([p[i][k] - p[0][k] for k in range(3)] for i in (1, 2))
    c = (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]); long = math.sqrt(sum(x * x for x in c))
    return tuple(x / long for x in c) if long > 1e-9 else None
def obj(name, up=0.0):
    """Groups of faces; a face is a list of (position, texture, normal)."""
    v, t, n, groups = [], [], [], {}
    for line in (old / f"models/block/automation/{name}.obj").read_text().splitlines():
        w = line.split()
        if not w: continue
        if w[0] == "g": faces = groups.setdefault(w[1], [])
        elif w[0] == "v": v.append((float(w[1]), float(w[2]) + up, float(w[3])))
        elif w[0] == "vt": t.append((float(w[1]), float(w[2])))
        elif w[0] == "vn": n.append(tuple(map(float, w[1:4])))
        elif w[0] == "f":
            f = [(v[a - 1], t[b - 1], n[c - 1]) for a, b, c in (map(int, x.split("/")) for x in w[1:])]
            faces.append([(p, uv, normal([q[0] for q in f]) or was) for p, uv, was in f])
    return groups
def pick(groups, *starts):
    """Takes these groups out, as the old code did: what is asked for first is gone for the next."""
    names = [g for g in groups if any(g.startswith(s) for s in starts)]
    return [f for g in names for f in groups.pop(g)]
def turned(faces, quarters):
    """Around the middle of the block, seen from the front."""
    c, s = math.cos(quarters * math.pi / 2), math.sin(quarters * math.pi / 2)
    spin = lambda x, y: (x * c - y * s, x * s + y * c)
    return [[((lambda q: (q[0] + 0.5, q[1] + 0.5, p[2]))(spin(p[0] - 0.5, p[1] - 0.5)), t, (*spin(n[0], n[1]), n[2])) for p, t, n in f] for f in faces]
def moved(faces, up): return [[((p[0], p[1] + up, p[2]), t, n) for p, t, n in f] for f in faces]
def shape(name, faces, both=True):
    lines, seen = ["mtllib machine.mtl"], ({}, {}, {})
    body = ["usemtl machine"]
    def at(kind, value):
        value = tuple(f"{round(x, 6) + 0.0:.6f}" for x in value)
        if value not in seen[kind]: seen[kind][value] = len(seen[kind]) + 1
        return seen[kind][value]
    for f in faces:
        body.append("f " + " ".join(f"{at(0, p)}/{at(1, t)}/{at(2, n)}" for p, t, n in f))
        if both: body.append("f " + " ".join(f"{at(0, p)}/{at(1, t)}/{at(2, [-x for x in n])}" for p, t, n in reversed(f)))
    for kind, word in enumerate(("v", "vt", "vn")): lines += [f"{word} {' '.join(value)}" for value in seen[kind]]
    p = assets / f"models/block/torque/{name}.obj"; p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text("\n".join(lines + body) + "\n", encoding="utf-8", newline="\n")
(assets / "models/block/torque").mkdir(parents=True, exist_ok=True)
(assets / "models/block/torque/machine.mtl").write_text("newmtl machine\nmap_Kd #machine\n", encoding="utf-8", newline="\n")
def model(name, part, texture, **more):
    t = f"{NS}:block/torque/{texture}"
    copy(old / f"textures/model/automation/{texture}.png", assets / f"textures/block/torque/{texture}.png")
    write(assets / f"models/{name}.json", {"parent": "minecraft:block/block", "loader": "forge:obj", "model": f"{NS}:models/block/torque/{part}.obj", "flip_v": True, "automatic_culling": False, "textures": {"machine": t, "particle": t}, **more})
def nothing(name, texture): write(assets / f"models/block/{name}.json", {"textures": {"particle": f"{NS}:block/torque/{texture}"}})
SIX = {"down": {"x": 90}, "up": {"x": 270}, "north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}}
def machine(name, tier=None, loot=True):
    full, i = name if tier is None else f"{name}_{tier}", 0 if tier is None else TIERS.index(tier)
    write(data / f"loot_tables/blocks/{full}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:{full}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    text[f"block.{NS}.{full}"] = lang.get(f"tile.{name}.{i}.name") or lang[f"tile.{name}.name"]
    recipe(f"automation/torque/{full}", f"automation/{full}", {"item": f"{NS}:{full}"})
    MACHINES.append(full)
MACHINES = []

g = obj("torque_shaft", 0.5)
parts = {"input": pick(g, "southShaft."), "output": pick(g, "northShaft."), "shaft": pick(g, "shaft."), "box": pick(g, "gearBox.")}
if g: raise SystemExit(f"unknown parts {g.keys()}")
for k, f in parts.items(): shape(f"shaft_{k}", f)
shape("shaft_item", sum(parts.values(), []))
for tier in TIERS:
    machine("torque_shaft", tier); nothing(f"torque_shaft_{tier}", f"torque_shaft_{tier}")
    for k in parts: model(f"block/torque/shaft_{k}_{tier}", f"shaft_{k}", f"torque_shaft_{tier}")
    model(f"item/torque_shaft_{tier}", "shaft_item", f"torque_shaft_{tier}")
    write(assets / f"blockstates/torque_shaft_{tier}.json", {"variants": {"": {"model": f"{NS}:block/torque_shaft_{tier}"}}})
g = obj("torque_transport", 0.5)
heads = {d: pick(g, f"{d}Shaft.") for d in ("down", "up", "north", "south", "west", "east")}
box = pick(g, "gearBox.")
box_and_ends = box + heads["north"] + heads["south"]
if g: raise SystemExit(f"unknown parts {g.keys()}")
for d, f in heads.items(): shape(f"head_{d}", f)
shape("box", box)
for name, shown in (("junction", ("north", "east", "west")), ("distributor", ("south", "east", "west"))):
    shape(f"{name}_item", box + sum((heads[d] for d in shown), []))
    for tier in TIERS:
        full = f"torque_{name}_{tier}"; machine(f"torque_{name}", tier)
        model(f"block/{full}", "box", full); model(f"item/{full}", f"{name}_item", full)
        for d in heads: model(f"block/torque/{name}_{d}_{tier}", f"head_{d}", full)
        write(assets / f"blockstates/{full}.json", {"variants": {f"facing={d}": {"model": f"{NS}:block/{full}", **r} for d, r in SIX.items()}})

g = obj("flywheel_controller")
parts = {"input": pick(g, "inputGear"), "output": pick(g, "outputGear"), "spindle": pick(g, "spindle")}
rest = pick(g, "")
for k, f in parts.items(): shape(f"controller_{k}", f)
shape("controller", rest); shape("controller_item", rest + sum(parts.values(), []))
for tier in TIERS:
    full = f"flywheel_controller_{tier}"; machine("flywheel_controller", tier)
    model(f"block/{full}", "controller", full); model(f"item/{full}", "controller_item", full)
    for k in parts: model(f"block/torque/controller_{k}_{tier}", f"controller_{k}", full)
    write(assets / f"blockstates/{full}.json", {"variants": {f"facing={d}": {"model": f"{NS}:block/{full}", **SIX[d]} for d in TURN}})
for size in ("small", "large"):
    g = obj(f"flywheel_{size}")
    parts = {"extension": pick(g, "spindle.flywheelExtension."), "spindle": pick(g, "spindle."), "upper": pick(g, "shroudUpper."), "lower": pick(g, "shroudLower."), "window": pick(g, "windowLower."), "window_upper": pick(g, "windowUpper."), "bars": pick(g, "caseBars.")}
    if g: raise SystemExit(f"unknown parts {g.keys()}")
    for k, f in parts.items(): shape(f"flywheel_{size}_{k}", f)
    if size == "small": shape("flywheel_item", sum((parts[k] for k in ("spindle", "bars", "upper", "lower")), []))
    for tier in TIERS:
        for k in parts: model(f"block/torque/flywheel_{size}_{k}_{tier}", f"flywheel_{size}_{k}", f"flywheel_{size}_{tier}")
for tier in TIERS:
    full = f"flywheel_storage_{tier}"; machine("flywheel_storage", tier); nothing(full, f"flywheel_small_{tier}")
    model(f"item/{full}", "flywheel_item", f"flywheel_small_{tier}")
    write(assets / f"blockstates/{full}.json", {"variants": {"": {"model": f"{NS}:block/{full}"}}})

def generator(name, item=None, **parts):
    """@param parts what moves, the innermost first"""
    g = obj(name); taken = {k: pick(g, *v) for k, v in parts.items()}; rest = pick(g, "")
    machine(name); shape(name, rest); shape(f"{name}_item", rest + sum((f for k, f in taken.items() if item is None or k in item), []))
    for k, f in taken.items(): shape(f"{name}_{k}", f); model(f"block/torque/{name}_{k}", f"{name}_{k}", name)
    model(f"block/{name}", name, name); model(f"item/{name}", f"{name}_item", name)
    write(assets / f"blockstates/{name}.json", {"variants": {f"facing={d}": {"model": f"{NS}:block/{name}", **SIX[d]} for d in TURN}})
generator("hand_cranked_generator", output=["base.outputGear."], input=["base.inputGear."])
generator("waterwheel_generator", item=("output",), wheel=["waterwheelBase.waterwheelSpindle."], output=["base.outputGear."])
generator("windmill_generator", output=["base.outputGear."])
crank = "part1.crank_mount.piston_crank."
generator("stirling_generator", flywheel_arm=["part1.flywheel_mount.flywheel2.flywheel_arm"], piston_arm=[crank + "piston_arm."], piston_arm2=[crank + "piston_arm2."],
          flywheel=["part1.flywheel_mount.flywheel2."], crank=[crank], crank2=["part1.piston_crank2."])

g = obj("windmill_blade")
sail = {"shaft": moved(pick(g, "windmillShaft."), 0.5), "arm": pick(g, "bladeShaft."), "blade": pick(g, "blade."), "joint": pick(g, "bladeJoint.")}
if g: raise SystemExit(f"unknown parts {g.keys()}")
for k, f in sail.items(): shape(f"sail_{k}", f); model(f"block/torque/sail_{k}", f"sail_{k}", "windmill_blade")
shape("sail_item", sail["shaft"] + sail["arm"] + turned(sail["arm"], 1) + [f for i in range(4) for f in turned(sail["blade"] + sail["joint"], i)])
shape("windmill_blade_cube", pick(obj("windmill_blade_cube"), ""), False)
machine("windmill_blade"); model("block/windmill_blade", "windmill_blade_cube", "windmill_blade_cube"); nothing("windmill_blade_formed", "windmill_blade_cube")
seen = lambda size, turn=(0, 0, 0), up=0: {"rotation": list(turn), "translation": [0, up, 0], "scale": [size] * 3}
model("item/windmill_blade", "sail_item", "windmill_blade", display={"gui": seen(0.32, (30, 225, 90)), "ground": seen(0.125, up=3), "fixed": seen(0.25), "thirdperson_righthand": seen(0.375, (75, 225, 0), 2.5),
      "thirdperson_lefthand": seen(0.375, (75, 45, 0), 2.5), "firstperson_righthand": seen(0.2, (0, 135, 0)), "firstperson_lefthand": seen(0.2, (0, 135, 0))})
write(assets / "blockstates/windmill_blade.json", {"variants": {"formed=false": {"model": f"{NS}:block/windmill_blade"}, "formed=true": {"model": f"{NS}:block/windmill_blade_formed"}}})
p = res / "data/minecraft/tags/blocks/mineable/pickaxe.json"
write(p, {"values": sorted(set(read(p)["values"]) | {f"{NS}:{m}" for m in MACHINES if m != "windmill_blade"})})
p = res / "data/minecraft/tags/blocks/mineable/axe.json"
write(p, {"values": sorted(set(read(p)["values"]) | {f"{NS}:windmill_blade"})})

# ---- warehouse and automatic crafting
def block(name, old_name=None, state="0", folder="automation", mineable="pickaxe", gated=None):
    """What every block needs besides its models."""
    write(data / f"loot_tables/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:{name}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    old_name = old_name or name
    text[f"block.{NS}.{name}"] = lang.get(f"tile.{old_name}.{state}.name") or lang[f"tile.{old_name}.name"]
    recipe(f"{folder}/{name}", f"automation/{name}", {"item": f"{NS}:{name}"})
    p = res / f"data/minecraft/tags/blocks/mineable/{mineable}.json"
    write(p, {"values": sorted(set(read(p)["values"]) | {f"{NS}:{name}"})})
def picture(path):
    f = path.split("/")[-1]; copy(old / f"textures/blocks/automation/{f}.png", assets / f"textures/block/{f}.png"); return f"{NS}:block/{f}"
def cube(name, parent, textures, turns):
    write(assets / f"models/block/{name}.json", {"parent": f"minecraft:block/{parent}", "textures": {k: picture(v) for k, v in textures.items()}})
    write(assets / f"models/item/{name}.json", {"parent": f"{NS}:block/{name}"})
    write(assets / f"blockstates/{name}.json", {"variants": {f"facing={d}": {"model": f"{NS}:block/{name}", **({"y": y} if y else {})} for d, y in TURN.items()} if turns else {"": {"model": f"{NS}:block/{name}"}}})
defaults = lambda n: read(old / f"blockstates/automation/{n}.json")["defaults"]["textures"]
cube("warehouse_control", "cube", defaults("warehouse_control"), True); block("warehouse_control", mineable="axe")
cube("warehouse_crafting", "cube", defaults("warehouse_crafting"), True); block("warehouse_crafting")
cube("warehouse_interface", "cube_bottom_top", defaults("warehouse_interface"), False); block("warehouse_interface")
for i, (size, v) in enumerate(read(old / "blockstates/automation/warehouse_storage.json")["variants"]["size"].items()):
    cube(f"warehouse_storage_{size}", "cube_bottom_top", v["textures"], False); block(f"warehouse_storage_{size}", "warehouse_storage", i, mineable="axe")
def shaped(name, source, textures):
    """A model of its own, made for 1.12.2 in Blockbench or by hand."""
    m = read(old / f"models/block/automation/{source}.json")
    m = {k: v for k, v in m.items() if k in ("elements", "ambientocclusion", "display")}
    for e in m["elements"]:
        e.pop("name", None); e.pop("comment", None)
        e["faces"] = {d: f for d, f in e["faces"].items() if f["texture"] != "#missing"}
    write(assets / f"models/block/{name}.json", {"parent": "minecraft:block/block", "textures": {k: picture(v) for k, v in textures.items()}, **m})
shaped("warehouse_stock_viewer", "sign", defaults("warehouse_stock_viewer"))
write(assets / "blockstates/warehouse_stock_viewer.json", {"variants": {f"facing={d}": {"model": f"{NS}:block/warehouse_stock_viewer", **({"y": y} if y else {})} for d, y in TURN.items()}})
for lit in ("off", "on"):
    t = f"ancientwarfare:blocks/automation/warehouse_stock_linker_{lit}"
    shaped(f"warehouse_stock_linker_{lit}", "warehouse_stock_linker", {"texture": t, "particle": t})
write(assets / "blockstates/warehouse_stock_linker.json", {"variants": {f"facing={d},lit={'true' if lit == 'on' else 'false'}": {"model": f"{NS}:block/warehouse_stock_linker_{lit}", **({"y": y} if y else {})} for lit in ("off", "on") for d, y in TURN.items()}})
write(assets / "models/item/warehouse_stock_viewer.json", {"parent": f"{NS}:block/warehouse_stock_viewer"}); write(assets / "models/item/warehouse_stock_linker.json", {"parent": f"{NS}:block/warehouse_stock_linker_off"})
block("warehouse_stock_viewer"); block("warehouse_stock_linker")
shaped("auto_crafting", "auto_crafting", read(old / "models/block/automation/auto_crafting.json")["textures"])
write(assets / "blockstates/auto_crafting.json", {"variants": {f"facing={d}": {"model": f"{NS}:block/auto_crafting", "y": (y + 180) % 360} for d, y in TURN.items()}})
write(assets / "models/item/auto_crafting.json", {"parent": f"{NS}:block/auto_crafting"}); block("auto_crafting", folder="automation/worksite", mineable="axe")

cube("mailbox", "cube", defaults("mailbox"), True); block("mailbox")

# ---- with Create only: made of parts of the junction. Not in 1.12.2
shape("coupling_item", box_and_ends)
model("block/create_coupling", "box", "torque_junction_medium"); model("item/create_coupling", "coupling_item", "torque_junction_medium")
write(assets / "blockstates/create_coupling.json", {"variants": {f"facing={d}": {"model": f"{NS}:block/create_coupling", **r} for d, r in SIX.items()}})
WITH_CREATE = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "create"}]}
write(data / "loot_tables/blocks/create_coupling.json", {**WITH_CREATE, "type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:create_coupling"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
write(res / "data/ancientwarfare/recipes/automation/create_coupling.json", {**WITH_CREATE, "type": "ancientwarfare:research_shaped", "research": "ancientwarfare:the_wheel", "pattern": ["C", "A", "S"], "key": {"C": {"item": "create:shaft"}, "A": {"item": "create:andesite_casing"}, "S": {"tag": "forge:shafts/iron"}}, "result": {"item": f"{NS}:create_coupling"}})
text[f"block.{NS}.create_coupling"] = "Shaft Coupling"
p = res / "data/minecraft/tags/blocks/mineable/pickaxe.json"
write(p, {"values": read(p)["values"] + [{"id": f"{NS}:create_coupling", "required": False}]})

# ---- orders
npc = res / "assets/ancientwarfarenpc"
for n in ("work_order", "routing_order"):
    copy(old / f"textures/items/npc/{n}.png", npc / f"textures/item/{n}.png")
    write(npc / f"models/item/{n}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"ancientwarfarenpc:item/{n}"}})

more = json.loads((pathlib.Path(__file__).parent / "lang_automation_en_us.json").read_text("utf-8"))
write(assets / "lang/en_us.json", {**text, **more})
print(f"{len(PARTS)} parts, {len(SITES)} work sites, {len(MACHINES)} machines, {len(UPGRADES)} upgrades, {len(list((data / 'aw_farming').rglob('*.json')))} farming files")
