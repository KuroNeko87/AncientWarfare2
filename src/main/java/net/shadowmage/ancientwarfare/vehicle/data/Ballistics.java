package net.shadowmage.ancientwarfare.vehicle.data;

import net.minecraft.util.Mth;

/** How shots fly, as in 1.12.2: first a step, then gravity. Speeds are blocks a second, angles degrees. */
public final class Ballistics {
	public static final float GRAVITY = 9.81F * 0.05F * 0.05F;
	/** Of rockets: blocks a tick in each tick, and ticks for each block a second. */
	public static final float THRUST = 0.01F;
	public static final float BURNING = 3.0F;
	private static final int TRIES = 20;

	private Ballistics() {}

	/** The flat and the steep angle that hit, or null if it is too far. @param x how far away @param y how much higher */
	public static float[] angles(double x, double y, double speed) {
		double v2 = speed * speed;
		double root = v2 * v2 - 9.81D * (9.81D * x * x + 2 * y * v2);
		if (root < 0 || x < 0.001D) {
			return null;
		}
		return new float[] {(float) (Math.atan((v2 - Math.sqrt(root)) / (9.81D * x)) * Mth.RAD_TO_DEG), (float) (Math.atan((v2 + Math.sqrt(root)) / (9.81D * x)) * Mth.RAD_TO_DEG)};
	}

	/** The speed at which something thrown at that angle comes down there; of a rocket, how much powder it needs. At most the given one, or -1. */
	public static float speed(double x, double y, float angle, boolean rocket, float most) {
		if (reach(most, y, angle, rocket, x) < x) {
			return -1;
		}
		float low = 0;
		float high = most;
		for (int i = 0; i < TRIES; i++) {
			float middle = (low + high) / 2;
			if (reach(middle, y, angle, rocket, x) < x) {
				low = middle;
			} else {
				high = middle;
			}
		}
		return high;
	}

	/**
	 * The search of 1.12.2 for things that are no rockets. It takes the wrong point for the one where the shot comes down, and so finds a speed that is often far too low:
	 * for 40 blocks at 70 degrees one that reaches 17. Or -1.
	 */
	public static float legacySpeed(double x, double y, float angle, float most) {
		double cos = Mth.cos(angle * Mth.DEG_TO_RAD);
		double sin = Mth.sin(angle * Mth.DEG_TO_RAD);
		float best = 0;
		float step = 10;
		float test = 10;
		for (int i = 0; i < TRIES; i++) {
			boolean ground = true;
			double px = 0;
			double py = 0;
			double mx = cos * test * 0.05D;
			double my = sin * test * 0.05D;
			while (my >= 0 || py >= y) {
				px += mx;
				py += my;
				if (px > x) {
					ground = false;
					break;
				}
				my -= GRAVITY;
			}
			my += GRAVITY;
			if (ground && px + (mx - px) * ((y - py) / (my - py)) < x) {
				best = test;
				test += step;
			} else {
				test -= step;
				best = test;
				step *= 0.5F;
				test += step;
			}
		}
		return best < most ? best : -1;
	}

	/** How far it has come when it falls past that height. @param enough stops there */
	public static double reach(float speed, double y, float angle, boolean rocket, double enough) {
		double cos = Mth.cos(angle * Mth.DEG_TO_RAD);
		double sin = Mth.sin(angle * Mth.DEG_TO_RAD);
		double v = rocket ? THRUST : speed * 0.05D;
		double mx = cos * v;
		double my = sin * v;
		int burn = rocket ? (int) (speed * BURNING) : 0;
		double px = 0;
		double py = 0;
		for (int i = 0; i < 6000; i++) {
			double nx = px + mx;
			double ny = py + my;
			if (my < 0 && ny < y) {
				return py <= y ? px : px + mx * (py - y) / (py - ny);
			}
			px = nx;
			py = ny;
			if (px > enough && my >= 0 && py < y) {
				return 0; // it runs into the ground before it rises high enough
			}
			if (burn > 0) {
				burn--;
				mx += cos * THRUST;
				my += sin * THRUST;
			} else {
				my -= GRAVITY;
			}
		}
		return px;
	}
}
