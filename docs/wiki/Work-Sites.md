# Work sites

A block with an area beside it. It harvests, plants or fells by itself as long as somebody brings energy.

**Placing.** Look at where the work should be and place the block. The area begins behind it, 7 wide and 4 deep. Whoever places it is the owner; the owner's team can use it too.

**Energy** comes from [workers](Workers.md), or from you: sneak and click the air with a hammer to switch it to work mode, then click the site. Each click brings 50 units. A site stores 150.

A strong redstone signal stops a site.

## The window

- **Storage:** 27 places for the harvest, 3 for what is planted, 3 for tools and bone meal. If there is no room for a harvest, it stays on the field.
- **Area:** move it around the site, make it larger or smaller, and click single fields to leave them alone. Hold shift to move or resize by eight. It has to touch the site. Hold a hammer, an upgrade or a work order to see it in the world.
- **Sides:** which side of the block leads to which part of the storage, for hoppers and pipes. At first: the bottom to the harvest, the front to the plants, the top to the tools.

What lies on the ground in the area is picked up.

## What work costs

Each action costs a share of 50 units, which is what one worker without experience or a good tool brings at a time.

| | Units |
|---|---|
| Crop farm: harvest, fertilize, plant, till | 10 |
| Tree farm: a leaf | 5, or 50 with shears |
| Tree farm: a log | 25 |
| Tree farm: plant, fertilize | 50 |
| Fruit farm: pick, plant, fertilize | 50 |
| Animal farm: shear, milk, breed, cull | 50 |
| Fish farm: a catch | 50 |
| Quarry: a block | 50 |

Tool upgrades and enchanted tools lower this. Their savings are added:

> cost = base cost × (1 − efficiency) × `consumption_multiplier`

| Upgrades | Efficiency | A log | Work for the same energy |
|---|---|---|---|
| None | 0 % | 25 | 100 % |
| Basic tools | 5 % | 23.75 | 105 % |
| Advanced tools | 25 % | 18.75 | 133 % |
| Advanced tools and highly enchanted tools | 35 % | 16.25 | **154 %** |

The best two save 35 %. That does not mean 35 % more work but about **54 % more**, because 1 ÷ 0.65 is 1.54. This counts where energy is what is missing. A farm that waits for wheat to grow does not get faster.

**On a server** all of this can be changed in `ancientwarfare-automation-server.toml`: the saving of each upgrade, the limit for all together, and a multiplier for all sites. In 1.12.2 a slip in the calculation made upgrades save less than 1 %. `legacy_efficiency = true` brings that back, for packs that are balanced around it. Work is never free, whatever the settings say.

## Upgrades

Click the site with one. A better one takes the place of a lesser one, which comes out. They come out as well when the site is broken.

| | Does | Research | Made from |
|---|---|---|---|
| Medium Bounds | Area up to 9 wide | Engineering | Fences and string |
| Large Bounds | Up to 16 | Mathematics | Fences and string |
| Medium Quarry | Quarry up to 32 wide | Mining | Planks and fences |
| Large Quarry | Up to 64 | Machinery | The same with iron |
| Basic Tool Quality | Saves 5 % | Engineering | Iron pickaxe, shovel and axe |
| Intermediate Tool Quality | 15 % | Construction | Diamond pickaxe, shovel and axe |
| Advanced Tool Quality | 25 % | Refining | The same with steel and obsidian |
| Lightly Enchanted Tools | 5 %, and Fortune I | Mathematics | Book with Fortune I, iron |
| Highly Enchanted Tools | 10 %, and Fortune II | Mass production | Two books with Fortune II, iron |
| Basic Chunkloader Upgrade | Keeps the site and its area [loaded](Chunk-Loaders.md). Not for quarries | Mathematics | Simple chunk loader, iron |
| Quarry Chunkloader Upgrade | Keeps the quarry loaded, and the chunk it digs in | Machinery | Deluxe chunk loader, iron |

## Land of others

A site works in the name of its owner. Where the area reaches into a claim that does not allow it, those blocks are left alone and nothing is paid for them. This holds for FTB Chunks, Open Parties and Claims, and spawn protection.

## It stands still. Why?

- No energy: is a worker there, with the right tool, food and daylight?
- No room in the storage.
- Nothing to plant, or no field switched on.
- A redstone signal, or a claim.
