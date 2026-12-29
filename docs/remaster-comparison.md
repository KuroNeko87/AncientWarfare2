# Ancient Warfare 2: Remastered, compared

[Ancient Warfare 2: Remastered](https://www.curseforge.com/minecraft/mc-mods/ancient-warfare-2-remastered) by TAWILATUMER is another port to 1.20.1, GPL-3.0. This compares version `0.2.21-remastered` (Forge, uploaded 2026-12-05) with the 1.12.2 history in this repository.

Examined on 2026-12-29 by comparing its files with ours and reading its decompiled code. **It was not run.** Its page links no source repository and its files carry no release notes; this is not a judgement of its quality.

## Which version it comes from

The original by P3pp3rF1y, not the Tweaked fork:

| Data | Compared with the original (`3b8d4fb19`, 2021-03-25) | Compared with Tweaked |
|---|---|---|
| Building templates | All 1,494 identical (line endings ignored) | 1,316 have the same content as a Tweaked template; the rest differ or exist on one side only |
| Factions | Identical | 44 values differ. Standing is fixed for 29 of 44 factions (none in Tweaked), and Empire, Norska, Sarkonid, Buffloka and Zimba are hostile instead of neutral |
| Faction NPC defaults | Identical | 3 values differ, among them the missing loot table for archers |
| Faction trade lists | Identical | Identical |

So neutral factions, dialogue, stealth, nemesis factions, the reworked loot tables and the other changes listed in [CHANGES.md](../CHANGES.md) are not in its data.

## What it adds or changes

- 186 new templates: 114 elf, 48 dwarf and 23 demon buildings, and a town layout. They need no other mods.
- One mod ID and one namespace, `ancientwarfare`, for everything. The original had five mods.
- GeckoLib is required. Its credits say all models were made anew with AI-assisted tools.
- Factions, trades and defaults are single JSON files. Gated recipes have the type `ancientwarfare:engineering`.
- Optional links to Iron's Spells, SlashBlade, Create, Ice and Fire and JEI. Classes for Valkyrien Skies are there too.
- Riders on dragons, hippogryphs and hippocampi, formations and command batons.
- It contains classes for nearly everything this port still lacks: workers, warehouses, torque, vehicles, towns, world generation, trading.

## Differences that matter when choosing

| | Remastered 0.2.21 | This port |
|---|---|---|
| Base | Original | Tweaked fork |
| Range of features | Nearly all modules have code | Research, buildings, encounters, loot, gates, faction NPCs |
| A block of a missing mod in a template | Becomes air, with a debug message | Replaced by rule and listed |
| Buildings | Reads `.aws` files, overrides in a config folder | Datapacks; old files are converted |
| Trades | Can be repeated without limit, as far as the code shows. The original's `max_trades` and `refill_frequency` are not read | Not ported yet |
| Required mods | GeckoLib | None |

**They cannot be installed together.** Both use the mod ID `ancientwarfare`. Worlds and datapacks do not carry over either, because the other names differ.

## What it is useful for here

Nothing is copied from it (decision 34). It helps as a second opinion:

- **Trading, next:** it repairs saved golden apple trades, a sign that something about them went wrong once. Old data also tells golden from enchanted golden apples only by a number. Ours will be tested for that. Our trades keep the original's limits and refill times.
- **NPCs in buildings:** it has separate code for people who suffocate, drown or get stuck in groups. Our test buildings should include such places.
- **World generation:** it splits large islands into chunk windows with a time budget and repairs chunk edges later. The same problems wait for us.
- **Workers, torque, vehicles:** what it kept, dropped or merged is worth a look when each module starts.

## How to repeat this

Unpack the jar and compare `assets/ancientwarfare/template` with the same folder at commit `3b8d4fb19`, ignoring carriage returns, and `data/ancientwarfare/npc/*.json` with `registry/npc` at that commit and at `fb348b771`.
