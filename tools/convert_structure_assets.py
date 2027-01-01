#!/usr/bin/env python3
"""Deterministic 1.12.2 -> 1.20.1 converter for the models, textures, sounds and item models of the structure blocks.

usage: convert_structure_assets.py <1.12.2 checkout> <port checkout>
Unknown textures or models abort the run; nothing is ever dropped silently.
"""
import itertools, json, pathlib, re, shutil, sys, zipfile

old = pathlib.Path(sys.argv[1]) / "src/main/resources/assets"
out = pathlib.Path(sys.argv[2]) / "src/main/resources/assets/ancientwarfarestructure"
src = old / "ancientwarfare"
NS = "ancientwarfarestructure"
VANILLA = {"cobblestone": "cobblestone", "fire_layer_0": "fire_0", "log_oak": "oak_log", "log_oak_top": "oak_log_top", "wool_colored_red": "red_wool",
           **{f"planks_{a}": f"{b}_planks" for a, b in (("oak", "oak"), ("big_oak", "dark_oak"), ("birch", "birch"), ("spruce", "spruce"), ("jungle", "jungle"), ("acacia", "acacia"))}}
WOOD = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak"]
SIDES = ["north", "south", "west", "east"]
BOOL = ["true", "false"]
SIZES = [str(i) for i in range(8, 65, 8)]
TOTEM = "base mid mid_alt top wings irminsul_base irminsul_mid irminsul_top irminsul_side elephant_left elephant_right elephant_body xoltec_idol_body_left xoltec_idol_body_right xoltec_idol_head_left xoltec_idol_head_right".split()
HALVES = {"facing": SIDES, "part": ["bottom", "top"], "visible": BOOL}
# block: state properties that matter for the model
BLOCKS = {
    "table": {"variant": WOOD, **{f"leg_{c}": BOOL for c in ("northeast", "northwest", "southeast", "southwest")}},
    "bench": {"variant": WOOD, "axis": ["x", "z"], "legs": ["none", "both", "left", "right"]},
    "chair": {"variant": WOOD, "facing": SIDES, "visible": BOOL}, "stool": {"variant": WOOD},
    "fire_pit": {"lit": BOOL, "variant": ["default", "log", "square"]}, "brazier_flame": {"lit": BOOL}, "brazier_ember": {"lit": BOOL},
    "altar_candle": {}, "altar_long_cloth": {}, "altar_short_cloth": {}, "altar_lectern": {"facing": SIDES}, "altar_sun": {"facing": SIDES},
    "scissor_seat": {"facing": SIDES}, "tribal_stool": {"facing": SIDES}, "tribal_chair": {"facing": SIDES, "visible": BOOL}, "wooden_throne": {"facing": SIDES, "visible": BOOL},
    "golden_throne": {"facing": SIDES, "part": ["bottom", "top"]}, "golden_idol": {"facing": SIDES, "bottom_part": BOOL},
    "wooden_post": HALVES, "iron_cage": HALVES, "gibbet": HALVES, "stake": {**HALVES, "on_fire": BOOL}, "stretching_rack": {**HALVES, "part": ["south", "north"]},
    "totem_part": {"variant": TOTEM, "visible": BOOL, "facing": SIDES}, "gravestone": {"variant": [str(i) for i in range(1, 9)], "facing": SIDES},
    "loot_basket": {"facing": SIDES, "double": BOOL, "visible": BOOL}, "urn": {}, "drafting_station": {"facing": SIDES}, "advanced_spawner": {"transparent": BOOL},
    **{f"coin_stack_{m}": {"size": SIZES} for m in ("ancient", "gold", "silver", "copper")},
    **{n: {"facing": SIDES} for n in ("orc_totem_1", "orc_totem_2", "orc_totem_2_lit", "goblin_totem_1", "goblin_totem_2", "goblin_totem_2_lit")},
}
PARTS = {"table", "bench", "stake"}  # built from several models at once
HIDDEN = {"visible": "false", "bottom_part": "false"}
# items with one look per variant: property, values, other properties of the state shown
ITEMS = {"table": ("variant", WOOD), "bench": ("variant", WOOD), "chair": ("variant", WOOD), "stool": ("variant", WOOD), "fire_pit": ("variant", ["default", "log", "square"]),
         "totem_part": ("variant", TOTEM), "gravestone": ("variant", [str(i) for i in range(1, 9)]), **{f"coin_stack_{m}": ("size", SIZES) for m in ("ancient", "gold", "silver", "copper")}}
