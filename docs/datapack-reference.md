# Datapack reference

Files with an unknown or misspelt key are rejected with a message in the log. After `/reload`, a set with any error is not used and the previous one stays. Factions and trade lists are the exception: there only the bad file is left out.
All file types accept `neoforge:conditions`, as recipes do, and `$schema`: with it, editors such as VS Code complete keys and mark mistakes while you type. The schemas are in [schemas/](schemas):

```json
{"$schema": "https://raw.githubusercontent.com/KuroNeko87/AncientWarfare2/port/1.21.1/docs/schemas/aw_encounters.schema.json", "pools": []}
```

Working examples of everything here are in `examples/`; `aw_changes` adds, changes and switches off one entry of every kind. A file that holds only `{"neoforge:conditions": [{"type": "neoforge:false"}]}` switches off the one of the same name below it. Territories and towns have `"enabled": false` as well.

## Coming from 1.20.1

`python tools/convert_datapack_1_21.py <old pack> <new pack>` writes a copy for 1.21.1 and leaves the old pack as it is. It converts vanilla's files as well as those of this mod and lists in `conversion-report.txt` what it could not decide. Item data that it does not know is kept as `minecraft:custom_data` and listed.

| | Alpha 8, 1.20.1 | From alpha 9, 1.21.1 |
|---|---|---|
| Folders | `structures`, `loot_tables`, `recipes`, `advancements`, `tags/items`, `tags/blocks` | `structure`, `loot_table`, `recipe`, `advancement`, `tags/item`, `tags/block` |
| Tags | `forge:ingots/iron` | `c:ingots/iron` |
| Result of a recipe | `"result": {"item": "minecraft:stick", "count": 4}` | `"result": {"id": "minecraft:stick", "count": 4}` |
| Conditions | `"conditions": [{"type": "forge:mod_loaded", "modid": "create"}]` | `"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "create"}]` |
| Goods of a trader | `{"item": "ancientwarfarenpc:coin", "count": 3, "nbt": "{metal:\"copper\"}"}` | `{"item": "ancientwarfarenpc:coin", "count": 3, "components": {"ancientwarfarenpc:metal": "copper"}}` |
| Equipment in an encounter | `{"item": "minecraft:iron_sword", "nbt": {"Damage": 20}}` | `{"item": "minecraft:iron_sword", "components": {"minecraft:damage": 20}}` |
| `pack_format` | 15 | 48 |

The `nbt` of a creature in an encounter is still NBT: creatures have no components.

Own components: `ancientwarfarenpc:metal` (`copper`, `silver`, `gold`, `ancient`) on coins; `ancientwarfarestructure:building` on a construction plan.

## `data/<namespace>/aw_buildings/<name>.json`

Optional. Any structure can be previewed and placed by its own ID without this file.

```json
{
  "template": "hearth:watchtower",
  "title": "Watchtower",
  "author": "",
  "category": "military",
  "faction": "empire",
  "tier": 1,
  "entrance": {"pos": [4, 1, 8], "facing": "south"},
  "construction": {"enabled": true},
  "foundation": {"depth": 6, "block": "minecraft:cobblestone"},
  "biome_palettes": [{"biomes": ["#minecraft:is_taiga"], "blocks": {"minecraft:oak_planks": "minecraft:spruce_planks"}}],
  "loot_table": "minecraft:chests/simple_dungeon",
  "required_mods": []
}
```

| Key | Default | |
|---|---|---|
| `template` | the file's own ID | `data/<ns>/structure/<path>.nbt` |
| `tiles` | none | `{"size": [x,y,z], "tile": 48}`: pieces are `<template>/x_y_z.nbt` |
| `entrance.pos` | front middle, bottom layer | Position inside the building. Its height is ground level |
| `entrance.facing` | `south` | Points out of the building |
| `foundation` | none | Fills down to solid ground, at most 64 blocks. Without `block`, the building's lowest layer continues |
| `biome_palettes` | none | Swaps block IDs by biome at the entrance. States that still exist carry over |
| `loot_table` | none | Used when a container's own loot table is missing and no rule covers it |
| `construction.enabled` | `false` | Players may draw a plan of it at a drafting station and build it from materials |
| `required_mods` | `[]` | Written by the exporter for information. A missing mod does not block the building; replacement rules decide |
| `worldgen` | none | Makes it come into new land by itself, see below |

