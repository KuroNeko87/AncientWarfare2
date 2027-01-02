#!/usr/bin/env python3
"""Writes the example datapacks into examples/. Usage: make_examples.py <port checkout>

The buildings are drawn here rather than recorded in game so that the examples can be read, changed and rebuilt. Same input, same bytes.
"""
import gzip
import io
import json
import pathlib
import re
import struct
import sys

ROOT = pathlib.Path(sys.argv[1]) / "examples"
AW = "ancientwarfarestructure:"


def nbt(value, name=""):
    """Python values to NBT: int, float (double), str, list, dict; Byte for flags."""
    out = io.BytesIO()

    def text(s):
        b = s.encode(); out.write(struct.pack(">H", len(b)) + b)

    def tag(v):
        return 1 if isinstance(v, bool) else 3 if isinstance(v, int) else 6 if isinstance(v, float) else 8 if isinstance(v, str) else 9 if isinstance(v, list) else 10

    def write(v):
        t = tag(v)
        if t == 1: out.write(struct.pack(">b", v))
        elif t == 3: out.write(struct.pack(">i", v))
        elif t == 6: out.write(struct.pack(">d", v))
        elif t == 8: text(v)
        elif t == 9:
            out.write(struct.pack(">bi", tag(v[0]) if v else 0, len(v)))
            for e in v: write(e)
        else:
            for k, e in v.items(): out.write(struct.pack(">b", tag(e))); text(k); write(e)
            out.write(b"\0")

    out.write(b"\x0a"); text(name); write(value)
    return gzip.compress(out.getvalue(), mtime=0)


class Building:
    def __init__(self, x, y, z):
        self.size = (x, y, z); self.at = {}; self.entities = []

    def set(self, x, y, z, block, data=None):
        assert all(0 <= a < b for a, b in zip((x, y, z), self.size)), (x, y, z, block, self.size)
        self.at[x, y, z] = (block, data)

    def fill(self, a, b, block):
        for x in range(a[0], b[0] + 1):
            for y in range(a[1], b[1] + 1):
                for z in range(a[2], b[2] + 1): self.set(x, y, z, block)

    def walls(self, a, b, block):
        for x in range(a[0], b[0] + 1):
            for y in range(a[1], b[1] + 1):
                for z in range(a[2], b[2] + 1):
                    if x in (a[0], b[0]) or z in (a[2], b[2]): self.set(x, y, z, block)

    def air(self, y0=1):
        for x in range(self.size[0]):
            for y in range(y0, self.size[1]):
                for z in range(self.size[2]): self.at.setdefault((x, y, z), ("air", None))

    def door(self, x, y, z, facing, wood="oak"):
        for i, half in enumerate(("lower", "upper")): self.set(x, y + i, z, f"{wood}_door[facing={facing},half={half}]")

    def spawner(self, x, y, z, encounter):
        self.set(x, y, z, AW + "advanced_spawner[transparent=true]", {"id": AW + "advanced_spawner_tile", "encounter": encounter})

    def chest(self, x, y, z, facing, plan):
        self.set(x, y, z, f"{AW}advanced_loot_chest[facing={facing}]", {"id": AW + "advanced_loot_chest_tile", "lootSettings": {"plan": plan}})

    def flag(self, x, y, z, faction):
        self.set(x, y, z, AW + "protection_flag[rotation=0]", {"id": AW + "decorative_flag_tile", "name": faction})

    def entity(self, x, y, z, kind, **data):
        self.entities.append({"pos": [float(x), float(y), float(z)], "blockPos": [int(x), int(y), int(z)], "nbt": {"id": kind, **data}})

    def check(self):
        """A torch on a door falls off as soon as the door opens, so torches may only hang on whole blocks."""
        behind = {"south": (0, -1), "north": (0, 1), "east": (-1, 0), "west": (1, 0)}
        for (x, y, z), (block, _) in self.at.items():
            if block.startswith("wall_torch"):
                dx, dz = behind[re.search(r"facing=(\w+)", block)[1]]; wall = self.at.get((x + dx, y, z + dz), ("nothing",))[0]
                assert wall.endswith(("planks", "bricks", "cobblestone", "_log")), f"torch at {x} {y} {z} hangs on {wall}"

    def save(self, path):
        self.check()
        palette, blocks = {}, []
        for (x, y, z), (block, data) in sorted(self.at.items(), key=lambda e: (e[0][1], e[0][2], e[0][0])):
            m = re.fullmatch(r"([a-z0-9_:./]+)(?:\[(.*)\])?", block)
            state = {"Name": m[1] if ":" in m[1] else "minecraft:" + m[1]}
            if m[2]: state["Properties"] = dict(p.split("=") for p in m[2].split(","))
            index = palette.setdefault(json.dumps(state), len(palette))
            blocks.append({"state": index, "pos": [x, y, z], **({"nbt": data} if data else {})})
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(nbt({"DataVersion": 3465, "size": list(self.size), "palette": [json.loads(p) for p in palette], "blocks": blocks, "entities": self.entities}))


class Pack:
    def __init__(self, name, description):
        self.dir = ROOT / name; self.ns = name
        self.json("../../pack.mcmeta", {"pack": {"pack_format": 15, "description": description}})

    def json(self, path, value):
        p = (self.dir / "data" / self.ns / path).resolve(); p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(value, indent=2) + "\n", "utf-8")

    def text(self, path, value):
        p = self.dir / "data" / self.ns / path; p.parent.mkdir(parents=True, exist_ok=True); p.write_text(value, "utf-8")

    def building(self, name, b, entrance, **definition):
        b.save(self.dir / "data" / self.ns / "structures" / f"{name}.nbt")
        self.json(f"aw_buildings/{name}.json", {"template": f"{self.ns}:{name}", **definition, "entrance": {"pos": list(entrance), "facing": "south"}})


