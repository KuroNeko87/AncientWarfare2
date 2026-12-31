# Decisions

Why this port is the way it is. New entries go at the end and keep their number. A decision that is dropped stays, marked *Replaced by*.

**By** says who decided: *Owner* is KuroNeko87's instruction, *Port* was chosen during the work and can be changed.

## Foundation

| # | Decision | Why | Rejected | By |
|---|---|---|---|---|
| 1 | Start from the Tweaked 1.12.2 fork at `fb348b771` | Its friendlier factions are the point of this version | Upstream (lacks them); the Remastered port (unknown changes, see 2) | Owner |
| 2 | Do not use the Remastered port as a source | When the work started nobody could say what it had changed. It turned out to come from the original, without any Tweaked change | Copying parts of it | Owner |
| 3 | *Replaced by 70.* 1.20.1 Forge first, 1.21.1 NeoForge later | The pack is on 1.20.1 | Both at once | Owner |
| 4 | Rewrite in modules instead of translating file by file | Most 1.12.2 classes rest on code that no longer exists | Mechanical translation | Port |
| 5 | Keep the old mod IDs and names | Templates and datapacks refer to them | One namespace for everything | Port |
| 6 | Register a mod ID only when its module has content | An empty mod claims something that is not there | Five IDs from the start | Port |
| 7 | One jar without required libraries | Fewer ways to break a pack | GeckoLib or similar | Port |
| 8 | Never bundle other mods. Reach optional ones without needing them | Licenses, and the mod must start alone | | Owner |
| 9 | Convert data with scripts that can be run again | Every change can be read and repeated | Editing by hand | Port |

## The move to 1.21.1

