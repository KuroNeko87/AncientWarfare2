# M3b: work

Checked against [the plan](../plans/M3b.md) on 2026-12-30. Build 3.0.0-alpha.10.

**Result: verified by automated tests on Linux (T-49). Not yet run on Windows, not yet played by a person.** All six work sites of 1.12.2 are there, with the people who work at them, their orders, upgrades and chunk loaders.

## What a player can do now

| | |
|---|---|
| Send people to work | By themselves to the nearest site, or with a work order: several places in turn, by need or by time, by day or by night |
| Farm | Crops, trees, fruit, animals, fish, and a quarry down to the bottom of the world |
| Improve a site | Larger area, tools, enchanted tools, chunk loaders |
| Keep places going | Simple and deluxe chunk loader |
| Use other mods with it | Dynamic Trees, Serene Seasons, Farmer's Delight, Farm & Charm, Pam's crops, Livestock Overhaul, Aquaculture |

How it works is in the [wiki](../wiki/Home.md).

## Cases of the plan

| # | Case | Evidence |
|---|---|---|
| B1, B2 | Full storage; seed from the harvest | `nothingIsLostWithFullStores`, `halfFelledTreesGoOn`, `quarryWaitsForRoomAndGoesOn` |
| B3 | Two workers, one site | `workersFindTheirWork` |
| B4 | Border of a stranger's claim | `strangersLandIsLeftAlone`, `crownsBeyondABorderStay`, `animalsOfOthers`, `dynamicTreesOfOthers`, `quarryDigsWhatItsToolsCan` |
| B5, B6 | Broken with an open window; upgrades | `everythingComesOutOnce` |
| B7 | Tool, food or order lost at work | `workersFindTheirWork`, `workOrdersAreFollowed` |
| B8 | Saved half way | `halfFelledTreesGoOn`, `quarryWaitsForRoomAndGoesOn`, `dynamicTreesFallWhenPaid`, and a real restart of the server with a quarry |
| B9 | Area not loaded | `farPlacesAreNotLoaded` |
| B10 | Datapack switched off and on, `/reload` | `reloadedFilesCountAtOnce` |
| B11 | A house beside a tree | `treesFallAsAWhole` |
| B12 | Drops exist once | `onlyTooManyAreCulled`, `sheepAndCowsGive` |
| B13 | Packed up, revived, sold | `ordersGoWithThePerson` |

Accepted when: harvest and replant (yes); seasons respected (yes, T-47); freshness and salted items survive the way from field to storage (yes for item components in general, `whatDiffersStaysApart`; the mod Salt itself could not be tried, because it stops every dedicated server).

## Changed against 1.12.2

Listed in [CHANGES.md](../../CHANGES.md), with the reasons in decisions 82 to 111. The ones that matter most for balance: upgrades save the energy they were meant to save, with a setting for the old way; the quarry reaches the bottom of today's deeper world.

## Findings

BUG-M3B-01, a tree farm that stopped the server when it got seeds of Dynamic Trees, was found and fixed before this build. BUG-M3B-02, an NPC who hesitates once between his first blows, is open and low.

## Left open

- The script on Windows, and a look in game.
- The whole pack at once: the mods above were tried together, not all 300.
- Driving sites by torque, automatic crafting, warehouses: M4.
- Two real clients, performance with many sites (W-117).
