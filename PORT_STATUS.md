# Port status

Target: Minecraft 1.20.1, Forge 47.4.28, Java 17, official mappings. Branch `port/1.20.1`, based on `fb348b7`. A 1.21.1 NeoForge port follows once 1.20.1 is finished.

## Done

- **M0 audit:** `docs/parity.md`, `docs/BACKLOG.md`, `docs/compat-matrix.csv`, `docs/config-map.csv`, `docs/template-inventory.csv`.
- **M1 research slice:** both benches, 30 goals, 11 gated recipes, saved progress, JEI, settings, command.
- **Replacement framework:** datapack rules for missing blocks, creatures, items and loot tables, with modes, server overrides and `/aw compat`. 483 built-in rules cover every missing block and creature ID in the old templates. See `docs/compatibility-framework.md`.
- **M2 building authoring, without survival construction:** scanner, builder with ghost preview, markers, export to a ready datapack, undo, `/aw structure`. See `docs/building-authoring.md`.
- **Template converter:** all 1,471 old templates convert. They still lack the Ancient Warfare blocks this port does not have.

## Next task

Port `advanced_spawner` and `advanced_loot_chest`. The converted templates use the spawner 35,354 times, and nearly all faction NPCs and most foreign creatures sit inside one, so creature rules only reach them once it exists. Then the furniture blocks, in the order of `aw_exports/reports/convert-*-waiting.txt`. After that: survival construction, and M3.

## Evidence (2026-12-29)

| Check | Result |
|---|---|
| `gradlew runGameTestServer` | 37 of 37 passed |
| `gradlew runClient -PwithJei -Psmoke` | 20 of 20 checks: benches and JEI, then select, export, install, preview, place and undo a building through the real tools |
| Convert all 1,471 templates on a clean Forge 47.4.28 server | 1,471 converted, 0 failed, about 4 minutes, 0 blocks or creatures without a rule |
| Same server with 84 of the pack's jars | Started. 483 rules checked, 0 names wrong |
| 15 converted buildings placed and undone there | All placed. Undo restored everything except 1 block in one building |
| 15 templates converted with and without those 84 mods | 30 of 32 files identical. The other two differ in a villager's sight range |
| Earlier: research lock removed on purpose | 3 tests failed, as they should |
| Earlier: packaged jar on a clean server, restart, broken datapack | Passed |

## Not tested yet

- The full Hearth and Kingdom pack. AW has run with 84 of its 622 jars on a server, and with JEI in a client.
- The new tools in a client with other mods, and the client without JEI since the building tools were added.
- Buildings above 4 million blocks: 37 of the old templates. They convert, but placing them at once is refused.
- Whether replacement creatures feel right in play. Only their base health, attack and size were compared.
- Two real players, and a client connected to a separate server. The client run used a single-player world.
- Sound, and anything that needs a person to judge feel.

## Commands

```
gradlew build                          jar in build/libs
gradlew runGameTestServer              automated tests
gradlew runClient -PwithJei            play with JEI
gradlew runClient -PwithJei -Psmoke    unattended client check, screenshots in run/client/screenshots
python tools/convert_core_data.py <1.12.2 checkout> .
```

Where Mojang's asset host is blocked, add `-x downloadAssets`.

## Rules for the next session

- The Prism instance is read-only.
- 1.12 item and block IDs must not change (`stableIds` guards them).
- Files in `data/ancientwarfare`, `assets/ancientwarfare` made by the converter are regenerated, so change the converter instead.
- Rules in `data/ancientwarfare/aw_replacements/legacy` and the three replacement CSVs come from `tools/legacy_replacements.py`.
- Convert old templates in an instance without other mods. Some mods change vanilla's data upgrade.
- The old code is in Git history: `git show fb348b7:<path>` or a worktree of `1.12.x`.
