package net.shadowmage.ancientwarfare.npc.entity;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.shadowmage.ancientwarfare.npc.item.Route;
import net.shadowmage.ancientwarfare.npc.item.Shop;
import net.shadowmage.ancientwarfare.npc.item.Wanted;

/** Carries things from one container into another. What is taken out goes in, back, or on the ground; it is never gone and never there twice. */
public final class Handover {
	/** In one container at a time, in case one never runs dry and the other is never full. */
	private static final int TRIPS = 1000;

	private Handover() {}

	public static int count(IItemHandler in, Predicate<ItemStack> which) {
		long n = 0;
		for (int i = 0; i < in.getSlots(); i++) {
			ItemStack stack = in.getStackInSlot(i);
			n += !stack.isEmpty() && which.test(stack) ? stack.getCount() : 0;
		}
		return (int) Math.min(Integer.MAX_VALUE, n);
	}

	/** @param most at most so many @param spilled for what fits nowhere any more, because a container said something else before @return how many moved */
	public static int move(IItemHandler from, IItemHandler to, Predicate<ItemStack> which, int most, Consumer<ItemStack> spilled) {
		int moved = 0;
		int trips = 0;
		for (int i = 0; i < from.getSlots() && moved < most; i++) {
			while (moved < most && trips++ < TRIPS) {
				ItemStack here = from.getStackInSlot(i);
				if (here.isEmpty() || !which.test(here)) {
					break;
				}
				ItemStack offered = from.extractItem(i, Math.min(most - moved, here.getMaxStackSize()), true);
				int fits = offered.getCount() - ItemHandlerHelper.insertItemStacked(to, offered.copy(), true).getCount();
				ItemStack taken = fits <= 0 ? ItemStack.EMPTY : from.extractItem(i, fits, false);
				if (taken.isEmpty()) {
					break;
				}
				int n = taken.getCount();
				ItemStack rest = ItemHandlerHelper.insertItemStacked(to, taken, false);
				moved += n - rest.getCount();
				if (!rest.isEmpty()) {
					rest = ItemHandlerHelper.insertItemStacked(from, rest, false);
					if (!rest.isEmpty()) {
						spilled.accept(rest);
					}
					break;
				}
			}
		}
		return moved;
	}

	/** Whether that many of what is found would go in. */
	private static boolean fits(IItemHandler from, IItemHandler to, Predicate<ItemStack> which, int amount) {
		for (int i = 0; i < from.getSlots(); i++) {
			ItemStack stack = from.getStackInSlot(i);
			if (!stack.isEmpty() && which.test(stack)) {
				return ItemHandlerHelper.insertItemStacked(to, stack.copyWithCount(amount), true).isEmpty();
			}
		}
		return false;
	}

	/** Does what is written for one stop of a courier. @return how many stacks that were, rounded up */
	public static int handOver(Route.Point point, IItemHandler courier, IItemHandler block, Consumer<ItemStack> spilled) {
		IItemHandler from = point.way().gives ? courier : block;
		IItemHandler to = point.way().gives ? block : courier;
		List<Wanted> things = point.things();
		if (things.stream().anyMatch(Wanted::lost)) {
			return 0; // half an order is worse than none: "all but these" would move just these
		}
		float stacks = 0.0F;
		if (point.way().measure == Route.Measure.ALL_BUT) {
			for (int i = 0; i < from.getSlots(); i++) {
				ItemStack stack = from.getStackInSlot(i).copy();
				if (!stack.isEmpty() && things.stream().noneMatch(w -> w.matches(stack, point.anyWear(), point.anyData()))) {
					stacks += (float) move(from, to, s -> ItemStack.isSameItemSameComponents(s, stack), Integer.MAX_VALUE, spilled) / stack.getMaxStackSize();
				}
			}
		} else {
			for (Wanted w : things) {
				Predicate<ItemStack> which = s -> w.matches(s, point.anyWear(), point.anyData());
				int amount = w.amount();
				int most = switch (point.way().measure) {
					case UP_TO -> amount - count(to, which);
					case ALL -> Integer.MAX_VALUE;
					case SHARE -> count(from, which) / amount;
					case EXACT -> count(from, which) >= amount && fits(from, to, which, amount) ? amount : 0;
					case AT_LEAST -> {
						int missing = amount - count(to, which);
						int there = count(from, which);
						yield missing > 0 && there >= missing && fits(from, to, which, missing) ? there : 0;
					}
					case ALL_BUT -> 0;
				};
				stacks += most <= 0 ? 0.0F : (float) move(from, to, which, most, spilled) / w.item().getMaxStackSize();
			}
		}
		return (int) Math.ceil(stacks);
	}

	/** What a trader leaves in his store. */
	static void bring(Shop.Store store, IItemHandler backpack, IItemHandler block, Consumer<ItemStack> spilled) {
		for (Shop.Move m : store.moves()) {
			Predicate<ItemStack> which = s -> m.thing().matches(s, true, false);
			int most = switch (m.much()) {
				case ALL -> Integer.MAX_VALUE;
				case NUMBER -> m.thing().amount();
				case EXCESS -> count(backpack, which) - m.thing().amount();
			};
			move(backpack, block, which, most, spilled);
		}
	}

	static void fetch(Shop.Store store, IItemHandler backpack, IItemHandler block, Consumer<ItemStack> spilled) {
		for (Shop.Move m : store.moves()) {
			Predicate<ItemStack> which = s -> m.thing().matches(s, true, false);
			move(block, backpack, which, m.much() == Shop.Much.ALL ? Integer.MAX_VALUE : m.thing().amount() - count(backpack, which), spilled);
		}
	}
}
