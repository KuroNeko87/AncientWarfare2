# Backlog

Every known piece of missing work, each with one owning milestone. What the milestones mean and how far they are is in [MASTER_ROADMAP.md](MASTER_ROADMAP.md); defects are in [ISSUE_REGISTER.md](ISSUE_REGISTER.md); single settings are in [config-map.csv](config-map.csv). `python tools/roadmap_stats.py --check` fails if something here or there has no owner.

IDs are never reused. State: open, active, done, dropped.

| ID | Milestone | State | Item |
|---|---|---|---|
| W-001 | M2d | done | Trading with faction traders: screen, stock, refill, standing |
| W-002 | M2d | done | Trade lists as datapack files; the lists recorded in old templates keep working |
| W-003 | M2d | done | Changing a trader's offers in creative mode |
| W-004 | M2d | done | Faction loot chests are shut until the building is taken or nobody looks |
| W-005 | M2d | done | Witnesses and defenders in the way glow |
| W-006 | M2d | done | Blocks of faction buildings take longer to mine |
| W-007 | M2d | done | Demons do not burn |
| W-008 | M2d | done | Recount the templates that only lack trading |
| W-094 | M3a | done | Changing what an NPC carries, in creative mode (the Inventory button in the window of a trader) |
| W-095 | M6b | done | Prices after replacement: several old items can become the same one today, so that buying from one trader and selling to another may pay. Compare all 132 lists by script |
| W-096 | R0 | open | The 43 templates that were not taken back without a trace, and the 8 that lacked more than 1 % of their blocks: look at each (template-run.csv) |
| W-097 | M6b | done | Marker kinds for beds, workstations and patrols: not in 1.12.2, and no building needs them. Now an idea for after parity, X-06 |
| W-098 | M6b | done | Replacement rules and palettes for pieces that vanilla itself places: not in 1.12.2. Now an idea for after parity, X-07 |
| W-099 | M4 | done | Traders and couriers of players: trade orders, routing orders, the routes between places |
| W-100 | M3a | done | Town hall block: registers NPCs, alarm, list of the dead, revival by priests |
| W-101 | M6b | done | Skins of players by name for NPCs |
| W-010 | M2e | done | Undo for buildings placed over time, also after a restart |
| W-011 | M2e | done | Settings screens for spawner, loot chest, sound block and gate |
| W-012 | M2e | done | Statues |
| W-013 | M2e | done | Figures tied to a stake |
| W-014 | M2e | done | Marker kinds for guards, traders and encounters |
| W-015 | M2e | done | JSON Schema files for the datapack formats |
| W-016 | M2e | done | Buildings from jigsaw pieces |
| W-017 | M2e | done | Place and undo every converted template by script and record the result |
| W-020 | M3a | done | Player-owned NPCs: hiring, orders, command baton, levels, equipment, medics |
| W-021 | M3a | done | Integration framework: providers with auto/on/off, status command |
| W-022 | M3a | done | FTB Teams, FTB Chunks, Open Parties and Claims, scoreboard teams; unknown means no |
| W-023 | M3a | done | Move orders come first (Tweaked) |
| W-024 | M3a | done | `docs/faction-integrations.md` |
| W-030 | M3b | done | Work sites: crops, trees, fruit, mushrooms, animals, fish |
| W-031 | M3b | done | Quarry; it fires harvest events (Tweaked) |
| W-032 | M3a | done | Food and upkeep of NPCs; combat NPCs without food (Tweaked) |
| W-033 | M3b | done | Seasons, food freshness, crops of Farmer's Delight and others |
| W-034 | M3b | done | Working hours by dimension, for the Twilight Forest |
| W-040 | M4 | done | Torque network, generators, conduits, storage |
| W-041 | M4 | done | Warehouse with its blocks, mailboxes, couriers |
| W-042 | M4 | done | Automatic crafting |
| W-043 | M4 | done | Forge Energy and Create |
| W-044 | M3b | done | Chunk loaders |
| W-045 | M4 | done | Torque input of the research bench; gears, bearings and shafts, without which *Machinery* and *Mass Production* cannot be researched |
| W-050 | M5 | done | Dialogue (Tweaked) |
| W-051 | M5 | done | Stealth: sneaking, invisibility and cover (Tweaked) |
| W-052 | M5 | done | Nemesis factions (Tweaked) |
| W-053 | M5 | done | Bard songs |
| W-054 | M5 | done | Compare the rest of the friendlier behaviour of the fork; friendly fire |
| W-055 | M5 | done | Spell Engine as second spell provider |
| W-060 | M6a | done | World generation from the recorded settings, spacing applied once, correct height |
| W-061 | M6a | done | Territories and towns (the town hall block is in M3a) |
| W-062 | M6a | done | Foundation: leveling, borders, biome block swaps |
| W-063 | M6a | done | Lava buildings; bad templates do not stop the others (Tweaked) |
| W-070 | M6b | done | Research book screen; choice between several matching recipes. Counted ingredients are not needed: no recipe of 1.12.2 asks for more than one in a place |
| W-071 | M6b | done | All recipes whose items exist: 94 of 281 gated ones, the rest belongs to the siege engines (M7); 39 of 39 others |
| W-072 | M6b | done | Research notes in chests and the manual (done 2027-01-01), info tool, block info clicker (the backpack came with M4) |
| W-073 | M6b | done | Jade, KubeJS |
| W-074 | M6b | done | Audit of the pack's own recipes and data; currency loops; 36 compatibility loot tables |
| W-075 | M6b | done | Translations of 1.12.2, where the English text is the same. Everything new is English only |
| W-076 | M6b | done | Keys for the hammer mode and other items |
| W-080 | M7 | open | Vehicles, ammunition, upgrades, armor, crews, missiles in flight ([plan](plans/M7.md)) |
| W-081 | M7 | open | Siege engineers of the factions |
| W-090 | R0 | open | Final review of parity, licenses and issues |
| W-091 | R1 | open | Full pack: 470 jars have never run with this port |
| W-092 | R1 | open | Two independent clients; long play; normal terrain; chunk unloading |
| W-093 | R2 | open | Clean checkout build, packaged candidate, documentation |

