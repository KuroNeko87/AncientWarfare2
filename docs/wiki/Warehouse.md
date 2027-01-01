# Warehouse

One storage for a whole building, with people who carry things in and out.

## Building one

1. Place the **control block** outside the building. Its area lies behind it, seven by four blocks and four high. *Area* in its window moves it; size upgrades make it larger, up to 16×16.
2. Put **storage blocks** anywhere in the area. The window of the control block shows everything in them as one list, with a search: a word looks at names and tooltips, `@farmersdelight` at the mod.
3. Pipes and hoppers use an **interface**. Somebody with a hammer has to carry things between interfaces and storage, or a [machine](Torque.md) drives the control block. A stack costs 12.5 energy, a quarter of the usual work.

| Block | |
|---|---|
| Small, medium, large storage | 576, 1,152 and 1,728 things, whatever they are. With filters, only those are put in, and before all storage without filters. Its own window shows what is in that block |
| Interface | Nine places. Without filters everything in it is carried inside. A filter with a number keeps that many here, for a pipe to take |
| Crafting table | On top of the control block it crafts from the warehouse and puts back what remains, such as buckets. With JEI, the + button lays out a recipe from the warehouse. A research book lets it craft what you have researched |
| Stock viewer | A board in or beside the area with up to four things and how many there are |
| Stock linker | The same for a warehouse anywhere in the same dimension: first sneak and use it on the control block, then place it. It gives a redstone signal if one of its lines is true, such as *wheat < 64*. A comparison with 0 is never true. It counts only while the control block has energy and is loaded |

**In the list:** click with something on the cursor to put it in. Otherwise the left button takes a stack, the right one half of it, shift sends a stack to your inventory, and shift with the right button takes one at a time.

**Who may use it:** you and your [team](../faction-integrations.md). A warehouse takes only storage of the same people into account, so nobody can empty yours with one beside it. Blocks that came with a building belong to nobody and work for everyone.

Nothing is stored in the control block. If it breaks, the storage blocks keep everything; a broken storage block drops what it holds.

# Auto crafting table

Lay the recipe out in the grid, put a research book in if the recipe needs one, and fill the 18 places below, by hand or by hoppers from the top and the sides. Products go to the nine places above them and leave through the bottom.

If more than one recipe fits the grid, arrows beside the result go through them. The engineering bench and the warehouse crafting station have the same arrows, and each block remembers the choice.

It is a work site for people with a hammer, 50 energy each time, less with tool upgrades. The button crafts once by hand, without energy. The things in the grid are only the pattern and stay there. If exactly these run out, it takes others that the recipe accepts, such as birch planks for oak. It starts nothing for which there is no room.
