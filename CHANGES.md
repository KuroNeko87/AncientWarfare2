# What was changed, and from what

For anybody who wants to use, fork or continue this version. It says where the code comes from, what each step changed, and what is missing. Reasons are in [docs/DECISIONS.md](docs/DECISIONS.md).

## Where this comes from

| Step | Who | Version | Exact starting point |
|---|---|---|---|
| 1. Ancient Warfare 2 | Shadowmage, then P3pp3rF1y and contributors | 1.12.2 | upstream up to `446b7db2c` (2021-08-21) |
| 2. Ancient Warfare 2: Tweaked | blahthebiste, Lumberjacksparrow, StarChaserStudio, Valentin Cadin, The Oddly Seagull, WinDanesz, K-LAgama, DevMaster1015 and the author "a" | 1.12.2, AW 2.10.2 | `446b7db2c` to `fb348b771` (2026-09-28) |
| 3. This port | KuroNeko87 | 1.20.1 Forge, alpha 1 to 8 | branch `port/1.20.1`, from `fb348b771` |
| 4. The same on | KuroNeko87 | 1.21.1 NeoForge, from alpha 9 | branch `port/1.21.1`, from `129a82d61` |

KuroNeko87's `1.12.x` branch is the Tweaked version unchanged. All commits are in this repository's history, so any line can be traced with `git log` or `git blame`.

