package net.shadowmage.ancientwarfare.npc.trade;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.core.compat.numismatic.Numismatic;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.item.CoinItem;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Which coins the traders of factions take and give. Their offers are always saved in the coins of Ancient Warfare; with another provider they are
 * worked out by value for each trade, so that the setting can be changed at any time, in both directions.
 */
public final class Money {
	public enum Provider {ANCIENT_WARFARE, NUMISMATIC_OVERHAUL}

	private Money() {}

	/** Whether the money is that of Numismatic Overhaul. */
	public static boolean foreign() {
		return AWNpcConfig.PROVIDER.get() == Provider.NUMISMATIC_OVERHAUL && Numismatic.works();
	}

	/** In bronze coins of Numismatic Overhaul. 0: it is no money, or a metal that stays what it is. */
	public static long value(ItemStack stack) {
		return stack.is(AncientWarfareNpc.COIN.get()) ? (long) stack.getCount() * AWNpcConfig.COIN_VALUES.get(CoinItem.metal(stack)).get() : Numismatic.value(stack);
	}

	public static long value(List<ItemStack> items) {
		return items.stream().mapToLong(Money::value).sum();
	}

	public static boolean is(ItemStack stack) {
		return foreign() && value(stack) > 0L;
	}

	/** What is no money, in the same order. */
	static List<ItemStack> others(List<ItemStack> items) {
		return items.stream().filter(s -> !s.isEmpty() && value(s) == 0L).toList();
	}

	private static List<ItemStack> pockets(Player player) {
		return Stream.concat(player.getInventory().items.stream(), player.getInventory().offhand.stream()).filter(s -> value(s) > 0L).toList();
	}

	/** Whether the purse and the pockets hold the money in a price. */
	public static boolean enough(Player player, List<ItemStack> price) {
		long value = value(price);
		return value <= 0L || Numismatic.purse(player) + value(pockets(player)) >= value;
	}

	/** Takes it out of the purse, and what is missing there out of the pockets. Change goes into the purse. */
	static void take(Player player, long value) {
		long purse = Math.min(value, Numismatic.purse(player));
		long left = value - purse;
		for (ItemStack stack : pockets(player)) {
			if (left <= 0L) {
				break;
			}
			long each = value(stack.copyWithCount(1)); // a bag is one thing with everything in it
			int count = (int) Math.min(stack.getCount(), (left + each - 1L) / each);
			left -= value(stack.copyWithCount(count));
			stack.shrink(count);
		}
		if (left > 0L) {
			throw new IllegalStateException("the money was counted before and is gone"); // cannot happen: nothing runs in between
		}
		if (purse + left != 0L) {
			Numismatic.change(player, -(purse + left));
		}
		player.getInventory().setChanged();
	}

	/** The offers as a customer sees them. Those that only change coins for coins are blank: with one money they would be a loss or a gift. */
	static Offers shown(Offers offers, HolderLookup.Provider registries) {
		if (!foreign()) {
			return offers;
		}
		Offers out = Offers.read(offers.save(registries), registries);
		for (Offer offer : out.list()) {
			if (offer.usable()) {
				boolean exchange = exchange(offer);
				show(offer.price(), exchange);
				show(offer.goods(), exchange);
			}
		}
		return out;
	}

	static boolean exchange(Offer offer) {
		return value(offer.price()) > 0L && value(offer.goods()) > 0L && others(offer.price()).isEmpty() && others(offer.goods()).isEmpty();
	}

	private static void show(List<ItemStack> side, boolean empty) {
		long value = value(side);
		if (value > 0L) {
			List<ItemStack> now = new ArrayList<>(empty ? List.of() : Numismatic.coins(value));
			now.addAll(others(side));
			for (int i = 0; i < side.size(); i++) {
				side.set(i, i < now.size() ? now.get(i) : ItemStack.EMPTY);
			}
		}
	}
}
