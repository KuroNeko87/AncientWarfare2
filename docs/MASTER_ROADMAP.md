# Master roadmap

What this port is to become, in which order, and how far it is. Work items are in [BACKLOG.md](BACKLOG.md), the current state on one screen in [PORT_STATUS.md](../PORT_STATUS.md).

States: planned, active, blocked, in review, verified, deferred. *Verified* means that every required check passed on the stated build and the documents are current. Baseline for all progress from here on: alpha 3, commit `b5218c1f5`.

## Numbers

<!-- stats:begin (python tools/roadmap_stats.py) -->

**Old templates.** Four different questions, never to be mixed up:

| Question | Templates |
|---|---|
| Converted: the file is read without an error | 1,471 of 1,471 |
| Functionally complete: everything of Ancient Warfare in it exists and works, judged by a list | 1,312 of 1,471 |
| Placed by script, compared with the file and taken back. Nobody has walked through them | 1,471 of 1,471 |
| Played | 0 of 1,471 |

**Features** (rows of [parity.md](parity.md), which are of very different size):

| Module | Ported | Partly | Not started | Rows |
|---|---|---|---|---|
| Core | 5 | 4 | 2 | 11 |
| Structures | 12 | 1 | 1 | 14 |
| NPCs | 4 | 0 | 2 | 6 |
| Tweaked's own changes | 4 | 1 | 10 | 15 |
| Automation, Vehicles | 0 | 0 | all | not listed one by one yet |

**Settings of 1.12.2:** 29 of 163 settled (24 ported, 3 replaced by datapack features, 2 were already switched off in the old code), 134 open. Every open one has its milestone:

| Milestone | Open settings |
|---|---|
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

**Work items:** 10 done, 48 open. **Defects:** 21 fixed, 3 open. **Automated game tests:** 106.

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
| M2d | trade with faction traders; take a building, or steal unseen, to get at its treasure | verified by tests, not yet played | `73f980034`. [Audit](audits/M2d_AUDIT.md) |

## Active: M2e, building tools

**A player can** finish and repair any building with the tools in game, and take back a mistake of any size. Plan: [plans/M2e.md](plans/M2e.md).

| Part | Content | State | Acceptance |
|---|---|---|---|
| M2e-1 | Undo over time, every template placed by script: W-010, W-017 | verified by tests, `fbbe272c6` | Undo of a large building works across a restart; a result line for each of 1,471 templates |
| M2e-2 | Settings screens, marker kinds: W-011, W-014 | active | Each setting of the commands can be changed in a window |
| M2e-3 | Statues and figures: W-012, W-013 | planned | Recorded poses are shown |
| M2e-4 | Schemas, jigsaw, three settings: W-015, W-016 | planned | The examples pass their schemas; a building of jigsaw pieces stands |

## Upcoming

| ID | A player can | Needs | Accepted when |
|---|---|---|---|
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
| Construction sites in survival cannot be undone | Their materials come from the player; taking down by hand gives them back | R0 |
| Integrations are switched in four different ways (spells, Lootr, FTB by events, Better Combat) | Each came with its feature | M3a, W-021 |
| Encounter and loot settings only through commands | Screens were postponed | M2e, W-011 |
| Better Combat and playerAnimator are used through internal classes | No API for mobs exists; failures switch the animations off | R0 |
| Tests on the server with pack mods are started by hand | Needs the pack's jars, which are not in the repository | R1 |
| All templates were placed by script in a flat world without other mods | Real terrain and stand-ins from the pack are not covered | M6a, R1 |
