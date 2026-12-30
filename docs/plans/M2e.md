# M2e: finish the building tools

Written before the work, 2026-12-29. **A player can** finish and repair any building with the tools in game, and take back a mistake of any size.

## Order

1. **M2e-1 proof (W-017, W-010).** Every converted template is placed and taken back by script, on a server without other mods, and every one gets a line in a result file. For that, undo has to work for buildings that go up over time.
2. **M2e-2 screens (W-011, W-014).** **Done in alpha 6.** Settings of spawner, loot chest, sound block and gate; marker kinds for guards, traders and encounters. Not for gates, which are recorded as they stand; beds, workstations and patrols moved to M3a (W-097).
3. **M2e-3 figures (W-012, W-013).** **Done in alpha 7.** Statues with their poses, and whoever is tied to a stake.
4. **M2e-4 formats (W-015, W-016).** **Done in alpha 7.** JSON Schema files that the examples are checked against; a building out of jigsaw pieces.
5. **Done in alpha 7.** The three settings: `excluded_loot_tables`, `excluded_entities`, `scanner_skipped_blocks`.

## Undo of large buildings

**Done in alpha 5.** U1, U3 to U6 have game tests, U2 is T-28. U7 (disk full) follows from the order of work and was not provoked. U8 limits the number, not the size on disk.

What was there before is written to files of the world before the first block changes (changed while building it, decision 50), so that neither memory nor a restart matters. Undo runs over ticks like the building itself.

| # | Case | Expected |
|---|---|---|
| U1 | Undo while the building still goes up | It stops, and what stands is taken back |
| U2 | Server stops in the middle of building, or of undoing | It goes on after the start, nothing is lost |
| U3 | Somebody has built or stored something since | That stays, and is counted |
| U4 | Two buildings overlap | Only the newer can be taken back first |
| U5 | Chests of before with contents | The contents come back once, not twice |
| U6 | The file is damaged or missing | Refused with a message, the world is untouched |
| U7 | Disk full while writing | The building stops before it changes more than it can take back |
| U8 | Many large buildings | Old files are deleted; the number and size have a limit in the settings |

## Tests

New GameTests for U1 to U6. A script on a server for all 1,471 templates: placed without an error, blocks as in the file, taken back without a trace. Templates higher than the world are listed, not hidden.
