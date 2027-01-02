package net.shadowmage.ancientwarfare.vehicle.data;

import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Kind;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Level;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Upgrade;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Weapon;

import java.util.List;

/** What a vehicle can do with its material, upgrades and armor. Speeds are for one tick. */
public record Stats(float health, float speed, float turning, float baseWeight, float weight, float accuracy, int reload, float launchSpeed, float pitchMin, float pitchMax, float turret, float general, float fire, float explosion) {
	public static Stats of(Kind kind, int level, List<Upgrade> upgrades) {
		Level m = kind.level(level);
		Weapon w = kind.weapon();
		float speed = kind.speed() * m.speed();
		float turning = kind.turning() * m.turning();
		float weight = kind.weight() * m.weight();
		float accuracy = w == null ? 0 : w.accuracy() * m.accuracy();
		float reload = w == null ? 0 : w.reload();
		float launch = w == null ? 0 : w.launchSpeed();
		float low = w == null ? 0 : w.pitchMin();
		float high = w == null ? 0 : w.pitchMax();
		float all = 0;
		float[] protection = new float[3];
		for (Upgrade u : upgrades) {
			speed += u.speed();
			turning += u.turning();
			all += u.weight();
			accuracy += u.accuracy() / 100.0F;
			reload *= 1.0F + u.reload() / 100.0F;
			launch += u.launchSpeed();
			low += u.pitch();
			high += u.pitch();
			if (w != null && w.aims() == Vehicles.Aims.PITCH) {
				low -= u.pitchRange();
				high += u.pitchRange();
			}
			for (int i = 0; i < 3; i++) {
				protection[i] += u.protection()[i];
			}
		}
		return new Stats(kind.health() * m.health(), Math.max(0, speed / 20), Math.max(0, turning / 20), weight, weight + all, Math.clamp(accuracy, 0.0F, 1.0F), Math.max(1, (int) reload), Math.max(0, launch), Math.clamp(low, -90.0F, 90.0F),
				Math.clamp(high, -90.0F, 90.0F), w == null ? 0 : w.turret(), protection[0], protection[1], protection[2]);
	}

	/** Armor weighs something, and a vehicle that is heavier than it was built for is slower. */
	public float drag() {
		return weight > baseWeight ? baseWeight / weight : 1.0F;
	}
}
