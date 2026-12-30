package net.shadowmage.ancientwarfare.npc.trade;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Everything one trader has to offer, in order. */
public final class Offers {
	public static final int MOST = 200;
	private static final String KEY = "tradeList";
	private final List<Offer> list = new ArrayList<>();

	public static Offers read(CompoundTag tag, HolderLookup.Provider registries) {
		Offers out = new Offers();
		for (Tag t : tag.getList(KEY, Tag.TAG_COMPOUND)) {
			if (out.list.size() < MOST) {
				out.list.add(Offer.read((CompoundTag) t, registries));
			}
		}
		return out;
	}

	public CompoundTag save(HolderLookup.Provider registries) {
		ListTag l = new ListTag();
		list.forEach(o -> l.add(o.save(registries)));
		CompoundTag tag = new CompoundTag();
		tag.put(KEY, l);
		return tag;
	}

	public List<Offer> list() {
		return list;
	}

	public boolean isEmpty() {
		return list.isEmpty();
	}

	public boolean restock(long now) {
		boolean changed = false;
		for (Offer offer : list) {
			changed |= offer.restock(now);
		}
		return changed;
	}

	/**
	 * Puts today's items in the place of old ones, a whole offer at a time, and fills the shelves. An offer with an item nothing stands in for
	 * stays as it was written, see {@link Offer}.
	 *
	 * @param item changes one item, or says no
	 */
	public static void resolve(CompoundTag offers, Predicate<CompoundTag> item, Consumer<CompoundTag> closed) {
		ListTag list = offers.getList(KEY, Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag offer = list.getCompound(i).copy();
			boolean whole = true;
			for (String side : List.of("inputItems", "outputItems")) {
				for (Tag t : offer.getList(side, Tag.TAG_COMPOUND)) {
					whole &= item.test((CompoundTag) t);
				}
			}
			if (whole) {
				offer.putInt("currentAvailable", offer.getInt("maxAvailable"));
				offer.remove("refillTime");
				list.set(i, offer);
			} else {
				closed.accept(list.getCompound(i));
			}
		}
	}
}
