# Test matrix

What was run, on what, with which result. *Dev* means the build tool's own run, *jar* means the finished mod file. "Rec." marks results copied from earlier notes; their raw logs were not kept. New runs keep a summary under `verification/`, which is delivered with each handoff and not published.

## How far the old templates are tested

| Question | Result | Date, build |
|---|---|---|
| Converted: all 1,471 read on a clean server, 0 failed. NeoForge 21.1.269, and Forge 47.4.28 before | 1,471 of 1,471 | 2026-12-30, alpha 9 |
| Functionally complete, judged from the list in [structure-inventory.md](structure-inventory.md) | 1,320 of 1,471 | 2026-12-29, `3497d72f4` |
| Placed in a flat world by script, compared with the file and taken back. Every one: [template-run.csv](template-run.csv) | 1,471 of 1,471 | 2026-12-30, alpha 9 |
| Looked at by hand | about 20 of 1,471 | 2026-12-29, `15bc64e2e` (rec.) |
| Played (entered, fought in, looted, taken) by a person | 0 of 1,471 | the example buildings are not old templates |

## On Minecraft 1.21.1, from alpha 9

NeoForge 21.1.269, Java 21. Everything further below was run on 1.20.1 and says nothing about this version.

| ID | What | Environment | Command | Last result | Build |
|---|---|---|---|---|---|
| T-30 | All game tests | Dev server, no other mods | `gradlew runGameTestServer` | 141 of 141 passed; six runs in a row with 140 before that | `ed2dcfb`, alpha 9 |
| T-31 | The same with Better Combat 2.4.0, playerAnimator 2.0.4, Cloth Config 15.0.166 | Dev server | `gradlew runGameTestServer -PwithBetterCombat` | 141 of 141 passed | `ed2dcfb`, alpha 9 |
| T-32 | Parties and claims of Open Parties and Claims 0.34.1, with an offline owner | Jar, dedicated server | `/awtest only claims` | 2 of 2 passed | `ed2dcfb`, alpha 9 |
| T-33 | All game tests with FTB Teams 2101.1.12, FTB Chunks 2101.1.25, Iron's Spells 3.16.5 and what they need | Jar, dedicated server | `/awtest` | 141 of 141 passed | `ed2dcfb`, alpha 9 |
| T-34 | Client check: the tour of T-04 with JEI; hired people and town hall; weapons and a duel with Better Combat | Dev client, software rendering | `gradlew runClient -PwithJei -Psmoke`, `-Psmoke=people`, `-Psmoke=combat -PwithBetterCombat` | 68, 14 and the weapon checks passed. Block and strike in turn: 13 of 13 blows stopped | `ed2dcfb`, alpha 9 |
| T-35 | Every old template converts | Jar, dedicated server | `/aw structure convert <folder> true` | 1,471 of 1,471, 0 failed | `ed2dcfb`, alpha 9 |
| T-36 | Every old template placed, compared with its file, taken back. No other mods, flat world | Jar, dedicated server | `/awtest templates awlegacy 0` | 1,471 of 1,471, none failed; all but 10 taken back without a trace. Apart from the 156 islands: 1,289 complete, 26 lack less than 1 % (alpha 7: 1,283 and 32). On 137 islands sand still hung in the air when it was compared, because the server had no player and no forced chunk; 19 repeated with one were as in alpha 7. [template-run.csv](template-run.csv) | `ed2dcfb`, alpha 9 |
| T-37 | Generated data is the same as in the repository | Any | `python tools/regenerate.py <1.12.2 checkout> .` | 1,147 files, none differs | `ed2dcfb`, alpha 9 |
| T-38 | The verification script | Windows on the owner's computer; tried on Linux | `tools\verify\verify-aw2.ps1` | Linux: all 10 passed, 14 minutes. Windows, 2026-12-30: all 10 passed, `f60037288` | `ed2dcfb`, alpha 9 |
| T-39 | Permanent identity of hired people: everything the script runs, with a new step that stops a real server and starts it again (`V3-restart`), and the group window in the scripted client | Linux | `tools\verify\verify-aw2.ps1` | All 11 passed: 154 of 154 game tests in development, with Better Combat and with the finished jar; 72, 18 and 6 client checks. Windows: with the next milestone | `9b3f35e39`, after alpha 9 |
| T-40 | Crop farm, workers and work orders: game tests in development, with Better Combat, and the finished jar on a real server with FTB Teams 2101.1.12, FTB Chunks 2101.1.25; scripted client with the three pages of the window and the work order | Linux | `gradlew runGameTestServer`, `/awtest`, `-Psmoke=people` | 166 of 166 three times; 25 client checks. Not run: the whole verification script, Windows, a person | `8fcfbc70c`, after alpha 9 |
| T-41 | X-04, tree farm, fruit farm, researchers, and everything before them | Linux | `tools\verify\verify-aw2.ps1` | All 11 passed: 177 of 177 game tests in development, with Better Combat and with the finished jar; 81, 27 and 6 client checks. Not run: Windows, a person, FTB mods again | `b0d265200`, after alpha 9 |
| T-42 | Dynamic Trees 1.7.2: the tree farm neither fells its trees nor takes its seeds, and everything else works beside it | Jar, dedicated server; and without it in development | `/awtest` | 178 of 178, 178 of 178. Felling them as a whole: M3b-5 | `dfa94e5ac`, after alpha 9 |
| T-43 | Animal farm and fish farm beside Livestock Overhaul 4.0.3 (geckolib 4.9.6, Patchouli 93) and Aquaculture 2.7.22: milk with rests, wool, a pair of male and female, culling; fish of Aquaculture | Finished jar, dedicated server | `/awtest` | 184 of 184. Four of them ended at once, because they need the game's own animals, which that mod takes away. Not run: chickens and mooshrooms of that mod, a person | `c7509481f`, after alpha 9 |
| T-44 | M3b-3 and everything before it | Linux | `tools\verify\verify-aw2.ps1` | All 11 passed: 184 of 184 game tests in development, with Better Combat and with the finished jar; 86, 32 and 6 client checks. Not run: Windows, a person | `c7509481f`, after alpha 9 |
| T-45 | M3b-4: quarry, chunk loaders, and everything before them | Linux | `tools\verify\verify-aw2.ps1` | V0 to V3, V4-people and V5 passed: 187 of 187 game tests in development, with Better Combat and with the finished jar; a quarry far from everybody digs on after a restart. V4-client failed 2 of 89: the test script closed a window and opened the next too fast. Not run: Windows, a person | `72c5aa3b0`, after alpha 9 |
| T-46 | The client scripts after that was corrected; the mod is unchanged | Linux | `-Psmoke` three times, `=people`, `=combat` | 89 of 89 three times, 35 of 35, 6 of 6 | `88922de0a` |
| T-47 | M3b-5 beside Dynamic Trees 1.7.2, Dynamic Trees Plus 1.3.2, Farmer's Delight 1.3.4, Farm & Charm 1.1.32, Serene Seasons 10.1.0.9, Quality Food 2.4.7, Livestock Overhaul 4.0.3, Aquaculture 2.7.22, all at once | Finished jar, dedicated server | `/awtest` | 194 of 195; the one, `blowsKeepTheirPace`, passed three times on its own (BUG-M3B-02). Four of them need the game's own animals and ended at once. Not run: a person, the whole pack | `318e9b5bd`, after alpha 9 |
| T-48 | M3b-5 and everything before it | Linux | `tools\verify\verify-aw2.ps1` | 10 of 11 passed: 195 of 195 game tests in development and with Better Combat; 89, 35 and 6 client checks. V3-tests 194 of 195: `workCostsEnergy` counted farmland that had dried out again. With that test corrected, the finished jar 195 of 195, then 194 with BUG-M3B-02. Not run: Windows, a person | `318e9b5bd`, after alpha 9 |
| T-49 | The checkpoint of M3b: everything | Linux; Windows on the owner's computer | `tools\verify\verify-aw2.ps1` | Linux: all 11 passed, 197 of 197 game tests in development, with Better Combat and with the finished jar; 89, 35 and 6 client checks. Windows, 2026-12-30: all 11 passed with the same numbers, `078cd601d` | `78d3699d2`, alpha 10 |
| T-50 | Torque: energy counted along a line, shared, stored, saved; all generators; Forge Energy to and from a foreign block, trials, tiny rooms, other rates; flywheels and sails broken and mended; a farm driven by an engine; old templates | Linux | `TorqueGameTests`, `BuildingGameTests.legacyMachinesPointWhereTheyDid`, `runClient -Psmoke=machines` | 207 of 207 game tests in development; 4 client checks and 7 pictures | `b6c4478ac` |
| T-51 | Warehouse: counted before and after filling, breaking, loading, unknown things; strangers; hoppers through interfaces, counted each tick; two players and the last stack; viewer and linker with signal; crafting with buckets that remain; automatic crafting with stand-ins, research and full places | Linux | `WarehouseGameTests`, `runClient -Psmoke=machines` | 214 of 214 game tests in development; all client checks, 17 pictures | `bb1e38a7a` |
| T-52 | Backpacks: added to, moved, filled from outside, exchanged while open. Mail: in time, once, full box, box broken on the way, saved, private and public. All twelve ways of a routing order, worn and unknown things. A courier's round past a stranger's mailbox; a trader's round with food and stores; buying, two customers, worn goods, no room, other orders. Counted each tick | Linux | `CourierGameTests`, `runClient -Psmoke=machines` | 222 of 222 game tests in development, twice; 19 client checks, 27 pictures. The whole client tour with JEI, 101 checks, after M4-2 | `b5d165ef0` |
| T-53 | The checkpoint of M4: everything, with Create as an own part, and storage, flywheel, courier and mail over a restart | Linux; Windows on the owner's computer | `tools\verify\verify-aw2.ps1` | 12 of 13 passed: 224 of 224 game tests in development, with Create, with Better Combat and with the finished jar; 35, 19 and 6 client checks. V4-client was stopped by hand after 2 checks, because the software renderer of the test computer stood still while drawing; the same tour on the same commit, with that renderer on one thread: 108 of 108. Windows, 2026-12-31: all 13 passed, 224 of 224 game tests each time and 108, 35, 19 and 6 client checks, `619bca7b9`. Not run: a person | `377bc3cf1`, alpha 11 |
| T-54 | The finished jar beside Create 6.0.10, Dynamic Trees and Dynamic Trees Plus, Farmer's Delight, Farm & Charm, Pam's crops, Serene Seasons, Quality Food, Livestock Overhaul, Aquaculture, Iron's Spells, FTB Teams and Chunks, all at once | Finished jar, dedicated server | `/awtest` | 223 of 224; the one, `forgeEnergyIsNeverFree`, lacked its own test machine there. That is corrected, and it passed in T-53. Four of them need the game's own animals and ended at once | after M4-4 |
| T-55 | M5-1: noticing at exact distances while sneaking, invisible and behind a wall; not going for the unseen; rivals, accidents, switched off; dialogue of all factions, added up, switched off, wrong; clicks with and without a shield | Linux | `StandingGameTests` | 228 of 228 game tests in development, also with Better Combat. Not run: a finished jar, a person | `29b419e82`, after alpha 11 |
| T-56 | M5-2: songs in order with exact pauses, at random, for visitors only, a missing sound; reading what 1.12.2 saved, saving, the contract; who may choose; limits; old names and damage values of instruments and backpacks. Client: window, choosing a record, order, what arrives at the server | Linux | `BardGameTests`, `gradlew runClient -Psmoke=people` | 234 of 234 game tests in development; client 41 of 41. Not run: a finished jar, a person | `b12a7d923`, after alpha 11 |
| T-57 | M5-3: an archer at 45 blocks, his pace, a comrade in the line; the range as a setting, standing ground; potions and magic among friends, enemies and strangers; the commands for standings | Linux | `ArcherGameTests` | 238 of 238 game tests in development, also with Better Combat. Not run: a finished jar, a person | `47b4668c9`, after alpha 11 |
| T-58 | M5-4: spells that fly and that spread, comrades and bystanders spared; every spell there is cast once | Linux, dev server | `gradlew runGameTestServer -PwithSpellEngine` | 240 of 240, also without that mod | `21568e6e8`, alpha 12 |
| T-59 | The finished jar with Spell Engine 1.10.9 and Wizards 3.1.3; then with these, Create 6.0.10, Iron's Spells and the other mods of T-54 at once, 29 jars | Linux, finished jar, dedicated server | `/awtest` | 240 of 240 both times. 36 of the 37 spells were cast, one was out of range. Some tests need the game's own animals and end at once beside Livestock Overhaul | before `21568e6e8` was committed, same code |
| T-60 | The checkpoint of M5: everything, with Spell Engine as an own part | Linux; Windows on the owner's computer | `tools\verify\verify-aw2.ps1` | All 14 parts passed: 240 of 240 game tests in development, with Create, with Spell Engine, with Better Combat and with the finished jar; 114, 41, 19 and 6 client checks | Linux `f5a74b9c2`, Windows `c6ce6a218`, alpha 12, same code |
| T-61 | M6a-1 and M6a-2: territories, 285 old biomes, settings; a house on a hillside and as an island | Linux, dev server | `WorldgenGameTests` | 244 of 244 game tests in development | `82ff6eb88`, after alpha 12 |
| T-62 | A new world, seed 12345, with all 1,471 converted buildings: 4,503 new chunks away from the beginning | Linux, finished jar, dedicated server | Conversion, then `/forceload` and `/aw worldgen stats` | 315 chunks chosen, 39 buildings, no error from them. Territories hold together (Norska beside Empire). Three places drawn from the saved world and looked at: slopes and trees are right. The longest single step took 199 ms. Stopped with 357 new chunks waiting: six buildings came after the restart. Stopping while thousands of chunks are being made ends in a stack overflow of the game itself, with and without this mod | the same, before the last commit |
| T-63 | The library in the mod: all 1,471 there and readable; packs, categories, single buildings and packs of others off, and nothing of them opened; what is being built keeps its building; frequencies; the format itself, also damaged | Linux, dev server | `LibraryGameTests` | 257 of 257 game tests in development. All files read in 2.5 s, the slowest in 65 ms | `2f93cb837`, after alpha 12 |
| T-64 | A pack in `config/ancientwarfare/structure_packs`, two categories off and on again and the pack excluded, each with `/reload`; then a new world, 4,491 new chunks | Linux, finished jar, dedicated server | See [performance-baseline.md](performance-baseline.md) | 1,472 buildings, 832 without two categories, 1,472 again; 301 chunks chosen, 32 buildings, no errors, longest step 80 ms | `2f93cb837`, after alpha 12 |
| T-65 | Orders to soldiers by other mods, O1 to O11 | Linux, dev server | `OrdersGameTests` | 257 of 257 game tests in development. Not with the bridge itself | `01d019ad8`, after alpha 12 |
| T-66 | O12 to O14 and O11 again; the same without the changes, where the tests for the place, the range and packing fail | Linux, dev server | `OrdersGameTests` | 261 of 261 game tests in development, three times in a row | `fcb3375e0`, alpha 12.1 |
| T-67 | The checks of the bridge to Bannerhost, version 0.2.0 at `6c7ccdd`, with Bannerhost at `bfe443f` | Linux, finished jar, dedicated server, all three mods | `gradlew interopTest` in the repository of the bridge | 53 of 53 | `fcb3375e0`, alpha 12.1 |
| T-67b | The bridge again, now with checks for A1 to A4 | By the owner, reported 2026-12-31 | The bridge 0.2.0 | 65 of 65 | alpha 12.1 |
| T-68 | G5: monsters, blocks and biome of a building, the form of the scanner, lookup by chunk | Linux, dev server and client | `SurroundingsGameTests`, client script of the buildings | 266 of 266 game tests; client script without a failure, windows looked at | `18a027796`, after alpha 12.1 |
| T-69 | New land with everything; six buildings with a biome of their own | Linux, finished jar, dedicated server | Forceload; `/aw worldgen build` and `execute if biome` | 6,667 new chunks, 70 buildings, longest step 249 ms. 29 complaints about frames without a place, corrected, none in the second run, where all six changed the biome under them and not 60 blocks away | `18a027796`, after alpha 12.1 |
| T-70 | Friend and foe for other mods, F1 to F6 | Linux, dev server | `FriendOrFoeGameTests`, a husk stands in for the other mod | 271 of 271 game tests, twice | `399bd842c`, alpha 12.2 |
| T-71 | The checks of the bridge to Bannerhost, version 0.3.0 at `822b573`, with Bannerhost at `ece310b` | Linux, finished jar, dedicated server, all three mods | `gradlew interopTest` in the repository of the bridge | 75 of 75 in one of three full runs, 74 in the others. Alpha 12.1 has the same check failing in two of two runs: the enemy it finds is another one than it means. Two more fail now and then because arrows miss and because he has arrived already | `399bd842c`, alpha 12.2 |
| T-72 | Towns, G4: all ten kinds in every size, 174 plans; files of datapacks; one built and written down at every step; books with nameless enchantments | Linux, dev server | `TownGameTests` | 275 of 275 game tests | `986bae93d` |
| T-73 | Towns on a finished server. New land with the usual settings; the five walled kinds on flat land, seen from above; the server stopped while one was being built | Linux, finished jar, dedicated server, 2 cores, 2.6 GB | Land made with `forceload`; `/aw worldgen town` | A graveyard of 6 by 7 chunks with 377 buildings came by itself and was finished after a restart. The five: 24 to 38 seconds each, 99 to 271 buildings, 2 to 6 ms per tick on average, longest step 28 ms, no gap in any wall. A survey of 7,200 by 7,200 blocks of one seed, without making the land, has room for about 12 towns of four peoples. Not looked at in a client | `986bae93d` |

