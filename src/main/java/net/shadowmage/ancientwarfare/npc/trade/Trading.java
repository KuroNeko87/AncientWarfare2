package net.shadowmage.ancientwarfare.npc.trade;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.core.compat.numismatic.Numismatic;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.faction.Factions;
import net.shadowmage.ancientwarfare.npc.faction.Standings;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/** The trade itself. Runs on the server only; clients just ask for the number of an offer. */
public final class Trading {
	/** A click with shift trades until something runs out, but no more often than this: some offers never run out. */
	public static final int AT_ONCE = 64;

	private Trading() {}

	/** The same item with the same settings. Wear does not matter, as in 1.12.2. */
	public static boolean same(ItemStack a, ItemStack b) {
		return a.is(b.getItem()) && settings(a).equals(settings(b));
	}

	private static DataComponentPatch settings(ItemStack stack) {
		return stack.isDamageableItem() ? stack.getComponentsPatch().forget(type -> type == DataComponents.DAMAGE) : stack.getComponentsPatch();
	}

	/** Backpack, hotbar and off hand. Not what the player wears: nobody means to sell the armor off his back. */
	private static List<ItemStack> purse(Inventory inventory) {
		return Stream.concat(inventory.items.stream(), inventory.offhand.stream()).toList();
	}

	public static int count(Player player, ItemStack wanted) {
		return purse(player.getInventory()).stream().filter(s -> !s.isEmpty() && same(s, wanted)).mapToInt(ItemStack::getCount).sum();
	}

	/** The price with equal items added up, so that three and three of a thing are six. */
	static List<ItemStack> total(List<ItemStack> price) {
		List<ItemStack> out = new ArrayList<>();
		for (ItemStack stack : price) {
			if (!stack.isEmpty()) {
				out.stream().filter(s -> same(s, stack)).findFirst().ifPresentOrElse(s -> s.grow(stack.getCount()), () -> out.add(stack.copy()));
			}
		}
		return out;
	}

	/** At a trader of a faction, whose prices may be in the money of another mod. */
	public static boolean canAfford(Player player, Offer offer) {
		return Money.foreign() ? Money.enough(player, offer.price()) && total(Money.others(offer.price())).stream().allMatch(s -> count(player, s) >= s.getCount()) : canPay(player, offer);
	}

	public static boolean canPay(Player player, Offer offer) {
		return total(offer.price()).stream().allMatch(s -> count(player, s) >= s.getCount());
	}

	/** @return how many times the offer was carried out */
	public static int trade(ServerPlayer player, FactionNpc trader, int index, boolean repeat) {
		List<Offer> offers = trader.offers().list();
		if (index < 0 || index >= offers.size() || !offers.get(index).usable() || offers.get(index).blank() || !player.isAlive() || player.isSpectator()) {
			return 0;
		}
		Offer offer = offers.get(index);
		boolean foreign = Money.foreign();
		if (foreign && Money.exchange(offer)) {
			return 0;
		}
		long now = trader.level().getGameTime();
		int done = 0;
		while (done < (repeat ? AT_ONCE : 1)) {
			offer.restock(now);
			if (offer.stock() <= 0 || !canAfford(player, offer)) {
				break;
			}
			if (foreign) {
				total(Money.others(offer.price())).forEach(s -> take(player.getInventory(), s, new ArrayList<>()));
				Money.take(player, Money.value(offer.price()));
			} else {
				pay(player, offer);
			}
			offer.sold(now);
			(foreign ? Stream.concat(Numismatic.coins(Money.value(offer.goods())).stream(), Money.others(offer.goods()).stream()) : offer.goods().stream())
					.filter(s -> !s.isEmpty()).forEach(s -> give(player, s.copy()));
			Standings.of(player.server).change(player.getUUID(), trader.faction(), Factions.get(trader.faction()).tradeChange());
			trader.addExperience(AWNpcConfig.XP_PER_TRADE.get());
			done++;
		}
		if (done > 0) {
			player.inventoryMenu.broadcastChanges();
			trader.level().playSound(null, trader, AWStructureRegistries.COIN_STACK_INTERACT.get(), SoundSource.NEUTRAL, 0.6F, 1.0F);
		}
		return done;
	}

	/** Takes the price from the player, who has it. @return what exactly that was */
	static List<ItemStack> pay(Player player, Offer offer) {
		List<ItemStack> paid = new ArrayList<>();
		total(offer.price()).forEach(s -> take(player.getInventory(), s, paid));
		return paid;
	}

	private static void take(Inventory inventory, ItemStack wanted, List<ItemStack> paid) {
		int left = wanted.getCount();
		for (ItemStack stack : purse(inventory)) {
			if (left > 0 && !stack.isEmpty() && same(stack, wanted)) {
				int part = Math.min(left, stack.getCount());
				paid.add(stack.split(part));
				left -= part;
			}
		}
		if (left > 0) {
			throw new IllegalStateException("the price was counted before and is gone"); // cannot happen: nothing runs in between
		}
		inventory.setChanged();
	}

	static void give(ServerPlayer player, ItemStack goods) {
		Item item = goods.getItem();
		int count = goods.getCount();
		while (!goods.isEmpty()) { // the count in an offer may be more than one stack of the item
			ItemStack part = goods.split(goods.getMaxStackSize());
			boolean creative = player.getAbilities().instabuild;
			player.getAbilities().instabuild = false; // in creative mode vanilla makes what does not fit disappear
			try {
				player.getInventory().add(part);
			}
			finally {
				player.getAbilities().instabuild = creative;
			}
			if (!part.isEmpty()) {
				player.drop(part, false);
			}
		}
		player.awardStat(net.minecraft.stats.Stats.ITEM_PICKED_UP.get(item), count);
	}

	/** For screens: the items of one side without the gaps. */
	public static List<ItemStack> shown(List<ItemStack> side) {
		return Collections.unmodifiableList(side.stream().filter(s -> !s.isEmpty()).toList());
	}
}
