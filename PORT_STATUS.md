# Port status

Minecraft 1.20.1, Forge 47.4.28, Java 17, official mappings. Branch `port/1.20.1`, from `fb348b7`. All documents: [docs/INDEX.md](docs/INDEX.md).

| | |
|---|---|
| Last verified | **M2e-1**, alpha 5, `fbbe272c6`: large buildings can be taken back, every old template placed by script. **M2d**, alpha 4: trade and property. By tests, not yet played |
| Active | **M2e**, building tools, part 2 of 4. Plan: [docs/plans/M2e.md](docs/plans/M2e.md) |
| Open defects | 3, all low. [docs/ISSUE_REGISTER.md](docs/ISSUE_REGISTER.md) |
| Does not exist yet | Workers, automation, world generation, dialogue, vehicles. [docs/MASTER_ROADMAP.md](docs/MASTER_ROADMAP.md) |
| Tests | 106 of 106 alone, with Better Combat, and beside 151 jars of the reference pack; 37 client checks. [docs/TEST_MATRIX.md](docs/TEST_MATRIX.md) |
| Next step | M2e-2: settings screens for spawner, loot chest, sound block and gate, then marker kinds |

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
python tools/roadmap_stats.py          numbers in docs/MASTER_ROADMAP.md; --check before a commit
python tools/check_change_record.py    commits that forgot CHANGES.md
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