SHOWN = {"visible": "true", "facing": "south", "lit": "true", "part": "bottom", "bottom_part": "true", "legs": "both", "axis": "x", "double": "false", "on_fire": "false", "transparent": "false"}

def write(path, obj):
    path = out / path
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=1) + "\n", encoding="utf-8", newline="\n")

used, models = set(), {}
def texture(t):
    if t.startswith("#"): return t
    name = t.split(":")[-1].removeprefix("blocks/")
    if name.startswith("structure/"):
        f = src / "textures/blocks" / f"{name}.png"
        if not f.exists(): raise SystemExit(f"missing texture {t}")
        used.add(name); return f"{NS}:block/{name.removeprefix('structure/')}"
    if name not in VANILLA: raise SystemExit(f"unmapped texture {t}")
    return f"minecraft:block/{VANILLA[name]}"

BLOCK_DISPLAY = {"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]}, "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]}, "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]}, "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]}}
def model(ref):
    """Converts a model once and returns its new id."""
    if ref in models: return models[ref]
    name = ref.split(":")[-1]
    if not name.startswith("structure/"):
        known = {"cube": "minecraft:block/cube", "cube_all": "minecraft:block/cube_all", "fire_floor0": "minecraft:block/fire_floor0"}
        if name not in known: raise SystemExit(f"unmapped model {ref}")
        return known[name]
    j = json.loads((src / "models/block" / f"{name}.json").read_text("utf-8"))
    if "parent" in j and j["parent"] != "block/block": raise SystemExit(f"model {ref} has parent {j['parent']}")
    j.pop("__comment", None); j.pop("parent", None)
    j["textures"] = {k: texture(v) for k, v in j.get("textures", {}).items()}
    if j["textures"]: j["textures"].setdefault("particle", next(iter(j["textures"].values())))  # or breaking it sprays the pattern of a missing texture
    j.setdefault("display", BLOCK_DISPLAY)
    for e in j["elements"]:
        e.pop("name", None)
        e["faces"] = {k: v for k, v in e["faces"].items() if v["texture"][1:] in j["textures"] or v["texture"].startswith("#") and v["texture"] not in ("#missing", "#null", "null")}  # never painted, and not visible
        r = e.get("rotation")
        if r and r["angle"] not in (-45, -22.5, 0, 22.5, 45): raise SystemExit(f"model {ref} has angle {r['angle']}")
    new = name.removeprefix("structure/")
    write(f"models/block/{new}.json", {"render_type": "minecraft:cutout", **j})
    models[ref] = f"{NS}:block/{new}"
    return models[ref]

made = {}
def look(block, state, m, textures):
    """A model with other textures becomes a small child model, named after the states that ask for it first."""
    base = model(m)
    if not textures: return base
    t = {k: texture(v) for k, v in textures.items()}
    if base.startswith(NS):
        j = json.loads((out / f"models/block/{base.split('/')[-1]}.json").read_text("utf-8"))
        if all(j["textures"].get(k) == v for k, v in t.items()): return base
    key = (base, json.dumps(t, sort_keys=True))
    if key not in made:
        name = base.split("/")[-1] if base.startswith(NS) else block
        tail = state.get("variant") or (state.get("size") and f"{block}") or ""
        n = f"{name}_{tail}" if tail and tail != name else name
        while (out / f"models/block/{n}.json").exists() or n in made.values(): n += "_alt"
        t.setdefault("particle", next(iter(t.values())))
        write(f"models/block/{n}.json", {"parent": base, "render_type": "minecraft:cutout", "textures": t}); made[key] = n
    return f"{NS}:block/{made[key]}"

