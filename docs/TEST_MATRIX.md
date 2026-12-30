# Test matrix

What was run, on what, with which result. *Dev* means the build tool's own run, *jar* means the finished mod file. "Rec." marks results copied from earlier notes; their raw logs were not kept. New runs keep a summary under `verification/`, which is delivered with each handoff and not published.

## How far the old templates are tested

| Question | Result | Date, build |
|---|---|---|
| Converted: all 1,471 read on a clean Forge 47.4.28 server, 0 failed | 1,471 of 1,471 | 2026-12-29, `73f980034` |
| Functionally complete, judged from the list in [structure-inventory.md](structure-inventory.md) | 1,312 of 1,471 | 2026-12-29, `73f980034` |
| Placed in a world and looked at or undone | about 20 of 1,471 | 2026-12-29, `15bc64e2e` (rec.) |
| Played (entered, fought in, looted, taken) by a person | 0 of 1,471 | the example buildings are not old templates |

## Automated

| ID | What | Environment | Command | Last result | Build |
|---|---|---|---|---|---|
| T-01 | All game tests | Dev server, no other mods | `gradlew runGameTestServer` | 100 of 100 passed | `73f980034`, alpha 4 |
| T-02 | The same with Better Combat 1.9.0, playerAnimator 1.0.2-rc1, Cloth Config 11.1.136 | Dev server | `gradlew runGameTestServer -PwithBetterCombat` | 100 of 100 passed | `73f980034` |
| T-03 | The same tests beside 151 jars of the reference pack | Jar, dedicated server 47.4.28, 5 GB, flat world | `/awtest` from the test mod | 100 of 100 passed (first run 99: one test took Rustic for a missing mod) | `73f980034` |
| T-04 | Client check: benches, tools, building tools, furniture, people, examples, construction, gates, trade, digging, weapons | Dev client, JEI, software rendering | `gradlew runClient -PwithJei -Psmoke` | 37 checks passed, 42 pictures | `73f980034` |
| T-05 | Weapons, stances and a duel with sword and shield | Dev client, Better Combat | `gradlew runClient -Psmoke=combat -PwithBetterCombat` | Block and strike in turn: 13 of 13 blows stopped (alpha 2: 5 of 29). Not repeated since | `b5218c1f5` |
| T-06 | Every old template converts | Jar, clean dedicated server | `/aw structure convert <folder> true` | 1,471 of 1,471 | `73f980034` |
| T-07 | Every change is recorded; every open point has a milestone | Any | `python tools/check_change_record.py`, `python tools/roadmap_stats.py --check` | Passed | see handoff |

## By script on a server, now and then

| ID | What | Result | Build |
|---|---|---|---|
| T-20 | A 4.2 million block building carries on after the server was stopped at 17 % | Passed | `15bc64e2e` (rec.) |
| T-21 | Construction site on a chunk claimed by somebody else with FTB Chunks | Waited, took nothing | `15bc64e2e` (rec.) |
| T-22 | Castle with 24 people out, saved, restarted | 24 afterwards, none doubled | `15bc64e2e` (rec.) |
| T-23 | Performance | [performance-baseline.md](performance-baseline.md) | `a0636f0cc`, alpha 2 |
| T-24 | Animals stay in the pen of the example farm: four farms, four turns, four minutes | 20 of 20 | `5ef32e985` |
| T-27 | Every old template placed, compared with its file, taken back, and the ground compared with before | @T27@ | @SHA@ |
| T-28 | A building of 2.4 million blocks: server stopped while it went up, and again while it was taken back | It went on both times; 0 blocks left over from a player's view, a chest in its way came back once | `8fe78c283` minus later fixes |
| T-26 | A trader with a sold and a closed offer, and a building, over a restart of a finished server | Stock and both offers unchanged, building recorded | `73f980034` |
| T-25 | Everybody is in the example watchtower for a neutral player | 1 captain, 3 soldiers, 2 archers | `b5218c1f5` |

## In game, by a person

| ID | Who, what | Result |
|---|---|---|
| P-01 | Owner, alpha 1, single player, Forge 47.4.32, Windows, no other mods: the three example packs | No errors; three findings, BUG-M2B-02, -03, BUG-M2C-01 |
| P-02 | Owner, alpha 2, with Better Combat: watchtower in survival | No errors; two findings, BUG-M2C-03, -04 |

## Never run

- The whole reference pack (621 jars). 470 have never run beside this port.
- Two real clients on one server. Players in the tests are stand-ins on the server.
- Normal terrain, world generation, long play, unloading of chunks under load.
- Sounds: nobody has listened.
- Screens of the other mods, for example Lootr's.
- Windows and Linux builds from a clean checkout by somebody else.
