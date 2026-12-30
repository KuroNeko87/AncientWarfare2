# M3a: people

Written before the work, 2026-12-30. **A player can** hire soldiers, workers and priests, give them orders, feed them and get them back after death, and decide who else may do that.

## Scope

| Part | Contents |
|---|---|
| M3a-1 permissions (W-021, W-022, W-024) | One place that knows who belongs with whom and who may do what where. Providers for scoreboard teams, FTB Teams, FTB Chunks, Open Parties and Claims. One switch for every integration and a command that explains its state |
| M3a-2 people (W-020, W-023, W-032, W-094) | Combat NPC (soldier, archer, medic, engineer, commander), worker, priest. Contract item, window with equipment, name, look, home. Food, levels, patrol and upkeep orders, command baton |
| M3a-3 town hall (part of W-061) | Registers NPCs nearby, alarm by redstone, list of the dead; priests bring them back |

**Moved here.** Food (W-032) from M3b: hired people who cost nothing would be a different game for one milestone, and fetching food is the first thing an NPC does to somebody's block. The town hall block from M6a: two settings of this milestone (keeping equipment and orders after death) mean nothing without it.

**Moved away.** Work itself stays in M3b; workers here can be hired, fed and commanded, and wait for work sites. Traders and couriers of players move goods between places and go to M4 (W-099). Marker kinds for beds, workstations and patrols (W-097) go to M6a, where settlements use them.

## Rules for permissions

Every action of an NPC is an action of its owner, who may be offline.

| Question | Answer |
|---|---|
| Who may command, dress, pack up? | The owner and members of the same team |
| Who is a friend and not attacked? | These, and allies |
| A provider cannot answer (error, unknown version, not loaded yet) | Commanding: no. Attacking: no. Touching a block: no |
| An NPC without an owner | Touches nothing |
| A provider is switched off | It grants nothing. If its mod protects land, NPCs then touch no block at all, because nobody can say whose land it is |
| What a faction thinks of a player | Has nothing to do with any of this |

Asked at the moment of the action, never remembered: whoever leaves a team loses its rights with the next click.

## Cases

| # | Case | Expected |
|---|---|---|
| A1 | Stranger opens, commands, feeds or packs up an NPC | Refused |
| A2 | Team member does | Works |
| A3 | Ally does | Refused, but not attacked |
| A4 | The ally is removed | Attacked from then on |
| A5 | Owner offline, NPC fetches food from a chest in the claim of the owner's team | Works |
| A6 | The same in a stranger's claim, one block across the border | Refused, the chest is untouched |
| A7 | Claim mod installed, provider switched off or broken | Refused |
| A8 | FTB mods absent | Scoreboard teams still work |
| A9 | Baton used by hand-made packets: too far, not held, foreign NPC, other dimension | Ignored |
| A10 | Two players dress the same NPC at once | Nothing doubled or lost |
| A11 | NPC dies or is packed up while the window is open | Window closes, nothing doubled |
| A12 | NPC dies: with and without town hall, with and without the settings for equipment and orders | Each item exists exactly once afterwards |
| A13 | Two priests, one dead | Comes back once |
| A14 | Save and load | Owner, orders, food, levels, home and command are kept |

## Tests

Game tests for all cases with a provider of the tests' own; A5 to A7 again with the real FTB mods and with Open Parties and Claims on a server. Two real players: with two simulated ones here, two people in R1.
