# Working together with other mods

What a player can do across mods, and how sure we are. **Coexistence**: both run. **Integration**: one uses the other. **Interoperability**: a player finishes something that needs both, with the right costs and permissions. Versions are those for Minecraft 1.21.1. Every jar of the 1.21.1 pack is in [compat-matrix.csv](compat-matrix.csv), with the test it took part in, if any.

| What | With | Who decides | Switch | Without it | Claim | Evidence | Missing |
|---|---|---|---|---|---|---|---|
| Members command each other's people, allies are spared | FTB Teams 2101.1.12 | FTB Teams | `integrations.ftb_teams` | Scoreboard teams, owner alone | Interoperability | T-33 | Two real clients |
| People touch only chests and blocks their absent owner may touch | FTB Chunks 2101.1.25 | FTB Chunks | `integrations.ftb_chunks`; off closes the land | Spawn protection only | Interoperability | T-33 | Two real clients |
| Both of these | Open Parties and Claims 0.34.1 | that mod | `integrations.open_parties`, `open_claims` | as above | Interoperability | T-32 | Two real clients |
| Traders of factions take and give its coins, pay from its purse; loot holds its coins | Numismatic Overhaul 2.0.1 | that mod for coins and purse, offers are ours | `money.provider`, off by default | Coins of Ancient Warfare | Integration | T-80, T-81 | Two real clients |
| Casters of factions cast its spells | Iron's Spells 3.16.5 | that mod | `integrations.irons_spells` | They fight without spells | Integration | T-33 | Playing against one |
| The same with its spells and those of mods built on it, such as Wizards 3.1.3. Players' spells spare their own people | Spell Engine 1.10.9 | that mod | `integrations.spell_engine` | as above | Integration | T-58, T-59 | Playing against one; animations of casting are only for players |
| People swing weapons like players, shields stop them | Better Combat 2.4.0, playerAnimator 2.0.4 | Its weapon files; blows are ours. [Details](better-combat.md) | `integrations.better_combat` | Blows of 1.12.2 | Integration | T-31, T-34 | |
| Gated recipes are shown, and moved into the bench | JEI 19.76.1 | the server | none | Recipes only in game | Integration | T-34 | |
| The animal farm keeps, milks, shears, breeds and culls its cows, sheep and pigs | Livestock Overhaul 4.0.3 | that mod: food, sexes, rests, wool, drops | none; entity tags `livestock/…` | Animals of the game | Integration | T-43 | Chickens and mooshrooms are in the tags but were not tried; a person in game |
| The fish farm catches its fish | Aquaculture 2.7.22 | The game's fishing table | none | Fish of the game | Integration | T-43 | |
| Tree farms fell its trees as a whole and plant its seeds, fruit farms pick its fruit | Dynamic Trees 1.7.2, also with Dynamic Trees Plus 1.3.2 | that mod: growth, wood, seeds, soil | `integrations.dynamic_trees` | Its trees are left alone | Interoperability | T-47 | A person in game; trees of its add-ons |
| Work sites sow and fertilize what grows now | Serene Seasons 10.1.0.9 | that mod: seasons, greenhouses, what grows when | `integrations.serene_seasons` | Everything grows always | Interoperability | T-47 | A person in game |
| Crop farms grow all its crops | Farmer's Delight 1.3.4, Farm & Charm 1.1.32 | farming files | a datapack | | Integration | T-47 | Tomatoes on ropes of Farmer's Delight |
| The quality of a harvest stays on the way into the storage | Quality Food 2.4.7 | that mod | none | | Coexistence | T-47 | Whether a farm's harvest gets quality was not looked at |
| Its shafts drive our machines through a coupling; its chutes reach into mailboxes and warehouses | Create 6.0.10 | that mod: speed and stress; the rate is ours | `create.stress_per_torque` | No coupling | Integration | T-53 | Playing with it; contraptions |
| Couriers and traders carry them; couriers also those of other mods | any backpack with NeoForge's item capability | that mod | none | Our four sizes | Not tested | | Sophisticated Backpacks |
| Loot for each player | Lootr 1.11.38.128 | Lootr | `integrations.lootr`, `per_player` | Shared loot | Integration | T-87 | Opening one in game |
| Riders get a horse of a mod that replaces those of the game | Livestock Overhaul 4.0.3 | that mod | none | Horses of the game | Integration | T-88 | |
| A look at machines, mailboxes, guarded chests and people says whose they are, their energy, food, level and mood | Jade 15.11.0 | the server; numbers only for those who may use the thing | in Jade's own settings | Nothing is shown | Integration | T-87 | |
| Scripts add, change and remove gated recipes, and write all our datapack files | KubeJS 2101.7.2 | the script | none | Datapacks | Integration | T-87 | |
| Creatures and people of buildings get its strength | Dungeon Difficulty 3.9.2 | that mod | none | Strength of 1.12.2 | Coexistence | T-88: a soldier had its health, not ours | How hard that is in play |
| Quarries know its kinds of tools: iron ore needs the first tool upgrade | Overgeared 1.7.6 | that mod, by the tags of the game | a datapack | Stone tools suffice | Coexistence | T-88 | |

Every key is explained in `ancientwarfare-core-server.toml`; `/aw compat integrations` says what is active and why not. For authors of datapacks: tags, recipes, loot tables and [our own files](datapack-reference.md) need no Java.
