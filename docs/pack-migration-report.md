# farmland_integration.zip and this port

Read on 2026-12-29 from the pack's `global_packs/required_data`. 39 files sit under `data/ancientwarfare`, 7 more recipes under `data/farmland/recipes/aw_exchange`. They were written for the remastered mod, which uses the namespace `ancientwarfare` for everything. This port keeps the 1.12.2 namespaces, so most IDs will differ. Nothing in the pack was changed.

| Files | Count | Now | Later |
|---|---|---|---|
| `spell_assignments/*.json` (spears, lances, halberds, scythes, sickle, clubs) | 21 | No effect: the weapons are not ported | Migrate to `ancientwarfarenpc:` with the weapons (M5). The special ones (`giant_club`, `ice_spear`, `obsidian_spear`) exist in the fork too |
| `recipes/engineering/*.json` | 8 | Recipe type `ancientwarfare:engineering` does not exist here, so each should log one parse error at load and do nothing else (from reading the files, not tested in the pack) | Rewrite as `ancientwarfare:research_shaped` with the NPC module (M4) |
| `engineering_recipes/*.json` | 8 | No effect. Same recipes in the remaster's older folder | Drop: duplicates of the row above |
| `tags/entity_types/npc_friendly.json`, `npc_neutral.json` | 2 | No effect: nothing reads them | Keep the lists. Reuse as NPC target rules (M4) |
| `farmland/recipes/aw_exchange/*.json` | 7 | Conditions check for the mod ID `ancientwarfare`, which this port also has, but `ancientwarfare:coin` is not there, so they log errors | Rewrite for `ancientwarfarenpc:coin` (M6), and check each pair for profit loops |

Before the port goes into the pack: disable or replace the 8 engineering recipes and the 7 exchange recipes, or accept about 15 harmless recipe errors in the log. The remastered mod must not be loaded beside this port; both use the mod ID `ancientwarfare`, so Forge refuses to start with both.
