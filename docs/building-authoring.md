# Making and sharing buildings

Needs creative mode and operator level 2 (`authoring.permission_level` in `ancientwarfare-structure-server.toml`).

1. Build it in the world.
2. Take the **Structure Scanner**. Click one corner block, then the opposite corner. A white outline shows the selection.
3. Stand in front of the entrance, face the building and click the ground in the doorway. The green box is where a visitor stands. The small box shows which way is out. The height of the green box is the building's ground level.
4. Optional: put **Building Markers** inside. Click one to choose what it does; click the top button for the next kind:
   - **Loot** gives the chest or barrel below it a loot table.
   - **Creature or NPC** spawns it as soon as the building stands.
   - **Guards** come when the first player is within 48 blocks, friend or not, and count as defenders.
   - **Trader** is a faction trader with a trade list, for example `ancientwarfarenpc:simple_grocer`.
   - **Spawner** runs an encounter file.

   A marker without a faction takes the building's, so one building can serve several. Gates need no marker: they are recorded as they stand. Markers become the real thing once, when an exported building is placed, and then remove themselves.
5. Right-click with the scanner. Give it a name such as `mytown:watchtower`, tick what you want, press **Check**, then **Export**.
6. Copy the folder `aw_exports/mytown` from the game folder into a world's `datapacks` folder and run `/reload`. That folder is the whole pack and can be shared as it is.

To start over, sneak and right-click with the scanner.

## Previewing, placing, undoing

The **Structure Builder** lists every building and every vanilla, modded or datapack structure. Pick one, click a block to see it there, turn, mirror or move it in the screen, then press **Place** (or sneak and right-click). **Undo** takes back up to five placements. It leaves alone every place where something was built or stored since. Undo history ends when the server stops.

Everything that will be missing or replaced is listed as soon as the preview appears, with the missing things first. If anything would be missing, **Place** asks once more before it builds.

The preview does not draw chests, banners, signs or fluids. They are still placed. Of a building that is too large to be placed at once it shows only the outline.

## Large buildings

Up to `authoring.instant_volume` (250,000 blocks, counting air) a building appears at once. Anything larger goes up piece by piece, `authoring.blocks_per_tick` blocks at a time, in a queue for each dimension. The queue is saved with the world and carries on after a restart. `/aw structure jobs` shows it, `/aw structure jobs cancel` stops the first one and leaves what stands. Undo takes back the newest building, large or small, also while it is still going up and after a restart; for the last ten large ones per dimension (`authoring.remember_large_buildings`). If something newer stands on the same ground, that has to go first.

## Building in survival

1. Tick **Allow survival construction** when exporting, or set `"construction": {"enabled": true}`. Old templates marked for survival have it already.
2. Make a **Drafting Station** (needs the Construction research). It lists those buildings, their cost, and what will be left out. **Draw plan** takes one sheet of paper (`ancientwarfarestructure:plan_paper` tag).
3. Use the plan on the ground. The first click shows the building, the second one on the same spot starts it. The building stands a few blocks behind the site, its entrance towards you.
4. Put containers against the **Construction Site**. It takes one block's cost at a time from them, and puts what it digs up into them. Any mod's container with an item handler works, so hoppers and pipes can feed it.
5. Use the site to see its progress, what it waits for and the materials still needed, or to pause it. Break it to stop: the plan drops, what stands stays, and a new site in the same place goes on without charging for blocks that are there.

What it never does:

- It works in the name of the player who placed it and asks other mods for every block, so claims hold. If it is refused, it waits and takes nothing.
- It does not dig away containers or unbreakable blocks. It waits until somebody has.
- It leaves out loot chests, spawners, operator blocks (`ancientwarfarestructure:not_constructible` tag), blocks without an item, creatures and gates, and it builds chests empty. Materials cannot become treasure.

Water, fire and the second half of doors, beds and large furniture are free. Grass, paths and farmland cost dirt. Settings: `[construction]` in `ancientwarfare-structure-server.toml`.

## Example datapacks

`examples/` holds six packs to copy into `datapacks`, made by `tools/make_examples.py`:

| Pack | Shows |
|---|---|
| `aw_watchtower` | One building with foundation, biome palettes, three encounters, own loot, a flag to take it over |
| `aw_faction_farm` | People and animals, night raiders, a crop from an optional mod with a replacement, loot for each player |
| `aw_settlement` | Modules on a 12-block grid (wall, gate, corner tower, house, great hall) and two functions that put them together: `/function aw_settlement:small` and `large`. A module's entrance is its anchor, so turned pieces line up |
| `aw_hamlet` | Vanilla jigsaw pieces with guards, traders and loot from Building Markers |
| `aw_towns` | A new kind of town, one changed, one taken away |
| `aw_changes` | One entry of every kind of file added, one of the mod's own changed, one switched off, and one that waits for another mod. To look things up in, not to play with |

## Settings of spawners, loot, sounds and gates

In creative mode as an operator, with anything but a scanner or builder in hand:

