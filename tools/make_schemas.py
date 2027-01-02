#!/usr/bin/env python3
"""Writes docs/schemas/*.schema.json, one for each datapack format, and checks them.

usage: make_schemas.py [--check]     needs the Python package jsonschema
Checked: every file that ships with the mod or its examples passes; and the keys of every object are the ones the Java code accepts.
"""
import json, pathlib, re, sys

root = pathlib.Path(__file__).resolve().parent.parent
RAW = "https://raw.githubusercontent.com/KuroNeko87/AncientWarfare2/port/1.21.1/docs/schemas/"
ID = {"type": "string", "pattern": r"^([a-z0-9_.-]+:)?[a-z0-9_./-]+$"}
PATTERN = {"type": "string", "pattern": r"^([a-z0-9_.*-]+:)?[a-z0-9_./*-]+$", "description": "An id, or a pattern with *"}
FREE = {"type": "object"}  # checked elsewhere, or by nobody
TEXT, BOOL, NUMBER = {"type": "string"}, {"type": "boolean"}, {"type": "number"}
SIDE = {"enum": ["north", "south", "east", "west"]}
SLOTS = ["mainhand", "offhand", "feet", "legs", "chest", "head"]
DIFFICULTY = ["peaceful", "easy", "normal", "hard"]
objects = []  # key sets of all closed objects, for the comparison with the code


def d(schema, text): return {**schema, "description": text}
def whole(low=None, high=None, text=None):
    return {"type": "integer", **({"minimum": low} if low is not None else {}), **({"maximum": high} if high is not None else {}), **({"description": text} if text else {})}
def many(item, **more): return {"type": "array", "items": item, **more}
def one(*values, text=None): return {"enum": list(values), **({"description": text} if text else {})}
def table(value, keys=None): return {"type": "object", "additionalProperties": value, **({"propertyNames": keys} if keys else {})}
def named(keys, value): return {"type": "object", "additionalProperties": False, "properties": {k: value for k in keys}}
def closed(required=(), **keys):
    keys = {k.rstrip("_"): v for k, v in keys.items()}
    objects.append(frozenset(keys))
    return {"type": "object", "additionalProperties": False, **({"required": list(required)} if required else {}), "properties": {"$schema": TEXT, **keys}}
def snbt(text="NBT, as an object or as text"): return {"type": ["object", "string"], "description": text}


conditions, comment = {"neoforge:conditions": many(FREE, description="NeoForge conditions: the file is used only if all are true")}, {"description": "For people. Ignored"}
PARTS = {"type": "object", "description": "Data components, as in /give or a loot table"}
span = {"anyOf": [whole(0), many(whole(0), minItems=2, maxItems=2)], "description": "A number, or [smallest, largest]"}
words = many(TEXT)
strings = table({"type": ["string", "boolean", "number"]})
xyz = many({"type": "integer"}, minItems=3, maxItems=3)

old = d(words, "Written by the converter: names of 1.12.2")
worldgen = closed(
    comment=comment, enabled=BOOL, terrain=one("ground", "underground", "sky", "water", "underwater", "harbor", "island", "lava"), territory=d(TEXT, "Default: the faction. Empty: any"),
    weight=whole(0, 1_000_000), cluster_value=whole(0, 1_000_000, "What it takes from the budget of its territory. Above 50 it stands near the middle"), min_duplicate_distance=whole(0, 1_000_000), unique=BOOL,
    border=whole(0, 64, "Width of the slope around it"), leveling=whole(0, 384, "How much higher the land around may be"), fill=whole(0, 384, "How much lower. Default: the depth of the foundation"),
    min_height={"type": "integer", "minimum": -2048, "maximum": 2048}, max_height={"type": "integer", "minimum": -2048, "maximum": 2048}, min_water_depth=whole(0, 384), max_water_depth=whole(0, 384), min_depth=whole(0, 384), max_depth=whole(0, 384),
    min_cover=whole(0, 384), flying_height=whole(0, 384), keep_terrain=d(BOOL, "The land is not touched"), min_distance_from_spawn=whole(0, 30_000_000), mods=d(words, "Mods it was made with, see mod_distance_from_spawn in the settings"),
    swap_biome_blocks=d(BOOL, "Blocks follow aw_biome_blocks"), prevent_hostile_spawns=d(BOOL, "No monsters appear inside until it is taken"), set_biome=d(TEXT, "The land under it gets this biome"), biomes=d(words, "Ids or #tags. Without a list of biomes it goes nowhere"), excluded_biomes=d(words, "Everywhere but there"),
    dimensions=d(words, "Default: the overworld"), excluded_dimensions=words, legacy_biomes=old, legacy_excluded_biomes=old, legacy_biome_groups=old, legacy_dimensions=old, legacy_excluded_dimensions=old)
