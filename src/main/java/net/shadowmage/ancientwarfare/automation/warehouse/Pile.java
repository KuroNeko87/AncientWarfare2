package net.shadowmage.ancientwarfare.automation.warehouse;

import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenCustomHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;

/** Counted things. What cannot be read, because its mod is gone, is kept as it was and takes up its room. */
final class Pile {
	final Object2IntLinkedOpenCustomHashMap<ItemStack> things = new Object2IntLinkedOpenCustomHashMap<>(ItemStackLinkedSet.TYPE_AND_TAG);
	private final ListTag unknown = new ListTag();
	private int total;

	int total() {
		return total;
	}

	void add(ItemStack like, int amount) {
		if (amount > 0 && !like.isEmpty()) {
			if (things.containsKey(like)) {
				things.addTo(like, amount);
			} else {
				things.put(like.copyWithCount(1), amount);
			}
			total += amount;
		}
	}

	int take(ItemStack like, int amount) {
		int there = things.getInt(like);
		int taken = Math.clamp(amount, 0, there);
		if (taken == there) {
			things.removeInt(like);
		} else if (taken > 0) {
			things.addTo(like, -taken);
		}
		total -= taken;
		return taken;
	}

	void clear() {
		things.clear();
		unknown.clear();
		total = 0;
	}

	ListTag save(HolderLookup.Provider registries) {
		ListTag list = unknown.copy();
		for (Object2IntMap.Entry<ItemStack> e : things.object2IntEntrySet()) {
			CompoundTag tag = new CompoundTag();
			tag.put("item", e.getKey().save(registries));
			tag.putInt("amount", e.getIntValue());
			list.add(tag);
		}
		return list;
	}

	void load(ListTag list, HolderLookup.Provider registries) {
		clear();
		for (Tag t : list) {
			CompoundTag tag = (CompoundTag) t;
			int amount = Math.max(0, tag.getInt("amount"));
			ItemStack stack = ItemStack.parse(registries, tag.getCompound("item")).orElse(ItemStack.EMPTY);
			if (stack.isEmpty()) {
				unknown.add(tag.copy());
				total += amount;
			} else {
				add(stack, amount);
			}
		}
	}
}