**Code from elsewhere:** [Bannerhost](https://github.com/KuroNeko87/bannerhost) 0.2.2, commit `91dca00`, by KuroNeko87, GPL-3.0-only. `SwingGeometry` is unchanged; `WeaponProfile`, `BetterCombatWeapons`, `MeleeAction` and `KeyframeAnimator` are adapted, and each says so at its top. These files allow GPL version 3 only, the rest of the mod version 3 or later; as a whole it is under version 3.

**Not a source:** *Ancient Warfare 2: Remastered* by TAWILATUMER is a separate 1.20.1 port of step 1. Nothing here is taken from it. See [docs/remaster-comparison.md](docs/remaster-comparison.md).

## Step 2: what Tweaked changed in the original

The columns say whether the change is in this port yet. Its own release notes for 2.9.4, 2.9.6 and 2.9.8 are only on CurseForge; the list below is read from the code.

| Change | Commits | In this port |
|---|---|---|
| Empire, Sarkonid, Norska, Buffloka and Zimba are neutral at first. Standing can change with nearly every faction | `4e42aafdb` | Yes |
| Buildings can be claimed while a few defenders are left; they flee. Weights per rank | `4e42aafdb`, `7438acadc` | Yes |
| Defenders in the way glow for 5 minutes | `4e42aafdb` | Yes |
| Faction chests are protected unless the building is claimed or nobody is looking (stealing) | `4e42aafdb`, `7438acadc` | Yes |
| Blocks of faction buildings take 100 times as long to mine | `AWCoreStatics` | Yes |
| Stealth: sneaking, invisibility and cover shorten the range at which NPCs notice | `ca9d44db5` | Yes |
| Nemesis factions: killing one faction pleases its enemies | `a1aa11cd6` | Yes, as `rivals` in the faction files |
| NPC dialogue in `dialogue.json`, `/faction` additions | `ee0340f1f`, `54d5b5f9b`, `fb348b771` | Yes, as `aw_dialogue` files; `/aw faction standing <player> <faction> add <n>` and `/aw faction set_all` |
| Longer lists of creatures that NPCs fight | `4e42aafdb`, `f0da925d9` | Partly: as entity tags with vanilla creatures. Other mods' creatures are not listed yet |
| `mob_replacement`: stand-ins for spawner creatures of missing mods | `d577bcf60` and later | Replaced by datapack rules for blocks, creatures, items, loot and spells |
| `mod_distance_from_spawn` | `AWCoreStatics` | Yes |
| `faction_blacklist` for generation | `80e1c9382` | Yes, as `disabled_territories` |
| Demons immune to fire and lava | `d394ebc37` | Yes |
| Combat NPCs may go without food; owned NPCs may keep equipment; priests respect that | `3bea6b4fa`, `2733945f7`, `9d867a2dd`, `ec0ebd0ae` | Yes |
| Move orders come before everything else | `c4ac27940` | Yes |
| Archers use their own range setting; archers have a loot table | `c4ac27940`, `3bea6b4fa` | Yes |
| Shift-click trades a whole stack; trade crash fixes | `7829ad004`, `ae71a3ea5` | Yes, up to 64 times per click |
| Every vehicle upgrade and armor value is a setting; turret jerk fixed; ram damage setting | `b85da0ade`, `d7c4c487f`, `1bfdf8c3b` | No (vehicles) |
| Quarry fires harvest events | `9149c0f58` | Yes, as `BlockDropsEvent`, once for each block |
| Many chest tables reworked or added | `58d2358bf`, `652d69bd1`, `a394262e7`, `38290a359`, `ca5ea8caf` | Yes, converted |
| Building pack renamed from `MohawkyPack1.12.2V72` to `MohawkyPackTweaked1.12.2V75`. Demon buildings added, some empty ruins removed, coal in the Volcano Island replaced, water and Cursed Mobs creatures fixed | `467134fe3`, `4e42aafdb`, `d394ebc37`, `05a034b33` | Yes, all 1,471 convert |
| Lava buildings; bad template files are reported instead of crashing | `5d46ee53a`, `362903c4b` | Bad files are reported. Yes, terrain `lava` |
| Dragons of Ice and Fire no longer come back endlessly | `e1f7176bb`, `5b50e2f2a`, `455ea495f`, `08620a11b` | Spawner counts are limited here for every creature; not tested with Ice and Fire |
| Russian translation | `4f4551c59` | No. Only English so far |

## Step 3: what this port changed

### Different for players

**General**
- NeoForge 21.1, Minecraft 1.21.1, Java 21 (Forge 47.4, Minecraft 1.20.1 and Java 17 up to alpha 8). JEI is optional; no other mod is required.
- **Worlds of the 1.20.1 alphas are not supported.** Coins, contracts, orders and plans in them would lose what they hold, because the old form is read only from 1.12.2 templates.
- **Worlds and player data from 1.12.2 are not converted.** Old building templates are.
- The mod IDs `ancientwarfare`, `ancientwarfarestructure` and `ancientwarfarenpc` are the same as before. The automation and vehicle IDs come back with their content.

**Research and crafting**
- Research belongs to the player's UUID, not name. Players receive only their own research.
- Quills work on a plain use. The hammer changes mode with sneak-use instead of a key.
- Shift-clicking a result crafts until something runs out. Items are taken all or nothing.
- The server checks every recipe that JEI sends. In 1.12.2 it trusted the client.

**Buildings**
- The scanner writes vanilla structure files and a datapack, not `.aws` files.
- The builder also mirrors, moves, undoes and previews, and works with any structure in any datapack.
- Buildings above 250,000 blocks go up over time and survive a restart. They can be taken back as well, also after a restart and while they are still going up; what stood there before is kept in the world folder under `data/ancientwarfare_undo`, for the last ten per dimension.
- What has nothing to hold on to, such as a vine recorded without its tree or a torch on the side of a stair, stays until something beside it changes, as in 1.12.2. Up to alpha 4 it vanished.
- 27,163 vines in 62 old templates are turned by a quarter or half when converted, because a scanner of that time had recorded them wrong and they floated beside their trunk, in 1.12.2 as well. Only vines that have no hold as recorded, and have one when turned, are changed; the converter's report names the templates.
- Undo takes sand and gravel with it if the building brought the same kind.
- Buildings are no longer placed in a single tick when they are large.
- Before placing, everything missing is listed. Templates of missing mods are no longer skipped: rules pick stand-ins.
- Survival construction takes materials while it builds, from containers beside the site. In 1.12.2 the drafting station took them beforehand. A plan costs paper. Loot, spawners and creatures are never built from materials.

**Gates**
- A faction's gate opens for its friends and for whoever has taken the building. Its guards open it themselves. In 1.12.2 only creative players could use it.
- Seven items instead of one with damage values. Two clicks instead of three. Sneaking with an empty hand takes one's own gate down.

**Spawners and loot**
- Spawners do not tick. They wake near players and share a budget per tick. Old settings work as recorded; the defaults repeat 1.12.2.
- New: encounter files with budgets, ranks, equipment, spells, scaling, cooldowns and rewards.
- Loot can be personal to each player. With Lootr installed that is the default, and plain chests are handed to Lootr.
- Traps can be switched off.

**Trade and property**
- The server alone decides about a trade. In 1.12.2 the client carried it out as well and could be ahead of the server.
- An offer with an item that does not exist here is closed as a whole and kept in the save. Otherwise it would come cheaper than it was meant, or for nothing.
- Old templates carry the clock of the world they were made in, which would keep a sold-out trader empty for good. A time further away than one round counts as one round, and traders of a new building start with full shelves.
- An offer that needs a long time counts the time while nobody was near, without losing the part of a round that had passed.
- What the player wears is not taken as payment. In 1.12.2 it was.
- A trader stands still while serving, and says so when somebody else is being served.
- Trade lists are datapack files, `aw_trades`. A trader can be given one by name (`trades`). Lists saved in game go to `aw_exports/trade_lists` instead of the config folder.
- Creatures of other mods that stand in for the people of a building watch its chests as well.
- A container that a player puts into a building later is never watched. In buildings placed before alpha 4, only containers that still hold loot are.
- Breaking a protected wall also works out right on the client, because it is told about buildings within 96 blocks.
- The multiplier for digging starts at 1, not 0.

**NPCs**
- 1.12.2 had one entity type per role with a faction inside, and so has this port. Factions are datapack files.
- Casters use Iron's Spells 'n Spellbooks when it is there. Electroblob's Wizardry does not exist for 1.20.1.
- Mounts from livestock mods that replace the vanilla horse are used. A rider whose horse such a mod takes away gets another try, up to five.
- Every change of standing can be scaled or switched off.
- With Better Combat installed, NPCs that fight hand to hand swing weapons as it does for players: its stances, animations, swing sounds, reach and damage of each swing, a short wind-up, and wide swings that hit every enemy in them but no bystanders. Two one-handed weapons take turns, each with its own damage. This works with weapons of every mod that Better Combat knows. `use_better_combat` in `ancientwarfare-npc-server.toml` turns it off.
- So that a shield is of use against them, NPCs with Better Combat strike at most once in 20 ticks, wind up for at least 8, and need 10 more ticks after a blow that a shield has stopped. That mod keeps a player's shield down after every own swing, which 1.12.2 did not. Settings: `better_combat_min_interval`, `better_combat_min_windup`, `better_combat_blocked_pause`.
- Guards that only come out for enemies of their faction also come for a stranger who strikes one of them nearby.
- Without it, NPCs hit as in 1.12.2: at the pace of their weapon (12 ticks with a sword, 20 with a spear, 50 with the giant club), from about 2.5 blocks between the bodies and further with long weapons, and they stand still while in reach. The first alpha hit every 20 ticks with any weapon and had to be much closer. `melee_reach_modifier` is back.
- What a weapon does on a hit also counts for NPCs, as in 1.12.2: ice spears slow and tire, death scythes wither, clubs shove and break through shields, swords wear out. In the first alpha this was missing, and the club's effects were missing for players too.
- All 28 weapons have a Better Combat entry (`data/ancientwarfarenpc/weapon_attributes`). Spears and lances are one-handed there, so that they go with a shield.
- Barbarians die with the human voice, as in 1.12.2. Dryads and satyrs have no recorded attack there and make the ordinary sound of a blow.

**Hired people**
- Soldiers, workers and priests come from a contract (`npc_spawner`), are dressed and named in a window, get levels, eat, patrol, sleep and flee as in 1.12.2.
- Who may command them, use a gate or a town hall is decided in one place, for scoreboard teams, FTB Teams, and Open Parties and Claims. Allies are spared but may not command. Offline owners count. See [docs/faction-integrations.md](docs/faction-integrations.md).
- What they do to blocks is checked against FTB Chunks, Open Parties and Claims and spawn protection in the name of their owner. In 1.12.2 nothing was checked. If nobody can answer, the answer is no.
- Soldiers attack strangers on sight, as in 1.12.2, but now never where PvP is not allowed, and it can be switched off (`attack_strangers`).
- The command baton needs no key: a click on your people adds or removes them, a click on anything else gives the command there, sneaking and turning the wheel changes it. The server looks for itself where the player points; in 1.12.2 the client said so.
- Whoever is packed up, revived or was away stays in the baton's group. In 1.12.2 they had to be added again. "Show the group" on the wheel lists everybody and removes people who are not here.
- A contract that was copied in creative mode brings somebody new if the first one is alive, also far away.
- An order takes a point with an ordinary click on a block, not with a key. A chest can be written down without opening.
- A worker who sees an enemy calls soldiers nearby, and they attack that enemy. In 1.12.2 they walked to the worker. Workers do not flee from people who cannot fight, nor from players who have done nothing.
- A commander strengthens soldiers of the same side only. In 1.12.2 those of everybody.
- Whoever dies near no town hall drops orders as well, whatever the settings say; in 1.12.2 they were gone. "Give up" in the town hall gives back what was kept for the dead; in 1.12.2 it was deleted.
- The dead remember their levels, name and look. They come back with half their health.
- Bowls and bottles of eaten food go back into the container.
- A packed NPC does not fit into shulker boxes, and nobody can carry one in the hand.
- Mercenaries that traders of old buildings sell can be bought: their equipment, name and levels are read from the old data.
- Creatures that attack players on sight attack people of players and fighting people of factions as well (`creatures_attack_npcs`). So it is in 1.12.2; the port had left it out.
- Kills by your soldiers change what a faction thinks of you, as in 1.12.2, and its people nearby hunt you and yours for it.
- NPCs of factions gain experience too, traders by trading, as in 1.12.2.
- NPCs with shields raise them, which the port had left out. In 1.12.2 a shield stayed up as long as somebody kept striking; here it comes down after a second and stays down for two. An axe knocks it away. `use_shields` switches it off.
- Operators in creative mode can change what people of factions carry: sneak and click with an empty hand.
- Names and health over heads depend on what the server knows about teams and factions, so allies of FTB Teams are not shown as enemies.

**Talk, stealth, rivals** ([how it works](docs/wiki/Factions.md))
- As in Tweaked. Rivals (its "nemesis factions") are in the faction files, and what people say in files of its own, both for datapacks.
- Lizardmen speak; everybody keeps his sentence.

**Create** ([how it works](docs/wiki/Torque.md#create))
- New, only with Create: a shaft coupling that turns its rotation into torque. 1.12.2 had nothing of the kind.

**Backpacks, mail, couriers and traders** ([couriers and mail](docs/wiki/Couriers-and-Mail.md), [traders](docs/wiki/Traders.md))
- Routing orders know all twelve ways of 1.12.2. Things are drawn on the paper with a click, their number is changed with the mouse wheel.
- Stops are written down with a click on the block, as with the other orders, not with extra keys.
- A mailbox sends only to a name that exists. A stack that does not fit does not hold up the others.
- Private mail belongs to the player, not to his name of the day.
- Couriers respect claimed land, and leave alone what belongs to strangers.
- Traders sell the very things in their backpack, with their wear. They stand still for a customer.
- Backpacks spill their contents when they burn. Backpacks of other mods work for couriers, if mods can reach into them.

**Warehouse and automatic crafting** ([how it works](docs/wiki/Warehouse.md))
- All blocks of 1.12.2. The list, crafting table, interfaces, viewer and linker work as before; JEI lays recipes out from the warehouse.
- Only the owner and his team can open them, and a warehouse leaves the storage of strangers alone.
- Automatic crafting never drops or doubles anything when its places are full.
- The size of the first area is that of the farms.

**Torque** ([how it works](docs/wiki/Torque.md))
- All generators, shafts, junctions, distributors and flywheels as in 1.12.2, with their models and the parts that turn. They drive work sites and the research bench.
- Forge Energy instead of Redstone Flux, 10 for 1 as before, in whole units only: rounding gave a little for nothing.
- Flywheels keep their energy when they are built on at the bottom. Sails and flywheels also work when a building or a command places them.
- A stirling generator gives the lava bucket back.
- The settings for losses go from 0 to 1. Three settings for conduits that did nothing are gone; switching animations off works now.

**Work sites** (so far: crop farm, tree farm, fruit farm, animal farm, fish farm, quarry)
- **Upgrades for tools now save what was meant.** A slip in 1.12.2 took 0.05 to 0.35 units off a cost of 50 instead of 5 to 35 percent. With the best two, energy now goes about 54 % further. `legacy_efficiency` brings the old way back, and each value is a setting. [How it is worked out](docs/wiki/Work-Sites.md#what-work-costs)
- Cocoa beans are used up when the fruit farm plants them. In 1.12.2 they were not, and grew out of nothing.
- Animal farm: animals with a name or a rider are not culled. One cow alone gives milk, which it never did in 1.12.2. Fortune I has an effect on what culled animals leave. Milk is taken only while there is room for it. What the animals eat is what the game says today, so chickens take every kind of seed. Which animals count is set by entity tags; mooshrooms are cows as before.
- Animals of other mods count too, with their own males, females, rests and wool; tested with Livestock Overhaul.
- Dynamic Trees: its trees are felled as a whole, paid for by the amount of wood and in parts if need be; its seeds are planted and its fruit picked. Serene Seasons: nothing is sown or fertilized out of season. Tomatoes, rice and the soils of Farmer's Delight and Farm & Charm are farmed. All of this can be switched off or changed by datapack.
- People in the Nether and the End work without sleep. In 1.12.2 they slept there forever, unless they had a night shift.
- Quarry: digs to one block above the bottom of the world, which lies 64 blocks deeper today. It waits at chunks that are not loaded instead of loading them, passes blocks that other mods protect instead of stopping there, and says in its window where it is or what it waits for. It crosses caves faster. What its tools can dig follows today's tags for stone, iron and diamond tools.
- Chunk loaders and the upgrades made from them work as in 1.12.2. New: `chunk_loading` switches them all off. Clicking a chunk in the window of the deluxe one works for everybody who may use blocks there, as before.
- With shift, areas move and grow by eight. The fish farm shows how much water it has.
- Fish farm: treasure comes as often as in 1.12.2, though today's fishing table needs a hook for it. It has no sides for plants and tools, because it has none. Ink and fish are switched in its window.
- The tree farm does not take stripped logs and planks for a tree that no file names; 1.12.2 took all wood that touched. Leaves that withered in the meantime cost no time. It plants on the ground only, not hanging.
- New: cherry, mangrove, crimson and warped trees, sweet berries and glow berries.
- Energy, basic costs, stores and the first area are those of 1.12.2. Moving and resizing the area is decided by the server.
- Each block a site changes is checked in the name of its owner, also where its area reaches into somebody else's claim. In 1.12.2 only a break event was sent.
- A place of a work order that goes "by time" is left when the time is up. In 1.12.2 the clock started anew with every delivery, so nobody ever left. New places start with one minute instead of none.
- The farm plants what grows in stages, cane, cactus and what a datapack names; no flowers and saplings, which 1.12.2 would sow too. It plants the same crop again, and plants through grass that stands in the way.
- Borders of areas show while a hammer, an upgrade, a work order or a farm is in the hand, not always.
- The machine parts are nine items instead of one with nine damage values, because item tags cannot tell components apart. Crop farms in old buildings belong to nobody and stand still.

**Integrations**
- Every use of another mod has one switch, `integrations` in `ancientwarfare-core-server.toml`, and `/aw compat integrations` shows its state. `use_better_combat` of earlier alphas is now `integrations.better_combat`.

**Sounds, looks and other details**
- A sound block forgets what a player has heard when they leave the world.
- A fire pit stays when the block below cannot hold it, so chimneys with hoppers survive; it only needs a floor when placed by hand.
- Scanners that builders forgot inside templates are left out.

### Different between alpha 13.2 and alpha 13.3

All in `d3ffdbc93`.

- Spears, lances and halberds, fire pits, totems and piles of coins can be made at a crafting table, as in 1.12.2. Before, they could only be found, bought or taken from creative mode.
- The recipe of the second middle piece of a totem has two dyes swapped; in 1.12.2 it was the same as the first for a crafting table.
- Research notes lie in chests and teach their goal. Who knows it already gets a quarter of its time for what he is researching. Notes in old buildings keep what they are about.
- The manual is back, in English, German and Chinese, with its pictures. Whoever makes something of this mod for the first time gets one, as in 1.12.2; `manual.give_manual` switches that off. Resource packs can change chapters and add to them.
- The research book opens its overview: all goals with what they give and need, all things with their recipes. Both books are `58f1b59d8`.

### Different between alpha 13.3 and alpha 14

- Where several recipes fit the same things, arrows beside the result choose one: at the engineering bench, the warehouse crafting station and the auto crafting table, as in 1.12.2. The port made the first one it found (`155b47b2c`).
- With Jade installed, a look at machines, warehouses, mailboxes, town halls, guarded chests and people says whose they are, and to those who may use them how much energy, food or room there is. 1.12.2 had nothing like it (`45393cb01`).
- KubeJS knows the recipes that need research.
- The five keys of 1.12.2 are back: Z, X, C, V and B, for hammers, batons, orders, scanner, builder and gates, and F8 shows the areas of work sites. What a click does still works (`3500e6cd0`).
- Construction tool, lake builder, info tool and block info clicker are there; they had been missing in all alphas. The first two need the right to build.
- People can wear the skin of a player: type the name where you choose their look.
- German, French, Japanese, Dutch, Russian and Chinese where 1.12.2 had a translation of the same text.
- The example datapack `aw_changes` shows one entry of every kind added, changed and switched off.
- Rice and the cultivator of Growthcraft have stand-ins, and thick fur of ZAWA is leather, not a bone.

### Different between alpha 14 and alpha 14.1

- A player could be thrown out of the world with "Failed to encode packet" when his research changed, for example while choosing goals at the bench. Rare, and since the first version for NeoForge, alpha 9 (`a047316d5`).

### Different between alpha 14.1 and alpha 15

- The siege engines, carts and boats of 1.12.2 are there: 21 kinds in five materials, with their parts, upgrades, armor, ammunition and 186 recipes. They can be made, put down, driven on land and water, filled, and packed up with what is left of their health.
- What a vehicle is, its materials and its upgrades are datapack files; how it looks is in resource packs.
- In claimed land nobody uses or puts down a vehicle without the right to. 1.12.2 asked nobody.
- Only the driver steers. In 1.12.2 a client could steer, fire and pack up any vehicle on the server.
- Nobody can fly after standing on a vehicle, as everybody could in 1.12.2.
- They shoot: 51 kinds of ammunition, aimed by looking or with the keys, with the way of the shot on the screen. What each kind does is a datapack file.
- Shots, fire, lava, explosions and rams change only what whoever shoots may change. 1.12.2 asked nobody.
- Catapults and trebuchets reach what one aims at. In 1.12.2 they fell short, often by half; `exact_aim = false` brings that back.
- Battering rams break blocks, as their settings always said. `battering_ram_breaks_blocks = false` is what 1.12.2 did.
- Siege engineers man them, hired ones and those of 26 peoples. The 438 engines of the old buildings stand where they stood.
- Archers of factions notice enemies at 60 and 80 blocks, as in 1.12.2. In all alphas it was 35.
- JEI shows each vehicle, contract, upgrade and research note by itself.
- The upgrade for accuracy adds 3 in 100. In 1.12.2 it added 3 to a number between 0 and 1, so one of them made every shot perfect.
- The keys for driving are also those of chat, offhand and so on. While somebody drives, they only drive.

### Different between alpha 13 and alpha 13.1

- People sit in the saddle as deep as players do, as in 1.12.2. They floated above horses, polar bears and pigs in all alphas.
- Minossian buildings no longer come in the ocean. Their "aegean archipelago" is beach and stony shore now. What already stands in a world stays.
- People of buildings are there when a player is 40 blocks away, and no longer appear in front of him. 1.12.2 used the range of each spawner, mostly 16. `spawners.residents_range = 0` brings that back.
- People of factions say something else with each click, and have 409 more sentences, written for this port (`aaf89fcd6`). In 1.12.2 each had one for life. `standing.dialogue_goes_on = false` brings that back; the new sentences are in files of their own, `aw_dialogue/more`, so a datapack can take them out.

### Different between alpha 13.1 and alpha 13.2

All in `fd6616fb0`.

- Old buildings have more fitting creatures where today's mods are installed: Dungeons2, Dungeon Denizens, Grimoire of Gaia, Iron's Spells, Mob Classes, Alex's Mobs, Bones Uprising, Vampirism and Ice and Fire. Each one is in [docs/entity-replacements.csv](docs/entity-replacements.csv) with its strength.
- Without Vampirism, vampires are people of Ancient Warfare's vampire faction instead of zombies.
- Haunted guards and bone knights no longer stand in for ordinary skeletons and flying weapons.
- Traders of factions can use the coins and the purse of Numismatic Overhaul: `money.provider` in `ancientwarfare-npc-server.toml`. Coins in chests and pockets follow, and a click with coins of Ancient Warfare puts their value into the purse.
- Foods and crops of Pam's HarvestCraft are those of HarvestCraft 2 where it is installed, instead of bread. Raw fish is fish.
- Bottles of Rustic are the bottle of the same drink, in trades, chests and buildings. They were "Uncraftable Potions". Its logs are logs; they were apples.
- Sleeping bags come from Let's Do Camping where Comforts is missing, hang gliders from Reliable Gliders.

### Different between alpha 8 and alpha 9

- All weapons reach exactly as far as in 1.12.2, with Better Combat too. Alphas 2 to 8 took half a block off there.
- Enchanted books and gear in old chests have their enchantments again. In alphas 1 to 8 they were blank.
- Equal coins, contracts and plans are told apart by data components; commands and datapacks write `[ancientwarfarenpc:metal="gold"]` instead of `{metal:"gold"}`.
- Settings of a server are in `config/ancientwarfare-*-server.toml`. A file of the same name in `world/serverconfig` counts for that world only. On 1.20.1 they were only there.
- Datapacks have to be converted, see [docs/datapack-reference.md](docs/datapack-reference.md).

### New content that 1.12.2 did not have

- Block `ancientwarfarestructure:building_marker`.
- Items `gate_vertical_wooden`, `gate_vertical_iron`, `gate_single_wood`, `gate_single_iron`, `gate_double_wood`, `gate_double_iron`, `gate_drawbridge` in place of `gate_spawner`, and one spawn egg per NPC role of a faction. `npc_spawner` is the contract for people one hires.
- Commands `/aw structure`, `/aw encounter`, `/aw loot`, `/aw conquest`, `/aw compat` with `integrations` and `access`, `/aw faction`, `/awresearch list`.
- Datapack folders `aw_research`, `aw_replacements`, `aw_buildings`, `aw_encounters`, `aw_loot`, `aw_factions`, `aw_trades`. See [docs/datapack-reference.md](docs/datapack-reference.md).
- 740 replacement rules for content of other mods. Every single one is in [docs/block-replacements.csv](docs/block-replacements.csv), [docs/entity-replacements.csv](docs/entity-replacements.csv) and [docs/replacement-matrix.csv](docs/replacement-matrix.csv) with its reason.
- Six example datapacks in `examples/`.

### Converted data

Nothing below was edited by hand. Scripts in `tools/` read the 1.12.2 files and give the same result every time, so every change can be found by reading the script.

| Data | Script | What changed on the way |
|---|---|---|
| Research, gated recipes | `convert_core_data.py` | Format, item names. Only recipes whose items exist |
| Loot tables | `convert_loot_tables.py` | Item names; items of other or unported mods go through the replacement rules when rolled |
| Factions, weapons, voices, skins | `convert_npc_data.py` | Registry files became one file per faction. Values unchanged |
| 132 trade lists | in game, `/aw structure convert` with `faction_trade_lists.json` in `aw_exports/legacy_input` | One file per list, items renamed by the game itself. Names in lower case with underscores |
| Block models, textures, sounds | `convert_structure_assets.py` | Same pictures, new paths. Only sounds that a template plays are included |
| Building templates | in game, `/aw structure convert` | Blocks and creatures renamed to 1.21.1. The originals stay in the 1.12.x branch |
| All of the above but the last | `convert_datapack_1_21.py`, run by `regenerate.py` | From the format of 1.20.1 to that of 1.21.1 |
| Kinds of weapons, shields, tools | `item_tags.py` | New; since 1.21 Minecraft wants tags for it |
| Territories, biomes of 1.12.2 | `convert_worldgen_data.py` | `registry/structure/territory_settings.json`; what became of each biome is new, written for this port |
| Towns | `/aw structure convert ancientwarfare` with the ten `.awt` files | `template/…/towns/town_templates/*.awt` |
| Replacement rules | `legacy_replacements.py` | New, written for this port |
| How Better Combat swings the weapons | `weapon_attributes.py` | New, written for this port |

### Not in this port yet

Nothing that we know of. The parity review (R0) compares once more. [docs/parity.md](docs/parity.md) compares feature by feature and [docs/BACKLOG.md](docs/BACKLOG.md) gives the order.

### Settings

[docs/config-map.csv](docs/config-map.csv) lists all 163 settings of the 1.12.2 version with their new name or `pending`. New settings are explained in the config files themselves.

## Log of this port

Newest first. One entry per pushed milestone.

| Date | Commit | What |
|---|---|---|
| 2027-01-02 | `27f5af53c`, alpha 15 | Hired siege engineers hurt other players only where players may fight; shots of players in adventure mode change nothing |
| 2027-01-02 | `ded893a57`, alpha 15 | M7-4 to M7-6: siege engineers, engines in old buildings, files that make any item ammunition, a battle of 20 engines and 60 people measured |
| 2027-01-02 | `5c6f8b61f`, after alpha 14.1 | M7-2 and M7-3: siege engines are loaded, aimed and fired, by looking or with the keys of 1.12.2; rams ram |
| 2027-01-02 | `f401df7a8`, after alpha 14.1 | M7-1: all vehicles can be made, placed, driven, filled and packed up. Recipes may take several things from one place of the grid |
| 2027-01-01 | `2a17113da`, alpha 13 | Soldiers with a raised shield no longer stop the server when their enemy is suddenly gone; that could happen in alpha 12.2. They keep fighting whom they were told to fight |
| 2026-12-31 | `46bdb86a1`, alpha 13 | A world can be closed while buildings of new land are pending; since alpha 12.1 that could hang. Looking for a place for a town has a thread of its own. Pictures of a town in the client script |
| 2026-12-31 | `986bae93d`, after alpha 12.2 | M6a-4: towns. Empire, Norska, Nogg, Sarkonid and the undead, walled and open, with streets, halls, houses, lamps and outskirts; kinds of towns are data files, and `.awt` files of 1.12.2 can be converted. `/aw worldgen towns` and `town`. Items in buildings are no longer lost for an enchantment nobody can name. Buildings of new land no longer wait a minute for each other: two of them, or two steps of one, dropped the chunk they shared |
| 2026-12-31 | `399bd842c`, alpha 12.2 | For other mods: `FactionPeople` says what a faction thinks of a player, `OtherPeople` lets their creatures count as somebody's people, `Access.relation` and `Access.allows` are public. Soldiers of factions stop fighting a player when peace is made |
| 2026-12-31 | `18a027796`, after alpha 12.1 | No monsters appear in buildings that forbid them, until they are taken. Buildings made of the blocks of their biome, and with a biome of their own. The scanner has a window for where a building comes by itself. Own buildings stand first in lists. A building can only be claimed when its creatures are loaded. Buildings are looked up by chunk |
| 2026-12-31 | `fcb3375e0`, alpha 12.1 | Soldiers led by another mod: archers go to their place before they shoot, nobody runs more than 24 blocks from post or leader (`hired.outside_task_range`), `whereabouts` is right while somebody is being packed up. All hired people: who stops short of where he is going walks the last steps, and does not search for a path all the time when there is none |
| 2026-12-31 | `01d019ad8`, after alpha 12 | A public place for other mods to give orders to hired soldiers, `HiredOrders`, and to ask what became of somebody, `HiredPeople.whereabouts`. Nothing changes without such a mod |
| 2026-12-31 | `2f93cb837`, after alpha 12 | All 1,471 buildings of 1.12.2 are in the mod and switched on. Packs, categories and single buildings can be switched off and made rarer in `ancientwarfare-library-common.toml`; packs of others go into `config/ancientwarfare/structure_packs`. A changed setting for territories counts at once |
| 2026-12-31 | `b877ba820`, `82ff6eb88`, after alpha 12 | M6a-1 and M6a-2: territories, and buildings that come into new land by themselves, on eight kinds of terrain, with slopes. Packs converted before have to be converted again for it. Frames and pictures in buildings no longer fill the log |
| 2026-12-31 | `21568e6e8`, alpha 12 | M5-4: spells of Spell Engine and mods built on it, for casters of factions and encounters. Its spells know friend from enemy among our people. M5 complete |
| 2026-12-31 | `47b4668c9`, after alpha 11 | M5-3: archers shoot as in 1.12.2 (60 blocks, full strength, steady pace), three settings for them, drawn bows are seen, two commands for standings. The rest of the fork's changes to people compared line by line: nothing else was missing |
| 2026-12-31 | `b12a7d923`, after alpha 11 | M5-2: bards of factions and players, four instruments. Old files keep the kind of backpacks and instruments; an item with a new name counts as present for replacement rules |
| 2026-12-31 | `29b419e82`, after alpha 11 | M5-1: people of factions talk, stealth, rivals |
| 2026-12-30 | `68c6e739b`, `377bc3cf1`, alpha 11 | M4-4: the shaft coupling for Create. M4 complete |
| 2026-12-30 | `9239ba6f7`, `b5d165ef0`, after alpha 10 | M4-3: backpacks, mailboxes, couriers with routing orders, traders with trade orders |
| 2026-12-30 | `bb1e38a7a`, after alpha 10 | M4-2: warehouse with all its blocks, automatic crafting. The Engineering Bench and the warehouse's table share one grid |
| 2026-12-30 | `b6c4478ac`, after alpha 10 | M4-1: torque machines, Forge Energy, work sites and research bench driven by them |
| 2026-12-30 | `78d3699d2`, alpha 10 | The places of a written order show their numbers, also from the other hand, with the setting `render_work_points`. M3b complete |
| 2026-12-30 | `318e9b5bd`, after alpha 9 | M3b-5: Dynamic Trees, Serene Seasons, crops of Farmer's Delight and Farm & Charm, working hours by dimension. With this M3b is built |
| 2026-12-30 | `72c5aa3b0`, after alpha 9 | M3b-4: quarry with its three upgrades, simple and deluxe chunk loader, chunk loader upgrade for the other sites |
| 2026-12-30 | `c7509481f`, after alpha 9 | M3b-3: animal farm and fish farm, with animals of Livestock Overhaul and fish of Aquaculture. Work sites can have a page of settings |
| 2026-12-30 | `dfa94e5ac`, after alpha 9 | Fixed: a tree farm that got seeds of Dynamic Trees stopped the server (BUG-M3B-01). Its trees are left alone, because their wood would be lost. New block tag `ancientwarfareautomation:not_felled` |
| 2026-12-30 | `b0d265200`, after alpha 9 | X-04: upgrades of work sites save the 5 to 35 % that were meant, with settings and the old way as an option. M3b-2: tree farm and fruit farm. First pages of the [wiki](docs/wiki/Home.md), with all settings |
| 2026-12-30 | `8fcfbc70c`, after alpha 9 | M3b-1, first part: crop farm with area, storage, sides and upgrades for size, tools and enchanted tools; workers and researchers at work; work orders with night shift; nine machine parts; `aw_farming` datapack files. New mod id in the jar: `ancientwarfareautomation`, as in 1.12.2 |
| 2026-12-30 | `9b3f35e39`, after alpha 9 | Hired people have a permanent identity, beyond what 1.12.2 had: [docs/hired-people.md](docs/hired-people.md). The baton keeps people who are packed up, fallen or away, and has a new command "Show the group" with a list to remove them. Copied contracts bring somebody new. A new owner starts without the orders of the last one. Buildings with hired people in them bring new persons each time. New public class `npc.api.HiredPeople`. NPC network version 3: server and clients need the same version. A baton used with this version is empty in alpha 9 |
| 2026-12-30 | `443299f94`, `43e192a13`, `aee6d4edd`, alpha 9 | N0: Minecraft 1.21.1 and NeoForge. Data components, payloads, tags for the kinds of items, datapack converter, one script for all generated data. What players notice is under "Different between alpha 8 and alpha 9"; what was found on the way is BUG-N0-01 to -06 in the issue register |
| 2026-12-29 | `8fe78c283` to `fbbe272c6`, alpha 5 | M2e-1: large buildings can be taken back. Every old template placed and taken back by script, and what that found: walls, fences and torches of large buildings, contents of chests in the way, spawners and dried farmland left behind by undo, things lying around afterwards. Recorded late: `fe6396a4d` (nobody climbs out of a coffin when a building is taken back) and `98bd0ee9e` (vines turned back to their trunks) |
| 2026-12-29 | After alpha 5, the mod itself unchanged | `tools/verify/verify-aw2.ps1` runs all automatic checks on a Windows computer, client included, and writes a summary. The scripted client no longer takes the mouse. The test mod can run all tests by itself and stop the server (`-Dawtest.auto=true`) |
| 2026-12-29 | Alpha 6 | M2e-2: settings screens for spawner, loot containers, sound block and gate; building markers for guards, traders and encounter files, which take the building's faction if they have none of their own. Fixed: NPCs from markers always belonged to the empire; scanner and builder could not click a spawner. Clicking a spawner no longer prints its settings in chat (`/aw encounter info` still does). Network version 3: server and clients need the same alpha |
| 2026-12-29 | Alpha 7 | M2e-3 and M2e-4: statues with the recorded poses and a window to pose them, figures on stakes; JSON Schemas for all datapack formats (`tools/make_schemas.py`); example `aw_hamlet` of jigsaw pieces; settings `authoring.scanner_skipped_blocks`, `spawners.excluded_entities`, `loot.excluded_loot_tables`. `$schema` may stand in every datapack file. Fixed: missing textures of the new markers, of breaking weapons and on a few faces of long weapons; stakes that should not burn. The template converter refuses to work where another mod keeps Minecraft from upgrading old creatures. Convert old templates again to get their statues |
| 2026-12-29 | `73f980034`, alpha 4 | M2d: trade with faction traders, the 132 trade lists of 1.12.2, guarded chests, slow digging, fireproof demons, `spawner_conquer_resistance`. The tests run in a flat world with a fixed seed |
| 2026-12-29 | after `b5218c1f5` | Roadmap, issue register, test matrix, architecture, plans and audits; settings compared with the code again. No change to the mod |
| 2026-12-29 | `b5218c1f5`, alpha 3 | From the second test in game: shields could not be raised in time against NPCs with Better Combat, and the guards of the example buildings stayed away from neutral players |
| 2026-12-29 | `5ef32e985`, alpha 2 | From the first test in game: the torch of the example farm hung on the door, its animals could step over the fence from a hay bale, and dying barbarians were silent. New: Better Combat for NPCs on the code of Bannerhost, entries for all weapons. Corrected: pace, reach and weapon effects of NPCs |
| 2026-12-29 | `9bfee9f3d` to `f699069c3` | Change record, decision log and comparison with the Remastered port. No change to the mod |
| 2026-12-29 | `a0636f0cc`, `1ff3ef55e` | Food bundle. Names of converted creatures of other mods no longer get lost |
| 2026-12-29 | `ef32c2e40`, `15bc64e2e` | Large buildings over time, survival construction, gates, sound blocks, replacement weights, example packs. Undo no longer leaves fire pits behind |
| 2026-12-29 | `a3c1db89d`, `34e7ebfd4` | Faction NPCs, weapons, shields, voices, skins, spells |
| 2026-12-29 | `f03b568c5` | Encounters, loot containers, furniture, taking buildings over |
| 2026-12-29 | `c0fc93499`, `7b35915c8` | Building tools, datapack export, template converter |
| 2026-12-29 | `4bf869dc2` | Replacement rules |
| 2026-12-29 | `17331635b` | Audit, build, research |

## Rules for keeping this file true

1. A commit that changes what a player, server owner or datapack author notices changes this file too.
2. A choice with a real alternative gets an entry in `docs/DECISIONS.md`: what, why, what was rejected.
3. Code or assets from anywhere else are named here with source, version, author and license **before** they are committed.
4. Generated data is changed through its script, never by hand.

`python tools/check_change_record.py` lists commits that touched the mod but not this file.
