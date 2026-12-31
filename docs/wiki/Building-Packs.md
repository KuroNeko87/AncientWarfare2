# Building packs

Ancient Warfare brings all 1,471 buildings of 1.12.2, in 96 packs and 10 categories. All are switched on. 924 of them come into new land [by themselves](World-Generation.md), the others are parts of towns or were never meant to. Every single one is listed in [structure-library.csv](../structure-library.csv). This page is written by `tools/library_reference.py`.

Most were built by Mohawky, the others by many builders who allowed their use in this mod: [who they are](../structure-credits.md).

## Choosing

Everything is in `config/ancientwarfare-library-common.toml`, one file for all worlds of the game or server. `/aw structure packs` shows what is used.

| I want | Setting | From when |
|---|---|---|
| none of these buildings | `library.use_built_in_packs = false` | `/reload`, or loading a world |
| no towers, ships, … at all | `library.categories.<category> = false` | the same |
| not this pack | `library.packs.<category>.<pack> = false` | the same |
| not these buildings | `library.excluded_structures = ["ancientwarfare:awtribal_kong/some_name", "*dragon*"]` | the same |
| not a pack somebody else made | `library.disabled_other_packs = ["namespace:pack"]` | the same |
| a category or pack more or less often | `frequency.categories.<category>`, `frequency.packs.<category>.<pack>`: 2 is twice as often as others that could stand there, 0 never | at once |
| one building, or a pack of others, more or less often | `frequency.others = ["namespace:pack=0.5", "ancientwarfare:pack/name=3"]` | at once |
| more or fewer buildings of a faction | `frequency.territories = ["empire=0.5"]` | at once |
| more or fewer buildings altogether | `worldgen.generation_chance` in `ancientwarfare-structure-server.toml` | at once |

**No setting here needs a restart of the game.**

**Worlds you have already.** Settings only count for land that is new. Buildings that stand stay as they are, also those of packs you switch off, and what was being built is finished. The ids of buildings do not depend on settings or categories and will not change. A pack that is off is not opened, takes no memory and is not thought of when land is made; its buildings are not offered in lists either.

**Frequency 0 or off?** With frequency 0 a building does not come by itself, but can still be placed and built. Off, it is gone from the lists.

## Adding packs

