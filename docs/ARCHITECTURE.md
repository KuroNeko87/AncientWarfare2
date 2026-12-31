# Architecture

One jar with several mod IDs, as in 1.12.2: `ancientwarfare` (core), `ancientwarfarestructure`, `ancientwarfarenpc`. `ancientwarfareautomation` and `ancientwarfarevehicle` are registered once they have content. The IDs of blocks and items are those of 1.12.2, because old templates name them; the test `stableIds` guards them.

## Where things are

Package `net.shadowmage.ancientwarfare`:

| Package | Holds | Saved in |
|---|---|---|
| `core.research`, `core.menu`, `core.recipe` | Goals, queue, two benches, gated recipes | World data, by player UUID |
| `core.access` | Who belongs with whom, whose land it is, switches of all integrations. `core.compat` holds the classes that name other mods | |
| `core.replace` | Rules for content of missing mods | Datapacks |
| `core.network`, `structure.network` | Two channels. Clients send only IDs and wishes; the server works out the rest | |
| `structure.building` | Datapack buildings, placing at once or over time, undo | Region files per dimension |
| `structure.legacy` | Reads `.aws` templates and turns them into vanilla structure files | |
| `structure.encounter` | Spawners: one scheduler per dimension, no ticking blocks | Block entity |
| `structure.loot` | Loot containers, personal loot, Lootr | Block entity |
| `structure.conquest` | Placed buildings, who owns them, taking them | World data per dimension |
| `structure.construction`, `structure.gate` | Building in survival; gates | Block entity, entity |
| `npc.entity`, `npc.faction` | One class for fifteen roles; what differs is data. Standings | Entity, world data |
| `npc.person.People`, `npc.api.HiredPeople` | Who somebody is, apart from the entity: loaded bodies by person, and which body each person has. The second is for other mods | Saved data |
| `npc.entity.HiredNpc`, `npc.menu`, `npc.item` | People of players: one class, three kinds, the tool decides the trade. Commands, written orders, contracts | Entity, items |
| `automation.site`, `automation.farm` | What all work sites share; crop farm and its datapack files. A site acts for its owner | Block entity, datapacks |
| `npc.town` | Town hall: stores, alarm, the dead | Block entity |
| `npc.combat` | How weapons are swung; from Bannerhost | |

## Rules

1. **Data first.** Factions, buildings, encounters, loot, trades and replacements are datapack files that `/reload` reads again. A bad file is named in the log and does not stop the others.
2. **The server decides.** A client's message is checked as if it were made up.
3. **No blocks that tick without need.** What waits is found by looking around players.
4. **Whoever acts is asked for.** Machines, sites and later workers act as their owner. If an action cannot be checked, the answer is no.
5. **Other mods are optional.** Classes that name them are loaded only if they are there, and a surprise in them switches the integration off instead of crashing. Nothing of theirs is shipped.
6. **Old settings are kept.** What a template recorded and this version cannot use yet stays in its data.

## Tests

`src/gametest` holds the game tests and the unattended client check, `src/testmod` lets them run inside a finished server. Neither goes into the mod's jar. How to run them: [TEST_MATRIX.md](TEST_MATRIX.md).

## Generated files

Edit the script, not the file: `tools/convert_*.py` (data of 1.12.2), `legacy_replacements.py` (rules and three CSVs), `make_examples.py`, `weapon_attributes.py`, `structure_inventory.py`, `pack_structure_library.py` and `library_reference.py` (buildings in the mod), and the numbers in the roadmap by `roadmap_stats.py`.