| Block | Open its settings |
|---|---|
| Advanced Spawner, Sound Block | Click it. A full block in hand becomes the look of a Sound Block instead |
| Loot chest, basket, urn, coffin, gravestone | Sneak and click with an empty hand. A plain click opens it as a player would |
| Gate | Sneak and click with an empty hand |
| Statue, Stake | Click it with an empty hand |

**Done** sends what was changed and starts the block afresh: a spawner has its full number of creatures again, a chest can be looted again. Without a change nothing is sent. A name that is not in a list, for example of a mod that is not installed, can be typed. Anything too large for a screen belongs in a file, see the [datapack reference](datapack-reference.md).

A **Statue** shows any creature. Of everything shaped like a person, of vexes and guardians each part can be moved and turned. The statue follows every change at once; **Done** keeps it, **Cancel** does not. The mouse wheel over a number changes it. Broken or picked with the middle button, the statue keeps its pose.

## Jigsaw pieces

Vanilla jigsaw blocks are exported as they are, so exported buildings can be pieces of a `template_pool`. Building Markers in them go off when the piece is placed, also by `/place jigsaw` and world generation. `examples/aw_hamlet` is a small one: `/place jigsaw aw_hamlet:square aw_hamlet:road 3`.

What vanilla places itself does not go through Ancient Warfare: no replacement rules, no biome palettes, and it is not a building that can be taken over or undone. Give markers in such pieces a faction. Pieces are at most 48 blocks long, so tiled exports cannot be used.

## What an export leaves out

Always: players, dropped items, projectiles, commands in command blocks, owners, UUIDs and locks. Items in containers are left out unless **Container contents** is ticked, and always if the container has an owner or lock. Everything left out is listed on the screen.

Blocks listed in `authoring.scanner_skipped_blocks` (server settings) are recorded as air.

**Vanilla only** refuses anything from a mod and writes one plain structure file without an Ancient Warfare definition. Markers become vanilla data structure blocks.

Anything longer than 48 blocks in any direction is cut into 48-block pieces automatically, up to `authoring.max_volume` (4 million blocks).

## Commands

| Command | |
|---|---|
| `/aw structure list` | Counts, and the first 20 buildings |
| `/aw structure validate <id>` | What would be replaced, left out or missing with the current mods |
| `/aw structure materials <id>` | Item cost, and blocks that have none |
| `/aw structure preview <id> <pos>` | Show it to yourself |
| `/aw structure place <id> <pos> [rotation] [mirror]` | The entrance lands on `pos` |
| `/aw structure undo` | |
| `/aw structure jobs [cancel]` | Large buildings going up in this dimension |
| `/aw structure export` | Export the held scanner's selection |
| `/aw structure packs` | Packs of buildings by category, and which are switched off |
| `/aw structure convert <namespace> library` | The same as the next, but as a [library](datapack-reference.md#datanamespaceaw_librarycategorypackjson): one description for each folder and compact files, about a twentieth of the size |
| `/aw structure convert <namespace> [overwrite]` | Convert 1.12.2 `.aws` files from `aw_exports/legacy_input` (operator level 4). Town files (`.awt`) beside them become [`aw_towns`](datapack-reference.md#datanamespaceaw_townsnamejson); they find their buildings by name among those converted now and those already there. If `faction_trade_lists.json` of a 1.12.2 instance (`config/ancientwarfare/registry/npc`) lies there too, its trade lists are converted as well. Do it in an instance with only Ancient Warfare: some mods keep Minecraft from upgrading old creatures, and the command then refuses |

## A pack of your own

For a modpack: a datapack in `config/ancientwarfare/structure_packs/`, as folder or zip. It is there in every world.

```
config/ancientwarfare/structure_packs/my_castles/
  pack.mcmeta                                        {"pack": {"pack_format": 48, "description": "My castles"}}
  data/mypack/structure/castles/keep.nbt             the blocks, from the exporter, a structure block or another mod
  data/mypack/aw_buildings/castles/keep.json         what it is, and under "worldgen" where it comes by itself
```

1. Build, and [export](#commands) it. `/aw structure export` writes such a datapack to `aw_exports/`.
2. Give it a [`worldgen`](datapack-reference.md#worldgen-in-a-building) part: at least `enabled`, `weight` and `biomes`. The button **In the world...** of the scanner does it before the export.
3. Copy the datapack to the folder, `/reload`, and look with `/aw structure validate mypack:castles/keep` and `/aw worldgen build mypack:castles/keep <pos>`.

Its pack is the first part of the id, here `mypack:castles`. Server owners switch it off with `disabled_other_packs` or `excluded_structures` and set its frequency under `frequency.others`, see [Building packs](wiki/Building-Packs.md). Hundreds of buildings are better a [library](datapack-reference.md#datanamespaceaw_librarycategorypackjson).

**Only yours:** set `library.use_built_in_packs = false`. **Instead of one of ours:** a file `data/ancientwarfare/aw_buildings/<pack>/<name>.json` with your own `template`.

## Not in this version

- Builders. A construction site builds by itself; NPCs cannot carry materials or build.
- Towns. Their houses and walls are there, but nothing puts them together yet.
- Marker kinds for beds, workstations and patrols. They come with the workers.
- Moving the corners from the screen. Select again instead.