territory = closed(**conditions, comment=comment, enabled=BOOL, max_radius=whole(1, 64, "In chunks"), value_per_chunk=d(NUMBER, "Budget for buildings"), chance=d(NUMBER, "Multiplies generation_chance"), weight=d(NUMBER, "How often it is chosen"))

DRAW = d(table(whole(0, 1000), ID), "Buildings with their weight")
SECTION = closed(["building"], building=ID, part=one("wall", "corner", "gate", "left_gate", "right_gate"), weight=whole(0, 1_000_000))
PLACE = ("territory", "weight", "cluster_value", "set_biome", "prevent_hostile_spawns", "min_distance_from_spawn", "biomes", "excluded_biomes", "dimensions", "excluded_dimensions", "legacy_biomes", "legacy_excluded_biomes",
         "legacy_dimensions", "legacy_excluded_dimensions")
town = closed(
    **conditions, comment=comment, enabled=BOOL, **{k: worldgen["properties"][k] for k in PLACE},
    min_size=whole(4, 32, "Both sides at least, in chunks"), max_size=whole(4, 32, "A side gets one chunk longer than this at most"), block_size=whole(4, 256, "Blocks from one street to the next"),
    plot_size=whole(1, 64, "Buildings are lined up to it"), margin=whole(0, 32, "Free space beside a building"), outskirts=whole(0, 8, "Land outside the walls, in chunks"), empty_plots=whole(0, 100, "Chance that a plot stays empty"),
    villagers_per_chunk={"type": "number", "minimum": 0, "maximum": 16}, streets=many(TEXT, description="Block states, taken at random. Default: gravel"), lamp=ID,
    walls=closed(style=one("none", "corners", "random", "pattern"), size=whole(1, 16, "How thick"), sections=table(SECTION), comment=comment,
        patterns=d(table(TEXT, {"pattern": "^[0-9]+$"}), "By length in sections of 16 blocks: names of sections, corners included")),
    unique=many(ID, description="One of these, in the middle"), main=many(ID, description="Each of these once, if there is room"), houses=DRAW, decoration=DRAW, surroundings=DRAW)

building = closed(
    **conditions, comment=comment, template=d(ID, "The structure file. Default: the id of this file"),
    tiles=closed(["size", "tile"], size=many(whole(1), minItems=3, maxItems=3), tile=d(whole(1), "Edge length of the pieces <template>/x_y_z.nbt")),
    title=TEXT, author=TEXT, category=TEXT, faction=TEXT, tier=whole(),
    entrance=closed(["pos", "facing"], pos=d(xyz, "Inside the building. Its height is the ground level"), facing=d(SIDE, "Points out of the building")),
    required_mods=d(words, "Written by the exporter for information"), construction=closed(enabled=d(BOOL, "Players may build it from materials")),
    foundation=closed(["depth"], depth=whole(0, 64), block=ID),
    biome_palettes=many(closed(["blocks"], biomes=d(words, "Ids or #tags"), blocks=table(ID, ID))),
    loot_table=d(ID, "Used when the own loot table of a container is missing and no rule covers it"), worldgen=worldgen)

option = {"anyOf": [ID, {**closed(
    id=ID, block=ID, item=ID, entity=ID, weight=whole(1), required_mod=TEXT, required_mods=d(table(TEXT), "Mod id: version range"), properties=strings,
    property_map=d(table(table(strings)), "{old property: {old value: {new property: new value}}}"), feature=TEXT,
    extra=many(closed(["offset"], offset=d(xyz, "[right, up, forward]"), block=ID, properties=strings)), any_facing=BOOL,
    faction=d(TEXT, "Whom a person of Ancient Warfare who stands in belongs to"), comment=comment),
    "oneOf": [{"required": [k]} for k in ("id", "block", "item", "entity")]}]}
