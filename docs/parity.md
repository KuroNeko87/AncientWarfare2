# Parity: Ancient Warfare 2 1.12.2 to 1.21.1

Baseline: branch `1.12.x`, `fb348b77144d7337d32f011bfc8a114a53a238c9` (AW 2.10.2). It was still the newest commit on 2026-12-29.

**Parity is not reached.** Only the parts marked *Ported* exist. "Tested" means an automated test or scripted run covers it; nothing here is based on a successful launch alone.

## What the baseline contains

| Module | Mod ID | Java files | Lines | Main content |
|---|---|---|---|---|
| Core | `ancientwarfare` | 276 | 21,803 | Research, engineering and research stations, backpack, manual, commands, JEI, FTB |
| Automation | `ancientwarfareautomation` | 229 | 20,847 | 6 work sites, warehouse, mailbox, torque network, chunk loaders |
| NPC | `ancientwarfarenpc` | 265 | 25,094 | Player-owned and faction NPCs, orders, town hall, 44 factions, dialogue, trades |
| Structures | `ancientwarfarestructure` | 401 | 41,932 | Templates, scanner, builder, gates, spawners, territories, towns, 1,471 templates |
| Vehicles | `ancientwarfarevehicle` | 208 | 26,351 | Siege engines, boats, ammunition, upgrades, armor |

Those five folders hold 1,379 files. Two more `.java` files sit outside them, which gives 1,381 in the whole tree.

One jar held five mods that each needed Core. The port registers a mod ID only when its module has real content, and will keep the five IDs because templates and saves refer to them.

## Core

| Feature | State | Tests | Notes |
|---|---|---|---|
| 30 research goals | Ported, tested | `allLegacyDataLoads`, `brokenGoalsAreRejected`, server run | Now datapack files: `data/<ns>/aw_research/*.json` |
| Research queue, progress, resources | Ported, tested | `benchCompletesQueuedResearch`, `queueRulesHold`, client run | |
| Adjacent inventory option | Ported, tested | `benchPullsFromAdjacentChestOnlyWhenAllowed` | |
| Research Book | Ported, tested | `gatedRecipeNeedsResearch`, client run `books` | |
| Engineering Bench | Ported, tested | 8 tests, client run | |
| Gated recipes | Ported, tested | `gatedRecipeNeedsResearch`, `vanillaTableNeverSeesGatedRecipes`, `placesMayPaySeveral` | All 281. Where several recipes fit, one is chosen with arrows: `recipeCanBeChosen`, `automaticCraftingMakesWhatWasChosen` |
| JEI pages and transfer | Ported, tested | `recipeTransferIsCheckedByServer`, `failedTransferChangesNothing`, client run with and without JEI | Uses JEI 15.74.0.232 |
| Hammers and quills | Ported, tested | `toolsWork`, `keysDoWhatTheThingInTheHandDoes` | See changes below |
| `/awresearch` | Ported, tested | Server run | Added `list` |
| Backpack | Ported, tested | `backpacksKeepWhatIsInThem` | Four items for the four damage values |
| Research notes in chests | Ported, tested | `notesTeach` | |
| Recipes for any crafting table | 39 of 39 | `plainRecipesGiveTheirOwnThing` | |
| Manual | Ported, tested | `firstCraftBringsTheManual`, client run `books` | English, German, Chinese, as in 1.12.2 |
| Info tool, block info clicker | Ported, tested | `infoToolWritesLoot`, client run `books` | It speaks of components and states instead of numbers; a click on the text copies it, the clipboard of the server is left alone |
| Construction tool, lake builder | Ported, tested | `constructionToolFills`, `lakesComeAndGo`, client run `books` | Needs the right to build, like the scanner. A box is no larger than `/fill` allows. Missing until alpha 13.3 |
| Five keys for things in the hand | Ported, tested | `keysDoWhatTheThingInTheHandDoes`, client run `books` | |
| Placers for spawners and loot chests | Replaced | | The settings windows of the blocks, `/aw encounter` and `/aw loot` |
| Structure builder with terrain, town builder | Replaced | | `/aw worldgen build` and `/aw worldgen town` |
| FTB teams, scoreboard teams, torque input to the Research Bench | Ported, tested | `ftbTeamsAndClaims`, `stirlingEnginesDriveSites`, T-33 | |

### Deliberate changes

- **Research belongs to the player's UUID, not name.** A name change used to lose progress.
- **Each client receives only its own research**, plus that of a book in a bench it has open. 1.12 sent everyone's to everyone.
- **Quills work on a plain use.** Sneak to open the bench with a quill in hand. In 1.12 the screen opened first.
- **The hammer changes mode with its key, and also with sneak-use in the air.**
- **Shift-clicking the result crafts until ingredients or space run out,** like vanilla. 1.12 stopped at one stack.
- **Items are taken all or nothing** when research starts or JEI fills the grid.
- Dyes changed in Minecraft 1.13. Black dye or ink sacs, and blue dye or lapis, are both accepted.

