# Buildings that come by themselves

When new land is made, Ancient Warfare puts buildings into it: farms and castles of factions, ruins, lairs, islands. All 1,471 buildings of 1.12.2 come with the mod; 924 of them come by themselves. [Building packs](Building-Packs.md) says how to leave some out, make some rarer or add others.

**Territories.** Land belongs to somebody. A territory lies in biomes its buildings are made for and is up to 23 chunks from its middle to its edge. Every chunk adds to what it may build; large buildings cost more and stand near the middle. Stand somewhere and use `/aw worldgen here`.

**Where.** A building looks for ground that suits it. Around it the land is sloped, trees in the way go. It keeps clear of other buildings, villages and rivers, and of 400 blocks around the beginning of the world. A moment may pass between new land and its building.

**What belongs to it.** Many buildings let no monsters appear inside until they are taken. Some are built from the wood or stone of their biome, and some bring a biome of their own.

## For server owners

Settings are under `worldgen` in `ancientwarfare-structure-server.toml`, see [Configuration](Configuration.md). A world made without structures gets none.

| Command | |
|---|---|
| `/aw worldgen list` | Territories and how many buildings each has |
| `/aw worldgen here` | Whose land this is and how much of its budget is spent |
| `/aw worldgen stats` | What was built since the server started, and why the rest was not |
| `/aw worldgen build <building> <pos>` | Tries one there, with everything but dice and budget. Without taking it back: use a copy of your world |

Old worlds get buildings too, but only in chunks nobody has been to. Who wants none there sets `worldgen.enabled = false` before opening the world. Tools that make land in advance work too.

## For authors of datapacks

[`worldgen` in the file of a building](../datapack-reference.md#worldgen-in-a-building) and [`aw_territories`](../datapack-reference.md#datanamespaceaw_territoriesnamejson), [`aw_biome_blocks`](../datapack-reference.md#datanamespaceaw_biome_blocksnamejson). The structure scanner writes the first for you: **In the world...** The block tags `ancientwarfarestructure:worldgen_soil` (what a building may stand on) and `worldgen_cover` (what does not count as ground, such as trees) can be added to. Biomes of 1.12.2 are the biome tags `ancientwarfare:legacy/<mod>/<biome>`.