for d in ("models/block", "models/item", "blockstates", "textures/block"):
    p = out / d
    if p.exists():
        for f in p.rglob("*"):
            if f.is_file() and "building_marker" not in f.name and not f.stem.startswith("builder_") and f.stem not in ("structure_scanner", "structure_builder", "structure_builder_ticked", "construction_tool", "construction_tool_lakes", "block_info_clicker"): f.unlink()
write("models/block/empty.json", {"textures": {"particle": "minecraft:block/oak_planks"}})

def resolve(j, state):
    """Merges the parts of a Forge blockstate the way Forge 1.12 did. Returns [(model, y, textures)]."""
    v = j["variants"]; full = ",".join(f"{k}={state[k]}" for k in sorted(state))
    picked = [j.get("defaults", {})]
    if full in v: picked.append(v[full][0] if isinstance(v[full], list) else v[full])
    else:
        for k in sorted(state):
            if k in v: picked.append(v[k].get(state[k], {}))
    m, y, textures, subs = None, 0, {}, []
    for p in picked:
        m = p.get("model", m); y += p.get("y", 0); textures.update(p.get("textures", {}))
        s = p.get("submodel", {})
        subs += [{"model": s}] if isinstance(s, str) else s.values()
    return [(m, y % 360, textures)] + [(s["model"], (y + s.get("y", 0)) % 360, {**textures, **s.get("textures", {})}) for s in subs]

