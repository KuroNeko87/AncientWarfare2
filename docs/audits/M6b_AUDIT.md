# M6b: economy and integrations

Checked against [the plan](../plans/M6b.md) on 2027-01-01. Build 3.0.0-alpha.14.

**Result: verified by automated tests on Linux, all 15 parts of the verify script (T-91). Windows follows at the checkpoint. Not yet played by a person.**

## What a player can do now

| | |
|---|---|
| Meet the creatures and goods of the pack in old buildings | 740 rules. Vampires are those of Vampirism, brutes those of Ice and Fire; without them, people of this mod or creatures of the game |
| Pay with the coins of Numismatic Overhaul | `money.provider`. Off at first |
| Make everything 1.12.2 had a recipe for, but siege engines | And choose where two recipes fit the same things |
| Read | The manual of 1.12.2 in three languages, the research book with all goals and recipes, research notes in chests |
| Use the five keys | And the construction tool, the lake builder and the info tool, which had been forgotten |
| Look at things | With Jade: whose, how much energy, how much food |
| Change everything by datapack or KubeJS | An example shows one entry of every kind added, changed and switched off |

## Cases of the plan

| # | Case | Evidence |
|---|---|---|
| H1 | Rules | `StandInGameTests`, T-80, T-82 |
| H2 | No circle of trades | `tools/trade_loops.py`, `tools/recipe_loops.py`, T-86. The 25 goods of the original that bring a profit stay, decision 193 |
| H3 | Recipes | `plainRecipesGiveTheirOwnThing`, `recipeCanBeChosen`, `automaticCraftingMakesWhatWasChosen`, T-83, T-85 |
| H4 | With and without Jade, KubeJS, Lootr | T-87, T-88 |
| H5 | The example datapack in and out again | `oneOfEverythingCanBeChanged` |

## Together with the pack

35 jars that touch the same things ran at once, and all tests but three pass; the three are those mods doing their work (T-88). Of the 425 jars of the pack, 71 took part in tests, 15 started together, and **339 have never run beside this port**. The whole pack needs more memory than the test machine has.

What a player of the pack will notice: with Overgeared, a quarry needs its first tool upgrade before it digs iron ore. With Dungeon Difficulty, people of buildings are stronger than in 1.12.2, as everybody else.

## Findings

| | |
|---|---|
| Two tools of creative mode were missing in every alpha without a note | Found by comparing all names with 1.12.2 |
| Rustic's goods were apples, and one trader paid 126 copper for what another sells for 2 | BUG-M6B-01 |
| Our wooden bearings need the same things as the cross brace of Supplementaries | One chooses at the engineering bench; a usual crafting table makes what it finds first |
| The schemas marked a file that only switches something off as wrong | They allow it now |
| Seven rows of the parity list were out of date | Corrected; automation is listed there now |
| On Windows the client was thrown out of its world when its research changed | BUG-M6B-03, corrected in alpha 14.1. A client that loses its world now ends its test at once |

## Left open

Siege engines and boats with their 187 recipes, the siege engineer and two chapters of the manual: M7. Skins of players who are not on the server come from Mojang; the test machine cannot reach it, so that was not seen working. Translations cover what 1.12.2 had; what is new is in English only. More kinds of markers wait until after parity (decision 204).
