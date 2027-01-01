# M6a: the living world

Checked against [the plan](../plans/M6a.md) on 2026-12-31. Build 3.0.0-alpha.13.

**Result: verified by automated tests on Linux (T-76). Windows follows at the checkpoint. Not yet played by a person.**

## What a player can do now

| | |
|---|---|
| Walk through land that belongs to somebody | Territories of factions, and of ruins, seas and lairs, each in its biomes |
| Find buildings nobody has placed | Farms, castles, ruins, ships, islands: 924 of the 1,471 buildings of 1.12.2 come by themselves, on eight kinds of terrain, with slopes |
| Find towns | Empire, Norska, Nogg and Sarkonid, walled and open, and graveyards of the undead |
| Be safe from monsters where others live | Until the building is taken |
| Choose the buildings | Everything is in the mod and on. Packs, categories, single buildings and kinds of towns can be switched off or made rarer; packs of others added |

How it works is in the wiki: [World generation](../wiki/World-Generation.md), [Building packs](../wiki/Building-Packs.md).

## Cases of the plan

| # | Case | Evidence |
|---|---|---|
| G1, G2 | Territories, slopes, eight kinds of terrain | `WorldgenGameTests`, T-61 |
| G3 | A new world with all buildings | T-62, T-64, T-66, and the walk, T-74 |
| G4 | Towns | `TownGameTests`, T-72, T-73, the client script V4 |
| G5 | No monsters, biome and blocks | `SurroundingsGameTests` |
| G6 | The library | `LibraryGameTests`, T-63, T-64 |

For other mods, the public interfaces asked for by the bridge to Bannerhost: `HiredOrders`, `HiredPeople.whereabouts`, `FactionPeople`, `OtherPeople` (T-68 to T-71).

## The walk (M6a-6)

Seed 12345, the usual settings, finished jar on a dedicated server with two cores and 2.8 GB, 2026-12-31. Land from x 512 to 3,583 and z -1,792 to -512, square by square, each let go again; the server stopped and started in the middle.

| | |
|---|---|
| New chunks | 13,356 |
| Buildings standing | 140, one for about 95 chunks. 977 chunks were chosen by the dice |
| Towns | None on this stretch. 1,600 chunks were tried, 167 of them too hilly, the others not in the land of a people with towns. By the survey (T-73) about one could be expected here |
| Most frequent reasons against a building | The same stands nearby, the territory has enough, too steep |
| Longest step of a building | 251 ms, once; of a town's search 25 ms |
| Ticks afterwards, nobody there | 0.3 ms on average |
| Memory in use | 231 MB in the middle, 200 MB at the end: nothing piles up |
| Stop in the middle | 0.7 seconds, and building went on after it |
| In the log | Four times an item of the vehicles, which come with M7 (`ancientwarfarevehicle:spawner`). Nothing else from this mod. "Can't keep up" comes from `forceload`, which makes 256 chunks at once |

## Changed against 1.12.2

In [CHANGES.md](../../CHANGES.md) and the [plan](../plans/M6a.md#corrections), with the reasons in decisions 146 to 181. What a player notices: villages of the game are left alone; the same seed gives the same land; taking one building of a town does not take the town.

## Findings, all corrected

| | |
|---|---|
| A town that came by itself waited for its land for ever: the search gave back the chunks the town had just asked for | Found on a finished server, not by the game test, which starts towns by hand |
| Single buildings of new land dropped a chunk they shared with the next step or the next building, and then waited a minute | The same mistake, since M6a-2 |
| Closing a world while buildings were pending could hang for ever, in every build since M6a-2 | The worst finding of this milestone, BUG-M6A-01. Seen because the walk stops a server in the middle |
| A soldier with a raised shield whose enemy was suddenly gone stopped the server, in 12.2 | BUG-M6A-02, made by our own change for the bridge |
| Single buildings took the wide land before a town was tried | They wait (decision 178) |
| Books with enchantments nobody can name were lost with the enchantment | Decision 179 |

## Left open

- A look in game: new land, a town, a building being taken.
- Three buildings that the town files of 1.12.2 name exist nowhere: `SarkonidTownGenBank`, `NoggTownGenRuinedHouse`, `NorskaTownGenTavernTheRagnorok`.
- In the smallest towns some halls find no room, as in 1.12.2. The log names them.
- Two extras that 1.12.2 never had moved to M6b, because the towns did not need them: more kinds of building markers (W-097), and replacement rules for pieces that vanilla places itself (W-098).
- Which creatures of other mods stand in for those of 1.12.2 is M6b.
