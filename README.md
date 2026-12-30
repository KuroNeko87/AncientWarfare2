# Ancient Warfare 2 for Minecraft 1.20.1

A Forge port of Ancient Warfare 2: Tweaked, the friendlier-NPC fork of Ancient Warfare 2. **Early development:** research, buildings, encounters, loot, gates, survival construction, faction NPCs, trade, and hired soldiers with teams and claims work. Work sites, automation, vehicles and world generation do not exist yet. See [PORT_STATUS.md](PORT_STATUS.md) for progress, [docs/MASTER_ROADMAP.md](docs/MASTER_ROADMAP.md) for the plan and [docs/INDEX.md](docs/INDEX.md) for everything else.

**Forking or comparing?** [CHANGES.md](CHANGES.md) lists what differs from the original and from Tweaked, [docs/DECISIONS.md](docs/DECISIONS.md) says why, and [docs/remaster-comparison.md](docs/remaster-comparison.md) covers the other 1.20.1 port.

Needs Forge 47.4 or newer for 1.20.1. JEI is optional.

## Building

Install Java 17, then run `gradlew build`. The jar is written to `build/libs`.

## Adding research with a datapack

`data/<namespace>/aw_research/<name>.json`:

```json
{
  "time": 200,
  "dependencies": ["ancientwarfare:engineering"],
  "resources": [{ "ingredient": { "tag": "minecraft:planks" }, "count": 4 }]
}
```

Gated recipes use the vanilla format with type `ancientwarfare:research_shaped` or `ancientwarfare:research_shapeless`, plus a `"research"` field. `/reload` applies changes. If a file has an error, it is logged and the previous goals stay active.

## Making buildings

See [docs/building-authoring.md](docs/building-authoring.md) for recording and sharing buildings, [docs/datapack-reference.md](docs/datapack-reference.md) for the file formats, and [docs/compatibility-framework.md](docs/compatibility-framework.md) for what happens to content of missing mods.

## Credits and license

Created by Shadowmage and continued by P3pp3rF1y, blahthebiste, Lumberjacksparrow and the Ancient Warfare 2 contributors. 1.20.1 port by KuroNeko87. The combat of NPCs with Better Combat comes from his mod [Bannerhost](https://github.com/KuroNeko87/bannerhost) (GPL-3.0-only).

GPL-3.0-or-later, see [LICENSE.txt](LICENSE.txt).

Development of this unofficial port was assisted by Claude AI.