def npc(role, faction, weight=1, **more):
    """`total` 1 with a count means one group; the file wants the number of creatures."""
    if more.get("total") == 1 and "count" in more: more["total"] = max(more["count"]) if isinstance(more["count"], list) else more["count"]
    return {"entity": f"ancientwarfarenpc:faction.{role}", "faction": faction, "weight": weight, **more}


COLD = {"biomes": ["#minecraft:is_taiga", "minecraft:snowy_plains"], "blocks": {"minecraft:oak_planks": "minecraft:spruce_planks", "minecraft:oak_stairs": "minecraft:spruce_stairs", "minecraft:oak_slab": "minecraft:spruce_slab",
        "minecraft:oak_log": "minecraft:spruce_log", "minecraft:oak_fence": "minecraft:spruce_fence", "minecraft:oak_door": "minecraft:spruce_door"}}
DRY = {"biomes": ["minecraft:desert", "#minecraft:is_badlands"], "blocks": {"minecraft:stone_bricks": "minecraft:cut_sandstone", "minecraft:cobblestone": "minecraft:sandstone", "minecraft:stone_brick_stairs": "minecraft:sandstone_stairs",
       "minecraft:stone_brick_wall": "minecraft:sandstone_wall", "minecraft:stone_brick_slab": "minecraft:sandstone_slab"}}


def tower(b, x, z, size, height, floor="oak_planks"):
    """A square tower with battlements, its walls from the ground up to `height`."""
    e = size - 1
    b.fill((x, 0, z), (x + e, 0, z + e), "cobblestone")
    b.walls((x, 1, z), (x + e, height, z + e), "stone_bricks")
    b.fill((x + 1, 1, z + 1), (x + e - 1, height, z + e - 1), "air")
    for y in range(5, height, 5): b.fill((x + 1, y, z + 1), (x + e - 1, y, z + e - 1), floor)
    b.fill((x + 1, height, z + 1), (x + e - 1, height, z + e - 1), floor)
    for i in range(size):
        for a, c in ((x + i, z), (x + i, z + e), (x, z + i), (x + e, z + i)): b.set(a, height + 1, c, "stone_bricks" if i % 2 == 0 else "stone_brick_slab[type=bottom]")


def watchtower():
    p = Pack("aw_watchtower", "Ancient Warfare example: a watchtower with a garrison")
    b = Building(9, 19, 9)
    tower(b, 1, 1, 7, 15)
    b.fill((0, 0, 0), (8, 0, 8), "cobblestone")
    for y in range(1, 16): b.set(4, y, 2, "ladder[facing=south]")
    b.door(4, 1, 7, "north")
    b.set(4, 0, 8, "stone_brick_stairs[facing=north]")
    for y in (7, 12):
        for x, z in ((1, 4), (7, 4), (4, 7)): b.set(x, y, z, "iron_bars[%s]" % ("north=true,south=true" if x != 4 else "east=true,west=true"))
    b.set(3, 3, 2, "wall_torch[facing=south]"); b.set(5, 8, 2, "wall_torch[facing=south]"); b.set(5, 13, 2, "wall_torch[facing=south]")
    b.set(2, 1, 2, "barrel[facing=up]"); b.set(2, 6, 6, "crafting_table")
    for x in (2, 3): b.set(x, 11, 6, f"red_bed[facing=west,part={'head' if x == 2 else 'foot'}]")
    b.chest(6, 11, 6, "west", "aw_watchtower:armoury")
    b.spawner(3, 6, 4, "aw_watchtower:garrison"); b.spawner(5, 11, 4, "aw_watchtower:captain"); b.spawner(5, 16, 4, "aw_watchtower:lookouts")
    b.flag(4, 16, 4, "empire")
    b.air(1)
    p.building("watchtower", b, (4, 1, 8), title="Imperial Watchtower", author="Ancient Warfare 2", category="military", faction="empire", tier=1, construction={"enabled": True},
               foundation={"depth": 12, "block": "minecraft:cobblestone"}, biome_palettes=[COLD, DRY])
    p.json("aw_encounters/lookouts.json", {"comment": "Two archers on the roof. On hard and against larger groups there can be better ones among them.",
           "pools": [{"entries": [npc("archer", "empire", 4, cost=1), npc("archer.elite", "empire", cost=3)]}], "budget": {"points": 2, "per_player": 1, "difficulty": {"easy": 0.75, "hard": 1.5}},
           "activation": {"player_range": 40, "ignore_friends": False}, "limits": {"alive": 2}, "spawn": {"range": 2}, "rearm": {"mode": "cooldown", "cooldown": 48000}, "conquest": {"ends_when_conquered": True}})
    p.json("aw_encounters/garrison.json", {"comment": "They stand guard for everybody and only fight whoever the Empire dislikes or who strikes one of them. A patrol, and on hard also a squad with a priest.",
           "pools": [{"weight": 3, "entries": [npc("soldier", "empire", count=[2, 3], total=1)]}, {"weight": 2, "difficulties": ["hard"], "entries": [npc("soldier.elite", "empire", count=2, total=1), npc("priest", "empire", total=1)]}],
           "activation": {"player_range": 16, "ignore_friends": False}, "limits": {"alive": 6}, "spawn": {"range": 2}, "rearm": {"mode": "cooldown", "cooldown": 48000}, "conquest": {"ends_when_conquered": True}})
    p.json("aw_encounters/captain.json", {"comment": "Once only. Beating him counts for more towards taking the tower.",
           "pools": [{"entries": [npc("leader", "empire", total=1, rank="elite", name="Captain of the Watch", attributes={"minecraft:generic.max_health": 60},
                                      equipment={"mainhand": "minecraft:diamond_sword", "head": {"item": "minecraft:golden_helmet", "drop_chance": 0.1}})]}],
           "activation": {"player_range": 10, "ignore_friends": False}, "spawn": {"range": 1}, "scaling": {"health_per_player": 0.25}, "rearm": {"mode": "never"}, "reward": {"experience": 50}})
    p.json("aw_loot/armoury.json", {"pools": [[{"table": "aw_watchtower:chests/armoury", "rolls": 1}], [{"table": "minecraft:chests/simple_dungeon", "weight": 1}, {"weight": 2}]]})
    p.json("loot_tables/chests/armoury.json", {"type": "minecraft:chest", "pools": [{"rolls": {"min": 3, "max": 5}, "entries": [
        {"type": "minecraft:item", "name": "minecraft:arrow", "weight": 4, "functions": [{"function": "minecraft:set_count", "count": {"min": 8, "max": 24}}]},
        {"type": "minecraft:item", "name": "minecraft:bow", "weight": 2, "functions": [{"function": "minecraft:set_damage", "damage": {"min": 0.4, "max": 0.9}}]},
        {"type": "ancientwarfare:item", "name": "ancientwarfarenpc:iron_spear", "weight": 2}, {"type": "minecraft:item", "name": "minecraft:iron_ingot", "weight": 3, "functions": [{"function": "minecraft:set_count", "count": {"min": 1, "max": 5}}]}]}]})