| W-110 | M6b | done | The integration step for the 1.21.1 pack: replacement rules against the mods it has (done 2027-01-01), compatibility matrix anew, Lootr and horses of other mods. [What the pack has](pack-1.21.md) |
| W-111 | R0 | open | License review of the integration with Better Combat, before a release. Settled: nothing of it is copied, embedded or passed on, checked by `tools/check_artifact.py`. Open: whether our GPL allows distributing code that names its classes, and which of the two licenses in its jar holds. It does not stop development, and the integration stays. [Facts and questions](better-combat.md) |
| W-112 | M6b | done | An example datapack that adds, overrides and switches off one entry of every kind, with one that needs another mod, and a test that the defaults come back |
| W-113 | R2 | open | A wiki in `docs/wiki` for players, server owners and pack authors, with an offline export. Begun with M3b: workers, work sites, all six sites, chunk loaders, all settings. More pages come with each milestone; the rest is written for R2 |
| W-114 | R2 | open | Somebody who has only the jar, the guides and the examples changes a setting, makes, overrides and disables entries, connects a mod and finds a mistake |
| W-115 | R0 | open | Parity gate: every feature and setting of 1.12.2 with its evidence, in `docs/audits/PARITY_GATE.md`, accepted by the owner |
| W-116 | R0 | open | 1.20.1: blank enchanted books in old loot (BUG-N0-01), with the next fix of that version, if there is one |
| W-120 | M6b | done | Construction tool and lake builder of creative mode, with the keys (W-076). Missing since the beginning without a note; found by comparing all names of items and blocks of 1.12.2 with the port on 2027-01-01. Of the rest only siege engines and names without code behind them are missing |
| W-121 | M7 | open | The chapter about siege engines names items that come with them; the siege engineer is in the chapter about people |
| W-119 | M6a | done | Friend and foe for other mods |
| W-118 | M6a | done | The structure library in the mod: packs, categories, exclusions, frequencies, packs of others |
| W-117 | R1 | open | Performance on 1.21.1. The [baseline](performance-baseline.md) is from 1.20.1, alpha 2 |

## Facts that shape later milestones

- **Claims:** FTB Chunks' `shouldPreventInteraction` answers "allowed" for any entity that is not a `ServerPlayer`. Workers, quarries, builders and vehicles are checked as their owner, through `Access`. Unknown owner means deny.
- **World height:** the pack's Lithosphere worlds run from Y -64 to 512, while templates assume 0 to 255.
- **Spacing:** Sparse Structures multiplies distances by 1.75 in this pack.
- **Spells:** Iron's Spells lets any mob cast through `IMagicEntity`. AW must stay loadable without it, so that interface cannot sit on an always-loaded NPC class.
- **Twilight Forest:** its sky is fixed at 13000, so working hours must use the day counter.
- **NeoForge 1.21.1** is the target since alpha 9. The facts above come from the 1.20.1 pack; check them again before relying on them.
