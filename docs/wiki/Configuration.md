# Configuration

Every setting of the mod with its default, written by `tools/config_reference.py` from the files that the mod makes. All files are in `config/`. Those with `server` count for everybody on a server, and a world can have its own copy in `serverconfig/`; those with `client` are each player's own. The one with `common` is for the whole game or server, whatever the world.

**When a change counts.** Within a moment of saving the file, or the copy in the `serverconfig/` of the world if there is one. Exception: `[library]` in `ancientwarfare-library-common.toml` waits for `/reload` or for the next time a world is loaded. What a setting gives a creature or a block when it is made counts for new ones. No setting needs a restart of the game.

A value that is out of range is put back to its default by NeoForge, with a line in the log. How work is paid for is explained on [Work sites](Work-Sites.md#what-work-costs).

## Core: research, work, integrations (server)

`ancientwarfare-core-server.toml`

| Setting | Default | |
|---|---|---|
| `research.use_research_system` | `true` | If false, gated recipes need no research and also work in a normal crafting table. Takes effect immediately. Default: true |
| `research.use_research_resources` | `true` | If false, starting research consumes no items. Takes effect immediately. Default: true |
| `research.energy_per_research_unit` | `1.0` | Energy (torque units) spent per tick of research progress. Default: 1.0 Range: 0.0 ~ 1600.0. |
| `research.research_per_tick` | `1.0` | Energy a Research Bench gains each tick for every player who has it open. 0 means only quills, workers and torque power it. Default: 1.0 Range: 0.0 ~ 100.0. |
| `manual.give_manual` | `true` | Who makes something of Ancient Warfare for the first time gets the manual, once. Default: true |
| `work.energy_per_work_unit` | `50.0` | Energy a work site gains from one use of a quill or hammer. Default: 50.0 Range: 0.0 ~ 1600.0. |
| **`[integrations]`** | | What this mod uses of others. AUTO: if it is installed. ON: the same, and a missing mod is reported as an error. OFF: never. /aw compat integrations shows what works and why not. Takes effect immediately. |
| `integrations.scoreboard_teams` | `"AUTO"` | Teams of the /team command count as teams. One of: AUTO, ON, OFF. |
| `integrations.ftb_teams` | `"AUTO"` | Members of an FTB team may command each other's people, allies are not attacked. One of: AUTO, ON, OFF. |
| `integrations.ftb_chunks` | `"AUTO"` | People and machines do in a claim only what the claim allows their owner. OFF while the mod is installed: people and machines touch no block at all, because nobody can say whose land it is. One of: AUTO, ON, OFF. |
| `integrations.open_parties` | `"AUTO"` | Parties and allied parties of Open Parties and Claims, like FTB Teams. One of: AUTO, ON, OFF. |
| `integrations.open_claims` | `"AUTO"` | Claims of Open Parties and Claims, like FTB Chunks. OFF while the mod is installed: people and machines touch no block at all, because nobody can say whose land it is. One of: AUTO, ON, OFF. |
| `integrations.better_combat` | `"AUTO"` | NPCs swing weapons with its animations, reach and pace. One of: AUTO, ON, OFF. |
| `integrations.irons_spells` | `"AUTO"` | Creatures and NPCs with spells cast them. One of: AUTO, ON, OFF. |
| `integrations.spell_engine` | `"AUTO"` | The same for the spells of Spell Engine and the mods built on it. Used where Iron's Spells has none. One of: AUTO, ON, OFF. |
| `integrations.lootr` | `"AUTO"` | Loot chests of buildings are handed to Lootr, and per-player loot follows it. One of: AUTO, ON, OFF. |
| `integrations.dynamic_trees` | `"AUTO"` | Tree farms fell its trees as a whole and plant its seeds, fruit farms pick its fruit. Off: they leave them alone. One of: AUTO, ON, OFF. |
| `integrations.serene_seasons` | `"AUTO"` | Work sites plant and fertilize only what grows in the season. One of: AUTO, ON, OFF. |

## Buildings (server)

`ancientwarfare-structure-server.toml`

| Setting | Default | |
|---|---|---|
| `authoring.max_volume` | `4000000` | Largest building, in blocks including air, that can be recorded, previewed or placed at once. Range: 1 ~ 64000000. |
| `authoring.permission_level` | `2` | Operator level needed to record, export, preview, place and undo buildings. Range: 1 ~ 4. |
| `authoring.blocks_per_tick` | `4096` | Blocks placed per tick while a large building goes up. Lower it if the server lags during placement. Range: 16 ~ 1000000. |
| `authoring.instant_volume` | `250000` | Buildings up to this many blocks (width x height x depth) are placed at once and can be undone. Larger ones go up over time. Range: 0 ~ 4000000. |
| `authoring.remember_large_buildings` | `10` | How many larger buildings per dimension can be taken back, also after a restart. What stood there before is kept in the world folder under data/ancientwarfare_undo. 0: none. Range: 0 ~ 1000. |
| `authoring.scanner_skipped_blocks` | `[]` | Blocks that are recorded as air when a building is exported, for example some that crash when they are copied. Ids, or patterns with *. |
| **`[gates]`** | | Gates |
| `gates.max_size` | `21` | Longest side of a gate that players may place. Range: 1 ~ 64. |
| `gates.guards_open_gates` | `true` | People of a faction open their own gates when they walk up to them, and close them behind them. Drawbridges only move for players and redstone. |
| `gates.health.vertical_wooden` | `80` |  Range: 1 ~ 100000. |
| `gates.health.vertical_iron` | `80` |  Range: 1 ~ 100000. |
| `gates.health.single_wood` | `80` |  Range: 1 ~ 100000. |
| `gates.health.single_iron` | `80` |  Range: 1 ~ 100000. |
| `gates.health.double_wood` | `80` |  Range: 1 ~ 100000. |
| `gates.health.double_iron` | `80` |  Range: 1 ~ 100000. |
| `gates.health.drawbridge` | `80` |  Range: 1 ~ 100000. |
| **`[construction]`** | | Building in survival, with materials. |
| `construction.ticks_per_block` | `5` | Ticks between two blocks of a construction site. Range: 1 ~ 1200. |
| `construction.free` | `false` | Construction sites need no materials. |
| `construction.clear_ground` | `true` | Construction sites dig away what is in the way. What they dig up drops. Off: they wait until a player has cleared the place. |
| **`[spawners]`** | | Advanced spawners. The defaults repeat 1.12.2. |
| `spawners.search_interval` | `5` | Ticks between searches for spawners near players. Range: 1 ~ 100. |
| `spawners.checks_per_tick` | `32` | Most spawners worked on per tick, per dimension. The rest wait for the next tick. Range: 1 ~ 10000. |
| `spawners.residents_range` | `40` | People who belong to a building, and come once, are there when a player is at least this near, in blocks, so that nobody sees them appear. Spawners with a larger range keep it. An ambush by enemies, with a range below 8, stays one. 0: as the buildings say, as in 1.12.2. Range: 0 ~ 128. |
| `spawners.spawns_per_tick` | `24` | Most creatures spawned per tick, per dimension. A single wave may go over it. Range: 1 ~ 10000. |
| `spawners.rearm_old_spawners` | `0` | Ticks until a used-up spawner of an old building starts again, except single guards. 0: never, as in 1.12.2. 24000 is one day. Spawners with an encounter file use the setting in that file. Range: > 0. |
| `spawners.extra_count_per_player` | `0.0` | Share of extra creatures per additional player nearby. 0.5 means half as many again. Single guards and bosses stay single. Range: 0.0 ~ 10.0. |
| `spawners.extra_health_per_player` | `0.0` | Share of extra health per additional player nearby. Range: 0.0 ~ 10.0. |
| `spawners.excluded_entities` | `[]` | Creatures that no spawner or trap may bring, and that the settings windows do not offer. Their spawners stay as they are. Ids, or patterns with *. To put another creature in their place use a replacement rule with "when_present". |
| `spawners.difficulty.easy_health` | `1.0` |  Range: 0.1 ~ 100.0. |
| `spawners.difficulty.easy_damage` | `1.0` |  Range: 0.0 ~ 100.0. |
| `spawners.difficulty.normal_health` | `1.0` |  Range: 0.1 ~ 100.0. |
| `spawners.difficulty.normal_damage` | `1.0` |  Range: 0.0 ~ 100.0. |
| `spawners.difficulty.hard_health` | `1.0` |  Range: 0.1 ~ 100.0. |
| `spawners.difficulty.hard_damage` | `1.0` |  Range: 0.0 ~ 100.0. |
| **`[conquest]`** | | Claiming a building. Each living defender and each unused spawner adds its resistance; the total must stay below the threshold. |
| `conquest.threshold` | `5` |  Range: 1 ~ 100000. |
| `conquest.normal` | `1` |  Range: 0 ~ 1000. |
| `conquest.elite` | `2` |  Range: 0 ~ 1000. |
| `conquest.boss` | `5` |  Range: 0 ~ 1000. |
| `conquest.spawner` | `1` | For each spawner of enemies that has not been used up, whatever would come out of it. An encounter file can set its own. Range: 0 ~ 1000. |
| `conquest.highlight_duration` | `6000` | How long those glow who keep you from taking a building or opening a chest, in ticks. 6000 is five minutes. Range: 0 ~ 1000000. |
| **`[property]`** | | What belongs to a building until somebody takes it at its flag. |
| `property.loot_chest_protection` | `true` | Containers that came with a building cannot simply be opened. |
| `property.allow_stealing` | `true` | On: they open while nobody of the building sees you. Off: only after the building is taken and nobody who fights is left. Means nothing without loot_chest_protection. |
| `property.block_protection` | `true` | Walls and loot containers of a building with a flag are slow to dig through. |
| `property.block_protection_multiplier` | `100.0` | How many times as long it takes. Range: 1.0 ~ 1000000.0. |
| `loot.per_player` | `"AUTO"` | AUTO: each player gets their own loot if Lootr is installed. One of: AUTO, ALWAYS, NEVER. |
| `loot.hand_chests_to_lootr` | `true` | Turn loot chests without traps or messages into vanilla chests when a building is placed, so that Lootr takes them over completely. |
| `loot.excluded_loot_tables` | `[]` | Loot tables that the settings window of a loot chest does not offer. Tables of blocks are never offered. Ids, or patterns with *. |
| `loot.traps` | `true` | Allow potion traps and creatures in loot containers. |
| **`[worldgen]`** | | Buildings that come into new land by themselves. Which, and where, is in their files. A world made without structures gets none. |
| `worldgen.enabled` | `true` | Off: nothing of Ancient Warfare comes into the world by itself. |
| `worldgen.buildings` | `true` | Single buildings. |
| `worldgen.generation_chance` | `0.075` | The chance that a building is tried in a new chunk. Most tries fail, because the ground does not suit it or its territory has enough already. Range: 0.0 ~ 1.0. |
| `worldgen.chunk_cluster_value` | `1.0` | How much a territory may build for each of its chunks. Every building has its price, the cluster_value in its file. Files of territories multiply this. Range: 0.0 ~ 1000.0. |
| `worldgen.towns` | `true` | Whole towns, with walls, streets and houses. What they are made of is in data/&lt;namespace>/aw_towns. |
| `worldgen.town_chance` | `0.125` | The chance that a town is tried in a new chunk. Few places are flat and wide enough, and town_distance keeps them apart, so far fewer come. Range: 0.0 ~ 1.0. |
| `worldgen.town_distance` | `1440` | From the middle of one town to the next, in blocks. Range: 0 ~ 1000000. |
| `worldgen.disabled_towns` | `[]` | Kinds of towns that never come. /aw worldgen towns names them. Ids, or patterns with *. |
| `worldgen.spawn_protection_radius` | `400` | No buildings this near to where the world begins, in blocks. Range: 0 ~ 1000000. |
| `worldgen.mod_distance_from_spawn` | `["iceandfire=1000", "ebwizardry=500"]` | How far from the beginning of the world buildings come that were made with things of a certain mod, as "mod=blocks". |
| `worldgen.disabled_territories` | `[]` | Territories that never come, with all their buildings. /aw worldgen list names them. |

## People (server)

`ancientwarfare-npc-server.toml`

| Setting | Default | |
|---|---|---|
| `npcs.dimensions_by_the_clock` | `["twilightforest:twilight_forest"]` | Dimensions where the sun stands still, but people go to bed by the clock of the overworld, as in 1.12.2 for the Twilight Forest. In all others without day and night, people work without sleep, in day and night shifts alike. |
| `npcs.vanilla_equipment_drop_chance` | `true` | NPCs drop what they carry as rarely as zombies do. Off: always. |
| `npcs.home_range` | `30` | How far NPCs go from the place where they came into the world. Range: 4 ~ 256. |
| `npcs.fight_creatures` | `true` | NPCs attack the creatures their faction dislikes (its "targets" tag), not only players and other factions. |
| `npcs.fight_other_factions` | `true` | NPCs attack members of enemy factions. |
| `npcs.demons_immune_to_fire` | `true` | Fire and lava do nothing to people of the demon faction. |
| `npcs.alarm_range` | `24` | Members of a faction within this range help one that is attacked. Range: 0 ~ 128. |
| `npcs.revenge_seconds` | `300` | How long a faction hunts a player who killed one of them nearby, whatever it thought of the player before. Range: 0 ~ 86400. |
| `npcs.better_combat_min_interval` | `20` | With Better Combat, an NPC waits at least this many ticks from one blow to the next, however fast its weapon is. 1: the pace of the weapon, 12 for a sword. Range: 1 ~ 200. |
| `npcs.better_combat_blocked_pause` | `10` | With Better Combat, an NPC whose blow is stopped by a shield needs this many ticks more before the next one. Better Combat keeps your shield down for most of the time after your own swing, so without this pause you could either block or strike, but not both. Range: 0 ~ 200. |
| `npcs.better_combat_min_windup` | `8` | With Better Combat, a blow of an NPC lands at least this many ticks after it starts. A shield needs 5 ticks to work, so with 8 you can still raise it when you see the blow coming. Range: 1 ~ 100. |
| `npcs.melee_reach_modifier` | `0.0` | Added to the reach of NPCs in hand-to-hand combat, in blocks. Range: -10.0 ~ 10.0. |
| `npcs.archer_range` | `60.0` | From how far archers shoot, in blocks, also those of players. They have to notice somebody first, most of them at 35. Range: 4.0 ~ 128.0. |
| `npcs.mounted_archer_range` | `60.0` | The same for archers on horses. Range: 4.0 ~ 128.0. |
| `npcs.archer_spread` | `1.0` | How far the arrows of factions go astray. 0: every arrow flies as aimed, 1: as in 1.12.2, 6: like those of a skeleton in normal difficulty. Hired archers get better with their level. Range: 0.0 ~ 30.0. |
| `npcs.creatures_attack_npcs` | `true` | Creatures that attack players on sight also attack NPCs who would fight them, and workers and priests of players. |
| `npcs.use_shields` | `true` | NPCs with a shield raise it for a second when somebody strikes at them or aims a bow, and not again for two seconds. An axe knocks it away. |
| **`[experience]`** | | NPCs get better with experience: general levels give health, levels in a trade such as archer give damage. For NPCs of players and of factions. |
| `experience.combat_max_level` | `10` |  Range: 0 ~ 1000. |
| `experience.worker_max_level` | `10` | Everybody who does not fight. Range: 0 ~ 1000. |
| `experience.xp_per_attack` | `1` | For each blow that hits. Range: 0 ~ 10000. |
| `experience.xp_per_kill` | `5` |  Range: 0 ~ 10000. |
| `experience.xp_per_trade` | `1` | For a trader, each time somebody buys. Range: 0 ~ 10000. |
| `experience.xp_per_work` | `1` | For a worker, each time energy is handed over to a work site. Range: 0 ~ 10000. |
| `experience.xp_per_item_moved` | `1` | For a courier, for each stack moved. Range: 0 ~ 10000. |
| `experience.damage_per_level` | `0.05` | Damage added for each level, as a part of the damage without levels. 0.05: half as much again at level 10. Range: 0.0 ~ 10.0. |
| **`[hired]`** | | Soldiers, workers and priests of players. Who may command them is decided by teams, see [integrations] in ancientwarfare-core-server.toml. |
| `hired.attack_strangers` | `true` | Soldiers attack players who are neither on their owner's team nor allies, and the people of such players, on sight. Never where fights between players are not allowed. Off: only when these started it or the owner orders it. |
| `hired.combat_npcs_require_food` | `true` | Soldiers need food like everybody else. |
| `hired.allow_upkeep_any_inventory` | `true` | Food can be fetched from any container. Off: only from a town hall. |
| `hired.food_multiplier` | `350` | How many ticks one point of nourishment feeds an NPC. Range: 0 ~ 1000000. |
| `hired.food_values` | `["minecraft:apple=3000", "minecraft:mushroom_stew=4500", "minecraft:rotten_flesh ...` | How many ticks an item feeds an NPC, for items where the rule above does not fit. 0: not eaten. |
| `hired.action_range` | `3` | How near, in blocks, an NPC has to be to take food or lie down. Range: 2 ~ 16. |
| `hired.work_ticks` | `50` | How long a worker takes to hand over energy to a work site once, in ticks. More: slower. Range: 1 ~ 12000. |
| `hired.outside_task_range` | `24` | Soldiers whom another mod has told to follow somebody or to stay at a post leave enemies alone who are farther from there than this, in blocks. 0: no limit. Does not count for orders to attack, for the baton, or without such a mod. Range: 0 ~ 128. |
| `hired.keep_equipment` | `false` | Who dies near a town hall keeps the equipment for the day a priest brings them back. Off: it drops. |
| `hired.keep_orders` | `true` | The same for written orders. |
| `hired.pack_up_creative_only` | `false` | Only players in creative mode can put an NPC back into its contract. |
| `hired.town_hall_max_range` | `100` | The farthest a town hall can be set to look for NPCs, in blocks. Range: 8 ~ 256. |
| `hired.town_hall_ticks` | `100` | How often it looks, in ticks. Range: 20 ~ 12000. |
| **`[stealth]`** | | How far off people of factions and of players notice somebody, as a part of their usual range. What applies is multiplied. Also counts for who sees a thief. |
| `stealth.sneaking` | `0.5` | Who sneaks. Minecraft itself never lets it be more than 0.8. Range: 0.0 ~ 1.0. |
| `stealth.invisible` | `0.1` | Who is invisible. Minecraft itself makes it less still for those without armor. Range: 0.0 ~ 1.0. |
| `stealth.behind_cover` | `0.75` | Who is behind something, for instance when he shoots at them from there. Range: 0.0 ~ 1.0. |
| `standing.dialogue` | `true` | People of factions say something when you click them. What, is in the files aw_dialogue. |
| `standing.dialogue_goes_on` | `true` | Everybody says something else with each click. Off: everybody has one sentence for life, as in 1.12.2. |
| `standing.rivals` | `true` | Killing somebody pleases the rivals of his faction, as its file says. |
| `standing.rival_change` | `1` | By how much. Below 0 they resent it. Range: -1000 ~ 1000. |
| `standing.tell_rival_changes` | `false` | Tell the player each time. |
| `standing.tell_rival_peace` | `true` | Tell the player when a hostile faction becomes peaceful by it. |
| `standing.change_factor` | `1.0` | Multiplies every change of standing. 0: opinions never change. Range: 0.0 ~ 100.0. |
| `money.provider` | `"ANCIENT_WARFARE"` | Whose coins the traders of factions take and give, and lie in loot. NUMISMATIC_OVERHAUL: bronze, silver, gold and the purse of that mod, worked out by the values below; coins of Ancient Warfare are still taken, and a click with them puts their value into the purse. Without that mod the coins of Ancient Warfare are used. Offers are saved in coins of Ancient Warfare either way, so this can be changed at any time. Traders of players ask what their owners wrote down. One of: ANCIENT_WARFARE, NUMISMATIC_OVERHAUL. |
| **`[money.values]`** | | What one coin of Ancient Warfare is worth in bronze coins of Numismatic Overhaul, of which 100 are a silver and 10000 a gold one. In the original 9 copper make a silver and 9 silver a gold coin. 0: this metal is no money there and stays as it is. |
| `money.values.copper` | `2` |  Range: 0 ~ 1000000. |
| `money.values.silver` | `18` |  Range: 0 ~ 1000000. |
| `money.values.gold` | `162` |  Range: 0 ~ 1000000. |
| `money.values.ancient` | `0` |  Range: 0 ~ 1000000. |

## People (client)

`ancientwarfare-npc-client.toml`

| Setting | Default | |
|---|---|---|
| `render_work_points` | `true` | Show the places of a written order, with their numbers, while you hold it. |
| `overhead.tasks` | `true` | Icons for what your own people are doing. |
| `overhead.friendly_names` | `false` | Names of all NPCs that are not hostile to you. Off: only of the one you look at, if it has a name of its own. |
| `overhead.hostile_names` | `false` | Names of hostile NPCs, in red. |
| `overhead.friendly_health` | `true` | Health behind these names. |
| `overhead.hostile_health` | `true` |  |
| `overhead.team_colors` | `true` | Names of other players' people in the colour of the owner's scoreboard team. |

## Work sites (server)

`ancientwarfare-automation-server.toml`

| Setting | Default | |
|---|---|---|
| `fire_block_break_events` | `true` | Tell other mods each time a work site breaks a block, in the name of its owner, and leave the block if one of them objects; the same when it milks or shears an animal, and they may change what a quarry digs up. Claims of FTB Chunks and Open Parties and Claims are asked in any case. |
| `chunk_loading` | `true` | Let chunk loaders, and the chunk loader upgrades of work sites, keep chunks loaded while nobody is near. Switched off, all of them let go within a second; switched on again, they go on. |
| `animal_farm_pickups` | `["minecraft:leather", "minecraft:beef", "minecraft:cooked_beef", "minecraft:chic ...` | What animal farms pick up from the ground of their area, items or #tags. What comes from an animal that the farm itself milks, shears or culls goes into its storage in any case. |
| **`[dynamic_trees]`** | | Tree farms with Dynamic Trees. |
| `dynamic_trees.fell_from_logs` | `0` | Fell a tree already when it holds this many logs. 0: when it has stopped growing, which takes hours with the settings of that mod. An oak then holds two to five. Range: 0 ~ 1000. |
| `dynamic_trees.spacing` | `4` | How many blocks a new seed keeps away from other trees and saplings. Its trees need room for their branches. Range: 1 ~ 16. |
| **`[energy]`** | | What work costs. A work site pays base * (1 - efficiency) * multiplier for each thing it does; the base follows from energy_per_work_unit in ancientwarfare-core-server.toml. Changes count at once. |
| `energy.consumption_multiplier` | `1.0` | Multiplies what all work sites pay. 2: everything takes twice the work. Not more than 3, because a site stores no more energy than that needs. Range: 0.01 ~ 3.0. |
| `energy.max_efficiency` | `0.35` | The largest saving of all upgrades together, as a part of the cost. 0.35: the best tools and the best enchantment. Raise this too if you raise the values below. Range: 0.0 ~ 0.95. |
| `energy.legacy_efficiency` | `false` | Count as 1.12.2 did by mistake: an upgrade takes 0.05 to 0.25 units off a cost of 50, which is next to nothing. |
| **`[energy.efficiency]`** | | What each upgrade saves, as a part of the cost. 0.25: a quarter. |
| `energy.efficiency.enchanted_tools_1` | `0.05` |  Range: 0.0 ~ 0.95. |
| `energy.efficiency.enchanted_tools_2` | `0.1` |  Range: 0.0 ~ 0.95. |
| `energy.efficiency.tool_quality_1` | `0.05` |  Range: 0.0 ~ 0.95. |
| `energy.efficiency.tool_quality_2` | `0.15` |  Range: 0.0 ~ 0.95. |
| `energy.efficiency.tool_quality_3` | `0.25` |  Range: 0.0 ~ 0.95. |
| **`[create]`** | | Only with the mod Create. |
| `create.stress_per_torque` | `256.0` | Stress units for one unit of torque a tick, from Create to machines of this mod. 256: a small water wheel of Create is worth one of ours. Range: 1.0 ~ 1000000.0. |
| **`[mail]`** | | How long mail is under way, in ticks. |
| `mail.travel_time_per_block` | `10` | For each block between the two mailboxes. Range: 0 ~ 72000. |
| `mail.travel_time_per_dimension` | `100` | From one dimension to another, however far. Range: 0 ~ 1728000. |
| **`[torque]`** | | Shafts, junctions, distributors, flywheels and what drives them. |
| `torque.forge_energy_per_torque` | `10.0` | Forge Energy for one unit of torque, both ways. 0: machines of this mod and Forge Energy have nothing to do with each other. Range: 0.0 ~ 10000.0. |
| `torque.send_updates` | `true` | Tell clients how fast machines turn. Switched off, they stand still for everybody and work all the same. |
| `torque.update_ticks` | `5` | Tell them at most every so many ticks. Range: 1 ~ 200. |
| **`[torque.kept_each_tick]`** | | The part of its energy a machine still has a tick later. 1: nothing is lost. Flywheels lose a tenth of that. |
| `torque.kept_each_tick.light` | `0.9999` |  Range: 0.0 ~ 1.0. |
| `torque.kept_each_tick.medium` | `0.99995` |  Range: 0.0 ~ 1.0. |
| `torque.kept_each_tick.heavy` | `0.99999` |  Range: 0.0 ~ 1.0. |
| **`[torque.transfer]`** | | What a machine passes on in a tick, and holds on each side. |
| `torque.transfer.light` | `32.0` |  Range: 0.0 ~ 1000000.0. |
| `torque.transfer.medium` | `192.0` |  Range: 0.0 ~ 1000000.0. |
| `torque.transfer.heavy` | `1024.0` |  Range: 0.0 ~ 1000000.0. |
| **`[torque.flywheel]`** | | What each block of a flywheel stores. |
| `torque.flywheel.light` | `9600.0` |  Range: 0.0 ~ 1.0E9. |
| `torque.flywheel.medium` | `14400.0` |  Range: 0.0 ~ 1.0E9. |
| `torque.flywheel.heavy` | `24000.0` |  Range: 0.0 ~ 1.0E9. |
| **`[torque.generators]`** | | What generators make in a tick. |
| `torque.generators.stirling_generator` | `1.0` | While it burns. It passes on 4 at most. Range: 0.0 ~ 1000000.0. |
| `torque.generators.waterwheel_generator` | `1.0` | While it turns. It passes on 4 at most. Range: 0.0 ~ 1000000.0. |
| `torque.generators.windmill_generator` | `1.0` | For each block the sails are high. Range: 0.0 ~ 1000000.0. |
| `torque.generators.hand_cranked_generator` | `1.0` | Multiplies what people bring to a hand cranked generator. Range: 0.0 ~ 1000000.0. |

## Work sites (client)

`ancientwarfare-automation-client.toml`

| Setting | Default | |
|---|---|---|
| `render_work_bounds` | `true` | Show the area of work sites while you hold a hammer, an upgrade or a work order. |
| `torque_animations` | `true` | Let torque machines turn. Switched off, they work all the same; for slow computers. |

## Siege engines (server)

`ancientwarfare-vehicle-server.toml`

| Setting | Default | |
|---|---|---|
| `vehicles_tear_up_grass` | `true` | Vehicles that drive turn grass into dirt and break plants in their way, where their driver may change blocks. |
| `use_vehicle_setup_time` | `true` | A vehicle that was just put down has to be set up before anybody can use it. |
| `setup_ticks` | `100` | How long that takes. Range: 1 ~ 72000. |
| `oversize_ammo_enabled` | `true` | Catapults and trebuchets may be loaded with shots that are heavier than they were built for. They fly less far. |
| `adjust_missiles_for_accuracy` | `true` | Shots stray, the less accurate the vehicle the more. Switched off, all of them go where one aims. |
| `exact_aim` | `true` | Catapults and trebuchets find the power that reaches what one aims at. Switched off, they calculate as in 1.12.2, and mostly fall short. |
| `owned_soldiers_use_ammo` | `true` | Hired siege engineers shoot what is loaded. Switched off, they never run out. Those of factions never do. |
| `shots_destroys_blocks` | `true` | Shots break blocks, where whoever shoots may do so. |
| `block_fires` | `true` | Shots may leave fire and lava, where whoever shoots may change blocks. |
| `fire_block_break_events` | `true` | Tell other mods about each block that a shot or a ram breaks, and leave it if one of them objects. Claims of FTB Chunks and Open Parties and Claims are asked in any case. |
| `allow_friendly_fire` | `false` | What siege engineers shoot hurts their own people too. Explosions always do, and shots of players. |
| `battering_ram_breaks_blocks` | `true` | Battering rams break blocks. In 1.12.2 they never did, by a mistake in the calculation. |
| `battering_ram_block_break_percentage_chance` | `20` | How likely each of the seven blocks in front of it breaks with a blow, in percent. Range: 1 ~ 100. |

## Siege engines (client)

`ancientwarfare-vehicle-client.toml`

| Setting | Default | |
|---|---|---|
| `mouse_aim` | `true` | The weapon follows your look. A key switches this too. |
| `render_overlay` | `true` | Show aim, ammunition and speed while you drive. |
| `render_adv_overlay` | `true` | Show where the shot will fly, and a few more numbers. |
| `render_vehicles_in_first_person` | `true` | Draw the vehicle you sit on fully while you look through your own eyes. Switched off, it is nearly transparent. |
| `render_vehicle_nameplates` | `true` | Names above vehicles. |
| `render_vehicle_nameplate_health` | `true` | And their health beside it. |

## Stand-ins for missing mods (server)

`ancientwarfare-compat-server.toml`

| Setting | Default | |
|---|---|---|
| `replacements.mode` | `"FALLBACK"` | What to do with content from mods that are not installed. STRICT: refuse a building unless everything has a real replacement. FALLBACK: also accept each rule's fallback block or creature. Refuse only if no rule covers something. PERMISSIVE: always place, leave out what no rule covers, and list it. One of: STRICT, FALLBACK, PERMISSIVE. |
| `replacements.functional_waystones` | `true` | Allow working waystones in placed buildings. If false, the rule's next choice or fallback is used. |
| `replacements.functional_enchanting` | `true` | Allow working enchanting and spell-inscription blocks in placed buildings. |
| `replacements.valuable_blocks` | `true` | Allow ore, gold piles and similar valuable blocks as replacements. |
| `replacements.disabled_mods` | `[]` | Mod ids whose blocks, items and creatures are never used as replacements. Example: ["iceandfire"] |
| `replacements.overrides` | `[]` | Replacements that beat every datapack rule, as "type original=replacement". Example: ["block ebwizardry:crystal_flower=minecraft:blue_orchid"] |
| `replacements.weights` | `[]` | How often a replacement is chosen, as "replacement=weight" for every rule or "original>replacement=weight" for one. 0 means never. Example: ["ebwizardry:crystal_flower>iceandfire:fire_lily=0"] |

## Building packs (common)

`ancientwarfare-library-common.toml`

| Setting | Default | |
|---|---|---|
| **`[library]`** | | What is switched off is not read at all. Buildings that stand already stay. Changes to this part take effect with /reload or when a world is loaded; the game need not be started again. |
| `library.use_built_in_packs` | `true` | The buildings that come with Ancient Warfare. Off: none of them, whatever is said below. |
| `library.excluded_structures` | `[]` | Single buildings that are not used, also of datapacks. Ids as in /aw structure list, or patterns with *: "ancientwarfare:ocean_ships/*", "*dragon*". |
| `library.disabled_other_packs` | `[]` | Packs of others that are not used, as namespace:pack, or patterns with *. /aw structure packs names them. |
| **`[library.categories]`** | | Whole categories, also of packs of others that use the same names. |
| `library.categories.mod_lairs` | `true` | 10 packs, 109 buildings |
| `library.categories.monsters` | `true` | 2 packs, 27 buildings |
| `library.categories.nations` | `true` | 16 packs, 326 buildings |
| `library.categories.ocean` | `true` | 3 packs, 185 buildings |
| `library.categories.powers` | `true` | 9 packs, 61 buildings |
| `library.categories.ruins` | `true` | 3 packs, 15 buildings |
| `library.categories.survival` | `true` | 5 packs, 90 buildings |
| `library.categories.towns` | `true` | 27 packs, 454 buildings |
| `library.categories.tribes` | `true` | 20 packs, 202 buildings |
| `library.categories.wonders` | `true` | 1 packs, 2 buildings |
| **`[library.packs]`** | | Single packs of Ancient Warfare. |
| `library.packs.mod_lairs.mod_dungeon_mobs_lairs` | `true` | 3 buildings |
| `library.packs.mod_lairs.mod_electroblobs_towers` | `true` | 25 buildings |
| `library.packs.mod_lairs.mod_fish_undead_rising` | `true` | 2 buildings |
| `library.packs.mod_lairs.mod_grimoire_of_gaia_goblins` | `true` | 6 buildings |
| `library.packs.mod_lairs.mod_grimoire_of_gaia_lairs` | `true` | 25 buildings |
| `library.packs.mod_lairs.mod_grimoire_of_gaia_orcs` | `true` | 3 buildings |
| `library.packs.mod_lairs.mod_ice_fire_lairs` | `true` | 29 buildings |
| `library.packs.mod_lairs.mod_mowzies_mobs_boss_lairs` | `true` | 3 buildings |
| `library.packs.mod_lairs.mod_primitive_mobs_lairs` | `true` | 12 buildings |
| `library.packs.mod_lairs.mod_rats_lairs` | `true` | 1 buildings |
| `library.packs.monsters.monster_dungeons_and_lairs` | `true` | 6 buildings |
| `library.packs.monsters.monster_natural_lairs` | `true` | 21 buildings |
| `library.packs.nations.awnation_coven` | `true` | 18 buildings |
| `library.packs.nations.awnation_dwarf` | `true` | 18 buildings |
| `library.packs.nations.awnation_elf` | `true` | 1 buildings |
| `library.packs.nations.awnation_empire` | `true` | 66 buildings |
| `library.packs.nations.awnation_empire_coastal` | `true` | 7 buildings |
| `library.packs.nations.awnation_empire_mod` | `true` | 27 buildings |
| `library.packs.nations.awnation_guild_merchant` | `true` | 3 buildings |
| `library.packs.nations.awnation_nogg` | `true` | 49 buildings |
| `library.packs.nations.awnation_nogg_coastal` | `true` | 6 buildings |
| `library.packs.nations.awnation_nogg_mod` | `true` | 27 buildings |
| `library.packs.nations.awnation_norska` | `true` | 37 buildings |
| `library.packs.nations.awnation_norska_coastal` | `true` | 7 buildings |
| `library.packs.nations.awnation_reiksgard` | `true` | 1 buildings |
| `library.packs.nations.awnation_sarkonid` | `true` | 25 buildings |
| `library.packs.nations.awnation_witchbane` | `true` | 9 buildings |
| `library.packs.nations.awnation_xoltec` | `true` | 25 buildings |
| `library.packs.ocean.ocean_generic` | `true` | 16 buildings |
| `library.packs.ocean.ocean_islands` | `true` | 156 buildings |
| `library.packs.ocean.ocean_ships` | `true` | 13 buildings |
| `library.packs.powers.awpower_archivist` | `true` | 2 buildings |
| `library.packs.powers.awpowers_demon` | `true` | 6 buildings |
| `library.packs.powers.awpowers_guardian` | `true` | 9 buildings |
| `library.packs.powers.awpowers_icelord` | `true` | 3 buildings |
| `library.packs.powers.awpowers_ishtari` | `true` | 4 buildings |
| `library.packs.powers.awpowers_malice` | `true` | 14 buildings |
| `library.packs.powers.awpowers_undead` | `true` | 18 buildings |
| `library.packs.powers.awpowers_vampire` | `true` | 4 buildings |
| `library.packs.powers.awpowers_wizardly` | `true` | 1 buildings |
| `library.packs.ruins.ruins_desert` | `true` | 1 buildings |
| `library.packs.ruins.ruins_swamps` | `true` | 10 buildings |
| `library.packs.ruins.ruins_with_mobs` | `true` | 4 buildings |
| `library.packs.survival.survival_airships` | `true` | 8 buildings |
| `library.packs.survival.survival_balloons` | `true` | 11 buildings |
| `library.packs.survival.survival_bridges` | `true` | 17 buildings |
| `library.packs.survival.survival_ground_fills` | `true` | 12 buildings |
| `library.packs.survival.survival_structures` | `true` | 42 buildings |
| `library.packs.towns.town_cosmetic_empire` | `true` | 11 buildings |
| `library.packs.towns.town_cosmetic_generic` | `true` | 25 buildings |
| `library.packs.towns.town_cosmetic_nogg` | `true` | 5 buildings |
| `library.packs.towns.town_cosmetic_norska` | `true` | 6 buildings |
| `library.packs.towns.town_cosmetic_sarkonid` | `true` | 24 buildings |
| `library.packs.towns.town_cosmetic_undead` | `true` | 14 buildings |
| `library.packs.towns.town_house_empire` | `true` | 19 buildings |
| `library.packs.towns.town_house_nogg` | `true` | 25 buildings |
| `library.packs.towns.town_house_norska` | `true` | 7 buildings |
| `library.packs.towns.town_house_sarkonid` | `true` | 17 buildings |
| `library.packs.towns.town_house_undead` | `true` | 58 buildings |
| `library.packs.towns.town_structures_empire` | `true` | 79 buildings |
| `library.packs.towns.town_structures_nogg` | `true` | 35 buildings |
| `library.packs.towns.town_structures_norska` | `true` | 53 buildings |
| `library.packs.towns.town_structures_sarkonid` | `true` | 5 buildings |
| `library.packs.towns.town_structures_undead` | `true` | 11 buildings |
| `library.packs.towns.town_unique_empire` | `true` | 4 buildings |
| `library.packs.towns.town_unique_nogg` | `true` | 2 buildings |
| `library.packs.towns.town_unique_norska` | `true` | 1 buildings |
| `library.packs.towns.town_unique_sarkonid` | `true` | 1 buildings |
| `library.packs.towns.town_unique_undead` | `true` | 1 buildings |
| `library.packs.towns.town_wall_empire` | `true` | 11 buildings |
| `library.packs.towns.town_wall_nogg` | `true` | 11 buildings |
| `library.packs.towns.town_wall_norska` | `true` | 6 buildings |
| `library.packs.towns.town_wall_old` | `true` | 10 buildings |
| `library.packs.towns.town_wall_sarkonid` | `true` | 7 buildings |
| `library.packs.towns.town_wall_undead` | `true` | 6 buildings |
| `library.packs.tribes.awtribal_barbarian` | `true` | 14 buildings |
| `library.packs.tribes.awtribal_brigand` | `true` | 16 buildings |
| `library.packs.tribes.awtribal_buffloka_forest` | `true` | 7 buildings |
| `library.packs.tribes.awtribal_buffloka_plains` | `true` | 12 buildings |
| `library.packs.tribes.awtribal_ent` | `true` | 1 buildings |
| `library.packs.tribes.awtribal_giant` | `true` | 8 buildings |
| `library.packs.tribes.awtribal_gnome` | `true` | 4 buildings |
| `library.packs.tribes.awtribal_gremlin` | `true` | 1 buildings |
| `library.packs.tribes.awtribal_hobbit` | `true` | 1 buildings |
| `library.packs.tribes.awtribal_kong` | `true` | 23 buildings |
| `library.packs.tribes.awtribal_lizardman` | `true` | 13 buildings |
| `library.packs.tribes.awtribal_minossian` | `true` | 20 buildings |
| `library.packs.tribes.awtribal_orc_forest` | `true` | 11 buildings |
| `library.packs.tribes.awtribal_orc_ruined` | `true` | 13 buildings |
| `library.packs.tribes.awtribal_pirate` | `true` | 15 buildings |
| `library.packs.tribes.awtribal_rakshasa` | `true` | 1 buildings |
| `library.packs.tribes.awtribal_sealsker` | `true` | 10 buildings |
| `library.packs.tribes.awtribal_smingol` | `true` | 7 buildings |
| `library.packs.tribes.awtribal_vyncan_jungle` | `true` | 11 buildings |
| `library.packs.tribes.awtribal_zimba` | `true` | 14 buildings |
| `library.packs.wonders.awwonders` | `true` | 2 buildings |
| **`[frequency]`** | | How often buildings are chosen, compared with the others that could stand in the same place. 2 is twice as often, 0 never. Category and pack are multiplied. Changes count at once, for new land. How many buildings there are at all is generation_chance in ancientwarfare-structure-server.toml. |
| `frequency.others` | `[]` | For packs of others and single buildings: "namespace:pack=0.5", "ancientwarfare:pack/name=3", also with *. |
| `frequency.territories` | `[]` | How many buildings a territory has, compared with what its file says: "empire=0.5". /aw worldgen list names them. |
| `frequency.categories.mod_lairs` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.categories.monsters` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.categories.nations` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.categories.ocean` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.categories.powers` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.categories.ruins` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.categories.survival` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.categories.towns` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.categories.tribes` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.categories.wonders` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.mod_lairs.mod_dungeon_mobs_lairs` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.mod_lairs.mod_electroblobs_towers` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.mod_lairs.mod_fish_undead_rising` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.mod_lairs.mod_grimoire_of_gaia_goblins` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.mod_lairs.mod_grimoire_of_gaia_lairs` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.mod_lairs.mod_grimoire_of_gaia_orcs` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.mod_lairs.mod_ice_fire_lairs` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.mod_lairs.mod_mowzies_mobs_boss_lairs` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.mod_lairs.mod_primitive_mobs_lairs` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.mod_lairs.mod_rats_lairs` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.monsters.monster_dungeons_and_lairs` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.monsters.monster_natural_lairs` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_coven` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_dwarf` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_elf` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_empire` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_empire_coastal` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_empire_mod` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_guild_merchant` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_nogg` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_nogg_coastal` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_nogg_mod` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_norska` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_norska_coastal` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_reiksgard` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_sarkonid` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_witchbane` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.nations.awnation_xoltec` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.ocean.ocean_generic` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.ocean.ocean_islands` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.ocean.ocean_ships` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.powers.awpower_archivist` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.powers.awpowers_demon` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.powers.awpowers_guardian` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.powers.awpowers_icelord` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.powers.awpowers_ishtari` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.powers.awpowers_malice` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.powers.awpowers_undead` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.powers.awpowers_vampire` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.powers.awpowers_wizardly` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.ruins.ruins_desert` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.ruins.ruins_swamps` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.ruins.ruins_with_mobs` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.survival.survival_airships` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.survival.survival_balloons` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.survival.survival_bridges` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.survival.survival_ground_fills` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.survival.survival_structures` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_cosmetic_empire` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_cosmetic_generic` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_cosmetic_nogg` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_cosmetic_norska` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_cosmetic_sarkonid` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_cosmetic_undead` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_house_empire` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_house_nogg` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_house_norska` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_house_sarkonid` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_house_undead` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_structures_empire` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_structures_nogg` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_structures_norska` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_structures_sarkonid` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_structures_undead` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_unique_empire` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_unique_nogg` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_unique_norska` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_unique_sarkonid` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_unique_undead` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_wall_empire` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_wall_nogg` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_wall_norska` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_wall_old` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_wall_sarkonid` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.towns.town_wall_undead` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_barbarian` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_brigand` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_buffloka_forest` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_buffloka_plains` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_ent` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_giant` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_gnome` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_gremlin` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_hobbit` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_kong` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_lizardman` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_minossian` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_orc_forest` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_orc_ruined` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_pirate` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_rakshasa` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_sealsker` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_smingol` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_vyncan_jungle` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.tribes.awtribal_zimba` | `1.0` |  Range: 0.0 ~ 100.0. |
| `frequency.packs.wonders.awwonders` | `1.0` |  Range: 0.0 ~ 100.0. |