### `worldgen` in a building

```json
"worldgen": {"enabled": true, "terrain": "ground", "territory": "empire", "weight": 30, "cluster_value": 30, "min_duplicate_distance": 1000,
  "border": 10, "leveling": 25, "fill": 25, "biomes": ["#minecraft:is_forest"]}
```

| Key | Default | |
|---|---|---|
| `enabled` | `false` | |
| `terrain` | `ground` | Also `island`, `water` (floats), `underwater`, `harbor` (its back in the water), `lava`, `underground`, `sky` |
| `territory` | the faction | Without any it stands in every territory (`generic`) |
| `biomes`, `excluded_biomes` | none | Ids or #tags. Without either it goes nowhere; an empty `excluded_biomes` means everywhere |
| `dimensions`, `excluded_dimensions` | the overworld | |
| `weight` | 1 | How often it is chosen among those that fit |
| `cluster_value` | 1 | What it takes from the budget of the territory. Above 50 it stands near the middle |
| `min_duplicate_distance` | 1 | Blocks to the next of the same kind |
| `unique` | `false` | Only one in each dimension |
| `border` | 0 | Width of the slope around it |
| `leveling`, `fill` | 0, depth of the foundation | How much higher or lower the land at the end of the border may be |
| `min_height`, `max_height` | none | For the ground |
| `min_water_depth`, `max_water_depth` | 0 | For islands and under water |
| `min_depth`, `max_depth`, `min_cover` | 0 | Underground |
| `flying_height` | 0 | In the sky |
| `keep_terrain` | `false` | The land is not touched |
| `min_distance_from_spawn` | 0 | |
| `mods` | none | Compared with `mod_distance_from_spawn` in the settings |

