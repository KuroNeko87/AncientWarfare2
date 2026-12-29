# Datapack reference

Files with an unknown or misspelt key are rejected with a message in the log. After `/reload`, a set with any error is not used and the previous one stays.
Both file types accept Forge `conditions`.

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
| `template` | the file's own ID | `data/<ns>/structures/<path>.nbt` |
| `tiles` | none | `{"size": [x,y,z], "tile": 48}`: pieces are `<template>/x_y_z.nbt` |
| `entrance.pos` | front middle, bottom layer | Position inside the building. Its height is ground level |
| `entrance.facing` | `south` | Points out of the building |
| `foundation` | none | Fills down to solid ground, at most 64 blocks. Without `block`, the building's lowest layer continues |
| `biome_palettes` | none | Swaps block IDs by biome at the entrance. States that still exist carry over |
| `loot_table` | none | Used when a container's own loot table is missing and no rule covers it |
| `construction.enabled` | `false` | Saved, not used yet |
| `required_mods` | `[]` | Written by the exporter for information. A missing mod does not block the building; replacement rules decide |
| `worldgen` | none | Written by the converter, not used yet |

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
| `original_properties` | any | Only match these block state values |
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
| `feature` | `waystone`, `enchanting` or `valuable`: can be switched off in the server config |

Old block state values that still exist are copied without being listed.

What uses the rules today: blocks, creatures, spawner contents, items in containers and equipment, and loot tables in buildings, and Building Markers. The other types load, validate and resolve, but nothing asks for them yet.

## Choices repeat

A random choice depends only on the world seed, the place of the entrance, the original ID and, with `"per": "block"`, the position in the building. Placing the same building at the same place always gives the same result.