### Known gaps in this slice

- *Machinery* and *Mass Production* need gears, bearings and shafts, which arrive with Automation. Until then no item satisfies them, so everything behind them can only be unlocked by command.
- Anyone who can open a Research Bench can change the queue of the book inside, as in 1.12.
- Old worlds are not converted.

## Structures

| Feature | State | Tests | Notes |
|---|---|---|---|
| Structure Scanner | Ported, tested | `exportedDatapackPlacesTheSameBuilding`, client run | Writes structure NBT and a datapack in place of `.aws`. The scanner block is not ported |
| Structure Builder (creative) | Ported, tested | `everyTurnAndMirrorKeepsTheEntrance`, client run | Now also mirrors, moves, undoes, and shows any structure in any datapack |
| Old templates | Converter ported, tested | `legacyVillageConverts`, `legacyDoorsPlantsAndVinesKeepTheirShape`, all 1,471 on a server | See [structure-inventory.md](structure-inventory.md) for what they still lack |
| Template mod requirements | Replaced | `statusesAndConditions`, `replacementsArePlacedAndReported` | The old loader skipped a template if a mod was missing. Now rules pick a stand-in |
| Foundation, leveling, borders, blocks of the biome | Ported, tested | `foundationFillsTheGap`, `theLandRunsUpToTheWalls`, `SurroundingsGameTests` | |
| Survival construction, drafting station | Ported, tested | `siteTakesMaterialsAndNeverMakesTreasure`, `siteRespectsProtection`, client run, FTB Chunks claim on a server | The site takes materials while it builds; in 1.12 the station took them beforehand. A plan costs paper |
| Large buildings | New, tested | `overTimeGivesTheSameAsAtOnce`, a 4.2 million block island across a server restart | 1.12 placed everything in one tick |
| Gates and drawbridge | Ported, tested | `gatesBlockOpenAndBreak`, `drawbridgeCanBeWalkedOn`, `gatesTurnWithTheirBuilding`, `factionGatesKnowTheirFriends`, client run | See changes below. |
| Sound block | Ported | Conversion only; needs ears | What a player has already heard is forgotten when they leave |
| Advanced spawner | Ported, tested | `EncounterGameTests`, also in the 153-jar server | Old settings work unchanged; datapack encounters add the rest. Settings screen and `/aw encounter` |
| Loot chest, basket, urn, gravestone, coffins | Ported, tested | `EncounterGameTests`, client run | Per-player loot, refill, Lootr handover |
| Furniture, flags, totems, coins | Ported, tested | Client run, `statuesAndStakesKeepTheirFigures` | Statues can show any creature |
| Taking a building | Ported, tested | `EncounterGameTests` | Flag, defenders, thresholds in the config |
| Territories, buildings in new land, slopes, islands | Ported, tested | `WorldgenGameTests`, a new world with all 1,471 buildings (T-62, T-64). Not yet: no monsters, biome and blocks of the place |
| The default pack of buildings | Ported, tested | All 1,471 in the jar, on by default, with a setting for each pack and category. [Building packs](wiki/Building-Packs.md), `LibraryGameTests` |
| No monsters in buildings, blocks of the biome, change of biome | Ported, tested | Decisions 163 to 166, `SurroundingsGameTests` |
| Settings for new land in the scanner | Ported, tested | One window instead of four; without the list of mods |
| Towns | Ported, tested | All ten kinds, `TownGameTests`, a new world (T-72, T-73). Files: `aw_towns`; `.awt` files can be converted |

### Deliberate changes to gates

- **A gate belongs to its faction.** It opens for friends of the faction and for whoever has taken the building. In 1.12 nobody but creative players could use it.
- **Guards open their own gates** and close them again (`gates.guards_open_gates`).
- **Seven items instead of one with numbers.** Click two corners; the second click builds. In 1.12 a third click did.
- Sneaking with an empty hand takes one's own gate down. In 1.12 its screen had a button. Operators in creative mode still get a screen that way.

## NPCs

