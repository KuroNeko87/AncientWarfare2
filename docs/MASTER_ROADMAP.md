# Master roadmap

What this port is to become, in which order, and how far it is. Work items are in [BACKLOG.md](BACKLOG.md), the current state on one screen in [PORT_STATUS.md](../PORT_STATUS.md).

States: planned, active, blocked, in review, verified, deferred. *Verified* means that every required check passed on the stated build and the documents are current. Baseline for all progress from here on: alpha 3, commit `b5218c1f5`.

## Numbers

<!-- stats:begin (python tools/roadmap_stats.py) -->

**Old templates.** Four different questions, never to be mixed up:

| Question | Templates |
|---|---|
| Converted: the file is read without an error | 1,471 of 1,471 |
| Functionally complete: everything of Ancient Warfare in it exists and works, judged by a list | 1,277 of 1,471 |
| Placed in a world and looked at or undone | about 20 of 1,471 |
| Played | 0 of 1,471 |

**Features** (rows of [parity.md](parity.md), which are of very different size):

| Module | Ported | Partly | Not started | Rows |
|---|---|---|---|---|
| Core | 5 | 4 | 2 | 11 |
| Structures | 12 | 1 | 1 | 14 |
| NPCs | 3 | 0 | 2 | 5 |
| Tweaked's own changes | 2 | 1 | 12 | 15 |
| Automation, Vehicles | 0 | 0 | all | not listed one by one yet |

**Settings of 1.12.2:** 22 of 163 settled (17 ported, 3 replaced by datapack features, 2 were already switched off in the old code), 141 open. Every open one has its milestone:

| Milestone | Open settings |
|---|---|
| M2d | 7 |
| M2e | 3 |
| M3a | 18 |
| M3b | 10 |
| M4 | 23 |
| M5 | 10 |
| M6a | 15 |
| M6b | 3 |
| M7 | 52 |

**Compatibility:** 677 jars in [compat-matrix.csv](compat-matrix.csv): 621 active in the reference pack, the rest disabled there or test tools. Many states have no test behind them yet beyond starting together.

| State | Jars |
|---|---|
| Untested | 470 |
| Loads together | 66 |
| not assessed | 54 |
| Tested coexistence | 44 |
| Datapack compatibility | 40 |
| Partially integrated | 2 |
| Known conflict | 1 |

**Work items:** 55 open. **Defects:** 9 fixed, 4 open. **Automated game tests:** 83.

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

## Active: M2d, trade and property

**A player can** trade with faction traders, and has to take a building, or steal unseen, to get at its treasure. Plan: [plans/M2d.md](plans/M2d.md).

| Part | Content | State | Acceptance |
|---|---|---|---|
| M2d-1 | Trading: W-001, W-002, W-003 | active | Valid and refused trades; both golden apples; full inventory; two buyers at once; nothing doubled; restart |
| M2d-2 | Property: W-004 to W-007 | planned | A stranger is refused, seen and unseen; after conquest everything opens; mining is slow before and normal after; restart |
| M2d-3 | Recount: W-008 | planned | The inventory is made again and the difference explained |

## Upcoming

| ID | A player can | Needs | Accepted when |
|---|---|---|---|
| M2e | finish and repair any building with the tools in game | M2b | Undo of a large building works across a restart; four settings screens; statues; marker kinds; schemas validate the examples; a jigsaw building; every template placed by script |
| M3a | hire people and decide who may do what | M2c, FTB mods for tests | FTB Teams and Chunks present and absent; owner offline; ally removed; action across a border refused; two players; providers can be switched and explain themselves |
| M3b | live from the work of others | M3a | Harvest and replant; seasons respected; freshness and salted items survive the way from field to chest |
| M4 | store, craft and drive machines | M3a | Sided storage; Forge Energy and Create; simultaneous transfers; unload and restart; nothing doubled, no energy from nothing |
| M5 | talk, sneak, make enemies of enemies | M2d, M3a | Dialogue, standing, stealth, theft with witnesses, bards, spells; friendly fire; the fork's defaults |
| M6a | discover living settlements | M2e, M5 | Fixed seeds and fresh chunks; height and spacing right; territories; town hall |
| M6b | shape economy and integrations | M4, M6a | Pack recipes and data checked; no money loops; loot, Jade, KubeJS; remaining parity and settings settled |
| M7 | drive siege engines and boats | M3a | Crew, movement, damage, protected targets, saving; a large battle measured |
| R0 | - | M2 to M7 | Parity, licenses and issues reviewed; every open point accepted or fixed |
| R1 | - | R0 | The full pack, two independent clients, long play, performance |
| R2 | - | R1 | Clean checkout builds the candidate; that exact jar is tested; documents ready. [Checklist](release/RELEASE_CHECKLIST.md) |
| R3 | - | R2, the owner's word | Published and the published file checked |
| N0 | - | R3 | Separate plan for NeoForge 1.21.1 |

## Dependencies and blockers

- No blocker today.
- The full pack and two real clients cannot run in the development environment (memory, screens). R1 needs the owner's PC for part of it.
- FTB Teams and FTB Chunks run on the test server already; Open Parties and Claims has not been tried.

## Technical debt

| Debt | Why it is there | Owner |
|---|---|---|
| `BuildPlan`, `BuildJobs` and construction sites cannot be undone once spread over time | Undo was written for buildings placed at once | M2e |
| Integrations are switched in four different ways (spells, Lootr, FTB by events, Better Combat) | Each came with its feature | M3a, W-021 |
| Encounter and loot settings only through commands | Screens were postponed | M2e, W-011 |
| Better Combat and playerAnimator are used through internal classes | No API for mobs exists; failures switch the animations off | R0 |
| Tests on the server with pack mods are started by hand | Needs the pack's jars, which are not in the repository | R1 |
| 1,471 templates convert, about 20 were placed | Placing was checked by hand | M2e, W-017 |
