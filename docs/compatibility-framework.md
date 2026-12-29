# How missing content is handled

1. A building's structure file keeps the IDs it was recorded with, also those of mods that are not installed. Vanilla would turn them into air on loading, so Ancient Warfare reads the file itself.
2. On placing, each block, creature, item and loot table is looked up. Installed content stays as it is, unless a rule says `when_present`.
3. Missing content goes through, in this order: `overrides` in `ancientwarfare-compat-server.toml`, then datapack rules by priority. The first rule with an available replacement or fallback decides.
4. After placing, a replacement that cannot stand where it is (a flower on stone) makes way for the rule's next choice.
5. Everything that changed or was left out is listed. Nothing disappears silently.

| Mode | A rule's fallback | Nothing covers it |
|---|---|---|
| `STRICT` | refuses the building | refuses |
| `FALLBACK` (default) | used | refuses |
| `PERMISSIVE` | used | left out and listed |

Missing items and loot tables never stop a building. They are listed.

Ancient Warfare content that this port does not have yet is listed as "Not ported yet" and leaves an empty place. It stays in the file, so the same file gets complete with later versions.

## Data that is never carried over

Block data of one block is never given to another. From old or replaced blocks only plain items and the loot table are taken, and only if the new block is a container. A replaced creature keeps its name, rotation and persistence, nothing else. A replaced item keeps its slot and count, not its enchantments.

## Turning things off

- One mod: add its ID to `disabled_mods`.
- Working waystones, enchanting blocks, ores and gold piles: `functional_waystones`, `functional_enchanting`, `valuable_blocks`.
- One rule: ship a rule for the same `original` in any datapack; the default priority already beats the built-in one.

## Commands

`/aw compat list` shows each mod the rules draw from and how many of its replacements are available. `status` gives totals, `validate` finds IDs that do not exist in an installed mod, `report` writes `aw_exports/reports/compat.json` with versions and creature strength, `reload` reloads datapacks.

## Profiles

The built-in rules are the **Standalone** set: every one works without other mods and uses them when they are there. A **Hearth and Kingdom** set belongs in a separate datapack with rules of normal priority. It does not exist yet, because nothing in the built-in rules needs changing for the pack so far.

## Where the rules come from

`tools/legacy_replacements.py` holds the table and writes both the rules and the matrices in `docs/`. It refuses IDs that are in none of the pack's jars.