Put a datapack, as folder or zip with its `pack.mcmeta`, into `config/ancientwarfare/structure_packs/`. It is there in every world, old and new, without touching the worlds: made for modpacks. An ordinary datapack in a world works the same. How to write one: [for authors](../building-authoring.md#a-pack-of-your-own). In 1.12.2 the folder was `config/ancientwarfare/structures/included`, with `.aws` files; [convert](../building-authoring.md#commands) these.

A datapack can also replace one of the buildings below: with a file of the same id it comes first.

## The packs

Come by themselves: how many of the pack do. Plans: how many players can draw at a drafting station and build. Territories: whose land they stand in; "any" stands anywhere.

### `mod_lairs`

Made for creatures of other mods of 1.12.2, which is why the packs have their names. In 1.12.2 they came only with those mods. Here stand-ins live in them, see [replacement rules](../datapack-reference.md). 10 packs, 109 buildings. Folders in 1.12.2: `Mod…`

| Pack | Buildings | Come by themselves | Plans | Territories |
|---|---|---|---|---|
| `mod_dungeon_mobs_lairs` | 3 | 3 | 0 | dungeon, jungleruins, ruins |
| `mod_electroblobs_towers` | 25 | 25 | 0 | desertruins, dungeon, empire, magical, malice, minossian, norska, oceansearocks, ruins, swampruins, undead |
| `mod_fish_undead_rising` | 2 | 2 | 0 | coven, dungeon |
| `mod_grimoire_of_gaia_goblins` | 6 | 6 | 0 | goblin |
| `mod_grimoire_of_gaia_lairs` | 25 | 25 | 0 | any, beachruins, dungeon, magical, malice, minossian, ruins, swampruins, undead, vampire, zimba |
| `mod_grimoire_of_gaia_orcs` | 3 | 3 | 0 | ruins |
| `mod_ice_fire_lairs` | 29 | 29 | 0 | beachruins, desertruins, dungeon, icelord, norska, ruins, swampruins |
| `mod_mowzies_mobs_boss_lairs` | 3 | 3 | 0 | coldruins, icelord, ruins |
| `mod_primitive_mobs_lairs` | 12 | 12 | 0 | any, dungeon, ruins, swampruins |
| `mod_rats_lairs` | 1 | 1 | 0 | empire |

### `monsters`

Dungeons and lairs of ordinary monsters. 2 packs, 27 buildings. Folders in 1.12.2: `Monster…`

| Pack | Buildings | Come by themselves | Plans | Territories |
|---|---|---|---|---|
| `monster_dungeons_and_lairs` | 6 | 6 | 0 | beachruins, dungeon, ishtari, minossian |
| `monster_natural_lairs` | 21 | 21 | 0 | any, buffloka, dungeon, icelord, malice, ruins, swampruins |

### `nations`

Castles, villages, farms and camps of the great factions. 16 packs, 326 buildings. Folders in 1.12.2: `AWNation…`

| Pack | Buildings | Come by themselves | Plans | Territories |
|---|---|---|---|---|
| `awnation_coven` | 18 | 18 | 0 | any, coven, dungeon, empire, nogg |
| `awnation_dwarf` | 18 | 18 | 0 | dwarf |
| `awnation_elf` | 1 | 1 | 0 | elf |
| `awnation_empire` | 66 | 64 | 0 | any, empire |
| `awnation_empire_coastal` | 7 | 7 | 0 | empirecoastal |
| `awnation_empire_mod` | 27 | 27 | 0 | empire |
| `awnation_guild_merchant` | 3 | 3 | 0 | beachruins, guild, nogg |
| `awnation_nogg` | 49 | 49 | 0 | any, nogg |
| `awnation_nogg_coastal` | 6 | 6 | 0 | noggcoastal |
| `awnation_nogg_mod` | 27 | 27 | 0 | nogg |
| `awnation_norska` | 37 | 37 | 0 | norska |
| `awnation_norska_coastal` | 7 | 7 | 0 | norska, norskacoastal |
| `awnation_reiksgard` | 1 | 1 | 0 | reiksgard |
| `awnation_sarkonid` | 25 | 25 | 0 | sarkonid |
| `awnation_witchbane` | 9 | 9 | 0 | empire, empirecrusader |
| `awnation_xoltec` | 25 | 25 | 0 | xoltec |

### `ocean`

Islands, ships, what lies on the sea floor. 3 packs, 185 buildings. Folders in 1.12.2: `Ocean…`

| Pack | Buildings | Come by themselves | Plans | Territories |
|---|---|---|---|---|
| `ocean_generic` | 16 | 16 | 0 | oceanopen |
| `ocean_islands` | 156 | 156 | 0 | birchforest, oceanbirchforest, oceancastaway, oceancold, oceanforest, oceanforestandplains, oceanforestspires, oceanjungle, oceanjungleflat, oceanmountain, oceanplains, oceanrocky, oceansavanna, oceansbirchforest, oceansearocks, oceansjungleflat, oceanswampy |
| `ocean_ships` | 13 | 13 | 0 | any, empirecoastal, oceancold, oceanplains, oceanrocky, oceansavanna |

### `powers`

Seats of the powers: undead, demons, wizards, vampires. 9 packs, 61 buildings. Folders in 1.12.2: `AWPower…`

| Pack | Buildings | Come by themselves | Plans | Territories |
|---|---|---|---|---|
| `awpower_archivist` | 2 | 2 | 0 | empirecrusader, minossian |
| `awpowers_demon` | 6 | 6 | 0 | any, demon |
| `awpowers_guardian` | 9 | 9 | 0 | any, beachruins, guardians, ruins |
| `awpowers_icelord` | 3 | 3 | 0 | icelord |
| `awpowers_ishtari` | 4 | 4 | 0 | desertruins |
| `awpowers_malice` | 14 | 14 | 0 | malice, ruins, swampruins |
| `awpowers_undead` | 18 | 18 | 0 | icelord, ruins, undead |
| `awpowers_vampire` | 4 | 4 | 0 | any, vampire |
| `awpowers_wizardly` | 1 | 1 | 0 | guardians |

### `ruins`

Ruins in deserts and swamps. 3 packs, 15 buildings. Folders in 1.12.2: `Ruins…`

| Pack | Buildings | Come by themselves | Plans | Territories |
|---|---|---|---|---|
| `ruins_desert` | 1 | 1 | 0 | any |
| `ruins_swamps` | 10 | 10 | 0 | beachruins, ruins |
| `ruins_with_mobs` | 4 | 4 | 0 | beachruins, ruins |

### `survival`

Huts, bridges, balloons, airships. 5 packs, 90 buildings. Folders in 1.12.2: `Survival…`

| Pack | Buildings | Come by themselves | Plans | Territories |
|---|---|---|---|---|
| `survival_airships` | 8 | 0 | 8 |  |
| `survival_balloons` | 11 | 0 | 11 |  |
| `survival_bridges` | 17 | 0 | 17 |  |
| `survival_ground_fills` | 12 | 0 | 12 |  |
| `survival_structures` | 42 | 0 | 42 |  |

### `towns`

Houses, walls and squares that towns are made of. Until there are towns they only come by themselves where the table says so, but can be placed and built. 27 packs, 454 buildings. Folders in 1.12.2: `towns/…`

| Pack | Buildings | Come by themselves | Plans | Territories |
|---|---|---|---|---|
| `town_cosmetic_empire` | 11 | 0 | 0 |  |
| `town_cosmetic_generic` | 25 | 0 | 0 |  |
| `town_cosmetic_nogg` | 5 | 0 | 0 |  |
| `town_cosmetic_norska` | 6 | 0 | 0 |  |
| `town_cosmetic_sarkonid` | 24 | 0 | 0 |  |
| `town_cosmetic_undead` | 14 | 0 | 0 |  |
| `town_house_empire` | 19 | 0 | 0 |  |
| `town_house_nogg` | 25 | 0 | 0 |  |
| `town_house_norska` | 7 | 0 | 0 |  |
| `town_house_sarkonid` | 17 | 0 | 0 |  |
| `town_house_undead` | 58 | 0 | 0 |  |
| `town_structures_empire` | 79 | 1 | 0 | any |
| `town_structures_nogg` | 35 | 0 | 0 |  |
| `town_structures_norska` | 53 | 0 | 0 |  |
| `town_structures_sarkonid` | 5 | 0 | 0 |  |
| `town_structures_undead` | 11 | 0 | 0 |  |
| `town_unique_empire` | 4 | 0 | 0 |  |
| `town_unique_nogg` | 2 | 0 | 0 |  |
| `town_unique_norska` | 1 | 0 | 0 |  |
| `town_unique_sarkonid` | 1 | 0 | 0 |  |
| `town_unique_undead` | 1 | 0 | 0 |  |
| `town_wall_empire` | 11 | 0 | 0 |  |
| `town_wall_nogg` | 11 | 0 | 0 |  |
| `town_wall_norska` | 6 | 0 | 0 |  |
| `town_wall_old` | 10 | 0 | 0 |  |
| `town_wall_sarkonid` | 7 | 0 | 0 |  |
| `town_wall_undead` | 6 | 0 | 0 |  |

### `tribes`

Camps and villages of the tribes. 20 packs, 202 buildings. Folders in 1.12.2: `AWTribal…`

| Pack | Buildings | Come by themselves | Plans | Territories |
|---|---|---|---|---|
| `awtribal_barbarian` | 14 | 14 | 0 | barbarian |
| `awtribal_brigand` | 16 | 16 | 0 | brigand, nogg, ruins |
| `awtribal_buffloka_forest` | 7 | 7 | 0 | bufflokaforest, bufflokaplains |
| `awtribal_buffloka_plains` | 12 | 12 | 0 | bufflokaplains |
| `awtribal_ent` | 1 | 1 | 0 | ent |
| `awtribal_giant` | 8 | 8 | 0 | any, ruins |
| `awtribal_gnome` | 4 | 4 | 0 | gnome |
| `awtribal_gremlin` | 1 | 1 | 0 | nogg |
| `awtribal_hobbit` | 1 | 1 | 0 | hobbit |
| `awtribal_kong` | 23 | 23 | 0 | kong |
| `awtribal_lizardman` | 13 | 13 | 0 | jungleruins, lizardmantribal |
| `awtribal_minossian` | 20 | 20 | 0 | minossian |
| `awtribal_orc_forest` | 11 | 11 | 0 | orcforest |
| `awtribal_orc_ruined` | 13 | 13 | 0 | mesaruins, orc, orcruined, ruins |
| `awtribal_pirate` | 15 | 13 | 0 | any, piratecoastal, rocky |
| `awtribal_rakshasa` | 1 | 1 | 0 | rakshasa |
| `awtribal_sealsker` | 10 | 10 | 1 | sealsker |
| `awtribal_smingol` | 7 | 7 | 0 | smingol |
| `awtribal_vyncan_jungle` | 11 | 11 | 0 | vyncanjungle |
| `awtribal_zimba` | 14 | 14 | 0 | zimba |

### `wonders`

Very large and very rare. 1 pack, 2 buildings. Folders in 1.12.2: `AWWonders`

| Pack | Buildings | Come by themselves | Plans | Territories |
|---|---|---|---|---|
| `awwonders` | 2 | 2 | 0 | beachruins |
