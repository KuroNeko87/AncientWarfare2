# M5: talk, sneak, make enemies of enemies

Checked against [the plan](../plans/M5.md) on 2026-12-31. Build 3.0.0-alpha.12.

**Result: verified by automated tests on Linux (T-60). The run on Windows is outstanding. Not yet played by a person.**

## What a player can do now

| | |
|---|---|
| Talk | People of factions have something to say, to friends and to enemies |
| Sneak | Sneaking, invisibility and cover decide who notices him, also at a chest that is not his |
| Set factions against each other | Killing one pleases its rival |
| Hire a bard | A list of any sounds, in order or at random, always or for visitors; four instruments |
| Meet archers | From up to 60 blocks, as in 1.12.2 |
| Meet casters | With the spells of Iron's Spells, of Spell Engine, or both |

How it works is in the [wiki](../wiki/Home.md).

## Cases of the plan

| # | Case | Evidence |
|---|---|---|
| D1, D2, N1, N2, R1 | Dialogue, stealth, thieves, rivals | `StandingGameTests`, `PropertyGameTests` |
| B1 | Order, chance, pause, visitors, saving, a sound whose mod is gone | `BardGameTests`; the window in the client script V4-people |
| A1 | Archers at 45 blocks, their pace, the range as a setting; no harm to their own side | `ArcherGameTests` |
| M5-4 | Spells that fly and that spread; every spell of Spell Engine and Wizards cast once | `SpellGameTests`, T-59 |

Compared line by line: all commits of the Tweaked version that change people, factions and chests. What was still missing was the archers and two commands. Its changes to vehicles belong to M7, those to world generation to M6a. Creatures of other mods in the lists of targets are M6b.

## Changed against 1.12.2

In [CHANGES.md](../../CHANGES.md), with the reasons in decisions 136 to 145.

**Harder than alpha 11:** archers shoot from farther away, at full strength, straighter and more steadily. That is 1.12.2; `archer_range`, `mounted_archer_range` and `archer_spread` under `npcs` soften it.

## Findings, all corrected

| | |
|---|---|
| Backpacks and instruments in old buildings and trade lists lost their size or kind | The converter keeps them. Packs converted earlier have the smallest backpack and the lute; convert again to get the right ones |
| Replacement rules took an item that had only been renamed for missing | It counts as there |
| Spells around the caster would have hit comrades and spared the enemy | Decision 145 |

BUG-M3B-02, an NPC who hesitates once between his first blows, is still open and low.

## Left open

- A look in game: bards, an archer's building, casters with Spell Engine.
- Spell Engine is used through calls that are not its public interface (decision 144). A new version of it needs a run of `gradlew runGameTestServer -PwithSpellEngine`.
- Casting gestures of Spell Engine are only made for players; ours swing the arm.
