# Ranked backlog

Order weighs gameplay value, what other work depends on, and risk. Each milestone ends with automated tests, a dedicated-server run, and an unattended client run.

| # | Milestone | Why here | Main risks |
|---|---|---|---|
| M1 | Research slice | Done, see `PORT_STATUS.md` | |
| M2 | Building authoring round trip | Done | |
| M2b | Structure blocks, encounters, loot, gates, construction | Done except statue and settings screens | |
| M2c | Faction NPCs (brought forward from M5) | Done except trading, bards, siege engines, dialogue | Targeting cost in large battles |
| **M2d** | **Trading, protected faction chests and blocks** | Next. 47 buildings lack only trading; without protection a building can be looted without a fight | Coin exploits; golden apple variants in old trade data |
| M3 | Workers, farms, claims, seasons and food | First thing players will feel | Claims do not stop NPCs by themselves |
| M4 | Torque, warehouses, storage and Create | Needs workers | Item duplication and energy loops |
| M5 | Factions, dialogue, combat and spells | Largest fork-specific part | Double hits; non-player spell casting |
| M6 | Town halls, trade, loot, Jade, KubeJS, bulk template conversion | Needs NPCs, gates and spawners | Coin exploits; missing-mod blocks |
| M7 | Vehicles, sieges, full-pack performance | Needs NPC crews and claims | Pathfinding cost; custom models |

The integration framework (per-provider auto/on/off, status command, settings screen) starts in M3 with FTB Teams and FTB Chunks, its first real users.

## Left from the structure module

- World generation from the kept `worldgen` settings, with the pack's 1.75 spacing applied once. Towns and territories.
- Settings screens for spawner, loot chest, sound block and gate. Commands exist for the first two.
- Statues, and figures on stakes.
- Undo for buildings placed over time.
- JSON Schema files. Jigsaw pieces are untested. Marker kinds for gates, beds and guard posts.

## Not started from the compatibility directive

`faction-integrations.md` is not written, because there is nothing real to put in it yet. 470 jars in `compat-matrix.csv` are still untested.

## Facts that shape later milestones

- **Claims:** FTB Chunks' `shouldPreventInteraction` answers "allowed" for any entity that is not a `ServerPlayer`. Workers, quarries, builders and vehicles must be checked as their owner. Unknown owner means deny.
- **World height:** the pack's Lithosphere worlds run from Y -64 to 512, while templates assume 0 to 255.
- **Spacing:** Sparse Structures multiplies distances by 1.75 in this pack.
- **Spells:** one provider interface. Iron's Spells 'n Spellbooks first, Spell Engine second, built-in caster as fallback. Iron's Spells lets any mob cast through `IMagicEntity`. AW must stay loadable without it, so that interface cannot sit on an always-loaded NPC class.
- **1.21.1 NeoForge comes next.** Recipes, network, capabilities and item data are kept in few classes for that move.
