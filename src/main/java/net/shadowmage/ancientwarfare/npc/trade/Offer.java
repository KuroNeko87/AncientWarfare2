package net.shadowmage.ancientwarfare.npc.trade;

import net.minecraft.world.item.Item;
import net.minecraft.core.HolderLookup;
import net.shadowmage.ancientwarfare.core.item.ItemData;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;

import javax.annotation.Nullable;
import java.util.List;

/**
 * What a trader gives for what, how often, and how fast it comes back. Saved in the words of 1.12.2.
 * An offer with an item that does not exist here cannot be used, but is kept as it is: with half its price gone it would be a gift.
 */
public final class Offer {
	/** Fields on each side, three by three. */
	public static final int SLOTS = 9;
	/** The most a trader can hold of one offer. */
	public static final int MOST = 1_000_000;

	private final NonNullList<ItemStack> price = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
	private final NonNullList<ItemStack> goods = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
	private int stock = 1;
	private int most = 1;
	private int restockTicks = 6000;
	private long restockAt;
	@Nullable
	private CompoundTag unusable;

	public static Offer read(CompoundTag tag, HolderLookup.Provider registries) {
		Offer offer = new Offer();
		offer.most = Mth.clamp(tag.getInt("maxAvailable"), 0, MOST);
		offer.stock = Mth.clamp(tag.getInt("currentAvailable"), 0, MOST);
		offer.restockTicks = Math.max(-1, tag.getInt("refillFrequency"));
		offer.restockAt = tag.getLong("refillTime");
		if (!read(tag.getList("inputItems", Tag.TAG_COMPOUND), offer.price, registries) || !read(tag.getList("outputItems", Tag.TAG_COMPOUND), offer.goods, registries)) {
			offer.unusable = tag.copy();
		}
		return offer;
	}

	private static boolean read(ListTag list, List<ItemStack> side, HolderLookup.Provider registries) {
		for (Tag t : list) {
			CompoundTag item = (CompoundTag) t;
			ItemStack stack = ItemData.read(item, registries);
			if (item.contains("many") && !stack.isEmpty()) {
				stack.setCount(Mth.clamp(item.getInt("many"), 1, MOST));
			}
			int slot = ((CompoundTag) t).getInt("slot");
			if (slot < 0 || slot >= SLOTS || !side.get(slot).isEmpty()) {
				slot = side.indexOf(ItemStack.EMPTY);
			}
			if (stack.isEmpty() || slot < 0 || stack.getItem() instanceof NpcContractItem && NpcContractItem.kind(stack) == null) { // such as people of factions, whom nobody can hire yet
				return false;
			}
			side.set(slot, stack);
		}
		return true;
	}

	public CompoundTag save(HolderLookup.Provider registries) {
		if (unusable != null) {
			return unusable.copy();
		}
		CompoundTag tag = new CompoundTag();
		tag.putInt("maxAvailable", most);
		tag.putInt("currentAvailable", stock);
		tag.putInt("refillFrequency", restockTicks);
		tag.putLong("refillTime", restockAt);
		tag.put("inputItems", save(price, registries));
		tag.put("outputItems", save(goods, registries));
		return tag;
	}

	private static ListTag save(List<ItemStack> side, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		for (int i = 0; i < side.size(); i++) {
			if (!side.get(i).isEmpty()) {
				boolean many = side.get(i).getCount() > Item.ABSOLUTE_MAX_STACK_SIZE; // more than an item can be saved with
				CompoundTag t = ItemData.write(many ? side.get(i).copyWithCount(1) : side.get(i), registries);
				if (many) {
					t.putInt("many", side.get(i).getCount());
				}
				t.putInt("slot", i);
				list.add(t);
			}
		}
		return list;
	}

	public boolean usable() {
		return unusable == null;
	}

	public boolean blank() {
		return usable() && price.stream().allMatch(ItemStack::isEmpty) && goods.stream().allMatch(ItemStack::isEmpty);
	}

	/** May be changed by the editor. Never null, but with empty places. */
	public List<ItemStack> price() {
		return price;
	}

	public List<ItemStack> goods() {
		return goods;
	}

	public int stock() {
		return stock;
	}

	public int most() {
		return most;
	}

	public int restockTicks() {
		return restockTicks;
	}

	public long restockAt() {
		return restockAt;
	}

	public void setMost(int value) {
		most = Mth.clamp(value, 0, MOST);
		stock = most;
	}

	/** @param ticks until one more is there; 0: never runs out, -1: never comes back */
	public void setRestockTicks(int ticks) {
		restockTicks = Math.max(-1, ticks);
		restockAt = 0L;
	}

	/** @return whether there is more in stock than before */
	public boolean restock(long now) {
		int before = stock;
		if (restockTicks == 0) {
			stock = most;
		} else if (restockTicks > 0 && stock < most) {
			// A time further away than one round comes from another world: old templates carry the clock of the world they were made in.
			if (restockAt <= 0L || restockAt > now + restockTicks) {
				restockAt = now + restockTicks;
			}
			if (restockAt <= now) {
				long rounds = 1L + (now - restockAt) / restockTicks;
				stock = (int) Math.min(most, stock + rounds);
				restockAt += rounds * restockTicks;
			}
		}
		return stock != before;
	}

	void sold(long now) {
		if (restockTicks != 0) {
			stock--;
			restockAt = now + restockTicks;
		}
	}
}
