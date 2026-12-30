# Animal farm

Shears, milks and breeds animals, and culls those that are too many. For a **farmer** with a hoe. Research: *Animal Husbandry*. What all sites share is on [Work sites](Work-Sites.md).

**Made from:** three planks on top; a wooden gear, an iron sword, a wooden gear; a plank, a chest, a plank.

It does the first of these that is possible:

| | Needs | |
|---|---|---|
| 1. Shear | Shears in *Tools* | Grown sheep with wool. The shears do not wear |
| 2. Milk | Empty buckets in *Tools* | One try in four succeeds; the others cost nothing. The milk goes into the storage |
| 3. Breed | Two of the same food in *Food* | Two grown animals that are ready for it |
| 4. Cull | | Grown animals above the number on the page *Settings*, 6 of each kind at first. Meat, leather and the rest go straight into the storage |

For everything except breeding, one place in the storage has to be free. While buckets are left it goes on milking, so do not fill in more than you want.

**These are never culled:** young ones, animals in love, animals with a **name tag**, and those that carry somebody. Where males and females are needed for young, a pair is left as long as the number allows.

It looks at its animals every ten seconds, and picks up eggs, feathers, wool and meat that lie in its area. What it picks up is set by [`animal_farm_pickups`](Configuration.md).

**The area** is one block high, at the height of the site. It keeps no animal in: put up a fence. Animals on land where you have no rights are left alone.

## Animals of other mods

They count when they are in one of these entity tags, which already contain the common tags `c:cow`, `c:sheep`, `c:chicken` and `c:pig`:

`ancientwarfareautomation:livestock/cows`, `…/sheep`, `…/chickens`, `…/pigs`

What they eat, who mates with whom and how long they rest between two milkings is asked of the animals themselves. Food that only they eat goes into the item tag `ancientwarfareautomation:animal_food`; things they leave lying about into `ancientwarfareautomation:animal_goods`.

**Livestock Overhaul** works without any settings: its cows, mooshrooms, sheep, chickens and pigs take the place of the game's. Its bulls give no milk, each cow rests after milking, and for young it needs a male and a female. Fertilized eggs are left where they are, so that they can hatch.
