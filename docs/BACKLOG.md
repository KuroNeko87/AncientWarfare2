# Ranked backlog

Order weighs gameplay value, what other work depends on, and risk. Each milestone ends with automated tests, a dedicated-server run, and an unattended client run.

| # | Milestone | Why here | Main risks |
|---|---|---|---|
| M1 | Research slice | Done, see `PORT_STATUS.md` | |
| **M2** | **Building authoring round trip** | A core deliverable, and it sets the format 1,471 old templates convert to | Buildings over 48 blocks need tiling; no free loot from modded blocks |
| M3 | Workers, farms, claims, seasons and food | First thing players will feel | Claims do not stop NPCs by themselves |
| M4 | Torque, warehouses, storage and Create | Needs workers | Item duplication and energy loops |
| M5 | Factions, dialogue, combat and spells | Largest fork-specific part | Double hits; non-player spell casting |
| M6 | Town halls, trade, loot, Jade, KubeJS, bulk template conversion | Needs NPCs, gates and spawners | Coin exploits; missing-mod blocks |
| M7 | Vehicles, sieges, full-pack performance | Needs NPC crews and claims | Pathfinding cost; custom models |

The integration framework (per-provider auto/on/off, status command, settings screen) starts in M3 with FTB Teams and FTB Chunks, its first real users.

## M2: building authoring

1. Read any `StructureTemplate` by ID for creative preview. No AW file needed.
2. `data/<ns>/aw_buildings/<name>.json` with only `template` and `construction.enabled` required. Reload keeps the last good set, as research goals already do.
3. Selection tool and export form. Writes a ready datapack (format 15) to a dedicated export folder, with safe names and no silent overwrite. Players, owners, UUIDs, private inventories and command data are left out.
4. Ghost preview, rotate, mirror, test placement, and undo that skips changed blocks.
5. Survival construction. Blocked when a cost cannot be worked out safely.
6. Commands with the same abilities for dedicated servers.
7. Tests: every rotation and mirror, bad data, interrupted building, save and reload, export from one world into another.

Then convert a small fixture set, including `CovenMushroomVillage`, before any bulk conversion.

## Facts that shape later milestones

- **Claims:** FTB Chunks' `shouldPreventInteraction` answers "allowed" for any entity that is not a `ServerPlayer`. Workers, quarries, builders and vehicles must be checked as their owner. Unknown owner means deny.
- **World height:** the pack's Lithosphere worlds run from Y -64 to 512, while templates assume 0 to 255.
- **Spacing:** Sparse Structures multiplies distances by 1.75 in this pack.
- **Spells:** one provider interface. Iron's Spells 'n Spellbooks first, Spell Engine second, built-in caster as fallback. Iron's Spells lets any mob cast through `IMagicEntity`. AW must stay loadable without it, so that interface cannot sit on an always-loaded NPC class.
- **1.21.1 NeoForge comes next.** Recipes, network, capabilities and item data are kept in few classes for that move.
