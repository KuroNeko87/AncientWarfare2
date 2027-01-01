package net.shadowmage.ancientwarfare.core.compat.numismatic;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.compat.Reflect;

import java.util.List;

/**
 * Numismatic Overhaul 2.x: coins and bags with a value in bronze, and a purse that every player carries. Called by name, so that nothing of it is
 * needed to build or to start. When one of its methods is not there any more, it is told once and the coins of Ancient Warfare are used again.
 */
public final class Numismatic {
	public static final String MOD_ID = "numismaticoverhaul";
	private static final String PACKAGE = "tallestred.numismaticoverhaul.";
	private static volatile boolean broken;

	private Numismatic() {}

	public static boolean works() {
		return !broken && ModList.get().isLoaded(MOD_ID);
	}

	private static void fail(ReflectiveOperationException e) {
		if (!broken) {
			broken = true;
			AncientWarfareCore.LOG.error("This version of Numismatic Overhaul is not understood; traders use the coins of Ancient Warfare", e);
		}
	}

	/** In bronze, of the whole pile; 0 if it is no money of this mod. */
	public static long value(ItemStack stack) {
		try {
			return !works() || stack.isEmpty() || !Reflect.type(PACKAGE + "item.CurrencyItem").isInstance(stack.getItem()) ? 0L
					: (long) Reflect.call(stack.getItem(), PACKAGE + "item.CurrencyItem", "getValue", ItemStack.class, stack);
		}
		catch (ReflectiveOperationException e) {
			fail(e);
			return 0L;
		}
	}

	public static long purse(Player player) {
		try {
			return works() ? (long) Reflect.call(null, PACKAGE + "cap.CurrencyHolder", "getValue", Player.class, player) : 0L;
		}
		catch (ReflectiveOperationException e) {
			fail(e);
			return 0L;
		}
	}

	/** On the server. The player's client hears of it, and he reads what came or went. */
	public static void change(Player player, long by) {
		try {
			Reflect.call(null, PACKAGE + "cap.CurrencyHolder", "modify", Player.class, player, long.class, by);
		}
		catch (ReflectiveOperationException e) {
			fail(e);
		}
	}

	/** Gold, silver and bronze of this value, no pile larger than it may be. */
	@SuppressWarnings("unchecked")
	public static List<ItemStack> coins(long value) {
		try {
			return works() && value > 0L ? (List<ItemStack>) Reflect.call(null, PACKAGE + "currency.CurrencyConverter", "getAsValidStacks", long.class, value) : List.of();
		}
		catch (ReflectiveOperationException e) {
			fail(e);
			return List.of();
		}
	}
}
