// SPDX-License-Identifier: GPL-3.0-only
package net.shadowmage.ancientwarfare.npc.combat;

import javax.annotation.Nullable;
import java.util.List;

/**
 * How a weapon is swung. From Bannerhost 0.2.2 by KuroNeko87; new here: the swing's sound and `strike`, the part of the
 * animation that comes before the blow lands.
 */
public record WeaponProfile(double range, boolean twoHanded, @Nullable String category, List<Swing> swings, int minInterval) {
	WeaponProfile reaching(double reach) {
		return reach == range ? this : new WeaponProfile(reach, twoHanded, category, swings, minInterval);
	}

	public enum Shape {FORWARD_BOX, VERTICAL_PLANE, HORIZONTAL_PLANE}

	public record Swing(Shape shape, double angle, double damage, double windup, double strike, String animation, List<String> conditions, @Nullable Sound sound) {}

	public record Sound(String id, float volume, float pitch, float randomness) {}
}