def entry(m, y): return {"model": m, **({"y": y} if y else {})}
def item(block, j, state, name):
    inv = j["variants"].get("inventory", {})
    if inv.get("model") == "builtin/generated":
        layer = next(iter(inv["textures"].values())); path = layer.split(":")[-1]
        f = src / "textures" / f"{path}.png"
        if not f.exists(): raise SystemExit(f"missing item texture {layer}")
        (out / "textures/item").mkdir(parents=True, exist_ok=True); shutil.copyfile(f, out / "textures/item" / f"{block}.png")
        return {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{block}"}}
    if "model" in inv and (src / "models/block" / f"{inv['model'].split(':')[-1]}.json").exists(): return {"parent": model(inv["model"])}
    looks = resolve(j, state)
    if len(looks) == 1: return {"parent": look(block, state, looks[0][0], looks[0][2]), "display": BLOCK_DISPLAY} if looks[0][0] == "cube" else {"parent": look(block, state, looks[0][0], looks[0][2])}
    if any(y for _, y, _ in looks):  # the table: an item model cannot turn its parts, so the legs are written out
        return table_item(looks, state)
    return {"loader": "forge:composite", "display": BLOCK_DISPLAY, "gui_light": "side",
            "textures": {"particle": "minecraft:block/oak_planks"}, "children": {f"p{i}": {"parent": look(block, state, m, t)} for i, (m, _, t) in enumerate(looks)}}
def table_item(looks, state):
    tex = json.loads((out / f"models/block/{look('x', state, looks[0][0], looks[0][2]).split('/')[-1]}.json").read_text("utf-8"))["textures"]
    elements = []
    for m, y, _ in looks:
        base = json.loads((src / "models/block" / f"{m.split(':')[-1]}.json").read_text("utf-8"))
        for e in base["elements"]:
            for _ in range(y // 90):
                (x0, a, z0), (x1, b, z1) = e["from"], e["to"]
                e = {"from": [16 - z1, a, x0], "to": [16 - z0, b, x1], "faces": {{"north": "east", "east": "south", "south": "west", "west": "north"}.get(k, k): {q: w for q, w in f.items() if q != "cullface"} for k, f in e["faces"].items()}}
            elements.append(e)
    return {"textures": tex, "display": BLOCK_DISPLAY, "elements": elements}

for block, props in BLOCKS.items():
    j = json.loads((src / f"blockstates/structure/{block}.json").read_text("utf-8"))
    names = sorted(props)
    states = [dict(zip(names, c)) for c in itertools.product(*(props[k] for k in names))]
    if block in PARTS:
        parts = {}
        for s in states:
            if any(s.get(k) == v for k, v in HIDDEN.items()): continue
            for i, (m, y, t) in enumerate(resolve(j, s)): parts.setdefault((look(block, s, m, t), y), []).append(s)
        multi = []
        for (m, y), when in parts.items():
            keep = {}  # only the properties this part depends on
            for k in names:
                values = sorted({s[k] for s in when})
                if len(values) < len(props[k]): keep[k] = "|".join(values)
            size = 1
            for k in names: size *= len(keep[k].split("|")) if k in keep else len(props[k])
            if size != len(when): multi.append({"when": {"OR": when}, "apply": entry(m, y)}); continue
            multi.append({**({"when": keep} if keep else {}), "apply": entry(m, y)})
        write(f"blockstates/{block}.json", {"multipart": multi})
    else:
        variants = {}
        for s in states:
            if any(s.get(k) == v for k, v in HIDDEN.items()): e = {"model": f"{NS}:block/empty"}
            else:
                (m, y, t), = resolve(j, s); e = entry(look(block, s, m, t), y)
            variants[",".join(f"{k}={s[k]}" for k in names)] = e
        write(f"blockstates/{block}.json", {"variants": variants})
    base = {k: SHOWN.get(k, props[k][0]) for k in names}
    if block in ITEMS:
        prop, values = ITEMS[block]
        for v in values: write(f"models/item/{block}/{v}.json", item(block, j, {**base, prop: v}, v))
        first = json.loads((out / f"models/item/{block}/{values[0]}.json").read_text("utf-8"))
        write(f"models/item/{block}.json", {**first, "overrides": [{"predicate": {f"{NS}:variant": i}, "model": f"{NS}:item/{block}/{v}"} for i, v in enumerate(values)]})
    else: write(f"models/item/{block}.json", item(block, j, base, block))

# drawn by code: only particles come from the model
for block, props, particle in (("advanced_loot_chest", ["north", "south", "west", "east"], "oak_planks"),):
    write(f"models/block/{block}.json", {"textures": {"particle": f"minecraft:block/{particle}"}})
    write(f"blockstates/{block}.json", {"variants": {"": {"model": f"{NS}:block/{block}"}}})
for block, looks in (("wooden_coffin", {w: f"{w}_planks" for w in WOOD}), ("stone_coffin", {"stone": "stone", "sandstone": "sandstone_top", "prismarine": "prismarine_bricks", "demonic": "nether_bricks"})):
    for v, t in looks.items(): write(f"models/block/{block}_{v}.json", {"textures": {"particle": f"minecraft:block/{t}"}})
    write(f"blockstates/{block}.json", {"variants": {f"variant={v}": {"model": f"{NS}:block/{block}_{v}"} for v in looks}})
for block in ("decorative_flag", "protection_flag"):
    write(f"models/block/{block}.json", {"textures": {"particle": "minecraft:block/oak_planks"}})
    write(f"blockstates/{block}.json", {"variants": {"": {"model": f"{NS}:block/{block}"}}})
def display(gui, ground, third, first, fixed):
    d = lambda t, r, s: {"rotation": r, "translation": t, "scale": [s] * 3}
    return {"gui": d(*gui), "ground": d(*ground), "thirdperson_righthand": d(*third), "firstperson_righthand": d(*first), "fixed": d(*fixed)}
write("models/item/advanced_loot_chest.json", {"parent": "minecraft:item/chest"})
flag = display(([0, -3, 0], [30, 45, 0], 0.525), ([0, 3, 0], [0, 0, 0], 0.25), ([0, 2.5, 0], [75, -45, 0], 0.6), ([0, 0, 0], [0, -45, 0], 0.4), ([0, 0, 0], [0, 0, 0], 0.5))
coffin = display(([0, -1, 0], [30, 45, 0], 0.32), ([0, 3, 0], [0, 0, 0], 0.2), ([0, 2.5, 0], [75, 45, 0], 0.25), ([0, 0, 0], [0, 45, 0], 0.25), ([0, 0, 0], [0, 0, 0], 0.3))
for n, d in (("decorative_flag", flag), ("protection_flag", flag), ("wooden_coffin", coffin), ("stone_coffin", coffin)):
    write(f"models/item/{n}.json", {"parent": "minecraft:builtin/entity", "textures": {"particle": "minecraft:block/oak_planks"}, "display": d})

for n in sorted(used):
    for ext in (".png", ".png.mcmeta"):
        f = src / "textures/blocks" / f"{n}{ext}"
        if f.exists():
            to = out / "textures/block" / f"{n.removeprefix('structure/')}{ext}"
            to.parent.mkdir(parents=True, exist_ok=True)
            if ext == ".png": shutil.copyfile(f, to)
            else: to.write_text(f.read_text("utf-8"), encoding="utf-8", newline="\n")
for a, b in (("textures/model/structure", "textures/entity/coffin"), ("textures/entity/structure/banner", "textures/entity/banner")):
    (out / b).mkdir(parents=True, exist_ok=True)
    for f in (src / a).glob("*.png"): shutil.copyfile(f, out / b / f.name)

sounds = json.loads((old / "ancientwarfarestructure/sounds.json").read_text("utf-8")); kept = {}
for n in "protection_flag_claim coffin_opens stone_coffin_opens sandstone_sarcophagus_opens prismarine_coffin_opens demonic_coffin_opens urn_break coin_stack_break coin_stack_interact iron_gate iron_gate_break wooden_gate wooden_gate_break".split():
    entries = [e if isinstance(e, str) else e["name"] for e in sounds[n]["sounds"]]; kept[n] = {"sounds": entries}
    for e in entries:
        f = old / "ancientwarfarestructure/sounds" / f"{e.split(':')[1]}.ogg"; (out / "sounds").mkdir(exist_ok=True)
        shutil.copyfile(f, out / "sounds" / f.name)

# The sounds of places, under the names the templates use. Only those a template plays, and in one archive like the voices of the people.
wanted = set()
for f in (src / "template").rglob("*.aws"):
    for m in re.finditer(r'ancientwarfarestructure:structures/([a-z0-9_]+)"', f.read_text("latin-1")): wanted.add(m[1])
files = {}
for n in sorted(wanted):
    if n not in sounds: print("no sound", n); continue
    entries = [e if isinstance(e, str) else e["name"] for e in sounds[n]["sounds"]]
    kept["structures/" + n] = {"sounds": [{"name": e, "stream": True} for e in entries]}
    for e in entries: files[f"assets/ancientwarfarestructure/sounds/{e.split(':')[1]}.ogg"] = old / "ancientwarfarestructure/sounds" / f"{e.split(':')[1]}.ogg"
with zipfile.ZipFile(pathlib.Path(sys.argv[2]) / "media/structure_sounds.zip", "w", zipfile.ZIP_STORED) as z:
    for n in sorted(files): z.writestr(zipfile.ZipInfo(n, (2020, 1, 1, 0, 0, 0)), files[n].read_bytes())
write("sounds.json", kept)

# gates and the construction site
(out / "textures/entity/gate").mkdir(parents=True, exist_ok=True); (out / "textures/item").mkdir(parents=True, exist_ok=True)
for f in (src / "textures/model/structure/gate").glob("*.png"): shutil.copyfile(f, out / "textures/entity/gate" / f.name)
for new, was in {"vertical_wooden": "wood_basic", "vertical_iron": "iron_basic", "single_wood": "wood_single", "single_iron": "iron_single", "double_wood": "wood_double", "double_iron": "iron_double", "drawbridge": "wood_rotating"}.items():
    shutil.copyfile(src / f"textures/items/structure/gates/gate_{was}.png", out / f"textures/item/gate_{new}.png")
    write(f"models/item/gate_{new}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/gate_{new}"}})
