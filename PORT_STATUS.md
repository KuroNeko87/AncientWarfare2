# Port status

Target: Minecraft 1.20.1, Forge 47.4.28, Java 17, official mappings. Branch `port/1.20.1`, based on `fb348b7`. A 1.21.1 NeoForge port follows once 1.20.1 is finished.

## Done

- **M0 audit:** `docs/parity.md`, `docs/BACKLOG.md`, `docs/compat-matrix.csv`, `docs/config-map.csv`, `docs/template-inventory.csv`.
- **M1 research slice:** both benches, 30 goals, 11 gated recipes, saved progress, JEI, settings, command.

## Next task

M2 step 1 in `docs/BACKLOG.md`: preview any vanilla structure by ID, then the `aw_buildings` loader.

## Evidence (2026-12-29)

| Check | Result |
|---|---|
| `gradlew clean build`, twice | Same SHA-256 both times |
| `gradlew runGameTestServer` | 19 of 19 passed |
| Same, with the research lock removed on purpose | 3 failed, as they should |
| Packaged jar on a clean Forge 47.4.28 dedicated server | Started, ran commands, saved, restarted with progress and bench energy intact |
| Broken datapack enabled on that server | Rejected; previous 31 goals kept |
| `gradlew runClient -PwithJei -Psmoke` | 10 of 10 checks |
| `gradlew runClient -Psmoke` (no JEI) | 7 of 7 checks |

## Not tested yet

- The full Hearth and Kingdom pack. Only JEI has been run together with AW.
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
- The old code is in Git history: `git show fb348b7:<path>` or a worktree of `1.12.x`.
