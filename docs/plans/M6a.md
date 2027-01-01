# M6a: the living world

Written 2026-12-31 from the source of 1.12.2 (`structure/worldgen`, `structure/town`, `structure/template/WorldGenStructureManager`, `structure/template/build/validation`, `structure/registry/TerritorySettingRegistry`). **A player can** walk through land that belongs to somebody: farms, castles, ruins, islands and towns that nobody has placed.

## How it works in 1.12.2, and will here

| | |
|---|---|
| Territories | The first chunk of nobody becomes a territory of somebody who has buildings for its biome, and it grows over neighbouring chunks with such biomes, up to a radius. Each chunk gives it a budget |
| A chunk | Throws dice once, 7.5 %. Not near the beginning of the world |
| Choice | Among the buildings of the territory and those for any territory: biome, dimension, only one of its kind, price within the budget, distance to the next of the same kind, right ground. By weight; what costs much rather in the middle |
| Place | A random spot and direction. All around, at the end of the border, the ground may only be so much higher or lower, and no river |
| Land | A slope from the walls to the land, trees taken away as a whole, holes under the building filled. Islands get a foundation, what lies below the water line is under water |
| Time | After the land was made, some thousand blocks per tick |
| Towns | A place of 6 to 21 chunks each way with walls, streets, blocks and plots |

## Steps

| Step | Contents |
|---|---|
| M6a-1 (built 2026-12-31) | Territories, biomes of 1.12.2 and today, choice, `/aw worldgen` (W-060, W-061 in part) |
| M6a-2 (built 2026-12-31) | Placing on all eight kinds of terrain, slopes, water, the queue and its restart (W-060, W-062 in part, W-063) |
| M6a-3 (built 2026-12-31) | What belongs to a building that came by itself: no monsters, blocks and biome of the place, the windows for all this in the exporter (W-062); looking up buildings by chunk instead of one after the other |
| M6a-4 (built 2026-12-31) | Towns (W-061), with a converter for the ten town files |
| M6a-5 (built 2026-12-31, before M6a-3) | All 1,471 buildings in the mod and on, as in 1.12.2: decided by the owner. Packs, categories and buildings can be switched off and made rarer, packs added (W-118) |
| M6a-6 (done 2026-12-31) | A long walk through a new world, counted: [audit](../audits/M6a_AUDIT.md) |

## Corrections

| In 1.12.2 | Here |
|---|---|
| The dice and the territories hung on when a chunk was made, so the same seed gave another world each time | The same seed and the same way of walking give the same |
| Looking at the surroundings made new chunks, which threw dice themselves, which made new chunks | Chunks made for a building wait until somebody comes |
| The game stood still until all chunks were there | They are asked for, and the game goes on |
| Buildings were put into villages of the game | They keep clear of what the game and other mods have built |
| The settings of `nog`, `nogcoastal` and `lizardmentribal` never applied, because the buildings spell these names differently; four more names of territories were misspelt in buildings | Corrected in the data |
| Seven buildings say "no higher than 0" and could never come | They can |

## Cases

| # | Case |
|---|---|
| G1 | Territories stay in their biomes and radius; same seed, same land; budget; saved; old biomes |
| G2 | Hillside: refused if too steep, gentle otherwise; whole trees; no holes; not into another building. Island, depth of water, water line |
| G3 | A new world with all buildings: territories hold together, no errors, the server keeps running, stopped in the middle |
| G4 | Towns: each kind in every size without a gap in its walls and nothing in anything else; the same land gives the same town; broken files keep nobody else away; one is really built, with a restart at every step; new land gets some by itself |
| G6 | The library: all there; what is off is not opened; exclusions, frequencies; unfinished buildings survive switching off; packs of others from the config folder |
| G5 | No monsters where a building says so; biome and blocks |