| `prevent_hostile_spawns` | `false` | No monsters come from nowhere inside it: not by darkness, patrols or reinforcements. Its spawners go on. Over when it is claimed; without a flag, when its defenders are beaten. Counts for buildings placed by hand too |
| `swap_biome_blocks` | `false` | Made of what [`aw_biome_blocks`](#datanamespaceaw_biome_blocksnamejson) says for the biome |
| `set_biome` | none | The land under it gets this biome, from the bottom of the building to the sky, in steps of four blocks. Not where water is on top. Only when it comes by itself. Names of 1.12.2 lead to the first biome of their tag |

The scanner has a window for most of this: **In the world...** Keys with `legacy_` hold names of 1.12.2.

## `data/<namespace>/aw_biome_blocks/<name>.json`

What buildings with `swap_biome_blocks` are made of in some biomes. `desert`, `taiga` and `savanna` in the namespace `ancientwarfare` are as in 1.12.2 and can be replaced.

`{"biomes": ["#c:is_desert"], "blocks": {"minecraft:oak_log": "minecraft:sandstone"}}`. Directions and shapes are kept where the new block has them. If two files have something for the same block and biome, the first by name counts; `biome_palettes` of the building itself come before all.

## `data/<namespace>/aw_library/<category>/<pack>.json`

Many buildings in few files. This is how the 1,471 buildings of the mod are kept, and `/aw structure convert <namespace> library` writes it.

```json
{"buildings": {
  "keep": {"tiles": {"size": [60, 40, 52], "tile": 48}, "title": "Keep", "faction": "empire", "worldgen": {"enabled": true, "weight": 10, "biomes": ["#minecraft:is_forest"]}},
  "gatehouse": {"tiles": {"size": [20, 18, 12], "tile": 48}, "title": "Gatehouse"}
}}
```

| | |
|---|---|
| A building | As in `aw_buildings`, but without `template` |
| Its id | `<namespace>:<pack>/<name>`, here `mypack:castles/keep`. The category is not part of it, so a pack may change its category |
| Its blocks | `<pack>/<name>.awb` in the folder of the same name beside the file |
| Switched off | The files of a pack or category that is off in `ancientwarfare-library-common.toml` are not opened |
| Same id in `aw_buildings` | That one counts, with the structure files it names |
| `neoforge:conditions` | At the top for the whole pack, or in single buildings |

`.awb` is Minecraft's structure format in short: same block states, block data and creatures, one run for equal neighbours, equal data once. It has the data version of the game that wrote it and is brought up to date like any structure. Reading and writing is in `CompactStructure`.

## `data/<namespace>/aw_territories/<name>.json`

`{"max_radius": 23, "value_per_chunk": 2.5, "chance": 1.0, "weight": 2.2}`. The name of the file is the name of the territory; what is missing comes from `_defaults`. `max_radius` is in chunks. `value_per_chunk` is its budget, `chance` multiplies the chance of a building, `weight` how often it is chosen where several fit. `"enabled": false` keeps it away with its buildings.

## `data/<namespace>/aw_towns/<name>.json`

A kind of town. A new file adds one, a file with the name of an existing one counts instead of it, `"enabled": false` takes one away. Example: `examples/aw_towns`.

| Key | Default | |
|---|---|---|
| `territory` | any | Only there |
| `weight`, `cluster_value` | 1, 1 | How often it is chosen; what it takes from the budget of its territory, which must have more than that left |
| `biomes`, `excluded_biomes`, `dimensions`, `excluded_dimensions`, `min_distance_from_spawn`, `set_biome`, `prevent_hostile_spawns` | | As in [`worldgen` of a building](#worldgen-in-a-building). Without a list of biomes it goes nowhere |
| `min_size`, `max_size` | 8, 16 | In chunks. Both sides have at least the first; no side is more than one chunk longer than the second. A strip of 8 blocks at the edge is only for the slope |
| `outskirts` | 0 | So many chunks on every side lie outside the walls |
| `block_size`, `plot_size` | 48, 3 | Blocks from street to street, and the grid buildings are lined up to. A building takes as many plots as it needs, but not across a street: nothing larger than `block_size` finds room |
| `margin`, `empty_plots` | 0, 0 | Free blocks beside a building; chance of a hundred that a plot stays empty |
| `streets` | gravel | Block states, `"minecraft:dirt_path"`. One of them at random for each block, so naming one twice makes it twice as frequent |
| `lamp` | none | A building placed along the streets where nothing is in the way |
| `villagers_per_chunk` | 0 | Villagers of the game |
| `unique` | `[]` | One of these, in the middle |
| `main` | `[]` | Each of these once, in this order from the middle, if there is room |
| `houses`, `decoration` | `{}` | `{building: weight}`. Houses go to streets; decoration fills what is left |
| `surroundings` | `{}` | The same for the land outside the walls, fewer with the distance |
| `walls` | none | See below |

Buildings are named by their ids. One that does not exist, or whose pack is off, is passed over.

`walls`: `style` is `none`, `corners`, `random` or `pattern`. `size` (16) is how deep they are. `sections` names pieces: `{"tower": {"building": "...", "part": "wall", "weight": 1}}`; `part` is `wall`, `corner`, `gate`, `left_gate` or `right_gate`. A piece is 16 blocks wide, and its entrance side faces out. With `random`, the middle gets a `gate`, or `right_gate` and `left_gate` where the number of pieces is even. `patterns` says it exactly for one length: `{"5": "corner plain gate plain corner"}`; lengths without a pattern are done as with `random`. The length is the size in chunks, less one for the slope, less twice the `outskirts`.

## `data/<namespace>/aw_replacements/<name>.json`

One rule, or `{"priority": 0, "rules": [ ... ]}`.

```json
{
  "original": "ebwizardry:crystal_flower",
  "type": "block",
  "per": "block",
  "replacements": [
    {"block": "hexalia:celestial_bloom", "required_mod": "hexalia", "weight": 60},
    {"block": "hexalia:spirit_bloom", "required_mod": "hexalia", "weight": 30},
    {"block": "iceandfire:frost_lily", "required_mod": "iceandfire", "weight": 10}
  ],
  "fallback": "minecraft:allium"
}
```

| Key | Default | |
|---|---|---|
| `original` | required | ID, or a pattern with `*` |
| `type` | required | `block`, `item`, `entity`, `fluid`, `enchantment`, `effect`, `potion`, `profession`, `spell`, `biome`, `loot_table`, `recipe`. Also `weapon`, `armor`, `equipment` (items), `crop`, `block_entity` (blocks), `spawner` (entities) |
| `fallback` | required | An ID, a replacement object, or `"none"` to leave the place empty on purpose |
| `replacements` | `[]` | See below. Unavailable ones are skipped |
| `original_properties` | any | Blocks: only match these state values. Items: simple values of the custom data by their path, such as `{"Fluid.FluidName": "wine"}` |
| `when_present` | `false` | Also apply when the original is installed |
| `when` | always | `structures`, `categories`, `factions`, `biomes` (IDs or #tags), `dimensions`, `difficulties`, `min_tier`, `max_tier` |
| `per` | `structure` | `structure`: one choice for the whole building. `block`: a choice for each block or creature |
| `pick` | `weighted` | `weighted` or `first` available |
| `contents` | `keep_items` | `keep_items` moves items and loot table if the new block is a container. `discard` drops them |
| `priority` | 0 | Higher wins. The built-in legacy rules use -100, -90 for single variants |

A replacement is an ID or an object:

| Key | |
|---|---|
| `block`, `item`, `entity` or `id` | The new ID |
| `weight` | Default 1 |
| `required_mod`, `required_mods` | `"hexalia"`, or `{"hexalia": "[1.3,)"}` with a version range. Optional: an ID that is not registered is skipped anyway |
| `properties` | Block state values to set |
| `property_map` | `{"old property": {"old value": {"new property": "new value"}}}` |
| `extra` | Further blocks it needs, as `{"offset": [right, up, forward], "block": ..., "properties": ...}`. Used only where the building has air there |
| `any_facing` | Try all four directions to find room for `extra` |
| `faction` | Whom a person of Ancient Warfare belongs to who stands in, such as `{"id": "ancientwarfarenpc:faction.soldier", "faction": "vampire"}`. Without it the faction of the building |
| `feature` | `waystone`, `enchanting` or `valuable`: can be switched off in the server config |

Old block state values that still exist are copied without being listed.

What uses the rules today: blocks, creatures, spawner contents, items in containers and equipment, and loot tables in buildings, and Building Markers. The other types load, validate and resolve, but nothing asks for them yet.

## Choices repeat

A random choice depends only on the world seed, the place of the entrance, the original ID and, with `"per": "block"`, the position in the building. Placing the same building at the same place always gives the same result.

A server can change how often a choice is made, or switch it off, without a datapack: `weights` in `ancientwarfare-compat-server.toml`, as `"replacement=weight"` or `"original>replacement=weight"`. Haunted Guard and Bone Knight are listed there from the start.

## `data/<namespace>/aw_encounters/<name>.json`

What an Advanced Spawner does. Give a spawner in a building the NBT `{encounter: "<namespace>:<name>"}`, or choose it in the settings of the spawner, or use `/aw encounter set`. Spawners from old templates keep their recorded settings and need no file.

```json
{
  "pools": [
    {"weight": 3, "entries": [
      {"entity": "ancientwarfarenpc:faction.soldier", "faction": "empire", "weight": 4, "cost": 1},
      {"entity": "ancientwarfarenpc:faction.leader", "faction": "empire", "cost": 5, "total": 1, "rank": "elite", "name": "Captain",
       "equipment": {"mainhand": "minecraft:diamond_sword", "head": {"item": "minecraft:golden_helmet", "drop_chance": 0.1}},
       "spells": [{"spell": "irons_spellbooks:fireball", "level": 2, "cooldown": 100}],
       "attributes": {"minecraft:generic.max_health": 60}}
    ]}
  ],
  "budget": {"points": 8, "per_player": 3, "difficulty": {"easy": 0.7, "hard": 1.5}},
  "activation": {"player_range": 16, "ignore_friends": true},
  "rearm": {"mode": "cooldown", "cooldown": 48000}
}
```

| Key | |
|---|---|
| `pools` | Each round picks one by `weight`. Limit a pool with `difficulties`, `min_players`, `max_players` |
| `entries` | Without a budget all entries of the pool come, each `count` times (a number or `[min, max]`). With one, they are bought by `weight` and `cost` until it is spent |
| `total` | How many of this entry may ever come before the spawner has to rearm |
| `rank` | `normal`, `elite` or `boss`; counts towards conquest. `boss_bar` shows a bar |
| `faction`, `name`, `nbt`, `equipment`, `spells`, `attributes` | For each creature. Spells are those of Iron's Spells 'n Spellbooks or Spell Engine (such as `wizards:fireball`) and are ignored without these mods |
| `budget` | `points`, `per_player` for each further player, and a factor by `difficulty` |
| `activation` | `player_range`, `line_of_sight`, `redstone`, `max_light`, `creative_players`, `ignore_friends` (it stays asleep for everybody the faction does not attack, neutral players included, until they strike one of its members nearby. Set it to false for guards that should be there to be seen. An encounter with a single creature ignores this) |
| `timing` | `delay` between rounds and `first_delay`, in ticks, a number or a range |
| `limits` | `alive` from this spawner; `nearby` creatures within `nearby_range` |
| `spawn` | `range`, `y_offset` |
| `scaling` | `count_per_player`, `health_per_player`, `damage_per_player` for each player after the first |
| `rearm` | `never`, or `cooldown` with ticks |
| `conquest` | `resistance` a waiting spawner adds; `ends_when_conquered` |
| `reward` | `experience` and `loot_table` when everything is beaten |

A creature whose mod is missing goes through the replacement rules. If nothing stands in for it, it stays away and is not used up.

## `data/<namespace>/aw_loot/<name>.json`

What a loot chest, basket, urn, gravestone or coffin gives. In a building: `{lootSettings: {plan: "<namespace>:<name>"}}`, or its settings screen, or `/aw loot set`.

```json
{
  "pools": [
    [{"table": "minecraft:chests/simple_dungeon", "weight": 3, "rolls": 2}, {"weight": 1}],
    [{"table": "ancientwarfare:chests/castle_treasury_high_value", "difficulties": ["hard"], "min_distance_from_spawn": 2000}]
  ],
  "per_player": true,
  "refill": 168000
}
```

One choice from every pool is rolled. A choice without a `table` is nothing. Choices can also be limited by `factions`. `trap` and `message` use the 1.12.2 fields. Tables run through Minecraft's normal loot code, so global loot modifiers, LootJS and Loot Integrations apply. With Lootr installed, chests without a trap or message become vanilla chests that Lootr takes over.

In any loot table, `{"type": "ancientwarfare:item", "name": "some_mod:thing"}` is an item that may be missing: it goes through the replacement rules, and steps aside if nothing stands in. `"settings": {"Fluid.FluidName": "wine"}` says what rules with `original_properties` ask for.

## `data/<namespace>/aw_farming/<name>.json`

What the farms know beyond the ordinary. Animals need no file but tags, see [the animal farm](wiki/Animal-Farm.md#animals-of-other-mods). For the crop farm: whatever grows in stages like wheat, and pumpkins and melons beside their stems, needs no file. Fruit of other mods' stems goes into the block tag `ancientwarfareautomation:gourds`, plants without stages that may be sown into the item tag `ancientwarfareautomation:plants`.

```json
{ "kind": "keep_bottom", "block": "minecraft:sugar_cane" }
{ "kind": "ripe", "block": "minecraft:nether_wart", "ripe": { "age": "3" } }
{ "kind": "soil", "block": "minecraft:dirt", "tilled": "minecraft:farmland" }
```

| `kind` | |
|---|---|
| `keep_bottom` | Harvested above the lowest block |
| `tall` | Harvested as a whole, `height` blocks |
| `ripe` | Harvested when the block has the properties in `ripe` |
| `take` | Taken as it stands, never planted |
| `soil` | Ground to plant on. With `tilled`, it is made into that first |
| `ignore` | Left alone |

`block` is an id, a `#tag` or a list of them; ids go before tags.

**Trees and fruit.** Trees whose logs and leaves have the tags `logs` and `leaves` need no file. Saplings that are neither saplings nor mushrooms go into the item tag `ancientwarfareautomation:saplings`.

```json
{ "kind": "tree", "block": "minecraft:jungle_log", "leaves": "minecraft:jungle_leaves", "leaf_distance": 6, "search": "all_up_or_level" }
{ "kind": "tree_soil", "block": ["minecraft:dirt", "minecraft:grass_block"] }
{ "kind": "fruit", "block": "minecraft:sweet_berry_bush", "ripe": { "age": "3" }, "picked": { "age": "1" } }
{ "kind": "pick", "block": "farmersdelight:tomatoes", "height": 3, "ripe": { "age": "3" }, "picked": { "age": "0" }, "drop": "farmersdelight:tomato", "drop_most": 2 }
{ "kind": "grow", "block": "farmersdelight:rice", "in_water": true }
```

`pick` is for the crop farm what `fruit` is for the fruit farm. `grow` is for plants that are sown and fertilized but never harvested themselves, because they turn into another block or carry the harvest on top.

| | |
|---|---|
| `leaf_distance` | How far leaves may be from the trunk, 1 to 16. Default 5 |
| `search` | Where the next block of the tree may be: `connected_up_or_level` (default), `connected_down_or_level`, `connected_around`, or over corners as well with `all_up_or_level`, `all_around` |
| `ripe`, `picked` | Properties of the block when it can be picked, and what they become |
| `drop` | This item instead of what the block drops |
| `drop_most` | Between one and so many of `drop` |
| `in_water` | Sown into a water source with air above |
| `height` | For `pick`: how many blocks above each other are looked at |
| `keeps_one` | One item of the harvest goes back into the plant |

**To switch one off,** put a file with the same name into your datapack that holds only `{"neoforge:conditions": [{"type": "neoforge:false"}]}`; to change one, write it anew under the same name. `/reload` is enough.

## `data/<namespace>/aw_factions/<name>.json`

The 44 factions, and any you add. `_defaults.json` holds what all share. The built-in files in `data/ancientwarfarenpc/aw_factions` are the best reference; they carry standings, equipment and traits for each of the 15 roles, voices and looks. What a faction hunts or spares outside its own kind is in the entity tags `ancientwarfarenpc:targets/hostile` and `targets/friendly`.

`rivals` in such a file lists factions that are pleased when one of its people dies by a player's hand.

## `data/<namespace>/aw_dialogue/<name>.json`

What people of a faction say when they are clicked.

```json
{
  "faction": "empire",
  "friendly": ["Hail!", {"translate": "dialogue.mypack.hail"}],
  "hostile": ["Halt, trespasser!"]
}
```

Sentences are text or text components. **To add some,** write a file of your own; all files about one faction count together. **To change or remove the built-in ones,** put a file at `data/ancientwarfarenpc/aw_dialogue/empire.json`, with other content or with only `{"neoforge:conditions": [{"type": "neoforge:false"}]}`. That file holds the sentences of 1.12.2; those written for this port are in `aw_dialogue/more/empire.json` and are changed or removed the same way.

## `data/<namespace>/aw_research/<name>.json`

A goal that can be researched. The 30 of 1.12.2 are in the namespace `ancientwarfare`.

```json
{
  "time": 200,
  "dependencies": ["ancientwarfare:engineering"],
  "resources": [
    {"ingredient": {"tag": "minecraft:planks"}, "count": 4},
    {"ingredient": {"item": "minecraft:hopper"}, "count": 1}
  ]
}
```

| Key | Meaning |
|---|---|
| `time` | Steps of work; each costs `energy_per_research_unit` |
| `dependencies` | Goals that must be known first |
| `resources` | What is used up when it begins |

Its name is the translation `research.<namespace>.<name>`, from a resource pack.

**To add one,** write such a file. **To change one,** put a whole file with the same namespace and name into your datapack. **To switch one off,** put one there that holds only `{"neoforge:conditions": [{"type": "neoforge:false"}]}`. If other goals depend on it, change their `dependencies` too: a goal whose dependency is missing is an error, and after `/reload` the previous set stays in use.

**What a goal unlocks** is said by the recipes, not by the goal. A recipe of the type `ancientwarfare:research_shaped` or `ancientwarfare:research_shapeless` names it in `research`, and so does `ancientwarfare:research_counted`, where `ingredients` may have a `count`: `{"tag": "c:strings", "count": 4}` is four strings in one place of the grid:

```json
{
  "type": "ancientwarfare:research_shaped",
  "research": "ancientwarfare:the_wheel",
  "pattern": ["S", "S", "G"],
  "key": {"S": {"tag": "c:shafts/wood"}, "G": {"tag": "c:gears/wood"}},
  "result": {"id": "ancientwarfareautomation:torque_shaft_light"}
}
```

Recipes that need a goal you switched off can no longer be made; change them as well. `use_research_system = false` in `ancientwarfare-core-server.toml` switches all research off.

## `data/<namespace>/aw_trades/<name>.json`

What a trader sells. The 132 lists of 1.12.2 are in the namespace `ancientwarfarenpc`.

```json
{
  "title": "Baker",
  "faction": "empire",
  "offers": [
    {
      "price": [{"item": "ancientwarfarenpc:coin", "count": 3, "components": {"ancientwarfarenpc:metal": "copper"}}],
      "goods": ["minecraft:bread"],
      "stock": 12,
      "restock_ticks": 6000
    }
  ]
}
```

| Key | Default | Meaning |
|---|---|---|
| `title` | file name | For people who read the file |
| `faction` | all | Only traders of this faction are offered the list in the editor |
| `price`, `goods` | required | Up to 9 items each, up to 64 of one. `components` must match exactly in a price; wear on a tool does not matter. An empty price is a gift |
| `stock` | 1 | How often until it is sold out |
| `restock_ticks` | 6000 | Until one more is there. 0: never runs out, -1: never comes back |

**To switch a list off or change it,** put a file with the same namespace and name into your datapack: only `{"neoforge:conditions": [{"type": "neoforge:false"}]}`, or the whole list anew. `/reload` is enough. Traders copy their list when they first appear, so a change reaches new traders, not those already in the world. A new trader whose list is switched off has nothing to sell, and the log says which list he waits for.

Items go through the replacement rules. An offer with an item nothing stands in for is closed until the item exists.

A trader gets a list with `trades`: `/summon ancientwarfarenpc:faction.trader ~ ~ ~ {factionName:"empire",trades:"ancientwarfarenpc:simple_grocer"}`. The same key works in the `nbt` of an encounter. In creative mode the window of a trader has an Edit button to change offers, load lists and save them to `aw_exports/trade_lists`.

## Siege engines

Four kinds of files. Each is read on the server and sent to the clients. **To change one,** put a whole file of the same namespace and name into your datapack; **to switch one off,** one that holds only `{"neoforge:conditions": [{"type": "neoforge:false"}]}`. A vehicle whose file is gone keeps what it holds, but does nothing. The [example datapack](../examples/aw_changes) has one of each.

### `data/<namespace>/aw_vehicles/<name>.json`

```json
{
  "looks_like": "ancientwarfarevehicle:chest_cart", "material": "ancientwarfarevehicle:wood", "moves_on": "land",
  "width": 2, "height": 2, "health": 40, "weight": 400, "speed": 9, "turning": 60,
  "rider": {"forward": 0.8, "up": 0.65},
  "bays": {"storage": 9, "upgrade": 1}, "upgrades": ["ancientwarfarevehicle:vehicle_upgrade_speed"]
}
```

| Key | |
|---|---|
| `looks_like` | Whose model, pictures and icon it has. Without it, those of its own name from a resource pack |
| `material` | A file of `aw_vehicle_materials`, which says in how many qualities it exists and what they change |
| `speed`, `turning` | Blocks and degrees a second. 0 for a stand |
| `weight` | Armor makes it heavier than that, and then slower |
| `rider` | Where the driver sits, seen from the middle of the ground; `stands`, `turns_with_turret` |
| `bays` | How many places for `ammunition`, `upgrade` and `armor` (6 at most) and `storage` (540 at most) |
| `weapon` | See below. Without it, a cart or a boat |
| `ammunition`, `oversized_ammunition`, `upgrades` | Items it takes. Files of ammunition and upgrades can name vehicles too |
| `engineers` | `may_use`, and the `ammunition` of those of the factions, by rank |
| `traits` | Lines in its description: `torsion`, `gunpowder`, `weight`, `mobile`, `fixed`, `fullturret`, `midturret`, `noturret`, `storage`, `ram`, `barrage`, `large`, `noweapon`, `boat` |

`weapon` has a `mechanism` (`ballista`, `catapult`, `trebuchet`, `cannon`, `rockets`, `ram`), which decides how its parts move and how many shots leave it; `pitch` [lowest, highest]; `aims`: `pitch`, or `power` if it always throws at the same angle; `turret`, degrees to each side; `launch_speed`; `accuracy` from 0 to 1; `most_weight` of a shot in kg, above which it flies slower; `reload_ticks`; `pivot` and `muzzle`, where the shot leaves it; `fire` and `reload`, a `sound` and its `volume`; `damage`, for a ram.

An item of it: `/give @s ancientwarfarevehicle:spawner[ancientwarfarevehicle:vehicle={kind:"mypack:race_cart",level:0}]`.

### `data/<namespace>/aw_vehicle_materials/<name>.json`

`{"levels": [{"health": 0.75, "speed": 0.85, "turning": 0.85, "weight": 1.25, "accuracy": 0.85}, ...]}`, factors from the worst to the best quality. The pictures and icons of ours are for five.

### `data/<item's namespace>/aw_ammunition/<item>.json`

Called like the item. So any item can be thrown:

```json
{ "weight": 5, "damage": 4, "size": 0.25, "burning": true, "ignites": 5, "fires": 5, "vehicles": ["ancientwarfarevehicle:catapult_stand"] }
```

| Key | |
|---|---|
| `weight` | In kg |
| `damage` | To what it hits. `burning` makes it damage by fire |
| `shape`, `texture`, `size` | `ball`, `bolt`, or `rocket`, which drives itself |
| `stays` | Sticks in the ground |
| `ignites`, `fires`, `lava` | Seconds a creature burns; blocks that burn (21 at most) or become lava (5 at most). `also_under_creatures`: these also where it hits a creature |
| `explosion` | `ground` and `creature`: power. TNT has 4 |
| `breaks` | [least, most] hardness of the blocks it breaks; 15 less for each block from the middle |
| `scatters` | `into`, `count`: so many of another kind fly instead of it |
| `burst` | The same where it hits, with `speed` and `steepness` |
| `goes_off_near` | `ground`, `creature`: bursts so many blocks before, on its way down |
| `sounds` | `ground`, `creature` |
| `vehicles` | Which take it, beside those whose own file names it |

### `data/<item's namespace>/aw_vehicle_upgrades/<item>.json`

`{"bay": "armor", "protection": {"general": 4, "fire": 0, "explosion": 0}, "weight": 20, "vehicles": [...]}`. `bay` is `upgrade` or `armor`. Besides `protection` in percent there are `speed` and `turning` (more a second), `accuracy` and `reload` (percent), `launch_speed`, `pitch`, `pitch_range` and `weight`.

### Resource packs

`assets/<namespace>/vehicle_looks.json` names for each vehicle a `model`, one picture for each quality in `textures`, and a `scale`. `assets/<namespace>/vehicle_models/<name>.json` has the boxes: `texture` [width, height] and `parts`, each with `uv`, `pivot`, `turned` in degrees, `box` [x, y, z, width, height, depth] and `children`. Parts with the names that ours have move like ours. Names: `vehicle.<namespace>.<name>` in a language file, or what the file is called.

## KubeJS

Scripts can use the three gated recipe types, with the research as the last value:

```js
ServerEvents.recipes(event => {
  event.recipes.ancientwarfare.research_shaped('4x minecraft:torch', ['C', 'S'], { C: '#minecraft:coals', S: 'minecraft:stick' }, 'ancientwarfare:engineering')
  event.recipes.ancientwarfare.research_shapeless('minecraft:emerald', ['minecraft:dirt', 'minecraft:gravel'], 'ancientwarfare:invention')
  event.recipes.ancientwarfare.research_counted('ancientwarfarevehicle:torsion_unit', ['2x minecraft:iron_ingot', '4x minecraft:string'], 'ancientwarfare:the_wheel') // several from one place
  event.remove({ id: 'ancientwarfare:core/iron_hammer' })
})
```

Every file described here can be written by a script or put into `kubejs/data`:

```js
ServerEvents.generateData('after_mods', event => {
  event.json('mypack:aw_research/beekeeping', { time: 1200, dependencies: ['ancientwarfare:farming'], resources: [{ ingredient: { item: 'minecraft:honeycomb' }, count: 3 }] })
})
```

## Resource packs: `assets/<namespace>/aw_manual/<language>/<chapter>.json`

Chapters of the manual. A file at the same place replaces one; what another namespace has under the same name of language and chapter is added at the end, so `assets/mypack/aw_manual/en_us/table_of_contents.json` adds to the contents. What a language does not have is shown in English.

```json
{"content": [
  {"type": "heading", "level": 1, "text": "My chapter"},
  {"type": "text", "text": "One line.\nAnother."},
  {"type": "image", "texture": "mypack:textures/gui/picture.png", "width": 756, "height": 413},
  {"type": "items", "items": [{"id": "minecraft:stick"}, {"id": "ancientwarfarenpc:npc_spawner", "components": {"ancientwarfarenpc:npc_kind": "worker"}}]},
  {"type": "chapters", "chapters": [{"text": "My chapter", "chapter": "my_chapter"}]}
]}
```

`width` and `height` only say what shape the picture has. Items that do not exist are left out.
