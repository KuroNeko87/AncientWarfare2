# Issue register

Defects, not missing features (those are in [BACKLOG.md](BACKLOG.md)). IDs carry the milestone they belong to and are never reused. Severity: critical (data or items lost, crash), high (a feature is of no use), medium, low.

| ID | Severity | State | What happens | Milestone, build | Retest |
|---|---|---|---|---|---|
| BUG-M2B-01 | medium | fixed | Undo left fire pits behind, which fell off hoppers | M2b, `15bc64e2e` | 16 of 16 random buildings undone |
| BUG-M2B-02 | low | fixed | Example farm: a torch hung on the door | alpha 2 | `make_examples.py` refuses torches on anything but whole blocks |
| BUG-M2B-03 | low | fixed | Example farm: animals stepped from a hay bale over the fence | alpha 2 | T-24 |
| BUG-M2B-04 | medium | fixed | Names of converted creatures of other mods got lost | `a0636f0cc` | Converter tests |
| BUG-M2C-01 | low | fixed | Dying barbarians made no sound; three registered sounds had no recording | alpha 2 | `everySoundHasARecording` |
| BUG-M2C-02 | high | fixed | NPCs ignored speed, reach and effects of their weapons | alpha 2 | `blowsKeepTheirPace`, `weaponsOfNpcsDoWhatTheyDoForPlayers` |
| BUG-M2C-03 | high | fixed | With Better Combat a shield could not be raised in time against NPCs | alpha 3 | T-05, `shieldsStopBlows` |
| BUG-M2C-04 | medium | fixed | Guards of the example buildings stayed away from neutral players; striking one did not call the others | alpha 3 | T-25, `strikingOneCallsTheOthers` |
| BUG-M2C-05 | medium | fixed | Livestock Overhaul removes 30 % of new horses, so riders stood without one | alpha 3 | `riderGetsOneMount`, T-03 |
| BUG-M2C-06 | low | open | NPCs with a cleaver reach half a block further than in 1.12.2; with sickle, scythe and pitchfork it is as recorded | R0 | |
| BUG-M2C-07 | low | open | The giant club's head points up when a slam with Better Combat ends, for players too. The old item model is held that way | R0 | |
| BUG-M2C-08 | low | open | With bendy-lib, held items of NPCs may not follow a bent elbow. Not seen yet, bendy-lib is not in the reference pack | R0 | |
| BUG-M2B-05 | low | fixed | The weight of an unused spawner when a building is taken was fixed at 1; the setting `spawner_conquer_resistance` was missing. (An earlier text here said it added the weight of its creatures. It never did.) | alpha 4 | `unusedSpawnersHaveTheirOwnWeight` |
| BUG-M2D-01 | high | fixed before release | The converter took missing items out of offers one by one, so a price could lose half of what it asked | alpha 4 | `buildingsBringTheirOffers`, `tradersKeepTheirStockAndLostItemsStayClosed` |
| BUG-M2D-02 | medium | fixed | Test setup: the test server made a new random world each time, and a test could stand beside lava. `shieldsStopBlows` failed once that way | alpha 4 | Flat world, fixed seed; T-01 |
| BUG-M2D-03 | high | fixed | Handoff M2c: `TEST-SUMMARY.md` had numbers nobody had measured. Only that file; the documents were right. Corrected in `LATEST.md` | after `ca6c232a9` | The summary is now a copy of the test matrix |
| BUG-M2E-01 | high | fixed | Walls, fences and stairs of buildings above 250,000 blocks were not connected, and torches on walls vanished | alpha 5 | Mass run T-27 |
| BUG-M2E-02 | high | fixed | A large building spilled the contents of chests in its way. Only since undo exists would that have doubled them | alpha 5 | `largeBuildingsCanBeTakenBack` |
| BUG-M2E-03 | medium | fixed | Blocks without a hold (vines, mushrooms in daylight, torches on stairs) vanished when a building was placed | alpha 5 | T-27 |
| BUG-M2E-04 | medium | fixed | Undo left used spawners and dried farmland standing, taking them for a player's work | alpha 5 | T-27 |
| BUG-M2E-05 | low | fixed | Undo left things lying around that fell off a moment later | alpha 5 | T-27 |
| BUG-M2E-06 | high | fixed | A command block of an old template stopped the whole building: its name was plain text. 3 templates could not be placed, one lost 113,661 blocks | alpha 5 | T-27 |
| BUG-M2E-07 | medium | fixed | Undo left sand and gravel that had fallen, and creatures in parts of the world that were not awake | alpha 5 | T-27 |
| BUG-M2E-08 | medium | fixed | Taking back one half of a coffin opened the other and let out whoever was in it | alpha 5 | `nobodyClimbsOutOfACoffinThatIsTakenBack`, T-27 |
| BUG-M2E-09 | medium | fixed | Vines of 62 templates floated a quarter turn beside their trunk and fell at once. A fault of 1.12.2's scanner | alpha 5 | `legacyVinesHangOnTheirTrunk`, T-27 |
| BUG-M2E-10 | medium | fixed | An NPC placed by a building marker belonged to the empire, whatever faction the marker named | alpha 6 | `markersBecomeGuardsAndTraders` |
| BUG-M2E-11 | low | fixed | The Structure Scanner and Builder could not click a spawner | alpha 6 | none |
| BUG-M2E-12 | low | fixed | The marker kinds of alpha 6 were drawn with the pattern of a missing texture | alpha 7 | Client run: every block and item has its textures |
| BUG-M2E-13 | low | fixed | Breaking spears, halberds, lances, cleavers, scythes, shields and invisible spawners sprayed the pattern of a missing texture; a few faces of long weapons had it too | alpha 7 | The same |
| BUG-M2E-14 | low | fixed | Two converted stakes burned that had been out in 1.12.2, and the stake of the bishops' village | alpha 7 | `statuesAndStakesKeepTheirFigures` |
| BUG-M2E-15 | low | open | The game test `damagedMemoryChangesNothing` failed once, in a run in which other tests had failed and left players behind. Not seen again in more than ten runs; it now says what differs | R0 | |
| BUG-M2E-16 | medium | fixed | With some mods installed (seen beside the 151 jars of the pack) Minecraft does not upgrade old creatures. Converting templates there gave creatures with old names and settings, without a word. The converter now refuses and says where to do it | alpha 7 | T-03 |
| BUG-M3A-01 | medium | fixed | NPCs with shields never raised them, unlike in 1.12.2, and nobody had written it down | alpha 8 | `shieldsGoUpAndComeDown` |
| BUG-M3A-02 | medium | fixed | Gates, captured buildings and construction sites knew only scoreboard teams, or no team at all | alpha 8 | `AccessGameTests`, `scoreboardTeamsWork` |
| BUG-M3A-03 | medium | fixed | Monsters ignored the people of factions unless struck; 1.12.2 makes them enemies. Not noticed since alpha 2 | alpha 8 | `monstersHuntWorkers` |
| BUG-N0-01 | medium | fixed for 1.21.1, open for 1.20.1 | Enchanted books and gear of old loot tables were blank: the tables name enchantments by the numbers of 1.12.2, which nobody translated. Since alpha 1 | alpha 9 | `allOldLootTablesWork` looks at every book |
| BUG-N0-02 | medium | fixed before release | Potions in piles lost what is in them: 1.21 refuses components for a pile larger than the item allows | alpha 9 | `allOldLootTablesWork` looks at every potion |
| BUG-N0-03 | high | fixed before release | No settings window of a block opened: the client took the answer for a request | alpha 9 | T-34 |
| BUG-N0-04 | medium | fixed before release | Replacement rules and encounters with conditions were refused | alpha 9 | `conditionsDecideWhetherAFileCounts`, schema check |
| BUG-N0-05 | low | fixed in alpha 13.2 | Bottles of Rustic (wine, oil) in old loot become an "Uncraftable Potion" where that mod is missing. Since alpha 1 | M6b | |
| BUG-N0-06 | low | fixed before release | A building counted as undefended in the tick it was placed, because spawners report a tick later on NeoForge | alpha 9 | `buildingIsClaimedOnceItsDefendersAreBeaten` |
| BUG-M3B-01 | high | fixed the same day, before release | A tree farm took whatever has the tag `saplings` for a block. Seeds of Dynamic Trees have it and are none: the server stopped as soon as the farm planted one, or picked one up. Its branches have the tag `logs`, and would have been cut without giving wood | after alpha 9, found by reading the mod's files when the owner asked about it | `whatOnlyItsModCanPlant`, also with Dynamic Trees 1.7.2 |
| BUG-M3B-02 | low | open | Now and then an NPC hesitates once, 4 to 10 ticks, between his first blows. He never strikes too fast. Seen in 2 of about 10 runs on a finished server, never in development; the cause is not known | after alpha 9 | `blowsKeepTheirPace` allows it once |
| BUG-M6A-01 | critical | fixed | A world or server that is closed while buildings of new land are pending can hang for ever ("Saving world"), and is not saved to the end. Minecraft waits for a chunk that is being loaded on the thread that would load it; our requests for chunks made it likely | after alpha 12, also in 12.1 and 12.2; found on 2026-12-31 | T-75: 3 of 6 stops hung before, 0 of 10 after |
| BUG-M6A-02 | critical | fixed | The server stops when a soldier has his shield up and his enemy is gone in the same moment. Made likely by decision 170: soldiers looked for peace just before. They also let go of somebody they had only been told to fight | 12.2 only; found on 2027-01-01 by the client scripts | `shieldWithoutEnemy` crashes without the change |
| BUG-M6A-03 | medium | fixed | People float above the animals they ride. The port gave them a size without saying how they sit | all alphas; found by the owner in alpha 13 | `ridersSitInTheSaddle`; picture `44_riders` of the client script `town` |
| BUG-M6A-04 | medium | fixed | Minossian temples stand in the ocean: a stand-in for the islands of another mod was too wide | alpha 13, found by the owner | `noTemplesInTheSea` |
| BUG-M6B-01 | medium | fixed | Without Rustic all its goods became apples. Sixteen of its logs, as a price, were sixteen apples, and one trader bought for 126 copper what another sells for 2 | since alpha 4, found 2027-01-01 | `bottlesHoldWhatTheyHeld`, `tools/trade_loops.py --check` |
| BUG-M6B-02 | low | fixed | Rice and leek of Explorercraft in loot became emeralds | since alpha 4, found 2027-01-01 | the table of replacements |
| BUG-M7-01 | medium | fixed | Archers of factions noticed an enemy at 35 blocks, not at 60 and 80 as their files say. Minecraft remembers how far somebody sees when his goals are made, and ours learn it later | alpha 2 to 14.1, found 2027-01-02 when siege engineers did not see 120 blocks | `aLargeBattle` |
| BUG-M6B-03 | high | fixed | A player is disconnected, and single player stops, when his research changes in the moment in which the last change is written to the network. The packet held the entry itself, and NeoForge writes packets in another thread. All other packets were read for the same mistake; they carry copies | alpha 9 to 14, seen once, in V4-client on Windows | `researchIsSentAsItWas` |

