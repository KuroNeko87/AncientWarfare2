# Port status

Target: Minecraft 1.20.1, Forge 47.4.28, Java 17, official mappings. Branch `port/1.20.1`, based on `fb348b7`. A 1.21.1 NeoForge port follows once 1.20.1 is finished.

## Done

- **Audit:** `docs/parity.md`, `docs/BACKLOG.md`, `docs/compat-matrix.csv`, `docs/config-map.csv`, `docs/template-inventory.csv`.
- **Research:** both benches, 30 goals, 20 gated recipes, saved progress, JEI, settings, command.
- **Replacement framework:** datapack rules for missing blocks, creatures, items, loot tables and spells, with modes, overrides, configurable weights and `/aw compat`. 569 built-in rules. See `docs/compatibility-framework.md`.
- **Building authoring:** scanner, builder with preview, markers, export, undo, `/aw structure`. Missing content is listed before anything is placed. See `docs/building-authoring.md`.
- **Buildings of any size** go up over time and carry on after a restart. **Survival construction** with drafting station, plans and materials.
- **Encounters and loot:** advanced spawners and six loot containers, from old settings or datapacks. See `docs/datapack-reference.md`.
- **Structure blocks:** furniture, coffins, flags, totems, coins, seven gates, sound blocks. Taking buildings over.
- **Faction NPCs:** 44 factions, 15 roles, equipment, skins, voices, standings, spells through Iron's Spells, animations through Better Combat.
- **Template converter:** all 1,471 old templates convert. What they lack is ranked in `docs/structure-inventory.md`.
- **Example datapacks:** watchtower, faction farm, modular settlement, in `examples/`.

## Record of changes

`CHANGES.md` (what), `docs/DECISIONS.md` (why), `docs/remaster-comparison.md` (the other port). Keep them up to date with every commit; `python tools/check_change_record.py` helps.

## Next task

Trading and the protection of faction chests and blocks (M2d in `docs/BACKLOG.md`), then player-owned NPCs and workers, agriculture and claims (M3).

## Evidence (2026-12-29)

| Check | Result |
|---|---|
| `gradlew runGameTestServer`, alone and with `-PwithBetterCombat` | 83 of 83 passed both times |
| The same 83 tests inside a dedicated server with 151 of the pack's jars (`/awtest`) | 83 of 83 passed. Needs about 5 GB of memory; with 3 GB the server ran out |
| `gradlew runClient -Psmoke=combat`, with and without Better Combat | Pictures looked at: stances, blows, both hands, riding, left-handed. Next to a player doing the same swing, an NPC looks the same |
| First test in game by the owner, alpha 1, Forge 47.4.32, Windows | Started, played and stopped without errors. All three example packs placed. Found: torch on the farm's door, animals out of their pen, three silent sounds; fixed in alpha 2 |
| Second test, alpha 2, with Better Combat, playerAnimator and Cloth Config | No errors. Found: the shield never stopped a blow, guards missing. Both explained from the saved world and fixed in alpha 3 |
| Duel of a real client with a captain, Better Combat, 380 ticks each | Only blocking: all blows stopped. Striking after each blocked blow: 13 of 13 stopped (alpha 2: 5 of 29). Attacking without regard: 1 of 19 stopped |
| `gradlew runClient -PwithJei -Psmoke` | All checks passed; 29 pictures looked at: benches, tools, furniture, coffins, people, examples, drafting, construction, gates |
| All 1,471 templates on a clean Forge 47.4.28 server | 1,471 converted, 0 failed, about 6 minutes, 0 blocks or creatures without a rule. In 1,327 nothing of Ancient Warfare is left out (240 at the start of the day) |
| 16 random converted buildings placed and undone there | All 16 restored completely. The earlier leftovers were fire pits that fell off hoppers and into them; fixed |
| A 4.2 million block island, server stopped at 17 % and started again | Went on by itself and finished |
| Construction site on a chunk claimed with FTB Chunks by another player | Waited as "not allowed", took no materials. The same site outside the claim built |
| Castle with 24 NPCs out, saved, server restarted | 24 NPCs afterwards, none doubled |
| Speed | `docs/performance-baseline.md` |

## Not tested yet

- The full Hearth and Kingdom pack: 470 jars have never run with this port. The client has only run with JEI and with Better Combat.
- Two real players. Players in the tests are stand-ins on the server.
- Loot from Lootr chests through its own screen; only the handover is tested.
- World generation, normal terrain and long play.
- Whether encounters and replacement creatures feel fair. Only their values were compared.
- Sound blocks, gate sounds and swing sounds: nobody has listened.
- Undo for buildings placed over time does not exist.

## Commands

```
gradlew build                          jar in build/libs
gradlew runGameTestServer              automated tests; add -PwithBetterCombat to run them with that mod
gradlew runClient -PwithJei            play with JEI
gradlew runClient -PwithJei -Psmoke    unattended client check, screenshots in run/client/screenshots
gradlew gametestJar                    tests as a mod for a finished server: build/testlibs, then /awtest. Never publish it
gradlew runClient -Psmoke=combat -PwithBetterCombat   pictures of the weapons only, with Better Combat
python tools/weapon_attributes.py .    Better Combat entries of the weapons
python tools/convert_core_data.py <1.12.2 checkout> .          research and core data
python tools/convert_structure_assets.py <1.12.2 checkout> .   models, sounds
python tools/convert_loot_tables.py <1.12.2 checkout> .
python tools/convert_npc_data.py <1.12.2 checkout> .           factions, skins
python tools/make_examples.py .
python tools/structure_inventory.py <1.12.2 checkout> <convert report csv> .
```

Where Mojang's asset host is blocked, add `-x downloadAssets`.

## Rules for the next session

- The Prism instance is read-only.
- 1.12 item and block IDs must not change (`stableIds` guards them).
- Files in `data/ancientwarfare`, `assets/ancientwarfare` made by the converter are regenerated, so change the converter instead.
- Rules in `data/ancientwarfare/aw_replacements/legacy` and the three replacement CSVs come from `tools/legacy_replacements.py`.
- Convert old templates in an instance without other mods. Some mods change vanilla's data upgrade.
- The old code is in Git history: `git show fb348b7:<path>` or a worktree of `1.12.x`.