rule_keys = dict(
    original=PATTERN, type=one("block", "item", "entity", "fluid", "enchantment", "effect", "potion", "profession", "spell", "biome", "loot_table", "recipe", "weapon", "armor", "equipment", "crop", "block_entity", "spawner"),
    original_properties=d(strings, "Of a block: states. Of an item: simple values of its custom data by path, such as Fluid.FluidName"), when_present=d(BOOL, "Also when the original is installed"),
    when=closed(structures=words, categories=words, factions=words, biomes=d(words, "Ids or #tags"), dimensions=words, difficulties=words, min_tier=whole(), max_tier=whole()),
    replacements=many(option), fallback=d({"anyOf": [{"const": "none"}, option]}, "Used when no replacement is there. \"none\" leaves the place empty on purpose"),
    per=one("structure", "block"), pick=one("weighted", "first"), contents=one("keep_items", "discard"), priority=whole(), comment=comment)
rule = closed(["original", "type", "fallback"], **rule_keys)
alone = {**rule, "properties": {**rule["properties"], **conditions}}
replacements = {"if": {"required": ["rules"]}, "then": closed(["rules"], rules=many(rule), priority=whole(), comment=comment, **conditions), "else": {"if": {"required": ["neoforge:conditions"], "maxProperties": 1}, "then": {}, "else": alone}}

encounter = closed(
    ["pools"], comment=comment, **conditions,
    pools=many(closed(
        ["entries"], weight=whole(1, 1_000_000), comment=comment, difficulties=many(one(*DIFFICULTY)), min_players=whole(), max_players=whole(),
        entries=many(closed(
            ["entity"], entity=ID, weight=whole(1, 1_000_000), count=span, total=d(whole(), "How many may ever come before a rest. Negative: no limit"), cost=whole(1, 10_000, "Points of the budget"),
            rank=one("normal", "elite", "boss"), faction=TEXT, name=TEXT, nbt=snbt(), comment=comment,
            equipment=named(SLOTS, {"anyOf": [ID, closed(["item"], item=ID, components=PARTS, drop_chance=NUMBER)]}),
            spells=many(closed(["spell"], spell=ID, level=whole(1, 100), cooldown=whole(20, 72_000))), attributes=table(NUMBER, ID), boss_bar=BOOL), minItems=1)), minItems=1),
    budget=closed(["points"], points=whole(1, 10_000), per_player=whole(), difficulty=closed(peaceful=NUMBER, easy=NUMBER, normal=NUMBER, hard=NUMBER)),
    activation=closed(player_range=whole(1, 128), line_of_sight=BOOL, redstone=one("ignore", "while_powered", "pulse"), max_light=whole(), creative_players=BOOL,
                      ignore_friends=d(BOOL, "Friends of the only faction in it do not wake it. Default true")),
    timing=closed(delay=span, first_delay=whole()), limits=closed(nearby=whole(), nearby_range=whole(), alive=whole()), spawn=closed(range=whole(0, 32), y_offset=whole()),
    scaling=closed(count_per_player=NUMBER, health_per_player=NUMBER, damage_per_player=NUMBER), rearm=closed(mode=one("never", "cooldown"), cooldown=whole(20)),
    conquest=closed(resistance=whole(0, 1000), ends_when_conquered=BOOL), reward=closed(experience=whole(), loot_table=ID))

loot = closed(
    ["pools"], **conditions, comment=comment,
    pools=many(many(closed(table=d(ID, "Without a table this choice is nothing"), weight=whole(1), rolls=span, difficulties=many(one(*DIFFICULTY)), factions=words, min_distance_from_spawn=whole(), comment=comment)), minItems=1),
    refill=whole(0, text="Ticks until there is loot again. 0: never"), per_player=BOOL, trap=d(ID, "A creature that jumps out"), message=TEXT)

