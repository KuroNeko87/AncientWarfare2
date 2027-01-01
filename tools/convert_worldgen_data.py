#!/usr/bin/env python3
"""Territories of 1.12.2 and what became of its biomes.

usage: convert_worldgen_data.py <1.12.2 checkout> <port checkout>

aw_territories comes from registry/structure/territory_settings.json. The biome tags ancientwarfare:legacy/<mod>/<biome> say where a building goes
that was recorded for a biome of 1.12.2: Minecraft has renamed or merged most of its own, and nearly all mods of that time are gone. The first
table is by hand, the second goes by words in the name.
"""
import json, pathlib, re, sys

old, port = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
assets = old / "src/main/resources/assets/ancientwarfare"
data = port / "src/main/resources/data/ancientwarfare"


def write(path, content):
    path.parent.mkdir(parents=True, exist_ok=True); path.write_text(json.dumps(content, indent=1) + "\n", "utf-8")


# ---- territories. Three of the names were spelled differently in the buildings, so their settings never applied.
SPELLED = {"nog": "nogg", "nogcoastal": "noggcoastal", "lizardmentribal": "lizardmantribal"}
KEYS = {"max_radius_in_chunks": "max_radius", "per_chunk_cluster_value_multiplier": "value_per_chunk", "structure_generation_chance_multiplier": "chance", "territory_weight_multiplier": "weight"}
territories = json.loads(re.sub(r",(\s*[}\]])", r"\1", (assets / "registry/structure/territory_settings.json").read_text("utf-8")))
write(data / "aw_territories/_defaults.json", {KEYS[k]: v for k, v in territories["defaults"].items()})
for name, t in territories["territories"].items(): write(data / f"aw_territories/{SPELLED.get(name, name)}.json", {KEYS[k]: v for k, v in t.items()})

# ---- biomes
OWN = {}
for line in """beaches=beach;birch_forest=birch_forest;birch_forest_hills=birch_forest;cold_beach=snowy_beach;deep_ocean=deep_ocean deep_lukewarm_ocean deep_cold_ocean;desert=desert;desert_hills=desert
extreme_hills=windswept_hills stony_peaks;extreme_hills_with_trees=windswept_forest;smaller_extreme_hills=windswept_hills meadow;mutated_extreme_hills=windswept_gravelly_hills;forest=forest;forest_hills=forest
frozen_ocean=frozen_ocean deep_frozen_ocean;frozen_river=frozen_river;ice_flats=snowy_plains;ice_mountains=snowy_slopes frozen_peaks;mutated_ice_flats=ice_spikes;jungle=jungle bamboo_jungle;jungle_edge=sparse_jungle;jungle_hills=jungle
mesa=badlands;mesa_clear_rock=badlands;mesa_rock=wooded_badlands;mutated_mesa=eroded_badlands;mutated_mesa_clear_rock=eroded_badlands;mutated_mesa_rock=wooded_badlands;mushroom_island=mushroom_fields;mushroom_island_shore=mushroom_fields
mutated_birch_forest=old_growth_birch_forest;mutated_birch_forest_hills=old_growth_birch_forest;mutated_desert=desert;mutated_forest=flower_forest;mutated_plains=sunflower_plains;mutated_redwood_taiga=old_growth_spruce_taiga;mutated_redwood_taiga_hills=old_growth_spruce_taiga
mutated_roofed_forest=dark_forest;mutated_swampland=swamp mangrove_swamp;mutated_taiga=taiga;mutated_taiga_cold=snowy_taiga;ocean=ocean lukewarm_ocean cold_ocean warm_ocean;plains=plains;redwood_taiga=old_growth_pine_taiga;redwood_taiga_hills=old_growth_pine_taiga
roofed_forest=dark_forest;savanna=savanna;savanna_rock=savanna_plateau;stone_beach=stony_shore;swampland=swamp;taiga=taiga;taiga_cold=snowy_taiga grove;taiga_cold_hills=snowy_taiga grove;taiga_hills=taiga;hell=nether_wastes soul_sand_valley crimson_forest warped_forest basalt_deltas""".split("\n"):
    for pair in line.split(";"): k, v = pair.split("="); OWN[k] = v
# The first that fits counts.
WORDS = [("kelp|coral|coastal_waters", "ocean lukewarm_ocean warm_ocean"), ("archipelago", "beach stony_shore"), ("mangrove", "mangrove_swamp"), ("swamp|bayou|marsh|bog|wetland|(^|_)fen$|sludge|quagmire|silkglades", "swamp"),
         ("cold_beach|snowy_beach", "snowy_beach"), ("tropical_desert", "desert"), ("snow_dune", "snowy_plains"), ("(cold|snow|frost|white|icy).*(taiga|forest|conifer|pine|rain|evergeen)", "snowy_taiga grove"), ("(gravel|iron|black|olivine)_beach", "stony_shore"), ("beach|dune", "beach"), ("tropical_island|forested_island", "jungle beach"),
         ("bamboo", "bamboo_jungle"), ("fungal|mushroom|glowshroom", "mushroom_fields"), ("mini_jungle|monsoon", "sparse_jungle"), ("temperate_rainforest|redwood", "old_growth_pine_taiga old_growth_spruce_taiga"), ("jungle|rainforest|tropical", "jungle"),
         ("cherry|blossom", "cherry_grove"), ("ice_wasteland|glacier_spikes", "ice_spikes"), ("glacier|alps|alpine|icy_hills|snowdonia", "snowy_slopes jagged_peaks frozen_peaks"),
         ("tundra|cold_desert|icy|snow", "snowy_plains"), ("cold_savanna", "windswept_savanna"),
         ("badlands|sandstone|wasteland_|clay_land", "badlands eroded_badlands"), ("oasis|desert|scrub|sahel|wasteland", "desert"), ("savanna", "savanna savanna_plateau"),
         ("taiga|conifer|pine|boreal|northern", "taiga"), ("birch|aspen", "birch_forest old_growth_birch_forest"),
         ("roofed|dark|ominous|dead|witch|ghost|enchant|mystic|magic|blood|seeping|vampire|whisper", "dark_forest"), ("lavender|flower|meadow|poppy|alium|bamaranth", "meadow flower_forest sunflower_plains"),
         ("mountain|cliff|crag|highland|bluff|hills_stone|stone|rock|dover|skyris|foothills|hotspring", "windswept_hills stony_peaks windswept_gravelly_hills"),
         ("forest|wood|grove|maple|orchard|thicket|autumn|oak|sorbus|lush_hills", "forest"), ("", "plains")]
names = set()
for f in (assets / "template").rglob("*.aw[st]"):
    for value in re.findall(r"^\s*biome\w*\s*=(.*)$", f.read_text("utf-8", "replace"), re.M): names |= {n.strip().lower() for n in value.split(",") if re.fullmatch(r"\s*\w+:\w+\s*", n)}
names |= {f"minecraft:{n}" for n in OWN}
for name in sorted(names):
    mod, biome = name.split(":")
    if mod == "minecraft" and biome not in OWN: raise SystemExit(f"unknown biome {name}")
    now = OWN[biome] if mod == "minecraft" else next(v for words, v in WORDS if re.search(words, biome))
    write(data / f"tags/worldgen/biome/legacy/{mod}/{biome}.json", {"values": [f"minecraft:{b}" for b in now.split()] + ([{"id": name, "required": False}] if mod != "minecraft" else [])})
print(f"{len(territories['territories'])} territories, {len(names)} biomes")