## Environment, not this mod

| What | Seen as |
|---|---|
| Immersive Optimization freezes creatures where no player is near | Tests by command without a player nearby prove nothing |
| Mods in the pack arm every zombie | A test must empty its hands first |
| 1.21 builds invisible walls around each test. Who starts in one cannot walk, about every twentieth time | The arena of our tests is 16 blocks wide now, and tests wait until the ground around them is loaded |
| Open Parties and Claims cannot start in Forge's game test server (it has no player cache) | Tested in a finished server instead, `V3-claims` of the verify script |
| 3 GB are not enough for the server with 151 jars | It runs out of memory while loading; 5 GB are fine |
| A client script that closes a window and opens the next at once: the server may hear of the closing last and closes the new one | `ClientSmoke.close` waits until the server knows. A person cannot be that fast |
| A slow window makes up for lost ticks all at once, so a client script that counts ticks runs ahead of the server | The scripts take one step for each tick of the server. On a computer without a graphics card the whole tour takes 6 minutes instead of 1.5 |
| `oldGuardWaitsForAPlayerAndComesOnce` failed once in 19 runs on 2026-12-30: the guard had come and was not found near its post, and the test's player stood elsewhere | Seen again in 3 of 25 runs on 2027-01-01, twice with the guard there before the test's player. Players of other tests move about, one 12 and 24 blocks to the side, which ends in a neighbour's arena. The two tests that need nobody near have a batch of their own now |
| Salt 1.5.0 for 1.21.1 stops every dedicated server while loading, also without this mod: it loads a class of the client | Nothing to do here. Not tested together; its salt is an item component, and those are kept, `whatDiffersStaysApart` |
