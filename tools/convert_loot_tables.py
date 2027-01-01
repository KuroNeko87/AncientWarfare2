#!/usr/bin/env python3
"""Deterministic 1.12.2 -> 1.20.1 converter for the chest loot tables. Also writes the drops and tool tags of the structure blocks.

usage: convert_loot_tables.py <1.12.2 checkout> <port checkout>
Items of other mods and items not ported yet become "ancientwarfare:item" entries, which go through the replacement rules when loot is
rolled and are passed over while nothing stands in for them. An unknown vanilla item aborts the run.
"""
import collections, json, pathlib, re, shutil, sys

old = pathlib.Path(sys.argv[1]) / "src/main/resources/assets/ancientwarfare/loot_tables"
res = pathlib.Path(sys.argv[2]) / "src/main/resources/data"
WOOD = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak"]
COLOR = "white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black".split()
RENAMED = {"boat": "oak_boat", "cooked_fish": "cooked_cod", "wooden_door": "oak_door", "fence": "oak_fence", "fence_gate": "oak_fence_gate", "sign": "oak_sign", "web": "cobweb",
    "reeds": "sugar_cane", "melon": "melon_slice", "melon_block": "melon", "speckled_melon": "glistering_melon_slice", "hardened_clay": "terracotta", "yellow_flower": "dandelion",
    "silver_glazed_terracotta": "light_gray_glazed_terracotta", "snow": "snow_block"}
BY_DATA = {"dye": {0: "ink_sac", 3: "cocoa_beans", 4: "lapis_lazuli", 15: "bone_meal"}, "coal": {0: "coal", 1: "charcoal"}, "sand": {0: "sand", 1: "red_sand"}, "skull": {0: "skeleton_skull", 2: "zombie_head"},
    "fish": dict(enumerate(["cod", "salmon", "tropical_fish", "pufferfish"])), "log": dict(enumerate(f"{w}_log" for w in WOOD[:4])), "log2": {0: "acacia_log", 1: "dark_oak_log"},
    "planks": dict(enumerate(f"{w}_planks" for w in WOOD)), "sapling": dict(enumerate(f"{w}_sapling" for w in WOOD)), "wooden_slab": dict(enumerate(f"{w}_slab" for w in WOOD)),
    **{k: dict(enumerate(f"{c}_{k}" for c in COLOR)) for k in ("wool", "carpet", "stained_glass", "stained_glass_pane")}}
UNCHANGED = set(("acacia_door acacia_fence acacia_fence_gate acacia_stairs apple arrow baked_potato beef beetroot beetroot_seeds beetroot_soup birch_door birch_fence birch_fence_gate birch_stairs blaze_powder "
    "blaze_rod bone book bookshelf bow bowl bread brick brown_mushroom bucket cactus cake carrot cauldron chainmail_boots chainmail_chestplate chainmail_helmet chainmail_leggings chest chest_minecart chicken clay "
    "clay_ball clock cobblestone compass cooked_beef cooked_chicken cooked_mutton cooked_porkchop cooked_rabbit cookie crafting_table dark_oak_door dark_oak_fence dark_oak_fence_gate dark_oak_stairs diamond "
    "diamond_axe diamond_boots diamond_chestplate diamond_helmet diamond_hoe diamond_horse_armor diamond_leggings diamond_pickaxe diamond_shovel diamond_sword dirt dragon_breath egg emerald enchanted_book "
    "experience_bottle feather fermented_spider_eye fishing_rod flint flint_and_steel flower_pot furnace furnace_minecart ghast_tear glass glass_bottle glass_pane glowstone_dust gold_block gold_ingot gold_nugget "
    "gold_ore golden_apple golden_axe golden_boots golden_carrot golden_chestplate golden_helmet golden_hoe golden_horse_armor golden_leggings golden_pickaxe golden_shovel golden_sword gravel gunpowder iron_axe "
    "iron_boots iron_chestplate iron_helmet iron_hoe iron_horse_armor iron_ingot iron_leggings iron_nugget iron_ore iron_pickaxe iron_shovel iron_sword jungle_door jungle_fence jungle_fence_gate jungle_stairs "
    "knowledge_book ladder lead leather leather_boots leather_chestplate leather_helmet leather_leggings magma_cream map melon_seeds milk_bucket minecart mushroom_stew mutton name_tag nether_wart oak_stairs "
    "painting paper poisonous_potato porkchop potato potion pumpkin pumpkin_pie pumpkin_seeds rabbit rabbit_foot rabbit_hide rabbit_stew rail red_mushroom redstone rotten_flesh saddle sea_lantern shears shield "
    "slime_ball snowball spider_eye splash_potion sponge spruce_door spruce_fence spruce_fence_gate spruce_stairs stick stone_axe stone_hoe stone_pickaxe stone_shovel stone_sword string sugar torch "
    "totem_of_undying water_bucket wheat wheat_seeds wooden_axe wooden_hoe wooden_pickaxe wooden_shovel wooden_sword writable_book").split())
