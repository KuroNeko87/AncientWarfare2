# Chunk loaders

Places far from all players stand still. These blocks keep them going, with crops, animals, machines and people, also after a restart of the server.

| | Keeps loaded | Research | Made from |
|---|---|---|---|
| Simple Chunk Loader | Its chunk and the eight around it | Mathematics | Eight stone bricks around an ender pearl |
| Deluxe Chunk Loader | Its chunk, and any of the 24 around it that you click in its window. North is at the top | Machinery | Eight obsidian around an ender pearl |
| Basic Chunkloader Upgrade | A [work site](Work-Sites.md) and its area. Not for quarries | Mathematics | Simple chunk loader, iron |
| Quarry Chunkloader Upgrade | A [quarry](Quarry.md) and the chunk it digs in | Machinery | Deluxe chunk loader, iron |

When the block or the upgrade is taken away, its chunks are let go. If two of them hold the same chunk, it stays until both are gone.

**On a server:** every loaded chunk costs time in each tick. `chunk_loading = false` in `ancientwarfare-automation-server.toml` switches all of them off within a second, and `true` on again.
