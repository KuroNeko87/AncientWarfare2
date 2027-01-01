# Money

Traders of factions sell for copper, silver and gold coins. In the original, money changers give a silver coin for nine copper, and a gold one for nine silver; changing back costs two of nine. Eight coins in the hand can be laid down as a stack. Ancient coins are only to look at.

## With Numismatic Overhaul

Set `money.provider = "NUMISMATIC_OVERHAUL"` in `ancientwarfare-npc-server.toml`. It works at once and can be taken back at any time.

| | |
|---|---|
| Prices | Shown in bronze, silver and gold of that mod, worked out by value: a copper coin is 2 bronze, silver 18, gold 162. The numbers are under `money.values` |
| Paying | First from your purse, then from your pockets. Change goes into the purse. Bags of money count, and so do coins of Ancient Warfare |
| Being paid, chests, pockets of the dead | Coins of that mod |
| Coins of Ancient Warfare | Click the air with them: their value goes into your purse |
| Money changers | Their offers are gone, as there is only one money |

In creative mode you see the offers as they are saved, in coins of Ancient Warfare, so that you can change them. Traders of players ask for exactly what their owner wrote down, whatever that is.