roles = re.findall(r'\b[A-Z_]+\("([a-z_.]+)", Way\.', (root / "src/main/java/net/shadowmage/ancientwarfare/npc/entity/NpcRole.java").read_text("utf-8"))
person = closed(
    enabled=BOOL, health=NUMBER, speed=NUMBER, follow_range=NUMBER, damage=NUMBER, armor=NUMBER, armor_toughness=NUMBER, knockback_resistance=NUMBER, experience=whole(), can_swim=BOOL, can_break_doors=BOOL,
    undead=BOOL, burns_in_sun=BOOL, voice=TEXT, mount=ID, loot_table=ID, height=d(many({"type": "number", "exclusiveMinimum": 0, "maximum": 40}, minItems=2, maxItems=2), "[smallest, largest]"), thinness=NUMBER, heal_per_try=NUMBER,
    equipment=named(SLOTS, ID), spells=many(ID), comment=comment)
faction = closed(
    **conditions, comment=comment, color={"type": "string", "pattern": "^#?[0-9a-fA-F]{6}$"},
    standing=closed(start=d(whole(), "What a new player starts with. Below 0: war"), can_change=BOOL, kill=whole(), trade=whole()), enemies=words, rivals=d(words, "Factions that are pleased when one of these dies by a player's hand"),
    targets={"type": "string", "pattern": "^#", "description": "Entity tag of what its people hunt"}, all=person,
    types={"type": "object", "additionalProperties": False, "properties": {r: person for r in roles}, "patternProperties": {r"^spellcaster\.": person}})

said = many({"type": ["string", "object", "array"]}, description="Text, or a text component such as {\"translate\": \"...\"}")
dialogue = closed(["faction"], **conditions, comment=comment, faction=d(TEXT, "Whose people say it. Several files about one faction add up"), friendly=said, hostile=said)

ware = {"anyOf": [ID, closed(["item"], item=ID, count=whole(1, 64), components=d(PARTS, "Data components. In a price they must match exactly"))]}
trades = closed(
    ["offers"], **conditions, comment=comment, title=TEXT, faction=d(TEXT, "Only its traders are offered the list"),
    offers=many(closed(["price", "goods"], comment=comment, price=many(ware, maxItems=9), goods=many(ware, maxItems=9), stock=whole(0, 1_000_000), restock_ticks=d(whole(), "0: never runs out. -1: never comes back"))))

research = {"type": "object", "required": ["time"], "properties": {
    "time": whole(1, text="Ticks"), "dependencies": many(ID), **conditions,
    "resources": many({"type": "object", "required": ["ingredient"], "properties": {"ingredient": {"type": ["object", "array"], "description": "As in a recipe"}, "count": whole(1, 576)}})}}

BLOCK = {"type": "string", "pattern": r"^#?([a-z0-9_.-]+:)?[a-z0-9_./-]+$"}
BLOCKS = {"anyOf": [BLOCK, many(BLOCK, minItems=1)], "description": "An id or a #tag, or a list of them. Ids go before tags"}
STATE = table({"type": ["string", "boolean", "number"]})
farming = closed(["kind", "block"], **conditions, comment=comment,
    kind=one("keep_bottom", "tall", "ripe", "take", "soil", "ignore", "tree", "tree_soil", "fruit", "pick", "grow", text="Crop farm: keep_bottom, tall, ripe, take, pick, grow, soil, ignore. Tree farm: tree, tree_soil. Fruit farm: fruit"),
    block=BLOCKS, height=d(whole(1, 16), "For tall; for pick: how many blocks above each other are looked at"), ripe=d(STATE, "For ripe, pick and fruit: the block properties"), tilled=d(ID, "For soil: what a hoe makes of it. Without it, things are planted on it as it is"),
    leaves=BLOCKS, leaf_distance=d(whole(1, 16), "For tree: how far leaves may be from the trunk. Default 5"),
    search=one("connected_up_or_level", "connected_down_or_level", "connected_around", "all_up_or_level", "all_around", text="For tree: where the next block may be. all: also over corners"),
    picked=d(STATE, "For pick and fruit: the properties after picking"), drop=d(ID, "For pick and fruit: this item instead of what the block drops"), drop_most=d(whole(1, 64), "Between one and so many of it"), in_water=d(BOOL, "For the crop farm: sown into a water source"), keeps_one=d(BOOL, "For pick and fruit: one item goes back into the plant"))

plain = {k: v for k, v in building["properties"].items() if k not in ("$schema", "template")}
library = closed(["buildings"], **conditions, comment=comment, buildings=table({**building, "required": ["tiles"], "properties": plain}, {"pattern": r"^[a-z0-9_./-]+$"}))

