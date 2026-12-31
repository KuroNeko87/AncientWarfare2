package net.shadowmage.ancientwarfare.structure.worldgen;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Makes a gentle slope between a building and the land around it, with the curves of 1.12.2: near the building level, then steeper, and gentle
 * again where it meets the land, unless the land goes on just as steeply behind it.
 */
public final class Leveling {
	private final ServerLevel level;
	private final BoundingBox box;
	private final int border;
	/** The top layer of the ground at the building's walls. */
	private final int ground;
	private final int x0;
	private final int z0;
	private final int[][] heights;
	private final int[][] wanted;
	private int[][] before;
	private int measured;
	private int shaped;

	private Leveling(ServerLevel level, BoundingBox box, int border, int ground) {
		this.level = level;
		this.box = box;
		this.border = border;
		this.ground = ground;
		x0 = box.minX() - border - 2;
		z0 = box.minZ() - border - 2;
		heights = new int[box.getXSpan() + 2 * border + 4][box.getZSpan() + 2 * border + 4];
		wanted = new int[heights.length][heights[0].length];
	}

	/** @param clear takes away what is above the new ground */
	static void apply(ServerLevel level, BoundingBox box, int border, int ground, Consumer<BlockPos> clear) {
		new Leveling(level, box, border, ground).step(Long.MAX_VALUE, clear);
	}

	/** For large places, which are done bit by bit with {@link #step}. */
	public static Leveling begin(ServerLevel level, BoundingBox box, int border, int ground) {
		return new Leveling(level, box, border, ground);
	}

	private int height(int x, int z) {
		int y = Ground.top(level, x, z, true);
		if (y - ground > border) { // perhaps an island in the sky
			int from = ground + (y - ground) / 2;
			int below = Ground.top(level, x, z, true, from);
			return below == from || below < level.getMinBuildHeight() ? y : below;
		}
		return Math.max(y, level.getMinBuildHeight());
	}

	/** How far from the wall; 0 inside. */
	private double away(int x, int z) {
		return Math.sqrt(Mth.square((double) x - Mth.clamp(x, box.minX(), box.maxX())) + Mth.square((double) z - Mth.clamp(z, box.minZ(), box.maxZ())));
	}

	private boolean slope(int x, int z) {
		double d = away(x, z);
		return d > 0.0D && d <= border;
	}

	/** Straight out from the wall through this place. */
	private int beyond(int from, int to, double away, double distance) {
		return from + (int) Math.round((to - from) * distance / away);
	}

	private int at(int[][] map, int x, int z) {
		return map[Mth.clamp(x - x0, 0, map.length - 1)][Mth.clamp(z - z0, 0, map[0].length - 1)];
	}

	/** @param until the time to stop, as System.nanoTime tells it. @return whether it is done */
	public boolean step(long until, Consumer<BlockPos> clear) {
		for (; measured < heights.length; measured++) {
			if (until != Long.MAX_VALUE && System.nanoTime() - until > 0) {
				return false;
			}
			int x = measured;
			for (int z = 0; z < heights[0].length; z++) {
				boolean inside = away(x0 + x, z0 + z) == 0.0D;
				wanted[x][z] = heights[x][z] = inside ? ground : height(x0 + x, z0 + z);
			}
		}
		if (before == null) {
			slopes();
		}
		for (; shaped < heights.length; shaped++) {
			if (until != Long.MAX_VALUE && System.nanoTime() - until > 0) {
				return false;
			}
			int x = x0 + shaped;
			for (int z = z0; z < z0 + heights[0].length; z++) {
				if (slope(x, z)) {
					int sum = at(before, x, z) + at(before, x + 1, z) + at(before, x - 1, z) + at(before, x, z + 1) + at(before, x, z - 1);
					shape(x, z, Math.round(sum / 5.0F), clear);
				}
			}
		}
		return true;
	}

	private void slopes() {
		double outer = border + 1.0D;
		for (int x = x0; x < x0 + heights.length; x++) {
			for (int z = z0; z < z0 + heights[0].length; z++) {
				if (!slope(x, z)) {
					continue;
				}
				double d = away(x, z);
				int wx = Mth.clamp(x, box.minX(), box.maxX());
				int wz = Mth.clamp(z, box.minZ(), box.maxZ());
				int edge = at(heights, beyond(wx, x, d, outer), beyond(wz, z, d, outer));
				int behind = at(heights, beyond(wx, x, d, outer + 1.0D), beyond(wz, z, d, outer + 1.0D));
				int rise = edge - ground;
				boolean steep = rise >= 0 ? behind - edge > 2 : behind - edge < -2;
				int y;
				if (steep) {
					y = ground + (int) Math.round(rise * Mth.square(d / outer));
				} else if (d <= outer / 2.0D) {
					y = ground + (int) Math.round(rise / 2 * Mth.square(d / (outer / 2.0D)));
				} else {
					y = edge - (int) Math.round(rise / 2 * Mth.square((outer - d) / (outer / 2.0D)));
				}
				wanted[x - x0][z - z0] = y;
			}
		}
		before = new int[wanted.length][];
		for (int i = 0; i < before.length; i++) {
			before[i] = wanted[i].clone();
		}
	}

	private void shape(int x, int z, int y, Consumer<BlockPos> clear) {
		int now = at(heights, x, z);
		int surface = Ground.top(level, x, z, false);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, now, z);
		BlockState top = Ground.filling(level, x, now, z);
		BlockState own = level.getBlockState(pos);
		if (own.is(Ground.SOIL) && own.getFluidState().isEmpty()) {
			top = own;
		}
		boolean wet = surface > now && Ground.water(level.getBlockState(pos.setY(now + 1)));
		// Trees on a slope go where the ground changes; elsewhere the wood may stay.
		if (y == now) {
			return;
		}
		BlockState under = Ground.under(top);
		for (int h = Math.max(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z), now); h > now; h--) {
			if (!Ground.water(level.getBlockState(pos.setY(h)))) {
				clear.accept(pos.immutable());
			}
		}
		if (y < now) {
			for (int h = now; h > y; h--) {
				if (wet && h <= surface) {
					Ground.set(level, new BlockPos(x, h, z), Blocks.WATER.defaultBlockState());
				} else {
					clear.accept(new BlockPos(x, h, z));
				}
			}
		} else {
			for (int h = now; h < y; h++) {
				Ground.set(level, new BlockPos(x, h, z), under);
			}
		}
		// Bare rock from inside a hill gets the look of the land.
		Ground.set(level, new BlockPos(x, y, z), wet && y < surface ? under : top);
	}
}
