# M0 to M2c, written afterwards

**These audits were not written when the milestones ended.** They were put together on 2026-12-29 from the code, the 17 commits after `fb348b771`, [CHANGES.md](../../CHANGES.md), [DECISIONS.md](../DECISIONS.md) and the test results noted at the time. All work up to here was done on one day, so commit dates say nothing about its order; the order is that of the commits. Raw logs were not kept. Nobody signed the milestones off one by one; the owner's instructions are listed in DECISIONS.md as *Owner*.

## M0: audit

- **Meant to give:** sources, licenses, pack and build known before the first line.
- **There:** baseline `fb348b771` pinned; [parity.md](../parity.md); 163 settings; 1,471 templates listed; 621 jars of the pack listed; Forge 47.4.28 builds. License: GPL, see CHANGES.md.
- **Left open:** automation and vehicles are not yet listed feature by feature. That is due when their milestones are planned.

## M1: research

- **Player:** research at the bench, craft what it unlocks.
- **There:** 30 goals, both benches, JEI, command, saving.
- **Evidence:** `ResearchGameTests`, client check.
- **Left open:** 261 of 281 recipes wait for their items; book screen; choice between recipes; two goals cannot be reached without gears (W-045, W-070, W-071).

## M2: building tools and old templates

- **Player:** record a building, share it as a datapack, place, mirror, undo. Old templates convert.
- **There:** scanner, builder, preview, export, replacement rules, converter.
- **Evidence:** `BuildingGameTests`; T-06.
- **Left open:** jigsaw untested, schemas (W-015, W-016), foundation details (W-062).

## M2b: places

- **Player:** spawners, loot, furniture, gates, taking a building, building in survival, very large buildings.
- **There:** see parity.md, Structures.
- **Evidence:** `EncounterGameTests`, `GateGameTests`, `ConstructionGameTests`, T-20 to T-23.
- **Left open:** screens, statues, undo over time (M2e); faction chests are open to everybody (M2d). BUG-M2B-05 was found while writing this.

## M2c: people

- **Player:** 44 factions that fight each other, monsters and whoever they dislike; with Better Combat on its terms.
- **There:** fifteen roles, equipment, skins, voices, standings, casters, riders.
- **Evidence:** `EncounterGameTests`, `CombatGameTests`, T-05, P-01, P-02.
- **Left open:** trade (M2d), dialogue, stealth, nemesis, bards (M5), siege engineers (M7).

## Numbers that competed

| Topic | Numbers seen | Which is right, and when |
|---|---|---|
| Settings | "12 ported, 151 open" and "11 ported" | 12 were entered. Comparing with the code found 10 more that are settled: 22 of 163, 141 open (2026-12-29, after alpha 3) |
| Templates without anything of AW missing | 240, 1,277, 1,327 | 240 at the start of the day; 1,327 have everything placed, 1,277 of those also working (`1ff3ef55e`) |
| Templates that lack only trade | 47 | Still 47, `1ff3ef55e` |
| Game tests | 74, 80, 83 | Rose with alpha 1, 2 and 3 |
| Jars tested beside the port | 84, 151, 153 | 84 in the first run; 151 now. 153 counts this mod and its tests |
| Factions in the test of the pack | 621 jars, 470 untested | 621 active jars, 151 have run |
