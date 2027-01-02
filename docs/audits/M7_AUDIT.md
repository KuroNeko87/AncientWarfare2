# M7: siege engines and boats

Checked against [the plan](../plans/M7.md) on 2027-01-02. Build 3.0.0-alpha.15.

**Result: verified by automated tests on Linux, all 16 parts of the verify script (T-97). Windows follows at the checkpoint. Not yet played by a person.**

## What a player can do now

| | |
|---|---|
| Make, put down, drive, fill and pack up | 21 kinds in five materials, on land and water |
| Load, aim and fire | 51 kinds of ammunition, by looking or with the keys of 1.12.2, with the way of the shot on the screen |
| Improve them | 7 upgrades and 3 kinds of armor |
| Hire siege engineers | They man an engine nearby and shoot at enemies or where the baton points |
| Storm buildings that shoot back | The 438 engines of the old buildings stand where they stood, and the engineers of 26 peoples man them |
| Change all of it by datapack | Vehicles, materials, upgrades and ammunition; any item can become ammunition |

## Slices of the plan

| | Accepted when | Evidence |
|---|---|---|
| M7-1 | All 105 look right; speeds as in 1.12.2; nothing is lost | `allOfOldVehiclesAreThere`, `speedsAreThoseOfOld`, `playersDrive`, `boatsFloat`, `nothingIsLost`, client run `vehicles`. One picture of each kind was looked at, each in one of the five materials; that all pictures exist is checked |
| M7-2 | Every ammunition does what it did; range against the old formula; land of others is safe | `shotsFlyAsFarAsOnceUponATime`, `shotsDoWhatTheyDidWhereTheyMay`, `someShotsAreMany`, `ramsBreakDoors`, `everyKindLands` throws all 51 at the ground and at a creature (whether the four rockets hit is not checked there); five were also tried with and without permission to change blocks. The numbers come from the old code by script |
| M7-3 | Client run through all windows | `vehicles`: window, stats, pages of the cart, aiming, keys, choosing ammunition |
| M7-4 | 438 vehicles and 431 engineers stand where they stood; engineers hit | `enginesOfOldBuildingsAreKnown` reads all 438 and places one building in two directions; `engineersOfFactionsManTheirEngines`, `hiredEngineersObey`. The engineers were converted with the library before and were not counted again |
| M7-5 | Recipes, chapters, settings, examples | 281 of 281 gated recipes; the items of the chapter exist; 52 settings settled, of which 13 are settings again and 39 numbers in datapack files; `oneOfEverythingCanBeChanged` |
| M7-6 | A large battle | `aLargeBattle`: 20 engines, 20 engineers and 40 soldiers, half against half, for 40 seconds: 2.3 to 2.8 ms for a tick of the whole server on the test machine, up to 22 shots in the air. The longest tick was 242 to 301 ms, when the land was made and everybody appeared |

## Mistakes of 1.12.2 that were corrected

| | Setting for the old behaviour | Decision |
|---|---|---|
| Rams broke no blocks | `battering_ram_breaks_blocks = false` | 214 |
| Catapults and trebuchets fell short of what one aimed at | `exact_aim = false` | 213 |
| One upgrade made every shot perfect | `"accuracy": 100` in the file of the upgrade | 210 |
| Everybody could fly after standing on an engine | None | 209 |
| Any client could steer, fire and pack up any engine | None | 208 |
| Nothing asked whether somebody may break a block | None | 212 |
| With `owned_soldiers_use_ammo` off, hired engineers never fired | None | They never run out now, as the setting says |

## Findings

| | |
|---|---|
| Archers and siege engineers of factions noticed enemies at 35 blocks, whatever their files said | BUG-M7-01, in all alphas. Found because a battle did not start |
| JEI would have shown one vehicle instead of 105, and showed one contract instead of seven | Corrected, decision 219 |
| Hired people of the tests slept: with more tests the day ended while they worked | The clock of the tests stands still |
| Two tests of world generation met in the same place | Farther apart |

## Left open

- Nobody has listened to the sounds. The server plays them as 1.12.2 did.
- Two players with engines against each other, and a real server with lag: driving is moved by the server, so a slow connection is felt as in 1.12.2.
- Engines beside mods that move or carry creatures were not tested.
- What is new is in English only; German, Russian and Japanese have what 1.12.2 had.