## Automated, 1.20.1

| ID | What | Environment | Command | Last result | Build |
|---|---|---|---|---|---|
| T-01 | All game tests | Dev server, no other mods | `gradlew runGameTestServer` | 140 of 140 passed | `bfb05dea2`, alpha 8 |
| T-02 | The same with Better Combat 1.9.0, playerAnimator 1.0.2-rc1, Cloth Config 11.1.136 | Dev server | `gradlew runGameTestServer -PwithBetterCombat` | 140 of 140 passed | `bfb05dea2`, alpha 8 |
| T-03 | The same tests beside 151 jars of the reference pack | Jar, dedicated server 47.4.28, 5 GB, flat world | `/awtest` from the test mod | 139 of 139 passed, with the pack's FTB Teams and FTB Chunks | `cbe23c21a`, alpha 8 |
| T-04 | Client check: benches, tools, building tools, furniture, people, examples, construction, gates, trade, digging, settings, hired people and town hall, weapons | Dev client, JEI, software rendering | `gradlew runClient -PwithJei -Psmoke` | 68 checks passed, 67 pictures | `bfb05dea2` |
| T-05 | Weapons, stances and a duel with sword and shield | Dev client, Better Combat | `gradlew runClient -Psmoke=combat -PwithBetterCombat` | Block and strike in turn: 13 of 13 blows stopped (alpha 2: 5 of 29). Repeated with alpha 5: 13 of 13 | `60ab2ca` |
| T-06 | Every old template converts | Jar, clean dedicated server | `/aw structure convert <folder> true` | 1,471 of 1,471 | `98bd0ee9e` |
| T-07 | Every change is recorded; every open point has a milestone | Any | `python tools/check_change_record.py`, `python tools/roadmap_stats.py --check` | Passed | see handoff |
| T-08 | T-01, T-02, T-09 with the second mod, the jar alone on a clean Forge server, all tests with the jar on that server, T-04 and T-05, in one go | Windows on the owner's computer; tried on Linux with PowerShell 7.4 | `powershell -ExecutionPolicy Bypass -File tools\verify\verify-aw2.ps1 -AcceptMinecraftEula` | Linux: all 9 passed, alpha 8 (`bfb05dea2`). Windows: all 8 passed, alpha 7 (`89dfaf618`); alpha 8 not yet. Linux: all 8 passed, alpha 7 (`7d43f710e`) | see left |
| T-09 | Teams, allies, claims and an offline owner with the real mods: FTB Teams 2001.3.2, FTB Chunks 2001.3.8, Open Parties and Claims 0.34.1, all on one server | Jar, dedicated server | `/awtest only claims` | 2 of 2 passed; FTB again within T-03, Open Parties and Claims again within T-08 | alpha 8 |