def farm():
    p = Pack("aw_faction_farm", "Ancient Warfare example: a farm with people, animals and raiders")
    b = Building(27, 10, 21)
    b.fill((0, 0, 0), (26, 0, 20), "grass_block")
    # fields
    for x0, crop in ((14, "wheat[age=7]"), (20, "farmersdelight:tomatoes[age=3]")):
        for x in range(x0, x0 + 5):
            for z in range(2, 16):
                if x == x0 + 2: b.set(x, 0, z, "water")
                else: b.set(x, 0, z, "farmland[moisture=7]"); b.set(x, 1, z, crop)
    for x in range(13, 26):
        for z in (1, 16): b.set(x, 1, z, "oak_fence[east=true,west=true]")
    for z in range(1, 17):
        for x in (13, 25): b.set(x, 1, z, "oak_fence[north=true,south=true]")
    b.set(19, 1, 16, "oak_fence_gate[facing=south]")
    # house
    b.fill((1, 0, 11), (9, 0, 18), "cobblestone"); b.walls((1, 1, 11), (9, 3, 18), "oak_planks"); b.fill((2, 1, 12), (8, 3, 17), "air")
    for x in (1, 9):
        for z in (11, 18): b.fill((x, 1, z), (x, 3, z), "oak_log")
    b.door(5, 1, 18, "north")
    for x, z in ((3, 18), (7, 18), (1, 14), (9, 14)): b.set(x, 2, z, "glass_pane[%s]" % ("east=true,west=true" if z == 18 else "north=true,south=true"))
    for i in range(5):
        for x in range(0, 11):
            if 10 + i != 19 - i: b.set(x, 4 + i, 10 + i, "oak_stairs[facing=south]"); b.set(x, 4 + i, 19 - i, "oak_stairs[facing=north]")
        for x in (1, 9):
            for z in range(11 + i, 19 - i): b.set(x, 4 + i, z, "oak_planks")
    b.set(2, 1, 12, "furnace[facing=south]"); b.set(3, 1, 12, "crafting_table"); b.set(8, 1, 12, "red_bed[facing=north,part=head]"); b.set(8, 1, 13, "red_bed[facing=north,part=foot]")
    b.chest(2, 1, 17, "east", "aw_faction_farm:pantry"); b.set(5, 3, 12, "wall_torch[facing=south]"); b.set(5, 3, 19, "wall_torch[facing=south]")
    # pen
    for x in range(1, 11):
        for z in (1, 8): b.set(x, 1, z, "oak_fence[east=true,west=true]")
    for z in range(1, 9):
        for x in (1, 10): b.set(x, 1, z, "oak_fence[north=true,south=true]")
    b.set(6, 1, 8, "oak_fence_gate[facing=south]"); b.set(2, 1, 9, "hay_block"); b.set(3, 1, 9, "water_cauldron[level=3]")  # outside: from a block beside the fence animals step over it
    for x, z in ((4, 4), (7, 5), (8, 3)): b.entity(x + .5, 1, z + .5, "minecraft:cow")
    for x, z in ((5, 6), (3, 5)): b.entity(x + .5, 1, z + .5, "minecraft:sheep")
    b.spawner(5, 1, 14, "aw_faction_farm:farmers"); b.spawner(12, 1, 18, "aw_faction_farm:raiders"); b.spawner(12, 1, 10, "aw_faction_farm:guard")
    b.set(12, 1, 20, AW + "decorative_flag[rotation=0]", {"id": AW + "decorative_flag_tile", "name": "hobbit"})
    b.air(1)
    p.building("farm", b, (5, 1, 20), title="Hobbit Farm", author="Ancient Warfare 2", category="civil", faction="hobbit", tier=0, construction={"enabled": True}, foundation={"depth": 6}, biome_palettes=[COLD])
    p.json("aw_encounters/farmers.json", {"comment": "The people who live here. They stay, so there is nothing to fight for a friend.",
           "pools": [{"entries": [npc("civilian.male", "hobbit", total=1), npc("civilian.female", "hobbit", total=1)]}], "activation": {"player_range": 32, "ignore_friends": False, "creative_players": True}, "limits": {"alive": 2},
           "spawn": {"range": 2}, "rearm": {"mode": "never"}})
    p.json("aw_encounters/guard.json", {"pools": [{"entries": [npc("archer", "hobbit", count=2, total=1)]}], "activation": {"player_range": 32, "creative_players": True}, "spawn": {"range": 2}, "rearm": {"mode": "cooldown", "cooldown": 72000}})
    p.json("aw_encounters/raiders.json", {"comment": "Only in the dark, at most every third night, and only while somebody is around to help.",
           "pools": [{"entries": [npc("soldier", "brigand", 3, cost=1), npc("archer", "brigand", 1, cost=2)]}], "budget": {"points": 3, "per_player": 2, "difficulty": {"easy": 0.7, "hard": 1.4}},
           "activation": {"player_range": 24, "max_light": 7}, "limits": {"alive": 8}, "spawn": {"range": 5}, "rearm": {"mode": "cooldown", "cooldown": 72000}, "reward": {"experience": 25}})
    p.json("aw_loot/pantry.json", {"pools": [[{"table": "minecraft:chests/village/village_plains_house"}]], "refill": 168000, "per_player": True})
    p.json("aw_replacements/crops.json", {"comment": "The farm grows tomatoes where Farmer's Delight is installed and carrots elsewhere.", "original": "farmersdelight:tomatoes", "type": "block",
           "replacements": [], "fallback": {"block": "minecraft:carrots", "properties": {"age": "7"}}})


