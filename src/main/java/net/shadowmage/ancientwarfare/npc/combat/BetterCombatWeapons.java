// SPDX-License-Identifier: GPL-3.0-only
package net.shadowmage.ancientwarfare.npc.combat;

import net.bettercombat.BetterCombat;
import net.bettercombat.api.WeaponAttributes;
import net.bettercombat.logic.WeaponRegistry;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * Reads weapon definitions from Better Combat. It never calls its attack code, which only works for players.
 * After BetterCombatModule of Bannerhost 0.2.2 by KuroNeko87. Only loaded if that mod is there.
 */
final class BetterCombatWeapons {
	/** Read often in a battle and made anew by Better Combat only when it loads its files. */
	private static final Map<WeaponAttributes, WeaponProfile> KNOWN = new WeakHashMap<>();

	private BetterCombatWeapons() {}

	static Function<ItemStack, WeaponProfile> source() {
		BetterCombat.config.getUpswingMultiplier();
		return BetterCombatWeapons::profile;
	}

	@Nullable
	private static WeaponProfile profile(ItemStack stack) {
		WeaponAttributes a = WeaponRegistry.getAttributes(stack);
		if (a == null || a.attacks() == null) {
			return null;
		}
		WeaponProfile known = KNOWN.get(a);
		if (known == null) {
			known = read(a);
			if (known != null) {
				KNOWN.put(a, known);
			}
		}
		return known;
	}

	@Nullable
	private static WeaponProfile read(WeaponAttributes a) {
		double windup = BetterCombat.config.getUpswingMultiplier();
		List<WeaponProfile.Swing> swings = Arrays.stream(a.attacks()).filter(k -> k.animation() != null && k.hitbox() != null).map(k -> new WeaponProfile.Swing(
				WeaponProfile.Shape.valueOf(k.hitbox().name()), k.angle(), k.damageMultiplier(), k.upswing() * windup, k.upswing(), k.animation(),
				k.conditions() == null ? List.<String>of() : Arrays.stream(k.conditions()).filter(Objects::nonNull).map(Enum::name).toList(), sound(k.swingSound()))).toList();
		return swings.isEmpty() ? null : new WeaponProfile(a.attackRange(), a.isTwoHanded(), a.category(), swings, BetterCombat.config.attack_interval_cap);
	}

	@Nullable
	private static WeaponProfile.Sound sound(@Nullable WeaponAttributes.Sound s) {
		return s == null || s.id() == null ? null : new WeaponProfile.Sound(s.id(), s.volume(), s.pitch(), s.randomness());
	}
}
