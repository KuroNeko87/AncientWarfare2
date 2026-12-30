# M3b: work

**Done on 2026-12-30.** [Review](../audits/M3b_AUDIT.md).

Written before the work, 2026-12-30, from the source of 1.12.2 (`automation/tile/worksite`, `npc/ai/owned`). **A player can** set up a farm, a tree farm, a pasture, a fishing ground and a quarry, send workers there and live from what they bring in.

## How it works in 1.12.2, and will here

**Energy is what work costs.** A worker at a site hands over 50 units (`energy_per_work_unit`) times his effectiveness every 50 ticks (`npc_work_ticks`) and gains 1 experience. A site stores up to 150. A player who works himself hands over 50.

| | |
|---|---|
| Effectiveness | 1 + 0.05 for each level + 0.05 times the speed of the tool |
| Kind of work follows from the tool in the hand | hoe: farming; axe: forestry; pickaxe: mining; hammer: crafting; quill: research |
| Costs 10 | tilling, planting, fertilizing, harvesting a crop |
| Costs 50 | digging a block, a try at fishing, shearing, milking, breeding, culling; shearing leaves, planting and fertilizing trees; everything at the fruit farm |
| Costs 25, 5 | felling a log; a leaf |
| Stops | with a strong redstone signal, without room for the harvest, when there is nothing to do |

**Who works where** is remembered by the person, not the entity ([hired-people.md](../hired-people.md)), so a worker who was packed up or revived comes back to his place if his present owner may use the site. This is asked again each time work is handed over.

**Finding work.** With a work order: up to 8 places in turn, by need, or for a set time each; day or night shift. Without one: the nearest site within 40 blocks (20 up and down) that has work for his tool and belongs to his owner's people, looked for every 200 ticks. Hungry workers and those who should be at home do not work.

**Area.** 5 blocks wide, 9 and 16 with upgrades; the quarry 16, 32 and 64. In a farm each field of the area can be switched off.

**Storage.** 27 places for the harvest, 3 for seeds and 3 for tools and bone meal. Each side of the block can be given one of them, for hoppers and pipes.

| Site | Does |
|---|---|
| Crop farm | Harvest, then fertilize, then plant, then till. Replants from the harvest. Knows ordinary crops, stems with pumpkins and melons, cane and cactus (leaves the lowest block), nether wart, mushrooms |
| Tree farm | Fells whole trees, up to 15 blocks away from the trunk; leaves with shears or without; plants again; fertilizes |
| Fruit farm | Picks cocoa and what is registered, up to 7 blocks high |
| Animal farm | Shears, milks, breeds pairs, culls above a number set for each kind (6). Cows, sheep, chickens, pigs |
| Fish farm | Success depends on water in the area and up to 4 below, 1,280 blocks for certain success. Fish by the game's fishing table, or ink |
| Quarry | Digs layer by layer, chunk after chunk, down to 1 above the bottom. Hard blocks need tool upgrades. Asks other mods about the drops (Tweaked) |

## Steps

Each is finished and tested before the next.

| Step | Contents |
|---|---|
| M3b-1 (built 2026-12-30) | What all sites share: energy, owner, area, storage and sides, upgrades, windows, drawn borders. Crop farm. Workers at work, work order, night shift |
| M3b-2 (built 2026-12-30) | Tree farm and fruit farm |
| M3b-3 (built 2026-12-30) | Animal farm and fish farm |
| M3b-4 (built 2026-12-30) | Quarry, its events, upgrades that keep chunks loaded; the two chunk loader blocks, which those upgrades are made from (planned for M4) |
| M3b-5 (built 2026-12-30) | Dynamic Trees through its own interface: fell a tree as a whole, plant its seeds, pick its fruit. Decided by the owner on 2026-12-30: felling costs energy by the amount of wood, not by the cut. A tree that costs more than a site stores (150) is paid for over several deliveries and falls once it is paid in full; what is paid is saved. Seasons, freshness, crops of other mods; working hours by dimension |

**Not here:** driving a site by torque (the entrance for it is made, the machines come in M4), automatic crafting (M4), Research by workers with a quill uses the same way of handing over work and comes with M3b-1.

## What must become data

The lists of 1.12.2 for crops, soil, what can be tilled, saplings, trees and fruit are JSON files inside the jar. They become datapack files that can be added to, replaced and switched off, with schema, example and converter. Since 1.21 has no common type for "plants", ordinary crops are recognized by Minecraft's own classes and tags and anything special by these files.

## Permissions

A site acts for its owner, with the rules of M3a. New: every block a site changes is asked about, not only the site itself. The area may reach into land of somebody else, which 1.12.2 did not care about. Those blocks are left alone.

## Cases

| # | Case | Expected |
|---|---|---|
| B1 | Harvest with a full storage | Nothing is broken, nothing lost |
| B2 | Replanting takes its seed from the harvest | No seed doubled |
| B3 | Two workers at one site | Energy of both, each field worked once |
| B4 | The area crosses the border of a stranger's claim | Only the own side is worked |
| B5 | Site broken while the window is open and a worker is there | Contents and upgrades drop once |
| B6 | A better upgrade replaces a lesser one; the lesser one put on again | The replaced one drops once; the lesser one is refused and stays in the hand |
| B7 | Worker loses his tool, his food, his order while at work | Stops |
| B8 | Save and load in the middle of a tree, a quarry | Goes on there |
| B9 | Area reaches into chunks that are not loaded | Loads nothing, leaves them out |
| B10 | Datapack reloaded: a crop is switched off, then on again | Counts at once |
| B11 | Tall tree beside a house of the same wood | As far as 1.12.2 went, no further |
| B12 | Culling and shearing | Drops exist once; no drops on the ground as well |
| B13 | Assigned worker is packed up and unpacked, dies and is revived, is sold | The same place, the same place, no place |

## To be decided by the owner

**Decided on 2026-12-30 (X-04):** upgrades save what 1.12.2 meant, 5 to 35 %, and `legacy_efficiency` brings back what it did. See decision 90.