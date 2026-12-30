# Tree farm

Fells whole trees, plants and fertilizes. For a **lumberjack** with an axe. Research: *Farming*. What all sites share is on [Work sites](Work-Sites.md).

**Made from:** three planks on top; a wooden gear, an iron axe, a wooden gear; a plank, a chest, a plank.

1. Place it on dirt, grass or podzol.
2. Put saplings into *Saplings*. Bone meal and shears go into *Tools*.
3. In *Area*, switch off fields so that the trees have room. It plants a sapling on every field that is on. For dark oak and large spruce or jungle trees leave four together.
4. Send a lumberjack.

**Only the foot of a tree has to be in the area.** The rest may reach 15 blocks away. Leaves go first, then the trunk from the top, so nothing is left hanging. If the server stops in the middle, the farm goes on afterwards.

With **shears** in *Tools* you get the leaves themselves instead of saplings, for ten times the energy. The shears do not wear out.

| | |
|---|---|
| All trees of the game, cherry and mangrove too | |
| Trees of other mods | Logs and leaves are recognized by their tags |
| Dynamic Trees | See below |
| Large mushrooms, crimson and warped fungi | With their caps and shroomlights |
| Chorus | Only branches that have finished growing. The flower is kept |

**Careful with houses:** logs of the same kind that touch the tree belong to it. Planks and stripped logs do not. Leave a gap, or put the house on another claim.

## Dynamic Trees

The farm fells its trees as a whole, with everything that mod gives for them, and plants its seeds.

- **When:** a tree is felled when it has stopped growing. With the settings of that mod this takes hours, and an oak then holds two to five logs. `dynamic_trees.fell_from_logs` in `ancientwarfare-automation-server.toml` fells earlier, from so many logs on.
- **What it costs:** 25 units for each log, as with ordinary trees, and nothing for the leaves. A tree that costs more than the 150 units a site stores is paid for in parts; the window shows how far it is. What is paid is not lost, not even when the server stops.
- **Seeds** go into *Saplings*. The farm keeps four blocks between trees, `dynamic_trees.spacing`, because their branches need room. So a larger area gives more trees, not a denser one.
- **Bone meal** is used on saplings only.
- A tree whose branches reach into a claim where you have no rights stays as a whole.

Its fruit is picked by the [fruit farm](Fruit-Farm.md). `integrations.dynamic_trees = "OFF"` leaves all its trees alone.
