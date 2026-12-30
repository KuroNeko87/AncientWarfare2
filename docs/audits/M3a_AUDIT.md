# M3a: people

Checked against [the plan](../plans/M3a.md) on 2026-12-30. Build 3.0.0-alpha.8, `cbe23c21a`.

**Result: verified by automated tests on Linux. Not yet run on Windows or played by a person.** 140 of 140 game tests alone, with Better Combat, and on a finished server; 139 of 139 beside 151 jars of the reference pack (the test of sleeping came later); 68 client checks; teams and claims against the real mods.

## Implemented

| Part | What | Where |
|---|---|---|
| M3a-1 | One place for teams, claims and the switches of all integrations; two commands that explain them | `core/access`, `core/compat/ftb`, `core/compat/opac`, [faction-integrations.md](../faction-integrations.md) |
| M3a-2 | Contracts; soldiers, archers, medics, engineers, commanders, workers, priests; window, looks, levels, food, patrol and upkeep orders, baton; shields; operators change what people of factions carry | `npc/entity`, `npc/item`, `npc/menu` |
| M3a-3 | Town hall with stores, alarm, list of the dead, revival | `npc/town` |

## Acceptance

| Asked | Evidence |
|---|---|
| FTB Teams and Chunks present and absent | `ftbTeamsAndClaims` with FTB Teams 2001.3.2 and FTB Chunks 2001.3.8 on a dedicated server, alone with Open Parties and Claims and beside 151 jars; absent: every other run |
| Owner offline | The same test sends everybody home before their people eat |
| Ally removed | `teamsCommandAlliesAreSpared`, and with the real mods |
| Action across a border refused | Two chests side by side, one claimed: the bread in it is untouched, the other is eaten |
| Two players | `twoHandsOneSword`, `packedOnceAndTheSameAfterwards`; stand-ins on the server, not two real clients |
| Providers can be switched and explain themselves | Switched off, a claim mod closes the land; `/aw compat integrations`, `/aw compat access` |

Cases A1 to A14 of the plan each have a check with that number in `HiredGameTests` or `AccessGameTests`.

## Findings

BUG-M3A-01 to -03 in [ISSUE_REGISTER.md](../ISSUE_REGISTER.md): shields that were never raised, monsters that left NPCs alone, and gates that knew only scoreboard teams. The first two had been missing since alpha 2 without anybody having written it down; they came up when the old code was read again for this milestone.

Found by the tests while building: workers of different players ran away from each other; the first town hall was drawn black.

## Left open

- Workers have nothing to do until work sites exist (M3b). Engineers wait for siege engines (M7).
- Traders and couriers of players (W-099, M4), skins of players by name (W-101, M6b), markers for beds and patrols (W-097, M6a).
- Two real clients, and sounds.
- What many soldiers of many players cost the server was not measured (R1).