swaps = closed(["biomes", "blocks"], **conditions, comment=comment, biomes={"type": "array", "minItems": 1, "items": {"type": "string"}, "description": "Ids or #tags"}, blocks={"type": "object", "additionalProperties": {"type": "string"}, "description": "What stands there instead, by block"})

def num(low, high, text=None): return {"type": "number", "minimum": low, "maximum": high, **({"description": text} if text else {})}
spot = dict(forward=num(-32, 32), side=num(-32, 32, "To the right"), up=num(-32, 32))
sound = closed(["sound"], sound=ID, volume=num(0, 16))
vehicle = closed(["material"], **conditions, comment=comment, looks_like=d(ID, "Whose model, pictures and icon it has. Default: its own"), material=d(ID, "A file of aw_vehicle_materials"), moves_on=one("land", "water"),
    width=num(0.5, 8), height=num(0.5, 8), health=num(1, 1_000_000), weight=num(1, 1_000_000, "Armor makes it heavier, and slower"), speed=num(0, 40, "Blocks a second"), turning=num(0, 360, "Degrees a second"),
    rider=closed(**spot, stands=BOOL, turns_with_turret=BOOL), bays=closed(ammunition=whole(0, 6), upgrade=whole(0, 6), armor=whole(0, 6), storage=whole(0, 540)),
    weapon=closed(["mechanism", "pitch"], mechanism=one("ballista", "catapult", "trebuchet", "cannon", "rockets", "ram"), pitch=d(many(num(-90, 90), minItems=2, maxItems=2), "[lowest, highest], in degrees"), aims=one("nothing", "pitch", "power"),
        turret=num(0, 180, "How far it turns to each side"), launch_speed=num(0, 200, "Blocks a second"), accuracy=num(0, 1), most_weight=num(0, 1000, "Of a shot, in kg"), damage=num(0, 1_000_000, "Of the blow of a ram; its material adds 0 to 4"), reload_ticks=whole(1, 72000, "Default 100"),
        pivot=d(closed(**spot), "Where it turns"), muzzle=d(closed(**spot), "Where the shot leaves it, seen from the pivot"), fire=sound, reload=sound),
    ammunition=many(ID), oversized_ammunition=d(many(ID), "Only if the server allows it"), upgrades=d(many(ID), "Upgrades and armor it takes"),
    engineers=closed(may_use=BOOL, ammunition=d(many(ID), "What engineers of factions shoot, by rank")), traits=d(words, "Lines in its description"))
vehicle_material = closed(["levels"], **conditions, comment=comment, levels={"type": "array", "minItems": 1, "maxItems": 128, "description": "Factors, from the worst to the best",
    "items": closed(health=num(0.01, 1000), speed=num(0, 100), turning=num(0, 100), weight=num(0.01, 1000), accuracy=num(0, 100))})
vehicle_upgrade = closed(["bay"], **conditions, comment=comment, bay=one("upgrade", "armor"), speed=num(-40, 40, "Blocks a second more"), turning=num(-360, 360, "Degrees a second more"), accuracy=num(-100, 100, "Percent more"),
    reload=num(-99, 1000, "Percent longer; less than 0 is faster"), launch_speed=num(-200, 200, "Blocks a second more"), pitch=num(-90, 90, "Degrees higher"), pitch_range=num(-90, 90, "Degrees more, up and down"), weight=num(0, 1_000_000),
    protection=closed(**{k: num(-1000, 100, "Percent less damage") for k in ("general", "fire", "explosion")}), vehicles=d(many(ID), "Vehicles that take it, beside those whose own file names it"))

