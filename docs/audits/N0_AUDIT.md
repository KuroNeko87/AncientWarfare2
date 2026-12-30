# N0: Minecraft 1.21.1 and NeoForge

Checked against [the plan](../plans/N0.md) on 2026-12-30. Build 3.0.0-alpha.9.

**Result: verified by automated tests on Linux and Windows. Run on Windows on the same day, all passed. Not yet played by a person.** Everything alpha 8 could do on 1.20.1 works on 1.21.1. Nothing was left out and nothing was added.

## Acceptance

| | Asked | Evidence |
|---|---|---|
| N0-1 | Builds on Java 21, starts on a NeoForge server | T-38. The server here was installed with NeoForge's installer, except that one file it fetches from Mojang was fetched from another address of Mojang, because the first is blocked here |
| N0-2 | The 140 game tests of alpha 8, none removed | T-30, T-31, T-33, T-38, with one new test |
| N0-3 | The unattended client | T-34; about 25 pictures laid beside those of alpha 8. Differences: chance (skins, horses), and Minecraft's own text fields, which are a little smaller |
| N0-4 | Teams and claims | T-32, T-33, with the versions of the 1.21.1 pack |
| N0-5 | All templates | T-35, T-36 |
| N0-6 | Generated data | T-37 |
| N0-7 | The owner's computer | Verification script passed completely on 2026-12-30, commit `f60037288`: V0 to V5, 141 of 141 game tests three times, 68, 14 and 6 client checks. A look in game by hand: open |

## Tests that had to change, and why

| Test | Change |
|---|---|
| All with players or walking creatures | 1.21 puts invisible walls around the test area. It is 16 blocks wide now instead of 10, the ground is loaded before the test begins, and players leave when it ends |
| `everyWeaponTellsBetterCombatHowItIsSwung` | Asks for exactly the reach of 1.12.2, before it was "not shorter by more than half a block" |
| `exportedDatapackPlacesTheSameBuilding` | `pack_format` 48 instead of 15 |
| Undead people of factions | Asks for what undead means (healing harms, no poison) instead of a type that no longer exists |
| Bought contracts, trade | Items are written with components; those of 1.12.2 go through the same conversion as templates |
| `allOldLootTablesWork` | Also looks into every potion and every enchanted book |

## Findings

BUG-N0-01 to -06 in [ISSUE_REGISTER.md](../ISSUE_REGISTER.md). One concerns all earlier alphas: enchanted books in old chests were blank. One is left open, the bottles of Rustic, because what stands in for them is a decision of the integration step.

## Seen, not changed

- A sound block, gate and spawner window: same content as before. Behind windows of JEI the picture is blurred now; ours only darken it.
- Minecraft words the message about a datapack function that has run differently.

## Left open

- A look in game (N0-7), two real clients, long play, sounds, performance on this version (W-117).
- Lootr and horses of other mods have not been tried on 1.21.1 (W-110).
- License review of the integration with Better Combat before a release (W-111). Nothing of that mod is in our jar; what remains is a question about our own license. [Facts](../better-combat.md)