def cottage():
    """A furnished house with its door to the south."""
    house = Building(9, 9, 9); house.fill((1, 0, 1), (7, 0, 7), "cobblestone"); house.walls((1, 1, 1), (7, 3, 7), "oak_planks"); house.fill((2, 1, 2), (6, 3, 6), "air")
    for x in (1, 7):
        for z in (1, 7): house.fill((x, 1, z), (x, 3, z), "oak_log")
    house.door(4, 1, 7, "north")
    for i in range(5):
        for z in range(0, 9):
            if i < 4: house.set(i, 4 + i, z, "oak_stairs[facing=east]"); house.set(8 - i, 4 + i, z, "oak_stairs[facing=west]")
            else: house.set(4, 7, z, "oak_planks"); house.set(4, 8, z, "oak_slab[type=bottom]")
        for z in (1, 7):
            for x in range(1 + i, 8 - i): house.set(x, 4 + i, z, "oak_planks")
    house.set(2, 1, 2, "red_bed[facing=north,part=head]"); house.set(2, 1, 3, "red_bed[facing=north,part=foot]"); house.set(6, 1, 2, "crafting_table"); house.set(4, 3, 2, "wall_torch[facing=south]")
    return house


def settlement():
    p = Pack("aw_settlement", "Ancient Warfare example: a fortified settlement from modules")
    M = 12  # every module is a multiple of this wide
    common = dict(author="Ancient Warfare 2", faction="norska", construction={"enabled": True}, foundation={"depth": 10, "block": "minecraft:cobblestone"}, biome_palettes=[COLD, DRY])

    def wall(b, x0, x1, z):
        for x in range(x0, x1 + 1):
            b.fill((x, 0, z), (x, 5, z + 2), "cobblestone"); b.set(x, 6, z + 2, "stone_brick_wall[up=true]" if x % 2 == 0 else "stone_brick_slab[type=bottom]"); b.set(x, 5, z, "oak_planks"); b.set(x, 5, z + 1, "oak_planks")

    straight = Building(M, 8, 3); wall(straight, 0, M - 1, 0); straight.air(1)
    p.building("wall", straight, (6, 1, 2), title="Settlement: Wall", category="fortification", **common)

    gate = Building(M, 11, 5); wall(gate, 0, M - 1, 1)
    for x in (1, 8): tower(gate, x, 1, 3, 8); gate.fill((x + 1, 1, 2), (x + 1, 7, 2), "ladder[facing=south]"); gate.set(x + 1, 8, 2, "oak_trapdoor[half=top]"); gate.set(x + 1, 1, 1, "air"); gate.set(x + 1, 2, 1, "air")
    gate.fill((4, 1, 1), (7, 4, 3), "air"); gate.fill((4, 0, 0), (7, 0, 4), "cobblestone")
    for x in (3, 8): gate.set(x, 3, 4, "wall_torch[facing=south]")
    # Corners are kept relative to the gate's own place, the middle of its lowest row.
    gate.entity(6, 1, 2.5, AW + "aw_gate", gate="vertical_iron", a=[-1.5, 0.5, 0.0], b=[1.5, 3.5, 0.0], facing="south", faction="norska")
    gate.spawner(6, 6, 2, "aw_settlement:gate_guard"); gate.air(1)
    p.building("gate", gate, (6, 1, 4), title="Settlement: Gate", category="fortification", **common)

    corner = Building(7, 14, 7); tower(corner, 0, 0, 7, 11); corner.set(1, 1, 0, "air"); corner.set(1, 2, 0, "air"); corner.fill((3, 1, 1), (3, 11, 1), "ladder[facing=south]")
    corner.set(6, 6, 3, "air"); corner.set(6, 7, 3, "air"); corner.set(3, 3, 5, "wall_torch[facing=north]"); corner.spawner(4, 12, 4, "aw_settlement:tower_guard"); corner.air(1)
    p.building("corner", corner, (1, 1, 6), title="Settlement: Corner tower", category="fortification", **common)

    house = cottage()
    house.chest(6, 1, 6, "west", "aw_settlement:household"); house.spawner(4, 1, 4, "aw_settlement:townsfolk"); house.air(1)
    p.building("house", house, (4, 1, 8), title="Settlement: House", category="civil", **common)

    hall = Building(15, 14, 11); hall.fill((0, 0, 0), (14, 0, 10), "stone_bricks"); hall.walls((1, 1, 1), (13, 6, 9), "stone_bricks"); hall.fill((2, 1, 2), (12, 6, 8), "air")
    hall.door(7, 1, 9, "north", "spruce")
    for i in range(6):
        for x in range(0, 15):
            if i < 5: hall.set(x, 7 + i, i, "spruce_stairs[facing=south]"); hall.set(x, 7 + i, 10 - i, "spruce_stairs[facing=north]")
            else: hall.set(x, 12, 5, "spruce_slab[type=bottom]")
        for x in (1, 13):
            for z in range(1 + i, 10 - i): hall.set(x, 7 + i, z, "spruce_planks")
    for x in (3, 11): hall.set(x, 4, 2, "wall_torch[facing=south]"); hall.set(x, 4, 8, "wall_torch[facing=north]")
    hall.fill((5, 1, 5), (9, 1, 5), AW + "table"); hall.set(7, 1, 3, AW + "wooden_throne[facing=south,part=bottom]"); hall.set(7, 2, 3, AW + "wooden_throne[facing=south,part=top]")
    hall.chest(12, 1, 2, "west", "aw_settlement:treasury"); hall.spawner(4, 1, 3, "aw_settlement:jarl"); hall.spawner(10, 1, 3, "aw_settlement:champion"); hall.flag(3, 1, 7, "norska"); hall.air(1)
    p.building("hall", hall, (7, 1, 10), title="Settlement: Great hall", category="military", tier=2, **common)

    guard = {"activation": {"player_range": 32, "ignore_friends": False}, "limits": {"alive": 4}, "spawn": {"range": 2}, "rearm": {"mode": "cooldown", "cooldown": 48000}, "conquest": {"ends_when_conquered": True}}
    p.json("aw_encounters/gate_guard.json", {"pools": [{"entries": [npc("soldier", "norska", count=[1, 2], total=1), npc("archer", "norska", count=[1, 2], total=1)]}], **guard})
    p.json("aw_encounters/tower_guard.json", {"pools": [{"entries": [npc("archer", "norska", count=2, total=1)]}], **guard})
    p.json("aw_encounters/townsfolk.json", {"pools": [{"entries": [npc("civilian.male", "norska", total=1), npc("civilian.female", "norska", total=1)]}],
           "activation": {"player_range": 32, "creative_players": True, "ignore_friends": False}, "spawn": {"range": 1}, "rearm": {"mode": "never"}})
    p.json("aw_encounters/jarl.json", {"pools": [{"entries": [npc("leader.elite", "norska", total=1, rank="boss", name="Jarl", boss_bar=True, attributes={"minecraft:generic.max_health": 120}), npc("soldier.elite", "norska", count=2, total=1)]}],
           "activation": {"player_range": 12, "ignore_friends": False}, "limits": {"alive": 5}, "spawn": {"range": 2}, "scaling": {"health_per_player": 0.5, "count_per_player": 0.5}, "rearm": {"mode": "never"},
           "reward": {"experience": 150, "loot_table": "minecraft:chests/village/village_weaponsmith"}})
    p.json("aw_encounters/champion.json", {"comment": "A berserker, and where Bosses'Rise is installed two soul skeletons with him. Creatures of missing mods simply stay away.",
           "pools": [{"entries": [{"entity": "block_factorys_bosses:soul_skeleton", "count": 2, "total": 2}, npc("soldier.elite", "norska", total=1, name="Berserker")]}],
           "activation": {"player_range": 12, "ignore_friends": False}, "spawn": {"range": 2}, "rearm": {"mode": "never"}})
    p.json("aw_loot/household.json", {"pools": [[{"table": "minecraft:chests/village/village_taiga_house"}]]})
    p.json("aw_loot/treasury.json", {"pools": [[{"table": "ancientwarfare:chests/castle_treasury_high_value", "weight": 1, "difficulties": ["hard"]}, {"table": "minecraft:chests/village/village_weaponsmith", "weight": 2}]], "per_player": True})

    # The modules on a square of 3x3 fields between four towers, as offsets from the middle of the gate's threshold.
    size = {"wall": straight, "gate": gate, "corner": corner, "house": house, "hall": hall}
    entrance = {"wall": (6, 1, 2), "gate": (6, 1, 4), "corner": (1, 1, 6), "house": (4, 1, 8), "hall": (7, 1, 10)}

    def place(name, corner_at, turn):
        """Command that puts a module with its lowest corner there, turned clockwise by quarter turns."""
        sx, _, sz = size[name].size; x, y, z = entrance[name]
        x, z = [(x, z), (sz - 1 - z, x), (sx - 1 - x, sz - 1 - z), (z, sx - 1 - x)][turn]
        return f"aw structure place aw_settlement:{name} ~{corner_at[0] + x} ~ ~{corner_at[1] + z} " + ("none", "clockwise_90", "180", "counterclockwise_90")[turn]

    def ring(fields):
        """South side at z 0. The towers are 7 wide; the walls run flush with their middle."""
        w = fields * M; left = -(fields // 2) * M - M // 2; far = -w - 4
        lines = []
        for i in range(fields):
            x = left + i * M
            lines.append(place("gate", (x, -4), 0) if i == fields // 2 else place("wall", (x, -3), 0))
            lines.append(place("wall", (x, far - 3), 2)); z = -w - 4 + i * M + 1
            lines.append(place("wall", (left - 5, z), 1)); lines.append(place("wall", (left + w + 2, z), 3))
        for x in (left - 7, left + w):
            for z in (-5, far - 5): lines.append(place("corner", (x, z), 0))
        return lines

    p.text("functions/small.mcfunction", "\n".join(["# A walled square with four houses. Run it where the gate should stand; it reaches 50 blocks north.", *ring(3),
           place("house", (-16, -17), 3), place("house", (7, -17), 1), place("house", (-16, -30), 3), place("house", (7, -30), 1)]) + "\n")
    p.text("functions/large.mcfunction", "\n".join(["# The same with a great hall and eight houses. It reaches 75 blocks north.", *ring(5),
           place("hall", (-7, -50), 0), *[place("house", (x, z), t) for x, t in ((-26, 3), (17, 1)) for z in (-16, -28, -40, -52)]]) + "\n")
    p.json("tags/functions/all.json", {"values": ["aw_settlement:small", "aw_settlement:large"]})


def hamlet():
    """Vanilla jigsaw pieces with Building Markers in them. Nothing in it is an Ancient Warfare building, so there are no aw_buildings files."""
    p = Pack("aw_hamlet", "Ancient Warfare example: a hamlet put together by vanilla jigsaw blocks")
    save = lambda name, b: b.save(p.dir / "data" / p.ns / "structures" / f"{name}.nbt")

    def jigsaw(b, x, y, z, way, name, target, pool, final="minecraft:dirt_path"):
        b.set(x, y, z, f"jigsaw[orientation={way}_up]", {"id": "minecraft:jigsaw", "name": name, "target": target, "pool": pool, "final_state": final, "joint": "aligned"})

    def marker(b, x, y, z, kind, target, count=1):  # "armed" is what the exporter adds: it goes off once it is placed
        b.set(x, y, z, f"{AW}building_marker[kind={kind}]", {"id": AW + "building_marker", "target": target, "faction": "norska", "count": count, "armed": True})

    square = Building(13, 5, 13); square.fill((0, 0, 0), (12, 0, 12), "grass_block"); square.fill((6, 0, 0), (6, 0, 12), "dirt_path"); square.fill((0, 0, 6), (12, 0, 6), "dirt_path")
    square.fill((5, 0, 5), (7, 1, 7), "cobblestone"); square.set(6, 1, 6, "water"); square.set(6, 0, 6, "cobblestone")
    for x, z in ((5, 5), (7, 7)): square.set(x, 2, z, "oak_fence"); square.set(x, 3, z, "oak_fence"); square.set(x, 4, z, "lantern")
    for way, x, z in (("north", 6, 0), ("south", 6, 12), ("west", 0, 6), ("east", 12, 6)): jigsaw(square, x, 0, z, way, "aw_hamlet:road", "aw_hamlet:door", "aw_hamlet:homes")
    marker(square, 9, 1, 9, "guard", "ancientwarfarenpc:faction.soldier", 2); square.air(1); save("square", square)

    for name in ("home", "shop"):
        b = cottage(); jigsaw(b, 4, 0, 8, "south", "aw_hamlet:door", "aw_hamlet:road", "minecraft:empty")
        b.set(6, 1, 5, "barrel[facing=up]"); marker(b, 6, 2, 5, "loot", "minecraft:chests/village/village_plains_house" if name == "home" else "minecraft:chests/village/village_weaponsmith")
        if name == "shop": marker(b, 4, 1, 4, "trader", "ancientwarfarenpc:simple_grocer")
        b.air(1); save(name, b)

    def pool(name, *pieces):
        p.json(f"worldgen/template_pool/{name}.json", {"fallback": "minecraft:empty", "elements": [{"weight": w, "element": {"element_type": "minecraft:single_pool_element", "location": f"aw_hamlet:{n}",
               "projection": "rigid", "processors": "minecraft:empty"}} for n, w in pieces]})
    pool("square", ("square", 1)); pool("homes", ("home", 2), ("shop", 1))



def towns():
    """A kind of town of its own, made of buildings that come with the mod, and two of the mod's own towns changed."""
    p = Pack("aw_towns", "Ancient Warfare example: a new kind of town, one changed and one taken away")
    norska = lambda n: f"ancientwarfare:town_{n}"
    p.json("aw_towns/fishing_village.json", {
        "comment": "Six to eight chunks wide, a fence of houses around a meeting place, no walls. It comes to beaches and rivers of any territory",
        "weight": 100, "cluster_value": 40, "min_size": 6, "max_size": 7, "block_size": 32, "plot_size": 3, "outskirts": 1, "empty_plots": 5, "villagers_per_chunk": 0.5, "biomes": ["#minecraft:is_beach", "minecraft:plains"],
        "streets": ["minecraft:gravel", "minecraft:gravel", "minecraft:dirt_path"], "lamp": norska("cosmetic_norska/norska_town_gen_lamppost"), "unique": [norska("unique_norska/norska_town_gen_thing_meeting_place")],
        "main": [norska("structures_norska/norska_town_gen_craftsman_boat"), norska("structures_norska/norska_town_gen_market_tavern")],
        "houses": {norska(f"house_norska/norska_town_gen_hovel{i}"): 2 for i in range(1, 5)}, "decoration": {norska("structures_norska/norska_town_gen_market_stalls1"): 1}})
    p.json("aw_towns/walled_camp.json", {
        "comment": "Walls without patterns: gates in the middle of each side, everything else by weight", "weight": 20, "cluster_value": 60, "min_size": 8, "max_size": 9, "biomes": ["#minecraft:is_taiga"],
        "walls": {"style": "random", "sections": {n: {"building": norska(f"wall_norska/norska_town_wall_{f}"), "part": part, "weight": w} for n, f, part, w in (("corner", "corner", "corner", 1), ("plain", "straight", "wall", 4),
                  ("tower", "tower", "wall", 1), ("gate", "gate", "gate", 1), ("left", "gate_l", "left_gate", 1), ("right", "gate_r", "right_gate", 1))}},
        "houses": {norska("house_norska/norska_town_gen_house1"): 1, norska("house_norska/norska_town_gen_house2"): 1}})
    p.ns = "ancientwarfare"
    p.json("aw_towns/undead_unwalled_graveyard.json", {"comment": "The same name as in the mod: this file counts instead. No more open graveyards", "enabled": False})


def changes():
    """One of every kind of file added, one of the mod's own changed, one taken away, and one that waits for another mod."""
    p = Pack("aw_changes", "Ancient Warfare example: adds, changes and takes away one entry of every kind")
    mine, off = "aw_changes", {"conditions": [{"type": "forge:false"}]}
    only = lambda mod, value: {"conditions": [{"type": "forge:mod_loaded", "modid": mod}], **value}
    coins = lambda metal, n: {"item": "ancientwarfarenpc:coin", "count": n, "nbt": '{metal:"%s"}' % metal}

    def put(ns, path, value): p.ns = ns; p.json(path, value)
    bees = {"time": 1200, "dependencies": ["ancientwarfare:farming"], "resources": [{"ingredient": {"item": "minecraft:honeycomb"}, "count": 3}]}
    put(mine, "aw_research/beekeeping.json", bees); put(mine, "aw_research/rotation.json", only("create", bees))
    put("ancientwarfare", "aw_research/invention.json", {"time": 100, "resources": [{"ingredient": {"item": "minecraft:book"}, "count": 1}]}); put("ancientwarfare", "aw_research/rocketry.json", off)
    honey = {"type": "ancientwarfare:research_shapeless", "research": "aw_changes:beekeeping", "ingredients": [{"item": "minecraft:honeycomb"}, {"item": "minecraft:stick"}], "result": {"item": "minecraft:candle", "count": 4}}
    put(mine, "recipes/candles.json", honey); put(mine, "recipes/shafts.json", only("create", {**honey, "result": {"item": "create:shaft", "count": 2}}))
    put("ancientwarfare", "recipes/core/wooden_hammer.json", {**honey, "research": "ancientwarfare:invention", "ingredients": [{"item": "minecraft:stick"}, {"item": "minecraft:oak_log"}], "result": {"item": "ancientwarfare:wooden_hammer"}})
    put("ancientwarfare", "recipes/core/iron_hammer.json", off)
    shop = lambda goods: {"title": "Beekeeper", "offers": [{"price": [coins("copper", 3)], "goods": [goods], "stock": 8, "restock_ticks": 6000}]}
    put(mine, "aw_trades/beekeeper.json", shop("minecraft:honey_bottle")); put(mine, "aw_trades/mechanic.json", only("create", shop("create:cogwheel")))
    put("ancientwarfarenpc", "aw_trades/simple_grocer.json", shop("minecraft:bread")); put("ancientwarfarenpc", "aw_trades/nautical_ned.json", off)
    put(mine, "aw_dialogue/empire.json", {"faction": "empire", "friendly": ["Have you seen my bees?"]}); put(mine, "aw_dialogue/engineers.json", only("create", {"faction": "empire", "friendly": ["Everything turns these days."]}))
    put("ancientwarfarenpc", "aw_dialogue/gnome.json", {"faction": "gnome", "friendly": ["Good day, tall one."], "hostile": ["Mind your feet!"]}); put("ancientwarfarenpc", "aw_dialogue/more/gnome.json", off)
    put(mine, "aw_farming/spare_lilies.json", {"kind": "ignore", "block": "minecraft:lily_of_the_valley"}); put(mine, "aw_farming/hemp.json", only("supplementaries", {"kind": "take", "block": "supplementaries:flax"}))
    put("ancientwarfareautomation", "aw_farming/sugar_cane.json", {"kind": "ignore", "block": "minecraft:sugar_cane"}); put("ancientwarfareautomation", "aw_farming/nether_wart.json", off)
    put(mine, "aw_replacements/flowers.json", {"rules": [
        {"original": "ebwizardry:crystal_flower", "type": "block", "replacements": [{"block": "hexalia:celestial_bloom", "required_mod": "hexalia"}], "fallback": "minecraft:blue_orchid"},
        {"original": "minecraft:poppy", "type": "block", "when_present": True, "when": {"factions": ["undead"]}, "fallback": "minecraft:wither_rose"}]})
    put("ancientwarfare", "aw_replacements/legacy/spell.json", off)
    guard = {"pools": [{"entries": [npc("soldier", "empire", count=[1, 2])]}]}
    put(mine, "aw_encounters/patrol.json", guard); put(mine, "aw_encounters/drake.json", only("iceandfire", {"pools": [{"entries": [{"entity": "iceandfire:hippogryph"}]}]}))
    put(mine, "aw_loot/hive.json", {"pools": [[{"table": "minecraft:chests/village/village_plains_house"}]]}); put(mine, "aw_loot/magic.json", only("irons_spellbooks", {"pools": [[{"table": "irons_spellbooks:chests/generic_magic_treasure"}]]}))
    put(mine, "aw_biome_blocks/jungle.json", {"biomes": ["#minecraft:is_jungle"], "blocks": {"minecraft:oak_log": "minecraft:jungle_log", "minecraft:oak_planks": "minecraft:jungle_planks"}})
    put("ancientwarfare", "aw_biome_blocks/savanna.json", {"biomes": ["#minecraft:is_savanna"], "blocks": {"minecraft:oak_log": "minecraft:stripped_acacia_log"}}); put("ancientwarfare", "aw_biome_blocks/taiga.json", off)
    put(mine, "aw_territories/meadow.json", {"max_radius": 9, "value_per_chunk": 1.0, "chance": 0.5}); put("ancientwarfare", "aw_territories/brigand.json", {"max_radius": 20, "value_per_chunk": 4.0}); put("ancientwarfare", "aw_territories/malice.json", {"enabled": False})
    put(mine, "aw_factions/beekeepers.json", {"color": "#e0a020", "standing": {"start": 20}, "enemies": ["brigand"]}); put("ancientwarfarenpc", "aw_factions/hobbit.json", {"color": "#70a040", "standing": {"start": 100}}); put("ancientwarfarenpc", "aw_factions/klown.json", off)
    put(mine, "aw_buildings/igloo.json", {"template": "minecraft:igloo/top", "title": "A small igloo", "worldgen": {"enabled": True, "weight": 5, "biomes": ["minecraft:snowy_plains"]}})
    put("ancientwarfare", "aw_buildings/town_unique_norska/norska_town_gen_thing_meeting_place.json", {"template": "minecraft:igloo/top", "title": "Another building under the name of one of the mod's own"})
    put("ancientwarfare", "aw_library/mod_lairs/mod_rats_lairs.json", {**off, "buildings": {}})
    put(mine, "aw_towns/igloos.json", {"weight": 5, "cluster_value": 10, "min_size": 5, "max_size": 6, "biomes": ["minecraft:snowy_plains"], "houses": {"aw_changes:igloo": 1}})
    put("ancientwarfare", "aw_towns/undead_unwalled_graveyard.json", {"enabled": False})
    siege = "ancientwarfarevehicle"
    put(mine, "aw_vehicles/race_cart.json", {"comment": "Looks like the chest cart, holds little and is fast", "looks_like": f"{siege}:chest_cart", "material": f"{mine}:birch", "width": 2, "height": 2, "health": 40, "weight": 400, "speed": 9, "turning": 60,
        "rider": {"forward": 0.8, "up": 0.65}, "bays": {"storage": 9, "upgrade": 1}, "upgrades": [f"{siege}:vehicle_upgrade_speed"], "traits": ["mobile"]})
    put(mine, "aw_vehicles/drill.json", only("create", {"looks_like": f"{siege}:battering_ram", "material": f"{siege}:iron", "weapon": {"mechanism": "ram", "pitch": [0, 0], "damage": 9, "pivot": {"forward": 2.6, "up": 1.8}}}))
    put(mine, "aw_vehicle_materials/birch.json", {"levels": [{"health": 0.5}, {"speed": 1.2}]}); put(siege, "aw_vehicles/hwacha.json", off)
    put(mine, "aw_ammunition/nothing.json", only("create", {"weight": 1})); put("minecraft", "aw_ammunition/fire_charge.json", {"comment": "An item of the game as ammunition, for two vehicles", "weight": 5, "damage": 4, "size": 0.25, "burning": True, "ignites": 5, "fires": 5, "vehicles": [f"{siege}:catapult_stand", f"{siege}:catapult_mobile"]})
    put(siege, "aw_ammunition/ammo_ballista_bolt_iron.json", {"weight": 2, "damage": 60, "shape": "bolt", "texture": f"{siege}:textures/entity/ammo/arrow_iron.png", "size": 0.3, "stays": True}); put(siege, "aw_ammunition/ammo_arrow.json", off)
    put("minecraft", "aw_vehicle_upgrades/shield.json", {"comment": "A shield as armor", "bay": "armor", "protection": {"general": 4}, "weight": 20, "vehicles": [f"{siege}:ballista_mobile"]}); put(siege, "aw_vehicle_upgrades/armor_stone.json", off)


watchtower(); farm(); settlement(); hamlet(); towns(); changes()
