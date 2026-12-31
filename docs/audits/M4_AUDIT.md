# M4: store, craft and drive machines

Checked against [the plan](../plans/M4.md) on 2026-12-30. Build 3.0.0-alpha.11.

**Result: verified by automated tests on Linux (T-53). Not yet run on Windows, not yet played by a person.** Torque, warehouses, automatic crafting, mail, couriers and traders of 1.12.2 are there.

## What a player can do now

| | |
|---|---|
| Drive machines | Wind, water, steam and hand cranks; shafts, junctions, distributors, flywheels in three qualities; Forge Energy both ways; rotation of Create |
| Store | A warehouse with one list for all its blocks, doors for pipes, boards that show and signal what is there |
| Craft | From the warehouse, and automatically |
| Carry | Backpacks; couriers with twelve ways to load and unload; mail to any distance and dimension |
| Sell | A trader with a backpack, his route, his stores and his offers |

How it works is in the [wiki](../wiki/Home.md).

## Cases of the plan

| # | Case | Evidence |
|---|---|---|
| T1, T2 | Nothing from nothing in a line; sharing, gathering, flywheels, redstone | `torqueGoesDownTheLine`, `flywheelsKeepWhatTheyHold` and others in `TorqueGameTests` |
| T3, T7 | Generators; a site and a bench driven by a machine alone | `TorqueGameTests` |
| T4 | Forge Energy in tiny amounts | `forgeEnergyIsNeverFree`, `forgeEnergyCanBeSwitchedOff` |
| T5 | Flywheel and sails taken apart | `flywheelsKeepWhatTheyHold`, `TorqueGameTests` |
| T6 | Server stopped and started | V3-restart, with a flywheel |
| S1, S5 | Full, filtered, several at once, the last stack | `warehousesCountEverythingOnce` and others in `WarehouseGameTests` |
| S2, S3 | Interfaces; broken blocks; a stranger's warehouse | `WarehouseGameTests`; V3-restart, with a full storage block |
| S4 | Crafting with buckets and research | `WarehouseGameTests` |
| S6 | Viewer and linker | `WarehouseGameTests` |
| L1 | Mail in time, also from another dimension, once, full box, box gone, private | `mailArrivesOnceAndInTime`, `privateMailStaysPrivate`; V3-restart, with mail under way. |
| L2 | All ways of a routing order; a stranger's mailbox; packed up | `allWaysOfARoute`, `couriersCarryAndLoseNothing` |
| L3 | A round of a trader; a stranger buys; two at once; other orders | `tradersFetchTheirGoods`, `playersTradersSellFromTheirBackpack` |

Accepted when: sided storage (yes); Forge Energy and Create (yes); transfers at the same time (yes); unload and restart (yes); nothing doubled, no energy from nothing (yes, counted each tick).

## Changed against 1.12.2

In [CHANGES.md](../../CHANGES.md), with the reasons in decisions 112 to 135. What a player notices first: only the owner and his team open a warehouse or a mailbox; mail goes only to a name that exists; a trader sells the very things in his backpack. The backpack was planned for M6b and came forward, because couriers and traders need it. The shaft coupling for Create is new.

## Findings, all corrected

| | |
|---|---|
| A window opened before the client had heard of its block threw the player off the server | Found by the client script; decision 135 |
| An offer for more than 99 of a thing could not be sent | Prices that large are saved in another way now |
| The finished jar was never tested with the tests of torque and warehouses: the list in the test mod had been forgotten | It finds them by itself now |
| One test that failed left triple costs behind, and nine others failed after it | It tidies up in any case |

BUG-M3B-02, an NPC who hesitates once between his first blows, is still open and low.

## Left open

- Windows, and a look in game.
- Rotation from our machines to Create: left out on purpose, decision 133.
- Backpacks of other mods in the hands of couriers: they should work, and were not tried.
- Dynamic Trees for Pam's trees was not in the test with other mods, because Pam's trees were not at hand. Salt cannot run on a server.
