# Master roadmap

What this port is to become, in which order, and how far it is. Work items are in [BACKLOG.md](BACKLOG.md), the current state on one screen in [PORT_STATUS.md](../PORT_STATUS.md).

States: planned, active, blocked, in review, verified, deferred. *Verified* means that every required check passed on the stated build and the documents are current. Baseline for all progress from here on: alpha 3, commit `b5218c1f5`.

## Numbers

<!-- stats:begin (python tools/roadmap_stats.py) -->

**Old templates.** Four different questions, never to be mixed up:

| Question | Templates |
|---|---|
| Converted: the file is read without an error | 1,471 of 1,471 |
| Functionally complete: everything of Ancient Warfare in it exists and works, judged by a list | 1,320 of 1,471 |
| Placed by script, compared with the file and taken back. Nobody has walked through them | 1,471 of 1,471 |
| Played | 0 of 1,471 |

**Features** (rows of [parity.md](parity.md), which are of very different size):

| Module | Ported | Partly | Not started | Rows |
|---|---|---|---|---|
| Core | 6 | 4 | 2 | 12 |
| Structures | 14 | 1 | 1 | 16 |
| NPCs | 16 | 0 | 3 | 19 |
| Tweaked's own changes | 11 | 1 | 3 | 15 |
| Automation, Vehicles | 0 | 0 | all | not listed one by one yet |

**Settings of 1.12.2:** 105 of 163 settled (95 ported, 5 replaced by datapack features, 5 were already switched off in the old code), 58 open. Every open one has its milestone:

| Milestone | Open settings |
|---|---|
| M6a | 3 |
| M6b | 3 |
| M7 | 52 |

**Compatibility:** 677 jars in [compat-matrix.csv](compat-matrix.csv): 621 active in the reference pack, the rest disabled there or test tools. Many states have no test behind them yet beyond starting together.

| State | Jars |
|---|---|
| Untested | 470 |
| Loads together | 64 |
| not assessed | 54 |
| Tested coexistence | 44 |
| Datapack compatibility | 40 |
| Partially integrated | 4 |
| Known conflict | 1 |

**Work items:** 44 done, 28 open. **Defects:** 30 fixed, 6 open. **Automated game tests:** 261.

<!-- stats:end -->

## Completed

These were built before this roadmap existed. Their records were written afterwards from the code, the commits and the change record; see [audits/RETROSPECTIVE.md](audits/RETROSPECTIVE.md), which also names what each left open.

| ID | A player can | State | Last commit |
|---|---|---|---|
| M0 | nothing yet: audit of source, pack and licenses | verified, retrospective | `17331635b` |
| M1 | research and craft with it | verified, retrospective | `17331635b` |
| M2 | record, export, place and undo buildings; use old templates | verified, retrospective | `7b35915c8` |
| M2b | meet spawners, loot, gates, take buildings, build in survival | verified, retrospective | `a0636f0cc` |
| M2c | meet 44 factions that fight, also with Better Combat | verified, retrospective | `b5218c1f5` |
| M2d | trade with faction traders; take a building, or steal unseen, to get at its treasure | verified by tests, trade played by the owner in alpha 5 | `73f980034`. [Audit](audits/M2d_AUDIT.md) |
| M2e | finish and repair any building with the tools in game, and take back a mistake of any size | verified | `7d43f710e`. [Audit](audits/M2e_AUDIT.md) |
| M3a | hire people and decide who may do what | verified by tests on Linux | `cbe23c21a`. [Audit](audits/M3a_AUDIT.md) |
| N0 | do all of this on Minecraft 1.21.1 | verified by tests on Linux and Windows | [Audit](audits/N0_AUDIT.md) |
| M3b | live from the work of others: farms, animals, fish, quarry | verified by tests on Linux and Windows | [Audit](audits/M3b_AUDIT.md) |
| M4 | store, craft and drive machines, send couriers and mail, keep a trader | verified by tests on Linux and Windows | [Audit](audits/M4_AUDIT.md) |
| M5 | talk, sneak, make enemies of enemies, hire a bard, meet archers and casters | verified by tests on Linux and Windows | [Audit](audits/M5_AUDIT.md) |

## Active: M6a, the living world

**A player can** discover living settlements: buildings, territories and towns that come with the world. [Plan](plans/M6a.md). M6a-1 and M6a-2, territories and buildings in new land, are built, and so is M6a-5: all buildings of 1.12.2 come with the mod.

## Upcoming

| ID | A player can | Needs | Accepted when |
|---|---|---|---|
| M6a | discover living settlements | M2e, M5 | Fixed seeds and fresh chunks; height and spacing right; territories; town hall |
| M6b | shape economy and integrations | M4, M6a | Pack recipes and data checked; no money loops; loot, Jade, KubeJS; remaining parity and settings settled |
| M7 | drive siege engines and boats | M3a | Crew, movement, damage, protected targets, saving; a large battle measured |
| R0 | - | M2 to M7 | Parity, licenses and issues reviewed; every open point accepted or fixed; the parity gate accepted by the owner |
| R1 | - | R0 | The full pack, two independent clients, long play, performance |
| R2 | - | R1 | Clean checkout builds the candidate; that exact jar is tested; documents ready. [Checklist](release/RELEASE_CHECKLIST.md) |
| R3 | - | R2, the owner's word | Published and the published file checked |

M0 to M3a were built for 1.20.1 and Forge; that version stays at alpha 8. From N0 on everything is for 1.21.1 and NeoForge.

## The owner's phases and these milestones

His prompt for ongoing ports counts P0 to P10. They run through our milestones rather than one after the other:

| Phase | Here | State |
|---|---|---|
| P0 assessment, P1 setup | M0; for 1.21.1 [plans/N0.md](plans/N0.md) and [pack-1.21.md](pack-1.21.md) | done |
| P2 code, P3 data, P4 tests | N0 for what exists; then within M3b to M7 | done for N0. Of P3 an example that overrides and disables is missing (W-112) |
| P5 integrations | Teams, claims, Better Combat, Iron's Spells, JEI done; the rest M6b (W-110) | partly |
| P6 audit, parity gate | R0 (W-115) | open |
| P7 documentation, wiki | From M3b on; complete in R2 (W-113, W-114) | open |
| P8 candidate | R1, R2 | open |
| P9 publication, P10 afterwards | R3, on the owner's word | open |

## Dependencies and blockers

- No blocker today.
- The full pack and two real clients cannot run in the development environment (memory, screens). R1 needs the owner's PC for part of it.

## Technical debt

| Debt | Why it is there | Owner |
|---|---|---|
| Construction sites in survival cannot be undone | Their materials come from the player; taking down by hand gives them back | R0 |
| Better Combat and playerAnimator are used through internal classes | No API for mobs exists; failures switch the animations off | R0 |
| FTB Teams and FTB Chunks are called by name | Their Maven is not used for the build. A new version could rename something; the test says so, and until then nothing is touched | R1 |
| Tests on the server with pack mods are started by hand | Needs the pack's jars, which are not in the repository | R1 |
| All templates were placed by script in a flat world without other mods | Real terrain and stand-ins from the pack are not covered | M6a, R1 |
