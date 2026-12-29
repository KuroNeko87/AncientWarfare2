# M2d: trade and property

Written before the work, 2026-12-29. Changed during it: F3, F12, F13, F14 and the sentence on witnesses, after reading the old code again. **A player can** trade with faction traders, and has to take a building, or steal unseen, to get at its treasure.

## What 1.12.2 does

**Trade** (`NpcFactionTrader`, `FactionTrade`, `ContainerNpcFactionTradeView`)
- Right click opens the list of a trader, one player at a time. Traders are nobody's enemy.
- An offer has up to 9 items in and 9 out, a stock (`max_trades`) and a time until one more is back (`refill_frequency`: 0 fills up at once, below 0 never).
- The stock goes down with each trade. What does not fit into the inventory drops at the player's feet.
- A trade raises the standing with the faction (`trade` in its file).
- Tweaked: shift click repeats until something runs out.
- A trader without offers vanishes. In creative mode the offers can be changed, and saved as named lists.
- Lists come from `faction_trade_lists.json` or are recorded in the template.

**Property** (`EventHandler`, `ConquerHelper`)
- `loot_chest_protection` and `allow_stealing` on (the default): a loot container inside a building opens unless a member of a faction in that building sees the player. Whether he is a friend does not matter; traders and bards look away. That witness glows for `highlight_duration`.
- `allow_stealing` off: it opens only after the building is taken and nobody who fights is left.
- `block_protection`: until then, full blocks (not spawners) and loot containers take `block_protection_multiplier` times as long to mine.
- `demons_immune_to_fire`.
- An unused spawner counts `spawner_conquer_resistance`, whatever comes out of it (BUG-M2B-05).

## Parts and order

1. **M2d-1 trade.** Lists as datapack files `aw_trades`, converted by script; stock, refill and standing; the screen; offers recorded in old templates; creative editing.
2. **M2d-2 property.** The rules above with their seven settings.
3. **M2d-3 recount** of the templates, audit, handoff.

## What must not happen

| # | Case | Expected |
|---|---|---|
| F1 | The client asks for an offer that does not exist, or for more than there is | Nothing changes |
| F2 | The client asks after walking away, after the trader died, or without an open screen | Nothing changes |
| F3 | One item too few; the right item with other data (enchanted, named), or worn on the body | Refused, nothing taken. Wear on a tool does not matter, as in 1.12.2 |
| F4 | The same item twice in one offer: 3 + 3 with 5 in the bag | Refused |
| F5 | Full inventory | The rest drops at the feet, nothing is lost |
| F6 | Two players at one trader, last piece in stock | One gets it, the other is refused and keeps his goods |
| F7 | Shift click with an offer that gives back what it takes (loops) | Ends with the stock, at the latest after a fixed number |
| F8 | Golden apple with old damage value 1 | The enchanted golden apple, in and out |
| F9 | An item of a mod that is not there | The offer is left out and named in the log once, never offered for free |
| F10 | Stock after a restart, and after the chunk was away for longer than the refill time | Neither lost nor filled beyond the maximum |
| F11 | A player who is not in creative mode sends changed offers | Refused |
| F12 | Trading while the faction is after the player | As in 1.12.2 traders do not care. Decision 45 |
| F13 | Seen by a guard, by a trader, by a friend's guard, through glass, invisible, in creative mode | Whoever sees refuses, except traders and bards. Decision 46 |
| F14 | Chest opened by a hopper, broken, blown up | The mod's own containers give a hopper nothing; a vanilla chest does, as in 1.12.2 (decision 49). Breaking takes the long time |
| F15 | Building taken, restart, building undone | Protection ends, stays ended, and never comes back for another building |
| F16 | Loot chest placed by a player, or outside a building | Never protected |

## Tests

New: `TradeGameTests` (F1 to F11), `PropertyGameTests` (F13 to F16, mining, demons, spawner resistance). Client pictures of the screen. Then T-01 to T-03, T-07, and a run with two clients on one server if the environment can hold it; otherwise that stays open for R1 and is said so.
