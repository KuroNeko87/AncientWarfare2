# Performance baseline

Measured on 2026-12-29 on a dedicated server with 151 of the pack's jars plus Ancient Warfare and its tests, 5 GB heap, in a cloud container that is slower than a gaming PC. Flat world, natural spawning off, 2,209 chunks kept loaded. Times are for a whole server tick; 50 ms is the limit for 20 ticks a second. Compare runs with each other, not with your PC.

| Situation | Mean | Median | 95 % | Entities | Faction NPCs |
|---|---|---|---|---|---|
| Empty world, nobody on | 3.8 ms | 1.8 ms | 4.2 ms | 0 | 0 |
| *Empire village and earl's castle* placed (1.0 million blocks, 411 spawners), nobody near | 5.3 ms | 5.1 ms | 8.3 ms | 35 | 7 |
| The same with four players inside | 14.3 ms | 13.6 ms | 22.4 ms | 131 | 24 |
| 200 soldiers of two hostile factions summoned at once, four players on | 35.7 ms | 34.4 ms | 55.6 ms | 368 | 142 |
| The same a minute later | 19.7 ms | 17.6 ms | 27.0 ms | 306 | 86 |

With alpha 2, whose NPCs swing weapons with Better Combat, on the same server without a castle and without players:

| Situation | Mean | Median | 95 % | Entities | Faction NPCs |
|---|---|---|---|---|---|
| 100 soldiers of the Empire against 100 orcs, first 15 seconds | 8.4 ms | 5.1 ms | 25.9 ms | 136 | 80 left |
| The next 15 seconds | 4.8 ms | 4.5 ms | 5.9 ms | 136 | 80 |

This is not the same scene as above, so the numbers cannot be compared with it. They show that the new combat stays far from the limit.

What it says:

- Sleeping spawners cost little. 411 of them with nobody near are within 3.5 ms of an empty world, and that includes everything else in the building.
- A large battle is expensive. 142 fighting NPCs bring this machine near its limit. NPC targeting is the first thing to look at if sieges become common.
- Placing the castle over time took 15 seconds at the default 4,096 blocks a tick. The largest single tick was not recorded.

Not measured: a client, the full pack, several settlements at once, normal terrain, workers and vehicles (not ported).

To repeat: `gradlew gametestJar`, put both jars on a server, then `/awtest player <pos>` for a stand-in player and `/awtest measure <ticks> <name>`. The result is printed in the log.

## The library of buildings, on 1.21.1

Measured on 2026-12-31 on a dedicated server with nothing but Ancient Warfare, 4 GB heap, two cores, after alpha 12. "Without" is the same code without the library in the jar. "Partly" has `towns`, `ocean` and `mod_lairs` off, about half of all buildings.

| | Without | All | Partly | All off |
|---|---|---|---|---|
| Jar | 42.4 MB | 57.8 MB | 57.8 MB | 57.8 MB |
| Start to "Done", mean of four | 11.4 s | 12.0 s | 12.0 s | 11.4 s |
| from and to | 11.0 to 11.7 s | 10.2 to 13.1 s | 11.6 to 12.4 s | 10.4 to 12.7 s |
| Heap afterwards, cleaned | 159 MB | 164 MB | 162 MB | 160 MB |
| `/reload`, mean of twelve | 0.70 s | 0.79 s | 0.74 s | 0.75 s |
| 4,096 new chunks, nobody near | 305 s | 241 s | 237 s | |

- **Start and reload:** differences are smaller than from one start to the next. Only descriptions are read, 1 MB of text; blocks are read when a building is considered or built.
- **Memory:** 5 MB for all descriptions. The building read last stays in memory while there is room.
- **New land:** choosing costs nothing that can be measured. That the run without the library was slower is chance, probably other work on the same machine; it was measured once.
- **Building:** with the land kept loaded, 4,491 new chunks brought 32 buildings; the longest single step took 80 ms (199 ms with the datapack of ordinary structure files before). Afterwards a tick took 23 to 29 ms on average with 4,096 chunks held loaded; how much of it is the buildings was not separated.
- **Waiting buildings** keep their surroundings loaded, at most three and the next place: about 45 MB. On a server without players they wait until somebody comes. It does not grow with the land.

Not measured: with the pack, a client, a slow disk.