| # | Decision | Why | Rejected | By |
|---|---|---|---|---|
| 70 | From alpha 9 on, development is on Minecraft 1.21.1 and NeoForge. 1.20.1 stays at alpha 8 and gets fixes only | The owner's new pack is on 1.21.1. Work sites, automation and vehicles would otherwise be written twice | Finishing 1.20.1 first | Owner |
| 71 | The code of alpha 8 is moved, not started anew | Its rules were checked against 1.12.2 and have 140 tests; only what touches Minecraft had to change | Starting from the 1.12.2 source again | Owner, on advice |
| 72 | Commands to one's people stay those of 1.12.2. Bannerhost is no part of this | Parity comes first; Bannerhost gets an interface of its own, made separately | Replacing the baton now | Owner |
| 73 | Which mods stand in for others is decided in the integration step. Until then only what the 1.21.1 pack has is written down, in [pack-1.21.md](pack-1.21.md) | The pack is still changing | New rules now | Owner |
| 74 | Items keep their data in data components, one for each fact, and only the converter and the tools read the old form | Minecraft offers it, other mods and datapacks can read it, and equal items stack | One component that holds the old NBT | Owner's standard |
| 75 | Weapons reach exactly as far as in 1.12.2, stated as the attribute `entity_interaction_range`, with and without Better Combat | Better Combat 2 adds to the attribute instead of replacing it, so the half block of 38 is not needed | Keeping the correction | Port |
| 76 | Undead of factions state what follows from being undead one by one: harmed by healing, healed by harm, no poison, no regeneration, no drowning, more damage from Smite | `MobType` is gone, and Minecraft's entity tag cannot depend on the faction | Making all people of factions undead by tag; a type for each faction | Port |
| 77 | Our weapons and shields are in `minecraft:swords`, `minecraft:enchantable/durability`, `c:tools/melee_weapon` and `c:tools/shield` | Up to 1.20.1 enchantments followed from the class of the item | Own enchantment rules | Port |
| 78 | The converters of 1.12.2 data still write the format of 1.20.1, and `convert_datapack_1_21.py` turns that into 1.21.1. `tools/regenerate.py` runs all of it and compares | One tool for our data and for everybody's datapacks, tested on 1,147 files | Changing each converter | Port |
| 79 | Items of a loot table get their components before their number | 1.21 refuses components for a pile that is larger than the item allows, and two potions of healing became two of nothing | Leaving the order of 1.12.2 | Port |
| 80 | The owner's prompt for ongoing ports is adopted. Its records map to the files here, see [INDEX.md](INDEX.md); its phases to our milestones, see [MASTER_ROADMAP.md](MASTER_ROADMAP.md) | The same way of working in all his ports | Renaming files and milestones | Owner |
| 81 | The integration with Better Combat stays as it is: optional, against its interfaces, nothing copied or passed on. The question about the GPL is reviewed before a release and does not hold up development. [Facts](better-combat.md) | "All Rights Reserved" does not by itself forbid working together with a separately installed mod | Removing or rewriting it now | Owner |
| 82 | Hired people have an identity of their own, apart from the entity's UUID. This goes beyond 1.12.2 and comes before M3b, so that work sites can use it. [Rules](hired-people.md) | Packing and revival make a new entity, and the baton forgot everybody who went through either. The owner wants it as the ground for Bannerhost and does not compromise on it | Reusing the entity's UUID: Minecraft refuses the revived one while the old body is there | Owner |
| 83 | The world keeps a small list of which body each person lives in, as saved data | Only so a copied contract is noticed while the original is asleep. It costs two UUIDs for each living person, is changed only when somebody gets or gives up a body, and is never asked each tick. If it is behind after a crash, somebody loses the place in a group and nothing else | Looking only at loaded people; loading chunks to look; keeping level or belongings there | Port, asked for by the owner |
| 84 | People of older worlds take the UUID of their present body as identity | Old batons remember that very UUID, so they stay right even if somebody is packed up or revived first. Nothing has to be rewritten | A random one, and exchanging it in the baton at its next use: too late for whoever was packed up before | Port |
| 85 | Whoever is away stays in the baton's group, counts towards the 64 and is removed only by the player, in a list that opens with a new command of the wheel | A group that forgets on its own is what was to be repaired. No new key, see 67 | Not counting them; removing the lost by themselves | Owner; the list: Port |
| 86 | Two loaded bodies with one identity both stay. The one the world knows is found. Only a contract makes a new identity | A chunk that loads must never make the original somebody else, and nobody disappears | Changing or removing the later one | Port, by the owner's rules |
| 87 | Work sites do not remember who works there. Workers carry their order or look for a place each time | There is nothing that could be wrong after packing, revival or a sale, and the owner is asked at each delivery | A list of workers in the site, by person | Port |
| 88 | What crop farms know is one kind of datapack file, `aw_farming`, for exceptions only | Ordinary crops of any mod are recognized by their stages, so most need no file | Three lists as in 1.12.2; one entry for every crop | Port |
| 89 | Machine parts are nine items | Recipes and research of this and other mods ask for gears by tag, and a tag holds items, not components | One item with a component, as with upgrades and coins | Port |
| 90 | **X-04:** upgrades of work sites save a part of the cost, `cost = base * (1 - efficiency) * multiplier`. A correction of 1.12.2, on by default, with `legacy_efficiency` for the old way | The code of 1.12.2 says `50 * 1 - bonus` where `50 * (1 - bonus)` was meant, so upgrades for diamonds and steel saved less than 1 %. Now the best two save 35 %, which is about 54 % more work where energy is what is missing. The shares are those of 1.12.2 | Keeping it as it played; correcting it without a way back | Owner |
| 91 | One class, `WorkEnergy`, works out what every site pays. A site only says how much work something is. The number is worked out once and used both to ask and to pay | No site, also none to come, can count differently or ask for less than it takes. Never less than 5 % of the full price; no unit of work means no work, not free work | A method that each site overrides, as it was | Port |
| 92 | **Rule for all corrections:** intentional mechanics are preserved, demonstrable errors in the code are corrected, and where a correction matters for balance the old way stays as a setting | Fidelity is to what was meant, and packs balanced around the old numbers must not break | Copying every slip; correcting silently | Owner |
| 93 | Trees no file names: trunk is every log of the same mod except stripped ones, leaves are the tag `leaves` | 1.12.2 took everything of the material wood, planks and houses too. That material does not exist any more | Only the log one starts with, which leaves branches of mixed trees standing | Port |
| 94 | The page of settings in the wiki is written from the files that the mod makes | It cannot be wrong about a default | By hand | Port |
| 95 | A tree of Dynamic Trees will cost the tree farm energy by the amount of wood it gives, although it falls in one cut | A large tree stays more work than a small one, as with ordinary trees | One price for each cut | Owner |
| 96 | Work that costs more than a site can store is paid for in parts, over several deliveries, and done when it is paid in full. The part already paid is saved | A large dynamic tree can cost several times the 150 units a site stores, and would otherwise stand forever or be too cheap | A larger store for such sites; a limit to the price | Owner |
| 97 | The animal farm decides by entity tags what is a cow, a sheep, a chicken or a pig (`livestock/…`, with the common tags `c:cow` and so on). It asks an animal what it eats and whether two would mate, and milks and shears animals of other mods by holding a bucket or shears against them, as a player would | Mods such as Livestock Overhaul put their own animals in the place of the game's, with males and females, rests after milking and wool of their own. All that is kept without a line about any mod | Classes of the game only, as in 1.12.2; code for each mod | Port |
| 98 | Culling spares animals with a name or a rider, and leaves two that can have young as long as the number allows | In 1.12.2 a named cow went to slaughter like any other. With males and females, the last bull would be gone soon | As in 1.12.2 | Port |
| 99 | One cow gives milk as often as many; drops of culled animals grow by up to the level of the enchantment | Both are slips in the 1.12.2 code: its sum gave a single cow a chance of zero, and Fortune I added a number from zero to zero. Decision 92 applies; neither matters for balance, so there is no setting | Copying them | Port |
| 100 | The fish farm draws treasure itself, in the share of 1.12.2, and leaves the rest to the game's fishing table | Since 1.16 that table gives treasure only to a hook in open water, and there is no hook. So fish of other mods and datapacks count | No treasure; a table of our own | Port |
| 101 | The quarry digs to one block above the bottom of whatever world it stands in | 1.12.2 dug to height 1, one above the bottom of its time. Today that would leave the lower half, with the diamonds, untouched | Height 1 as a number | Port |
| 102 | The quarry waits at a chunk that is not loaded instead of loading it; other sites leave such places out as before | Loading land is what the upgrade is for. In 1.12.2 the quarry loaded each chunk with every look, upgrade or not | As in 1.12.2 | Port |
| 103 | What a block gives is worked out once and other mods are asked once (`BlockDropsEvent`), however long the storage is full. A block that another mod protects is passed | Asked every second, mods that count or reward would do so every second, and the yield could be rolled again until it is good. A protected block stopped the quarry of 1.12.2 for good | As in 1.12.2 | Port |
| 104 | The two chunk loader blocks come with M3b instead of M4 | Two upgrades are made from them; without them nobody could have those in survival | Other recipes for the time being | Port |
| 105 | One setting switches all chunk loaders off | Forge had a file with limits for that, NeoForge has none | None | Port |
| 106 | A dynamic tree is felled when it has stopped growing; a setting can fell it from a number of logs on | A sapling of that mod is a thin trunk at once and holds nothing worth felling. That it stops growing is the only sign of age it has itself | A fixed size, which fits one kind of tree and not the next | Port |
| 107 | Bone meal goes to its saplings, not to its trees | One portion makes such a tree grow by one of some hundred steps. A farm would use up the store without anybody noticing | Fertilizing trees too | Port |
| 108 | Seeds keep a distance of four blocks, by a setting | On every field, no tree would find room | Leaving it to the fields one switches off | Port |
| 109 | Serene Seasons is asked before anything is sown or fertilized | It stops bone meal only in the hand of a player, so a farm would have grown wheat in winter | Leaving seasons to that mod alone | Port |
| 110 | Crops of other mods are described by farming files. New for it: `pick`, `grow`, `drop_most`, `in_water` | So others can do the same for the next mod without code | Code for each mod | Port |
| 111 | Where the sun stands still, people work without sleep, except in a list of dimensions that go by the clock | 1.12.2 did this for the Twilight Forest only. In the Nether its people slept forever, and those on a night shift worked forever; as this port was, night shifts never worked there | As in 1.12.2 | Port |
| 112 | A connection to Bannerhost will be a mod of its own that uses the public interfaces of both; neither depends on the other. It is not begun before Bannerhost's interface is implemented and tested. [Requirements](MODERNIZATION_BACKLOG.md#x-01-a-bridge-to-bannerhost) | Both mods stay whole without each other | An adapter inside this mod, as planned before | Owner |
| 113 | No counter of bodies and no calls for packing, death and forgetting. Identity, ownership and permissions stay as they are, and Ancient Warfare alone decides about the life of its people | The identity and `HiredPeople` are enough as a foundation | The hooks an earlier plan listed | Owner |
| 114 | Forge Energy is taken only as whole units that are paid for. [Plan of M4](plans/M4.md#corrections) | 1.12.2 charged whole units and credited fractions, so a machine that is almost full got a little for nothing, every tick | Keeping it | Port, decision 92 |
| 115 | The part of its energy that a machine keeps can only be set from 0 to 1. Settings that did nothing are left out or work now | More than 1 made endless energy, as its own comment said | Any number | Port |
| 116 | The energy of a flywheel goes to the block that counts from now on when it is built on, never more than fits. Breaking that block still loses it | It stayed in a block that no longer counted and was gone from sight | Losing it; dropping it with the item | Port, decision 92 |
| 117 | Light, medium and heavy machines are blocks of their own (`torque_shaft_light`), as all things with damage values. Flywheels and sails find their shape by themselves, also when a building or `/fill` places them | Recipes, tags and loot can name them; 1.12.2 looked only when a player placed one | One block with a property | Port |
| 118 | A stirling generator gives back the empty bucket of lava. The factor of the hand crank counts for the crank alone | The bucket was destroyed; the factor also changed all work at work sites, which its name and comment do not say | Keeping both | Port, decision 92 |
| 119 | Machines of other mods cannot pull energy out | 1.12.2 pushed only. A pulling cable would drain flywheels | Letting them pull at the front | Port |
| 120 | Storage, interfaces and signs have an owner. A warehouse counts only blocks of people who belong together | In 1.12.2 anybody could put a control block beside a stranger's warehouse and empty it | Trusting claims alone | Port |
| 121 | A warehouse holds no list of its own; what is shown is counted from the storage blocks | 1.12.2 kept a second count, which could differ from what was there | A cache that is saved | Port |
| 122 | Things of a mod that is gone stay in storage blocks unseen, take up their room, and are back with the mod | They would be lost at the first save, up to 1,728 at once | Vanilla's way, which drops them | Port |
| 123 | Automatic crafting starts only if products and remains fit. Interfaces take turns | 1.12.2 dropped the whole stack on the ground if only a part of it fitted, and so doubled that part | Dropping only the rest | Port, decision 92 |
| 124 | The debug command `/awwarehouse` is left out | It looked for errors of the second count that is not there any more | - | Port |
| 125 | The backpack is built in M4 instead of M6b; four items for the four damage values. Its contents are Minecraft's `container` component | Couriers and traders cannot work without one | Letting them carry without | Port |
| 126 | A mailbox sends only to a name that a box has, and at most 1,024 stacks are under way to one name. Names come and go with the boxes; there is no list to tend | In 1.12.2 mail to nobody piled up in the file of the world, without limit | Keeping it, or throwing it away | Port, decision 92 |
| 127 | A mailbox may send without a name of its own. Pipes only take from the side of what arrived | 1.12.2 sent nothing then, without saying so; things piped into the half for arrivals stayed there for ever | - | Port, decision 92 |
| 128 | Couriers count and move by the same rule for wear and data. A stop with something unknown on it is left out as a whole | 1.12.2 counted by one rule and moved by another, so "up to 10" moved more. With an unknown thing gone from "all but", it would be carried off | Ignoring only the unknown thing | Port, decision 92 |
| 129 | "At least" moves all there are, as in 1.12.2, though its manual says up to the number | It is what routes built then do | Following the manual | Port |
| 130 | A trader stands still while somebody trades with him, and goes on with his goods if there is no place to eat | In 1.12.2 he walked away from customers, and stood still for ever without an upkeep point | - | Port, decision 92 |
| 131 | Goods and payment of a trader are exchanged in one step on a copy of the backpack, and it is the very items that change hands | 1.12.2 gave out copies of what was painted on the order; a worn sword became a new one | - | Port, decision 92 |
| 132 | New orders in the hand of a trader close the window of his customer | The number of an offer would mean another one | - | Port |
| 133 | With Create: one block that turns its rotation into torque, 256 stress for 1 torque a tick. Only this way round, and it stores nothing | Create has no Forge Energy of its own, so its machines and ours had nothing to do with each other. At this rate the small water wheels of both mods are worth the same. The way back could turn our wind and water into Create's stress at a rate its authors did not weigh | Both ways; leaving it to add-ons | Port, W-043 |
| 134 | The coupling exists only while Create is there. Its class files are compiled against Create's code (MIT); nothing of Create, neither code nor pictures, is in our jar | Create is optional | A block that does nothing without it | Port |
| 135 | Windows get from the server what decides how many places they have | A client that has not heard of the block or the thing yet was thrown off the server | - | Port |
| 136 | Nemesis pairs are `rivals` in the faction files, any number for each. What people say is in `aw_dialogue`, where files add up | Datapacks can add, change and remove them, and factions of a pack can take part | A list in the settings, as in 1.12.2 | Port |
| 137 | Our stealth and Minecraft's both apply, whichever hides better. Also for thieves | Without armor Minecraft hides the invisible better than 1.12.2 did; taking that away would surprise people | Only ours | Port |
| 138 | The sentence of a person follows from who he is and is not saved | In 1.12.2 it changed with every load | - | Port |
| 139 | The four instruments, one item with damage values in 1.12.2, are four items. The old name leads to the lute, and `ancientwarfare:backpack` to the smallest backpack, for buildings and trade lists made before. The converter of old files looks at the damage value | Damage values are gone. Without this, items vanish from chests and offers of traders close | One item with a component: recipes, tags and other mods would not see the difference | Port |
| 140 | A bard who is asleep is silent. A list has at most 32 songs of up to an hour | A bed next to a tavern would be no use; a request from a client needs limits | No limits, as in 1.12.2 | Port |
| 141 | A sound that does not exist stays in the list and takes its time in silence | Its mod may come back, and the rest keeps its rhythm | Removing it | Port |
| 142 | Archers are those of 1.12.2 again: 60 blocks, full strength at any distance, a steady 45 ticks (35 for players' archers), little spread. So far they were Minecraft's skeletons: 20 and 24 blocks, weak up close, wide of the mark. `archer_range`, `mounted_archer_range` and `archer_spread` soften it | Fidelity. It makes buildings with archers harder, so there are settings | Keeping the skeletons | Port |
| 143 | Mounted archers shoot as far as others, with a setting of their own | The description in 1.12.2 says half, its code never did it; players know the code | Half | Port |
| 144 | Spell Engine supplies the spells that Iron's Spells does not know, or all if that is missing. Casting uses the calls it has for its own summoned creatures; Wizards' spells stand in for those of Electroblob's where something like it exists, the rest is left out | GPL 3 like this mod as a whole, runs on servers. The calls are not its public interface and may change; then the integration reports it and creatures fight without spells | Only Iron's Spells; reflection as for that one, which would only hide the same dependency | Port |
| 145 | For Spell Engine our people say themselves who is friend, enemy or bystander | It sorts creatures by their kind, as a player sees them: spells around the caster passed over an iron golem that was attacked and would have hit comrades | Its own table | Port |

## Missing content

| # | Decision | Why | Rejected | By |
|---|---|---|---|---|
| 10 | Rules in datapacks replace content of missing mods | Buildings used dozens of mods that are gone | Skipping such buildings (1.12.2); turning blocks into air | Owner |
| 11 | Nothing disappears silently; missing content is listed before building | Players should know before they confirm | A line in the log | Owner |
| 12 | Structure files keep the original names | The same file becomes complete when the mod or feature arrives | Converting for good | Port |
| 13 | Never copy block data from one mod to another | It can crash or duplicate items | | Owner |
| 14 | Ordinary enemies are not replaced by bosses. Haunted Guard and Bone Knight stay rare, with weights in the config | Balance | Equal chances | Owner |
| 15 | Bosses'Rise and Mobs of Mythology are only suggested | No old creature is their natural match | Built-in rules | Port |
| 16 | Dragonfruit and cashew give way to a spore blossom or roots | They were used bare inside stone, where the new fruit cannot stay | Adding leaves, which changes the building | Port |
| 17 | Iron's Spells takes the place of Electroblob's Wizardry | It does not exist for 1.20.1 | | Owner |

## Buildings

| # | Decision | Why | Rejected | By |
|---|---|---|---|---|
| 18 | Vanilla structure files and datapacks instead of `.aws` | Other tools and mods can read them | A new private format | Port |
| 19 | Large buildings are built over time, one after another. (Until alpha 5 they could not be undone; see 50) | One tick froze the server | Placing all at once | Port |
| 20 | Construction sites act as the player who placed them and ask for each block | Claims must hold. An action that cannot be checked is refused | Acting as the server | Owner |
| 21 | Sites take materials while building and never build loot, spawners or creatures | Materials must not become treasure | Payment beforehand (1.12.2) | Port |
| 22 | A gate is an entity plus invisible blocks | Pathfinding, light and other mods meet ordinary blocks | Only an entity | Port |
| 23 | Faction gates open for friends and conquerors, and guards use them | In 1.12.2 guards were locked in and conquerors locked out | 1.12.2 behaviour | Port |

## Encounters, loot and people

| # | Decision | Why | Rejected | By |
|---|---|---|---|---|
| 24 | Spawners do not tick; one scheduler serves those near players | 35,000 placed spawners must cost nothing while asleep | A ticker in each | Owner |
| 25 | Old settings and new encounter files use the same code | One behaviour to test | Two spawners | Port |
| 26 | The defaults repeat 1.12.2; everything new is opt-in | Old buildings keep their balance | New balance for all | Owner |
| 27 | Loot is rolled through Minecraft's normal tables | LootJS, Loot Integrations and similar mods then just work | Own rolling | Port |
| 28 | Plain chests are given to Lootr if it is installed | One loot system in a pack | Two side by side | Port |
| 29 | Fifteen roles share one class; what differs is data | 44 factions can be changed without code | A class per role | Port |
| 35 | NPCs fight with Better Combat on the code of Bannerhost (KuroNeko87, GPL-3.0-only, version 0.2.2, commit `91dca00`) | It already solves this for soldiers and is tested there. Both mods then fight alike in one pack | A first version written for this port alone, replaced the same day; Better Combat's own attack code, which works for players only | Owner |
| 36 | Added to Bannerhost's code here: stance between blows, movement of the whole body, wind-up in step with the animation, swing sounds. Left out: ignoring the short invulnerability after a hit | The additions make an NPC look like a player doing the same swing. Without that pause, a castle full of guards would kill in a moment | Its behaviour unchanged | Port |
| 37 | Spears are one-handed in Better Combat | Its own spear needs both hands and would switch off the shield that about 20 faction roles, and players, carry with a spear | The standard two-handed spear | Port |
| 38 | *Replaced by 75.* Range with Better Combat: half a block less than the reach in 1.12.2, but never less than its own weapon of that kind | It gives a sword 2.5 where the game gives 3, so lengths stay in proportion | The values of its presets | Port |
| 39 | Better Combat and playerAnimator are compiled against, from Modrinth's Maven, and never shipped. Unknown versions switch the animations off and say so in the log | The mod must start with any version of them | Shipping them; copying their code | Port |
| 40 | With Better Combat, NPCs have a slowest pace, a shortest wind-up and a pause after a blocked blow, all settings | Measured with a real client: a player who struck after each blow of a captain blocked 5 of the next 29, because Better Combat holds the shield down after a swing and the shield then needs 5 ticks. With the three values he blocked 13 of 13 | The pace of the weapon as in 1.12.2 (still there without Better Combat); only a slower pace, which was not enough (1 of 19); less damage | Port, after the owner's test |
| 41 | The guards of the example buildings are there for neutral players too. In old buildings, spawners behave as recorded | The Empire is neutral at first, so the tower looked empty but for its captain | Making the Empire hostile in the example | Port |
| 44 | An offer is changed as a whole or not at all, and a closed one stays in the save | Dropping one missing item from the price would make a gift of the rest. Kept, it opens again when the mod is there | Dropping the item; dropping the offer | Port |
| 45 | Traders trade with everybody, also with somebody their faction is after | So it is in 1.12.2 | Refusing enemies | Port |
| 46 | A chest is refused by whoever of the building sees the player, friend or enemy, except traders and bards | So it is in 1.12.2. The first plan of M2d said "whoever would attack", which was wrong | Only enemies | Port |
| 47 | Which containers belong to a building is written down when it is placed, not marked on the block | Lootr and other mods put blocks of their own in the place, and a mark on the block would be lost | Data on the block | Port |
| 48 | A trader without a single offer goes away after loading, as in 1.12.2; one with only closed offers stays | 13 traders in old templates have no offers | Keeping all; an empty window | Port |
| 49 | Hoppers and pipes under a guarded vanilla chest are not stopped. The mod's own loot containers give them nothing | The same as in 1.12.2. Stopping them means changing vanilla's hopper, and one has to dig through a slow wall first | Changing the hopper | Port |
| 50 | What stands in the way of a large building is written to files of the world before the first block changes, and what was built is written too when it stands | Neither memory nor a restart matters, a full disk stops the work before anything is lost, and undo can tell a player's work from the building's | Writing piece by piece while building; keeping it in memory | Port |
| 51 | Of two buildings on the same ground the newer goes first, whoever placed it | The older files know nothing of the newer building and would tear a hole into it | Allowing it with a warning | Port |
| 52 | Undo takes away sand, gravel and the like if the building brought the same kind, also where it had put nothing itself | They fall. Leaving them buried a place under thousands of blocks | Leaving them; following every grain | Port |
| 53 | Vines are turned only where they have no hold as recorded and fit completely when turned | In several templates every single vine fits after a quarter turn, so it is an old fault of the scanner and not a wish of the builder | Leaving them; turning whole templates | Port |
| 62 | One class, `Access`, answers who belongs with whom and who may do what where. Everybody asks it at the moment of the action | Rights must end when the team does, and one forgotten check opens every claim | Each feature with its own check; remembering answers | Port |
| 63 | FTB Teams and FTB Chunks are called through their API by name; Open Parties and Claims is compiled against | FTB's Maven would be a third repository that every build depends on, and it could not be reached here. The other is on Modrinth, like Better Combat | A copy of FTB's classes; no FTB support | Port |
| 64 | FTB Chunks' rules are read and applied here instead of asking its own check | That check lets everything through that is not a player who is online | A fake player, which the claim treats by other settings | Port |
| 65 | Switching a claim provider off closes the land to people and machines instead of opening it | The owner's rule: disabling an integration must never be a way around protection | Treating it as absent | Owner |
| 66 | Food and the town hall came forward to M3a; traders and couriers of players went to M4 | Hired people who cost nothing would be another game for one milestone, and two settings of M3a mean nothing without a town hall. Traders of players need routes between storages | As first planned | Port |
| 67 | The baton and written orders work without extra keys | One key less in a pack with hundreds of mods, and nothing for the client to claim | The Z key of 1.12.2 | Port |
| 68 | Shields come down again by themselves | In 1.12.2 they stayed up while somebody struck, so swords never got through; with the pace of today's fights that would be a wall | As in 1.12.2; no shields | Port |
| 69 | Soldiers attack strangers on sight by default | So it is in 1.12.2. There is a setting, and land without PvP is respected | Off by default | Port |

## Working on it

| # | Decision | Why | Rejected | By |
|---|---|---|---|---|
| 30 | Test only in separate instances and throwaway worlds | The real pack must not be harmed | | Owner |
| 31 | The test mod for finished servers is never published | It can place anything | | Port |
| 32 | Public credits name KuroNeko87 | | | Owner |
| 33 | Every change and decision is recorded in this repository | The Remastered port could not be judged because nobody wrote down what it changed | Release notes elsewhere | Owner |
| 34 | The Remastered port may be read to compare behaviour. No code or assets are taken from it. If that ever changes, `CHANGES.md` names the file, version and author first | Its data is a useful cross-check, but its models and added buildings have their own history | Never opening it; merging it | Port |
| 42 | The owner's porting standard applies: milestones with plan and audit, one record per topic, dated handoffs. Existing files keep their role instead of the names the standard proposes | A session must be able to go on from the files alone | Renaming everything | Owner |
| 43 | The numbers in the roadmap are written by a script from the records | Numbers copied by hand had already drifted apart | Counting by hand | Port |
| 54 | `tools/verify/verify-aw2.ps1` checks a milestone on the owner's computer. It is modelled on `verify-mfr.ps1` from his MineFantasy Reforged port and tests a fresh copy of the branch from GitHub in a temporary folder | The same way of working in all his ports; a real graphics card and Windows; what is tested is what everybody else gets | Patches applied and committed on his computer, as in the MineFantasy port: the branch is pushed from elsewhere here, and his project folder is only a copy of the source | Owner |
| 55 | One screen form for spawner, loot, sound block and gate. It works on a copy; the server takes only known keys within limits, from operators in creative mode who stand near | The blocks keep the data of 1.12.2, so old templates and the screens use the same thing | A container menu for each, as in 1.12.2 | Port |
| 56 | Building markers for guards, traders and encounter files. Without a faction they take the building's | One tower can serve several factions, as the owner's plan asks. A gate needs none: it is recorded as it stands. Beds, workstations and patrols follow with the workers that use them | Markers for everything now, without anybody to use them | Port |
| 57 | Changed settings start a spawner or container afresh | Counts of an old list do not fit a new one | Carrying them over | Port |
| 58 | A statue can show any creature; parts can be moved of everything shaped like a person, of vexes and guardians. It uses the creature's own model and texture, so resource packs apply. The recorded data stays as it was | The seven creatures of 1.12.2 were a list in the code | The same seven | Port |
| 59 | The JSON Schemas are written by `tools/make_schemas.py`, which also compares their keys with those the Java code accepts and checks every file of the mod and the examples | Two descriptions of one format drift apart unless something compares them | Writing them by hand | Port |
| 60 | The three lists of things to leave out start empty and take patterns | The old lists named hundreds of things of 1.12.2 mods, most of which do not exist any more or were never creatures | Converting the lists | Port |
| 61 | Old templates are not converted where Minecraft's own upgrade of creatures does not work | Wrong creatures in 1,471 buildings would be noticed much later | A list of renamed creatures in our code: names are only part of what changes | Port |