ATTRIBUTES = {"generic.movementSpeed": "minecraft:generic.movement_speed", "generic.maxHealth": "minecraft:generic.max_health", "generic.attackDamage": "minecraft:generic.attack_damage"}
notes, parts = collections.Counter(), {}

def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=1, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")

# ---- text form of NBT, just enough to put names and enchantments into their new form
TOKEN = re.compile(r'\s*("(?:[^"\\]|\\.)*"|[{}\[\]:,]|[^\s{}\[\]:,"]+)')
def parse(text):
    t = TOKEN.findall(text); i = 0
    def value():
        nonlocal i
        c = t[i]; i += 1
        if c == "{":
            out = {}
            while t[i] != "}":
                k = t[i].strip('"'); i += 2; out[k] = value()
                if t[i] == ",": i += 1
            i += 1; return out
        if c == "[":
            out = []
            while t[i] != "]":
                out.append(value())
                if t[i] == ",": i += 1
            i += 1; return out
        return c
    return value()
def text(v):
    if isinstance(v, dict): return "{" + ",".join(f"{k}:{text(x)}" for k, x in v.items()) + "}"
    if isinstance(v, list): return "[" + ",".join(map(text, v)) + "]"
    return v
def component(s): return "'" + json.dumps({"text": json.loads(s)}, ensure_ascii=False).replace("\\", "\\\\").replace("'", "\\'") + "'"
ENCHANT = {"0": "protection", "16": "sharpness", "17": "smite", "19": "knockback", "20": "fire_aspect", "21": "looting", "32": "efficiency", "34": "unbreaking", "35": "fortune", "48": "power", "70": "mending"}
def nbt(name, tag):
    v = parse(tag)
    d = v.get("display", {})
    if "Name" in d: d["Name"] = component(d["Name"])
    if "Lore" in d: d["Lore"] = [component(x) for x in d["Lore"]]
    if "ench" in v:
        v["Enchantments"] = [{"id": '"minecraft:' + ENCHANT[re.sub(r"\D", "", e["id"])] + '"', "lvl": e["lvl"]} for e in v.pop("ench")]
    if name.startswith("ancientwarfarestructure:") and "variant" in v: v = {"BlockStateTag": {"variant": v["variant"]}}
    return text(v)

def vanilla(name, data):
    if name in BY_DATA:
        kinds = BY_DATA[name]
        if isinstance(data, dict):
            wanted = [kinds[i] for i in range(int(data["min"]), int(data["max"]) + 1)]
            parts[f"any_{name}"] = {"type": "minecraft:chest", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"minecraft:{w}"} for w in wanted]}]}
            return f"any_{name}"
        return kinds[int(data or 0)]
    if data not in (None, 0): raise SystemExit(f"unmapped data {name} {data}")
    n = RENAMED.get(name) or (f"music_disc_{name[7:]}" if name.startswith("record_") else name)
    if n == name and name not in UNCHANGED and not name.endswith("_glazed_terracotta"): raise SystemExit(f"unmapped item {name}")
    return n

def functions(name, fs, source):
    out, data = [], None
    for f in fs:
        f = json.loads(json.dumps(f)); kind = f["function"].split(":")[-1]; f["function"] = f"minecraft:{kind}"
        for c in f.get("conditions", []): c["condition"] = f"minecraft:{c['condition'].split(':')[-1]}"
        if kind == "set_data":
            data = f["data"]; extra = f.get("count")
            if extra is not None: out.append({"function": "minecraft:set_count", "count": extra})
            continue
        if kind == "set_nbt": f["tag"] = nbt(name, f["tag"]); f.pop("count", None)
        if kind == "enchant_randomly": f["enchantments"] = [e if ":" in e else f"minecraft:{e}" for e in f["enchantments"]]
        if kind == "set_attributes":
            for m in f["modifiers"]: m["attribute"] = ATTRIBUTES[m["attribute"]]
        out.append(f)
    return out, data

def entry(e, source):
    kind = e["type"].split(":")[-1]
    out = {"type": f"minecraft:{kind}", **{k: e[k] for k in ("weight", "quality") if k in e}}
    conditions = []
    for c in e.get("conditions", []):
        if c["condition"].endswith("entity_properties"): notes["entry for riders only, left for the NPCs"] += 1; return None
        conditions.append({**c, "condition": f"minecraft:{c['condition'].split(':')[-1]}"})
    if conditions: out["conditions"] = conditions
    if kind == "empty": return out
    name = e["name"]
    if kind == "loot_table":
        out["name"] = name; return out
    fs, data = functions(name, e.get("functions", []), source)
    if name == "forge:bucketfilled":
        fluid = next(parse(f["tag"])["FluidName"].strip('"') for f in e["functions"] if f["function"].endswith("set_nbt"))
        fs = [f for f in fs if not f["function"].endswith("set_nbt")]; notes[f"bucket of {fluid}"] += 1
        out.update(type="ancientwarfare:item", name=f"forge:bucketfilled/{fluid}")
    elif ":" in name and not name.startswith("minecraft:"):
        out.update(type="ancientwarfare:item", name=name + (f"/{int(data)}" if data else ""))
        if name == "rustic:fluid_bottle":  # a bottle of each drink today; the rules ask what was in it
            tags = [parse(f["tag"])["Fluid"] for f in fs if f["function"].endswith("set_nbt")]
            out["settings"] = {"Fluid.FluidName": tags[0]["FluidName"].strip('"')}
            fs = [f for f in fs if not f["function"].endswith("set_nbt")]
    else:
        n = vanilla(name.replace("minecraft:", ""), data)
        if n.startswith("any_"): out.update(type="minecraft:loot_table", name=f"ancientwarfare:chests/parts/{n}")
        else: out["name"] = f"minecraft:{n}"
    if fs: out["functions"] = fs
    return out