pieces = closed(["into", "count"], into=d(ID, "A file of aw_ammunition"), count=whole(1, 256), speed=num(0, 200, "Blocks a second, and half of it at least. Only for burst"), steepness=num(-90, 90, "The flattest they fly, in degrees. Only for burst"))
ammunition = closed(**conditions, comment=comment, weight=num(0.01, 1000, "In kg"), damage=num(0, 1_000_000, "To a creature or vehicle it hits"), shape=one("ball", "bolt", "rocket"), texture=ID, size=num(0.01, 10), burning=d(BOOL, "Looks like it, and hurts as fire does"),
    stays=d(BOOL, "Sticks in the ground"), scatters=d(pieces, "So many of these fly instead of it"), goes_off_near=d(closed(ground=num(0, 64), creature=num(0, 64)), "Bursts in the air, on its way down"), ignites=num(0, 600, "Seconds that a creature burns"),
    explosion=d(closed(ground=num(0, 32), creature=num(0, 32)), "Power; TNT has 4"), burst=d(pieces, "Becomes so many of these where it hits"), breaks=d(many(num(0, 1_000_000), minItems=2, maxItems=2), "[least, most] hardness of blocks it breaks; 15 less for each block from the middle"),
    fires=whole(0, 21, "Blocks that burn"), lava=whole(0, 5, "Blocks that become lava"), also_under_creatures=d(BOOL, "Fire and lava also where it hits a creature"), sounds=closed(ground=ID, creature=ID), vehicles=d(many(ID), "Vehicles that take it, beside those whose own file names it"))

SCHEMAS = {"aw_ammunition": ("Ammunition, called like its item", ammunition), "aw_vehicles": ("Vehicle", vehicle), "aw_vehicle_materials": ("Material of vehicles", vehicle_material), "aw_vehicle_upgrades": ("Upgrade or armor of a vehicle", vehicle_upgrade), "aw_biome_blocks": ("Blocks of a biome", swaps), "aw_library": ("Library of buildings", library), "aw_farming": ("What crop farms know", farming), "aw_buildings": ("Building", building), "aw_replacements": ("Replacement rules", replacements), "aw_territories": ("Territory", territory), "aw_towns": ("Town", town), "aw_encounters": ("Encounter of an advanced spawner", encounter), "aw_loot": ("Loot plan", loot),
           "aw_factions": ("Faction", faction), "aw_dialogue": ("What people say", dialogue), "aw_trades": ("Trade list", trades), "aw_research": ("Research goal", research)}
out, wrong = root / "docs/schemas", []
# A file with nothing but conditions switches off the one of the same name below it.
for name, (title, schema) in SCHEMAS.items():
    needs = {k: schema[k] for k in ("required", "anyOf", "oneOf") if k in schema}
    schema = {**{k: v for k, v in schema.items() if k not in needs}, "if": {"required": ["neoforge:conditions"], "maxProperties": 1}, "else": needs} if needs else schema
    text = json.dumps({"$schema": "http://json-schema.org/draft-07/schema#", "$id": f"{RAW}{name}.schema.json", "title": f"Ancient Warfare 2: {title}", **schema}, indent=1) + "\n"
    file = out / f"{name}.schema.json"
    if "--check" in sys.argv:
        if not file.exists() or file.read_text("utf-8") != text: wrong.append(f"{file.name} is out of date")
    else:
        out.mkdir(exist_ok=True); file.write_text(text, encoding="utf-8", newline="\n")

import jsonschema
checked = 0
for name in SCHEMAS:
    validator = jsonschema.Draft7Validator(json.loads((out / f"{name}.schema.json").read_text("utf-8")))
    for base in (root / "src/main/resources/data", *sorted((root / "examples").glob("*/data"))):
        for f in sorted(base.glob(f"*/{name}/**/*.json")):
            checked += 1
            for e in validator.iter_errors(json.loads(f.read_text("utf-8"))): wrong.append(f"{f.relative_to(root)}: {'/'.join(map(str, e.path))}: {e.message[:200]}")

# The code rejects unknown keys. What it knows has to be what the schemas know.
code = {}
for f in sorted((root / "src/main/java").rglob("*.java")):
    text = f.read_text("utf-8").replace("DataFiles.CONDITIONS", '"neoforge:conditions"')
    if "nknownKeys(" not in text: continue
    for m in re.finditer(r'(?:KEYS = |nknownKeys\([^;]*?|known\([^;]*?|object\([^;]*?)Set\.of\(((?:\s*"[^"]+",?)+)\s*\)', text): code[frozenset(re.findall(r'"([^"]+)"', m[1]))] = f.name
for keys, where in code.items():
    if keys not in objects: wrong.append(f"{where} accepts {sorted(keys)}, no schema does")
for keys in set(objects) - set(code): wrong.append(f"a schema accepts {sorted(keys)}, the code does not")
print("\n".join(wrong) or f"{len(SCHEMAS)} schemas, {checked} files pass, {len(code)} kinds of object as in the code.")
sys.exit(bool(wrong))
