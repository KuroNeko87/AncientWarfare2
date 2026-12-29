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

- How often a strong creature comes: `weights`. Haunted Guard and Bone Knight are listed there with their built-in weight of 10; 0 switches one off.

## Candidates for elite encounters

Bosses'Rise and Mobs of Mythology were looked at on 2026-12-29 (base values read on a running server). No built-in rule uses them, because the old templates have nothing they are the natural stand-in for, and ordinary enemies must not turn into bosses. They suit encounters written for them:

| Creature | Health / attack / armor | Use |
|---|---|---|
| `block_factorys_bosses:soul_skeleton` | 20 / 6 / 4 | Better skeleton. The settlement example has two in its great hall |
| `block_factorys_bosses:soul_knight_wither_skeleton` | 30 / 8 / 6 | Elite for undead factions |
| `block_factorys_bosses:dragon_guard_sword`, `flaming_skeleton_guard_sword` | 20 / 7 / 8 and 30 / 9 / 4 | Elite for demon and fire places |
| `block_factorys_bosses:pirate_rook`, `crossbow_pirate`, `pirate_captain` | 20 / 5 / 6, 15 / 9 / 2, 40 / 10 / 6 | Crew and captain for pirate buildings |
| `mobs_of_mythology:kobold_warrior`, `drake` | 20 / 5.5 / 6 and 30 / 5 / 0 | Ordinary dungeon enemies |
| `mobs_of_mythology:wendigo`, `automaton` | 80 / 10 / 6 and 100 / 16 / 0 | One per building, `rank: elite`. The wendigo is 5 blocks tall |
| Yeti, Underworld Knight, Infernal Dragon, Sandworm, Kraken | 150 to 500 health | Bosses with their own arenas. Leave them to their mod |

`frozen_skeleton`, `pile_of_bones` and the cages of Bosses'Rise are props, not enemies.

## Fruit without a tree

Pam's new dragonfruit and cashew only stay under leaves. The old buildings never have leaves there: they use the fruit bare inside stone, as decoration. So the rule tries the fruit first, for buildings that do have leaves, and otherwise hangs a spore blossom or roots from the stone. To choose something else, use `overrides`, for example `"block harvestcraft:pamdragonfruit=minecraft:shroomlight"`.

## Commands

`/aw compat list` shows each mod the rules draw from and how many of its replacements are available. `status` gives totals, `validate` finds IDs that do not exist in an installed mod, `report` writes `aw_exports/reports/compat.json` with versions and creature strength, `reload` reloads datapacks.

## Profiles

The built-in rules are the **Standalone** set: every one works without other mods and uses them when they are there. A **Hearth and Kingdom** set belongs in a separate datapack with rules of normal priority. It does not exist yet, because nothing in the built-in rules needs changing for the pack so far.

## Where the rules come from

`tools/legacy_replacements.py` holds the table and writes both the rules and the matrices in `docs/`. It refuses IDs that are in none of the pack's jars.
