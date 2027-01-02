# Ancient Warfare 2 for Minecraft 1.21.1

A NeoForge port of Ancient Warfare 2: Tweaked, the friendlier-NPC fork of Ancient Warfare 2. **Early development:** research, buildings, encounters, loot, gates, survival construction, faction NPCs, trade, hired people with teams and claims, work sites, warehouses, machines, couriers, siege engines and world generation with territories and towns work. What is left of 1.12.2 is looked for once more before a beta. The version for Minecraft 1.20.1 and Forge is on the branch `port/1.20.1` and has the same content up to alpha 8. See [PORT_STATUS.md](PORT_STATUS.md) for progress, [docs/MASTER_ROADMAP.md](docs/MASTER_ROADMAP.md) for the plan and [docs/INDEX.md](docs/INDEX.md) for everything else.

**Forking or comparing?** [CHANGES.md](CHANGES.md) lists what differs from the original and from Tweaked, [docs/DECISIONS.md](docs/DECISIONS.md) says why, and [docs/remaster-comparison.md](docs/remaster-comparison.md) covers another port, to 1.20.1.

Needs NeoForge 21.1 for Minecraft 1.21.1. JEI is optional. Datapacks for the 1.20.1 version can be [converted](docs/datapack-reference.md#coming-from-1201).

## Building

Install Java 21, then run `gradlew build`. The jar is written to `build/libs`.

## Adding research with a datapack

`data/<namespace>/aw_research/<name>.json`:

```json
{
  "time": 200,
  "dependencies": ["ancientwarfare:engineering"],
  "resources": [{ "ingredient": { "tag": "minecraft:planks" }, "count": 4 }]
}
```

Gated recipes use the vanilla format with type `ancientwarfare:research_shaped` or `ancientwarfare:research_shapeless`, or `ancientwarfare:research_counted` for several things from one place, plus a `"research"` field. `/reload` applies changes. If a file has an error, it is logged and the previous goals stay active.

## Making buildings

See [docs/building-authoring.md](docs/building-authoring.md) for recording and sharing buildings, [docs/datapack-reference.md](docs/datapack-reference.md) for the file formats, and [docs/compatibility-framework.md](docs/compatibility-framework.md) for what happens to content of missing mods.

## Credits and license

Created by Shadowmage and continued by P3pp3rF1y, blahthebiste, Lumberjacksparrow and the Ancient Warfare 2 contributors. Port by KuroNeko87. The combat of NPCs with Better Combat comes from his mod [Bannerhost](https://github.com/KuroNeko87/bannerhost) (GPL-3.0-only).

GPL-3.0-or-later, see [LICENSE.txt](LICENSE.txt).

Development of this unofficial port was assisted by Claude AI.
