# M2d: trade and property

Checked against [the plan](../plans/M2d.md) on 2026-12-29. Build 3.0.0-alpha.4, `73f980034`.

**Result: verified by automated tests; not yet played by a person.** 100 of 100 game tests alone, with Better Combat, and beside 151 jars of the reference pack; 37 client checks.

Templates with nothing of Ancient Warfare missing or idle: 1,277 before, **1,312 of 1,471** now. 47 had lacked only trade by blocks and creatures; 12 of them stay below because items that are not ported yet lie in chests or offers. In 60 templates with traders, 297 offers are closed on a server without other mods.

## Implemented

| Part | What | Where |
|---|---|---|
| Trade | Offers with stock and restocking, one customer at a time, standing, shift click, window with a countdown, editor in creative mode | `npc/trade`, `npc/client/TradeScreen`, `npc/network/AWNpcNetwork` |
| Lists | Datapack folder `aw_trades`, 132 lists of 1.12.2, export, converter for a player's own old lists | `TradeLists`, `structure/legacy/LegacyTrades` |
| Old buildings | Traders bring their recorded offers, resolved as a whole | `Offers.resolve`, `BuildingResolver` |
| Property | Watched chests, glowing witnesses, slow walls, what belongs to a building | `structure/conquest/Protection`, `StructureRecords` |
| Settings | 7 of 7 planned | [config-map.csv](../config-map.csv) |

## Failure cases of the plan

| Case | State | Evidence |
|---|---|---|
| F1, F2, F6 requests that must not count, second customer | Passed | `onlyRealRequestsCount`, client run |
| F3 other data, silver for gold, worn on the body | Passed | `thePriceMustBeExactlyThat` |
| F4 the same item twice | Passed | `tradeTakesThePriceAndGivesTheGoods` |
| F5 full inventory, also in creative mode | Passed | `whatDoesNotFitFallsToTheGround` |
| F7 endless offers | Passed, at most 64 times per click | `shiftStopsAtTheStock` |
| F8 both golden apples | Passed. The old files hold 41 of the enchanted kind (39 in blocks, 2 in offers); 41 come out of the converter | Count over all 1,471 files; `buildingsBringTheirOffers` |
| F9 items of missing mods | Passed, a defect found and fixed on the way (BUG-M2D-01) | `tradersKeepTheirStockAndLostItemsStayClosed` |
| F10 restart, long absence | Passed, also over a restart of a finished server (T-26) | `stockComesBackWithTime`, the same test |
| F11 changed offers from a survival player | Passed | `onlyCreativePlayersChangeOffers` |
| F12 trade during a feud | As in 1.12.2, not tested on its own | Decision 45 |
| F13 who sees | Passed. Invisibility only through the game's own rule, not tested | `chestsOpenOnlyUnseen` |
| F14 hopper, breaking | Breaking passed. Hopper under a vanilla chest: known limit, decision 49 | `wallsAreSlowUntilTheBuildingIsTaken` |
| F15 taken, saved, undone | Passed. The record of the building is in the world file after a restart; nobody clicked the chest again after one | `withoutStealingTheBuildingMustBeTaken`, `whatPlayersPutThereIsTheirs` |
| F16 a player's own chest | Passed | `whatPlayersPutThereIsTheirs` |

## Findings

BUG-M2D-01 to -03 and BUG-M2B-05 in [ISSUE_REGISTER.md](../ISSUE_REGISTER.md).

## Left open

- Two real clients at one trader (R1, never run).
- Prices after replacement: several old items can become the same one today, and then buying here and selling there may pay (W-095, R0).
- 1.12.2 let a player change what an NPC carries from this window (W-094, M3a).
- How far an NPC sees a sneaking or invisible player follows the game, not yet the settings of Tweaked (M3a).