for t in ("top", "bottom", "side"): shutil.copyfile(src / f"textures/blocks/structure/builder_{t}.png", out / f"textures/block/builder_{t}.png")
write("models/block/structure_builder_ticked.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {k: f"{NS}:block/builder_{k}" for k in ("top", "bottom", "side")}})
write("models/block/sound_block.json", {"parent": "minecraft:block/cube_all", "textures": {"all": "minecraft:block/note_block"}})
for n in ("structure_builder_ticked", "sound_block"):
    write(f"blockstates/{n}.json", {"variants": {"": {"model": f"{NS}:block/{n}"}}}); write(f"models/item/{n}.json", {"parent": f"{NS}:block/{n}"})
write("models/block/statue.json", {"textures": {"particle": "minecraft:block/stone"}}); write("blockstates/statue.json", {"variants": {"": {"model": f"{NS}:block/statue"}}})
write("models/item/statue.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "minecraft:item/armor_stand"}})  # 1.12.2 showed a stick
write("blockstates/gate_proxy.json", {"variants": {"": {"model": f"{NS}:block/empty"}}})

npc = out.parent / "ancientwarfarenpc"
(npc / "textures/item").mkdir(parents=True, exist_ok=True); shutil.copyfile(src / "textures/items/npc/coin.png", npc / "textures/item/coin.png")
p = npc / "models/item/coin.json"; p.parent.mkdir(parents=True, exist_ok=True)
p.write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "ancientwarfarenpc:item/coin"}}, indent=1) + "\n", encoding="utf-8", newline="\n")
# ---- decoration made at any crafting table
ORE = {"STICKWOOD": "forge:rods/wooden", "COBBLESTONE": "forge:cobblestone", "LOGWOOD": "minecraft:logs", "DYEBLACK": "forge:dyes/black", "DYEWHITE": "forge:dyes/white", "DYERED": "forge:dyes/red", "DYEBLUE": "forge:dyes/blue", "DYEYELLOW": "forge:dyes/yellow", "FEATHER": "forge:feathers"}
TOTEMS = ("base", "mid", "mid_alt", "top")
for f in sorted((src / "recipes/structure").glob("*.json")):
    r = json.loads(f.read_text("utf-8")); nbt = r["result"]["nbt"]
    if f.stem == "totem_part_mid_alt": r["pattern"][1] = "RLE"  # was the mirror image of totem_part_mid, and a table takes both for the same
    variant = re.search(r'variant:"?(\w+)', nbt); size = re.search(r"size:(\d+)", nbt)
    look = {"size": size[1]} if size else {"variant": TOTEMS[int(variant[1].rstrip("b"))] if "totem" in f.stem else variant[1]}
    key = {k: {"tag": ORE[v["item"][1:]]} if v["item"].startswith("#") else {"type": "forge:partial_nbt", "item": v["item"], "nbt": {"metal": re.search(r'metal:"(\w+)', v["nbt"])[1]}} for k, v in r["key"].items()}
    p = out.parent.parent / f"data/ancientwarfare/recipes/structure/{f.stem}.json"; p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps({"type": "minecraft:crafting_shaped", "category": "building", "pattern": r["pattern"], "key": key, "result": {"item": r["result"]["item"], "nbt": {"BlockStateTag": look}}}, indent=1) + "\n", encoding="utf-8", newline="\n")

print(f"{len(BLOCKS)} blocks, {len(models)} models, {len(made)} recoloured, {len(used)} textures, {len(kept)} sounds")