target = res / "ancientwarfare/loot_tables"
for d in ("chests", "entities"): shutil.rmtree(target / d, ignore_errors=True)
count = foreign = 0
for f in sorted(old.rglob("*.json")):
    j = json.loads(f.read_text("utf-8")); rel = f.relative_to(old); pools = []
    for i, p in enumerate(j["pools"]):
        q = {"name": f"{p['name']}_{i}" if sum(x["name"] == p["name"] for x in j["pools"]) > 1 else p["name"], "rolls": p["rolls"], **({"bonus_rolls": p["bonus_rolls"]} if "bonus_rolls" in p else {})}
        q["entries"] = [x for x in (entry(e, rel) for e in p["entries"]) if x]; foreign += sum(x["type"] == "ancientwarfare:item" for x in q["entries"])
        if q["entries"]: pools.append(q)
    write(target / rel, {"type": "minecraft:entity" if str(rel).startswith("entities") else "minecraft:chest", "pools": pools}); count += 1
for n, t in parts.items(): write(target / "chests/parts" / f"{n}.json", t)

# ---- drops of the structure blocks
def drop(entry): return {"type": "minecraft:block", "pools": [{"rolls": 1, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [entry]}]}
def item(block, *fs): return {"type": "minecraft:item", "name": f"ancientwarfarestructure:{block}", **({"functions": list(fs)} if fs else {})}
def looks(block): return {"function": "minecraft:copy_state", "block": f"ancientwarfarestructure:{block}", "properties": ["variant"]}
def data(*keys): return {"function": "minecraft:copy_nbt", "source": "block_entity", "ops": [{"source": k, "target": f"BlockEntityTag.{k}", "op": "replace"} for k in keys]}
AXE = "table chair bench stool scissor_seat tribal_stool tribal_chair wooden_throne wooden_post gibbet stake stretching_rack totem_part altar_lectern altar_long_cloth altar_short_cloth drafting_station decorative_flag protection_flag wooden_coffin advanced_loot_chest loot_basket".split()
TOTEMS = "orc_totem_1 orc_totem_2 orc_totem_2_lit goblin_totem_1 goblin_totem_2 goblin_totem_2_lit".split()
PICK = "golden_throne golden_idol iron_cage fire_pit brazier_flame brazier_ember altar_sun altar_candle gravestone stone_coffin urn advanced_spawner statue".split() + TOTEMS
VARIANTS = {"table", "chair", "bench", "stool", "fire_pit", "gravestone", "wooden_coffin", "stone_coffin", "totem_part"}
blocks = res / "ancientwarfarestructure/loot_tables/blocks"; shutil.rmtree(blocks, ignore_errors=True)
for b in AXE + PICK:
    if b in ("urn", "advanced_spawner"): continue
    if b == "advanced_loot_chest": write(blocks / f"{b}.json", drop({"type": "minecraft:item", "name": "minecraft:chest"})); continue
    fs = [looks(b)] if b in VARIANTS else [data("color", "flameColor", "flameSmoke")] if b in ("altar_candle", "altar_long_cloth", "altar_short_cloth") else [data("name")] if b.endswith("_flag") else [data("entityStatueInfo")] if b == "statue" else []
    write(blocks / f"{b}.json", drop(item(b, *fs)))
for m in ("ancient", "gold", "silver", "copper"):
    write(blocks / f"coin_stack_{m}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "ancientwarfarenpc:coin", "functions":
        [{"function": "minecraft:set_nbt", "tag": '{metal:"%s"}' % m}] + [{"function": "minecraft:set_count", "count": n, "conditions": [{"condition": "minecraft:block_state_property",
        "block": f"ancientwarfarestructure:coin_stack_{m}", "properties": {"size": str(n)}}]} for n in range(8, 65, 8)]}]}]})
for tool, names in (("axe", AXE + ["structure_builder_ticked"]), ("pickaxe", PICK)):
    p = res / f"minecraft/tags/blocks/mineable/{tool}.json"; now = json.loads(p.read_text("utf-8"))["values"] if p.exists() else []
    write(p, {"values": sorted(set(now) | {f"ancientwarfarestructure:{n}" for n in names})})
print(f"{count} loot tables, {foreign} entries through replacement rules, {len(parts)} part tables; {dict(notes)}")
