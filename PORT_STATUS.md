# Port status

Minecraft 1.21.1, NeoForge 21.1.269, Java 21, official mappings. Branch `port/1.21.1`, from alpha 8 of `port/1.20.1`, which stays as it is. All documents: [docs/INDEX.md](docs/INDEX.md).

| | |
|---|---|
| Last verified | **N0**, alpha 9: everything of alpha 8 on Minecraft 1.21.1, by tests on Linux and Windows. [Review](docs/audits/N0_AUDIT.md) |
| Active | **M3b**: work sites, and people who work at them. [Plan](docs/plans/M3b.md). Done before it: [permanent identity of hired people](docs/hired-people.md) |
| Open defects | 5, all low. [docs/ISSUE_REGISTER.md](docs/ISSUE_REGISTER.md) |
| Does not exist yet | Five of six work sites, warehouses and machines, world generation, dialogue, vehicles. [docs/MASTER_ROADMAP.md](docs/MASTER_ROADMAP.md) |
| Tests | [docs/TEST_MATRIX.md](docs/TEST_MATRIX.md). All at once: `tools/verify/verify-aw2.ps1` |
| Waiting for the owner | A look at alpha 9 in game; whether tool upgrades of work sites save energy as meant (X-04); the license review W-111 before a release (Better Combat's author was asked on 2026-12-30) |
| Next step | Rest of M3b-1: a look at the crop farm in game, first wiki page. Then M3b-2: tree farm and fruit farm |

## Commands

```
gradlew build                          jar in build/libs
gradlew runGameTestServer              automated tests; add -PwithBetterCombat to run them with that mod
gradlew runClient -PwithJei            play with JEI
gradlew runClient -PwithJei -Psmoke    unattended client check, screenshots in run/client/screenshots
gradlew gametestJar                    tests as a mod for a finished server: build/testlibs, then /awtest or /awtest only <part of a name>. Never publish it
gradlew runClient -Psmoke=people         hired people and town hall only
gradlew runClient -Psmoke=combat -PwithBetterCombat   pictures of the weapons only, with Better Combat
python tools/regenerate.py <1.12.2 checkout> .      all generated data: compares, --write to write it
python tools/check_artifact.py <our jar> [other jars]   nothing of other mods in the jar
python tools/convert_datapack_1_21.py <old pack> <new pack>   any datapack of 1.20.1
python tools/make_schemas.py             JSON Schemas; --check before a commit
python tools/roadmap_stats.py          numbers in docs/MASTER_ROADMAP.md; --check before a commit
python tools/check_change_record.py    commits that forgot CHANGES.md
python tools/structure_inventory.py <1.12.2 checkout> <convert report csv> .
```

Where Mojang's asset host is blocked, add `-x downloadAssets`.

## Rules for the next session

- The Prism instance is read-only.
- 1.12 item and block IDs must not change (`stableIds` guards them).
- Files in `data/ancientwarfare`, `assets/ancientwarfare` made by the converter are regenerated, so change the converter instead and run `tools/regenerate.py`.
- Rules in `data/ancientwarfare/aw_replacements/legacy` and the three replacement CSVs come from `tools/legacy_replacements.py`.
- Convert old templates in an instance without other mods. Some mods change vanilla's data upgrade.
- The old code is in Git history: `git show fb348b7:<path>` or a worktree of `1.12.x`.