## By script on a server, now and then

| ID | What | Result | Build |
|---|---|---|---|
| T-20 | A 4.2 million block building carries on after the server was stopped at 17 % | Passed | `15bc64e2e` (rec.) |
| T-21 | Construction site on a chunk claimed by somebody else with FTB Chunks | Waited, took nothing | `15bc64e2e` (rec.) |
| T-22 | Castle with 24 people out, saved, restarted | 24 afterwards, none doubled | `15bc64e2e` (rec.) |
| T-23 | Performance | [performance-baseline.md](performance-baseline.md) | `a0636f0cc`, alpha 2 |
| T-24 | Animals stay in the pen of the example farm: four farms, four turns, four minutes | 20 of 20 | `5ef32e985` |
| T-27 | Every old template placed, compared with its file, taken back, and the ground compared with before. No other mods, no player, flat world | None failed. 1,319 stood complete, 144 lacked less than 1 % of their blocks (sand that slid, vines, liquids), 8 lacked more. 1,428 went without a trace; in 43, mostly islands, sand or liquid was still moving or something had been left | `98bd0ee9e` |
| T-28 | An island of 146x112x148: server stopped while it went up, and again while it was taken back | It went on both times. All blocks between two corners the same as before; a chest in its way came back once | `fbbe272c6` |
| T-26 | A trader with a sold and a closed offer, and a building, over a restart of a finished server | Stock and both offers unchanged, building recorded | `73f980034` |
| T-25 | Everybody is in the example watchtower for a neutral player | 1 captain, 3 soldiers, 2 archers | `b5218c1f5` |

## In game, by a person

| ID | Who, what | Result |
|---|---|---|
| P-01 | Owner, alpha 1, single player, Forge 47.4.32, Windows, no other mods: the three example packs | No errors; three findings, BUG-M2B-02, -03, BUG-M2C-01 |
| P-02 | Owner, alpha 2, with Better Combat: watchtower in survival | No errors; two findings, BUG-M2C-03, -04 |
| P-03 | Owner, alpha 5, Windows, own test instance: undo with a chest in the way, trading, a guarded chest | "All seems good". No findings |
| P-04 | Owner, alpha 7, Windows, own test instance: posing a statue, spawner and loot chest through their windows | "All good on my end". No findings |

## Never run

- The whole reference pack (621 jars). 470 have never run beside this port.
- Two real clients on one server. Players in the tests are stand-ins on the server.
- Normal terrain, world generation, long play, unloading of chunks under load.
- Sounds: nobody has listened.
- Screens of the other mods, for example Lootr's.
- Windows and Linux builds from a clean checkout by somebody else.
