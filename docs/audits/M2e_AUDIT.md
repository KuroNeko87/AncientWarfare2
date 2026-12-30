# M2e: finish the building tools

Checked against [the plan](../plans/M2e.md) on 2026-12-30. Builds 3.0.0-alpha.5 to alpha.7, `7d43f710e`.

**Result: verified by automated tests. Alpha 5 (undo) was also played by the owner; alpha 6 and 7 not yet.** 115 of 115 game tests alone, with Better Combat, and beside 151 jars of the reference pack; 54 client checks.

Templates with nothing of Ancient Warfare missing or idle: 1,312 before, **1,320 of 1,471** now, by the statues. What the other 151 lack is in [structure-inventory.md](../structure-inventory.md); vehicles are the largest part.

## Implemented

| Part | What | Where |
|---|---|---|
| M2e-1 | Undo of buildings of any size, also after a restart; every old template placed and taken back by script | `structure/building` |
| M2e-2 | Settings windows for spawner, loot containers, sound block, gate, stake, statue. Markers for guards, traders, encounters | `structure/network/BlockSettings`, `structure/client/SettingsScreen`, `structure/marker` |
| M2e-3 | Statues of any creature with recorded poses, figures on stakes | `StatueBlockEntity`, `StatueRenderer`, `StakeRenderer` |
| M2e-4 | JSON Schemas for 7 formats, compared with the code; example of jigsaw pieces; 3 settings | `tools/make_schemas.py`, `examples/aw_hamlet`, `AWStructureConfig` |

## Acceptance

| Part | Asked | Evidence |
|---|---|---|
| M2e-1 | Undo across a restart; a line for each template | T-27, T-28 |
| M2e-2 | Each setting of the commands can be changed in a window; nobody else can | `onlyOperatorsNearbyMayChangeSettings` and three more, client run |
| M2e-3 | Recorded poses are shown | `statuesAndStakesKeepTheirFigures`; three templates looked at: skeletons lie on their slabs, bones on the ground. The 14 templates with statues or stakes placed and taken back again, as before |
| M2e-4 | Examples pass their schemas; a building of jigsaw pieces stands | 235 files pass, and the 1,471 definitions the converter writes; `jigsawPiecesWithMarkers`, client run |

## Findings

BUG-M2E-01 to -16 in [ISSUE_REGISTER.md](../ISSUE_REGISTER.md). One is open: a game test that failed once.

Three came out of checking the checks: the first picture of the new markers showed missing textures that had been overlooked in alpha 6, so the client run now looks at every block and item; a run across midnight looked like a server that had not started; and tests that changed settings raced with Forge reading the file again.

## Left open

- Vanilla places jigsaw pieces without replacement rules, palettes or a building record (W-098, M6a).
- Markers for beds, workstations and patrols come with their users (W-097, M3a).
- 43 templates not taken back without a trace, 8 lacking more than 1 % (W-096, R0).
- Two real operators changing the same block at once was not tried. The last one wins.
