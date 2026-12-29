// SPDX-License-Identifier: GPL-3.0-only
package net.shadowmage.ancientwarfare.npc.combat;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;

import javax.annotation.Nullable;
import java.util.function.Function;

/** Finds out how a weapon is swung. Without a combat mod nothing is known, and NPCs fight as in 1.12.2. */
public final class WeaponProfiles {
	@Nullable
	private static Function<ItemStack, WeaponProfile> source;
	private static boolean looked;

	private WeaponProfiles() {}

	@Nullable
	public static WeaponProfile of(ItemStack stack) {
		if (!looked) {
			looked = true;
			if (ModList.get().isLoaded("bettercombat")) {
				guarded(() -> source = BetterCombatWeapons.source());
			}
		}
		if (source == null || stack.isEmpty() || !AWNpcConfig.BETTER_COMBAT.get()) {
			return null;
		}
		WeaponProfile[] found = {null};
		guarded(() -> found[0] = source.apply(stack));
		return found[0];
	}

	private static void guarded(Runnable what) {
		try {
			what.run();
		} catch (LinkageError | RuntimeException e) {
			source = null;
			AncientWarfareCore.LOG.warn("This version of Better Combat is not known. NPCs fight without it", e);
		}
	}
}