| Feature | State | Notes |
|---|---|---|
| 44 factions, 15 roles, equipment, skins, voices, standings | Ported, tested | Datapack files. `archerShootsAndPriestHeals`, `enemiesFightAndFriendsDoNot`, client pictures |
| Better Combat (new) | Ported, tested | Code of Bannerhost. `CombatGameTests` with and without it, and pictures of an NPC next to a player doing the same swing | With bendy-lib, held items may not follow bent elbows |
| Spellcasters | Ported, tested | Iron's Spells 'n Spellbooks or Spell Engine when installed. `spellcasterUsesIronsSpells`, `SpellGameTests` |
| Trading with faction traders, 132 trade lists, changing offers in creative mode | Ported, tested | `TradeGameTests`, client run with the mouse. Two real clients at one trader: not tested | Lists are datapack files |
| Bard songs, instruments | Ported, tested | `BardGameTests`, client run |
| Siege engines | Not started | M7 |
| Hired soldiers, workers, priests: contract, equipment, levels, food, patrol and upkeep orders, command baton, medics, engineers and commanders | Ported, tested | `HiredGameTests`, client run. Engineers wait for siege engines (M7) |
| Town hall: stores, alarm, the dead, revival | Ported, tested | Territories and towns stand above |
| Permanent identity of hired people, list of the baton's group | New, tested | Not in 1.12.2, where the baton forgot people who were packed up or revived. [hired-people.md](hired-people.md), `PersonGameTests` |
| Orders to hired soldiers by other mods | New, tested | Not in 1.12.2. [hired-people.md](hired-people.md#orders-to-soldiers), `OrdersGameTests` |
| Quarry, its upgrades, chunk loaders and their upgrades | Ported, tested | `QuarryGameTests`, client run, restart |
| Animal farm, fish farm | Ported, tested | `LivestockGameTests`, client run. Animals of Livestock Overhaul too |
| Tree farm, fruit farm | Ported, tested | `OrchardGameTests`, client run, `OtherModsGameTests` |
| Crop farm; workers at work sites; work orders; upgrades for size, tools and enchanted tools; machine parts | Ported, tested | `WorkGameTests`, client run. Driving sites by torque: M4 |
| Teams and claims | New, tested | [faction-integrations.md](faction-integrations.md). 1.12.2 knew teams of the scoreboard and FTB, but no claims |
| Skins of players by name | Ported, tested | `looksAreChosen`, client run `books` with a player who is there. Looking up others needs Mojang, which the test machine cannot reach |
| Traders and couriers of players; work, trade and routing orders | Ported, tested | M3b, M4 |
| Bards of players | Ported, tested | As above |
| Siege engineers of players | Not started | M7 |

## Automation

Compared with the 26 blocks and the items of 1.12.2 on 2027-01-01. Details of each in the [wiki](wiki/Home.md).

| Feature | State | Evidence | Notes |
|---|---|---|---|
| Crop farm | Ported, tested | `farmTillsPlantsAndHarvests`, `specialCrops`, T-47 | Farming files for other mods |
| Tree farm, fruit farm | Ported, tested | `OrchardGameTests`, T-47 | Dynamic Trees too |
| Animal farm, fish farm | Ported, tested | `LivestockGameTests`, T-43 | |
| Quarry | Ported, tested | `quarryDigsWhatItsToolsCan`, `quarryWaitsForRoomAndGoesOn` | |
| Work, energy, areas, sides, upgrades | Ported, tested | `WorkGameTests`, `WorkEnergyGameTests` | Tool upgrades save what was meant, decision 90 |
| Warehouse: control, storage, interface, crafting station, stock viewer, stock linker | Ported, tested | `WarehouseGameTests`, client run `machines` | |
| Auto crafting table | Ported, tested | `automaticCrafting`, `automaticCraftingMakesWhatWasChosen` | |
| Mailboxes, couriers, traders of players | Ported, tested | `CourierGameTests` | |
| Torque: shafts, junctions, distributors, flywheels | Ported, tested | `TorqueGameTests`, client run `machines` | |
| Generators: hand crank, Stirling, water wheel, windmill | Ported, tested | `stirlingEnginesDriveSites`, `waterWheelsNeedWater`, `windmillsNeedWholeSails` | |
| Redstone Flux | Ported, tested | `forgeEnergyIsNeverFree` | As Forge Energy |
| Chunk loaders | Ported, tested | `chunksAreKeptAndLetGo` | |

## Vehicles

| Feature | State | Tests | Notes |
|---|---|---|---|
| 21 vehicles in five materials | Ported, tested | `allOfOldVehiclesAreThere`, client run `vehicles` | Datapack files, models in resource packs |
| Driving on land and water, tearing up grass | Ported, tested | `speedsAreThoseOfOld`, `playersDrive`, `boatsFloat` | The server moves; 1.12.2 let any client steer |
| Window, bays, storage, packing up, setting up | Ported, tested | `bayTakesWhatBelongsThere`, `nothingIsLost` | Storage in pages instead of a scroll bar |
| 51 kinds of ammunition | Ported, tested | `shotsDoWhatTheyDidWhereTheyMay`, `someShotsAreMany` | Datapack files; any item can be one |
| Aiming by look and keys, overlay, choosing ammunition | Ported, tested | `shotsFlyAsFarAsOnceUponATime`, `ballistaHitsWhatItAimsAt`, client run `vehicles` | |
| Upgrades and armor | Ported, tested | `bayTakesWhatBelongsThere`, `speedsAreThoseOfOld` | Accuracy adds 3 in 100, see decision 210 |
| Battering ram | Ported, tested | `ramsBreakDoors` | Breaks blocks now, decision 214 |
| Siege engineers, hired and of factions | Ported, tested | `engineersOfFactionsManTheirEngines`, `hiredEngineersObey` | |
| Vehicles in old buildings | Ported, tested | `enginesOfOldBuildingsAreKnown` | All 438 |
| Parts and recipes | Ported, tested | `placesMayPaySeveral` | 186 at the bench, 4 in the furnace, 1 for the engineer |
| Path finder for vehicles | Replaced | | Nothing in 1.12.2 used it, and nothing does here |

## Behaviour this fork added (since upstream `446b7db2c`)

1,590 files changed: 55 Java files (2 new), and 1,494 template files, nearly all renames. These must survive the port:

| Fork feature | Where | State |
|---|---|---|
| NPC dialogue, including lizardmen | `NPCDialogue`, `dialogue.json` | Ported, tested (M5-1) |
| Five factions neutral by default, friendlier behaviour | `factions.json`, `NpcFaction` | Standings ported as data; the rest of the behaviour is not compared yet |
| Nemesis factions | `AWCoreStatics`, `NpcFaction` | Ported, tested (M5-1) |
| Stealth: sneaking, invisibility and cover shorten detection | `AWCoreStatics`, `NpcFaction` | Ported, tested (M5-1) |
| Protected faction chests, stealing when unwatched, highlighted witnesses | `ConquerHelper`, `EventHandler` | Ported, tested: `PropertyGameTests` |
| Slow mining in faction buildings (`block_protection`) | `AWCoreStatics`, `EventHandler` | Ported, tested: `PropertyGameTests`, client run |
| `mob_replacement` for missing creatures | `AWCoreStatics`, `SpawnerSettings` | Replaced by the datapack rules |
| Claiming structures with few defenders left | `ConquerHelper` | Ported, tested |
| Faction blacklist for generation | `TerritoryManager` | Ported: `worldgen.disabled_territories` |
| Configurable vehicle upgrades and armor | `UpgradeRegistry`, `ArmorRegistry` | Replaced by datapack files: `aw_vehicle_upgrades` |
| NPCs keep equipment; combat NPCs without food | `NpcPlayerOwned`, `NpcCombat` | Ported, tested: `nothingIsLostOrDoubledInDeath` |
| Move orders come first | `NpcPlayerOwned` | Ported, tested: `moveOrdersComeFirst` |
| Demons immune to fire | `NpcFaction` | Ported (M2d) |
| Lava structures, bad template handling | `StructureValidatorLava`, `TemplateLoader` | Ported, tested: `WorldgenGameTests`, T-62 |
| Quarry fires harvest events | `WorkSiteQuarry` | Ported, tested |

## Legacy integrations

| 1.12 integration | Finding | Port |
|---|---|---|
| FTBLib teams | Membership, ally and team ID only; no claims | FTB Teams 2001.3.2 has all three. FTB Chunks permissions are new work |
| JEI | Client could send any recipe; server did not recheck research | Done, with server checks |
| RedstoneFlux | Pushes torque out at 10 RF each; zero or less disables it | Forge Energy bridge in M4 |
| BuildCraft | Only a load-order hint in `AncientWarfareAutomation`. No behaviour | Nothing to port |
| AgriCraft | Not in the pack | Data-driven crops; no direct replacement tested |
| Twilight Forest | Work time is day tick 0 to 11,999 of 24,000 | Dimension schedule in M3. The dimension's sky is fixed at 13000, so the rule must use the day counter |
| Epic Siege Mod | One AI class check for hostility. Not in the pack | Hostility tags and rules |
| Electroblob's Wizardry | One caster NPC, its spell AI, and ally events | Replaced, not identical: Iron's Spells 'n Spellbooks first, Spell Engine second. Both tested on 1.21.1; `irons_artifice` is a different mod |

## Data still to convert

- **Settings:** 163 rows in `config-map.csv`, each open one with its milestone; the count is in [MASTER_ROADMAP.md](MASTER_ROADMAP.md). In 1.12, two pairs of vehicle health settings share a key (`vehicle_ballista_health`, `vehicle_catapult_health`), so the boats could never be set separately.
- **Templates:** all 1,471 are listed in `template-inventory.csv` with size, territory and the other mods they need.
- **Loot:** 36 compatibility chest tables are ported. What they name of missing mods has stand-ins.

## Another port to know about

*Ancient Warfare 2: Remastered* is a separate port with the same mod ID. Never enable both. What it is, and how it differs, is in [remaster-comparison.md](remaster-comparison.md).
