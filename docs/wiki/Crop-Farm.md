# Crop farm

Tills, plants, fertilizes and harvests. For a **farmer** with a hoe. Research: *Agriculture*. What all sites share is on [Work sites](Work-Sites.md).

**Made from:** three planks on top; a wooden gear, an iron hoe, a wooden gear; a plank, a chest, a plank.

1. Place it beside the field. It turns grass and dirt into farmland by itself, but it brings no water.
2. Put seeds into *Seeds*, and bone meal beside them if you like.
3. Send a farmer.

It first harvests, then fertilizes, then plants, then tills. After a harvest it plants the same crop again from what came out.

| | |
|---|---|
| Wheat, carrots, potatoes, beetroot, and crops of other mods that grow in stages | Harvested when ripe, planted again |
| Pumpkins, melons | The fruit is taken, the stem stays. The fruit may lie one block outside the area |
| Sugar cane, cactus | The lowest block stays |
| Nether wart | On soul sand |
| Farmer's Delight | Everything. Tomatoes are picked and the vine stays. Rice is sown into water one block deep, and only its panicles are taken, so it grows again. Rich soil is tilled |
| Farm & Charm | Everything. Tomatoes are picked, up to four blocks high, and keep their ropes. Fertilized soil is tilled |
| Pam's HarvestCraft 2 | Crops that grow in stages, which are all of them |
| Mushrooms | Taken, never planted |
| Torchflowers, pitcher plants | Harvested. They give no seeds, so the field is sown with what is in the storage |

Sand, red sand and soul sand are planted as they are. Other ground needs a [farming file](../datapack-reference.md#datanamespaceaw_farmingnamejson).

## Seasons

With **Serene Seasons**, the farm sows and fertilizes only what grows now, following the settings of that mod. What only grows more slowly out of season is still sown. Under a glass roof everything goes on all year. Ripe crops are harvested in any season.

Put seeds for several seasons into *Seeds*, and the farm takes whichever fits. This holds for saplings and cocoa too. `integrations.serene_seasons = "OFF"` in `ancientwarfare-core-server.toml` switches it off.
