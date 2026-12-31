package net.shadowmage.ancientwarfare.automation.warehouse;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.item.ItemStack;

/** Things by kind and number, without slots. Kinds differ by item and components. */
public interface Stock {
	/** What is there; the keys are single things. Not to be changed. */
	Object2IntMap<ItemStack> all();

	int stored();

	int most();

	/** @return how many of them went in, or would */
	int insert(ItemStack like, int amount, boolean simulate);

	/** @return how many came out */
	int extract(ItemStack like, int amount);

	/** Another number whenever something has changed. */
	int version();

	default int count(ItemStack like) {
		return all().getInt(like);
	}
}
