# Ranked backlog

Order weighs gameplay value, what other work depends on, and risk. Each milestone ends with automated tests, a dedicated-server run, and an unattended client run.

| # | Milestone | Why here | Main risks |
|---|---|---|---|
| M1 | Research slice | Done, see `PORT_STATUS.md` | |
| **M2** | **Building authoring round trip** | Done except survival construction, see below | Costs of modded blocks |
| **M2b** | **Structure blocks: advanced spawner, loot chest, then furniture** | 1,231 of 1,471 templates wait for them, and creature rules reach most mobs only through the spawner | Spawner data holds NPCs that do not exist yet |
| M3 | Workers, farms, claims, seasons and food | First thing players will feel | Claims do not stop NPCs by themselves |
| M4 | Torque, warehouses, storage and Create | Needs workers | Item duplication and energy loops |
| M5 | Factions, dialogue, combat and spells | Largest fork-specific part | Double hits; non-player spell casting |
| M6 | Town halls, trade, loot, Jade, KubeJS, bulk template conversion | Needs NPCs, gates and spawners | Coin exploits; missing-mod blocks |
| M7 | Vehicles, sieges, full-pack performance | Needs NPC crews and claims | Pathfinding cost; custom models |

The integration framework (per-provider auto/on/off, status command, settings screen) starts in M3 with FTB Teams and FTB Chunks, its first real users.

## Left from M2

- Survival construction: a builder block that takes materials over time and survives a restart. The cost calculation exists and already refuses blocks without an item.
- Placing in steps instead of all at once, which also lifts the 4 million block limit.
- JSON Schema files, and the three example datapacks: watchtower, faction farm, modular fortified settlement.
- Jigsaw and modular settlements. Markers already work in vanilla jigsaw pieces, by design but untested.
- World generation from the kept `worldgen` settings, with the pack's 1.75 spacing applied once.
- Marker kinds for gates, beds and guard posts. A settings screen for the compat config.

## Not started from the compatibility directive

`faction-integrations.md` (M5) and `performance-baseline.md` (needs NPCs to measure) are not written, because there is nothing real to put in them yet. 537 jars in `compat-matrix.csv` are still untested.

## Facts that shape later milestones

- **Claims:** FTB Chunks' `shouldPreventInteraction` answers "allowed" for any entity that is not a `ServerPlayer`. Workers, quarries, builders and vehicles must be checked as their owner. Unknown owner means deny.
- **World height:** the pack's Lithosphere worlds run from Y -64 to 512, while templates assume 0 to 255.
- **Spacing:** Sparse Structures multiplies distances by 1.75 in this pack.
- **Spells:** one provider interface. Iron's Spells 'n Spellbooks first, Spell Engine second, built-in caster as fallback. Iron's Spells lets any mob cast through `IMagicEntity`. AW must stay loadable without it, so that interface cannot sit on an always-loaded NPC class.
- **1.21.1 NeoForge comes next.** Recipes, network, capabilities and item data are kept in few classes for that move.
