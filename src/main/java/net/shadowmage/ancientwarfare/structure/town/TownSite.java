package net.shadowmage.ancientwarfare.structure.town;

import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import java.util.function.LongToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.shadowmage.ancientwarfare.structure.worldgen.Ground;

/** Looks for flat land: from one chunk outwards on all four sides, as long as every chunk is about as high as the first. */
final class TownSite {
	/** No place for a town. */
	static final int UNFIT = Integer.MIN_VALUE;
	/** Two sides may not differ more than this, nor get longer, in chunks. */
	private static final int LONGEST = 32;
	/** Water no deeper than this is filled up. */
	private static final int SHALLOW = 8;
	private static final int REMEMBERED = 40_000;

	int minX;
	int minZ;
	int maxX;
	int maxZ;
	private final int low;
	private final int high;
	private final boolean[] closed = new boolean[4];
	private int side;
	private int along;

	/** @param height of the first chunk */
	TownSite(ServerLevel level, int x, int z, int height) {
		minX = maxX = x;
		minZ = maxZ = z;
		low = Math.max(level.getSeaLevel() - 4, height - 3);
		high = low + 40;
	}

	int width() {
		return maxX - minX + 1;
	}

	int length() {
		return maxZ - minZ + 1;
	}

	/** As large as it gets within these chunks. @param heights the average of a chunk, or {@link #UNFIT} */
	void grow(LongToIntFunction heights, int minX, int minZ, int maxX, int maxZ) {
		while (!(closed[0] && closed[1] && closed[2] && closed[3])) {
			boolean across = side < 2;
			int x = side == 0 ? this.minX - 1 : side == 1 ? this.maxX + 1 : this.minX + along;
			int z = side == 2 ? this.minZ - 1 : side == 3 ? this.maxZ + 1 : this.minZ + along;
			if (closed[side] || (across ? width() : length()) > LONGEST || x < minX || x > maxX || z < minZ || z > maxZ) {
				closed[side] = true;
				next();
				continue;
			}
			int h = heights.applyAsInt(ChunkPos.asLong(x, z));
			if (h == UNFIT || h < low || h > high) {
				closed[side] = true;
				next();
			} else if (++along >= (across ? length() : width())) {
				switch (side) {
					case 0 -> this.minX--;
					case 1 -> this.maxX++;
					case 2 -> this.minZ--;
					default -> this.maxZ++;
				}
				next();
			}
		}
		square();
	}

	private void next() {
		along = 0;
		side = side + 1 & 3;
	}

	/** Not more than twice as long as wide. */
	private void square() {
		for (boolean end = true; width() > 2 * length(); end = !end) {
			if (end) {
				maxX--;
			} else {
				minX++;
			}
		}
		for (boolean end = true; length() > 2 * width(); end = !end) {
			if (end) {
				maxZ--;
			} else {
				minZ++;
			}
		}
	}

	/** From the smaller end, as in 1.12.2. */
	void shrink(int longest) {
		maxX = Math.min(maxX, minX + longest);
		maxZ = Math.min(maxZ, minZ + longest);
	}

	// ---- heights

	/** What the generator says of land that has not been made, so that nothing has to be made just to be looked at. For one thread at a time. */
	static final class Guess implements LongToIntFunction {
		private final ServerLevel level;
		private final Long2IntLinkedOpenHashMap known = new Long2IntLinkedOpenHashMap();

		Guess(ServerLevel level) {
			this.level = level;
		}

		@Override
		public int applyAsInt(long chunk) {
			if (known.containsKey(chunk)) {
				return known.getAndMoveToLast(chunk);
			}
			int sum = 0;
			for (int i = 0; i < 2 && sum != UNFIT; i++) { // asking is slow, and what looks good is measured afterwards
				int x = ChunkPos.getX(chunk) * 16 + 4 + i * 8;
				int z = ChunkPos.getZ(chunk) * 16 + 4 + i * 8;
				int y = level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState()) - 1;
				sum = y < level.getSeaLevel() - SHALLOW ? UNFIT : sum + y;
			}
			int height = sum == UNFIT ? UNFIT : Math.floorDiv(sum, 2);
			known.put(chunk, height);
			if (known.size() > REMEMBERED) {
				known.removeFirstInt();
			}
			return height;
		}
	}

	/** Every column of a chunk that is there. */
	static int measure(ServerLevel level, long chunk) {
		int sum = 0;
		for (int i = 0; i < 256; i++) {
			int x = ChunkPos.getX(chunk) * 16 + (i & 15);
			int z = ChunkPos.getZ(chunk) * 16 + (i >> 4);
			int y = Ground.top(level, x, z, true);
			if (y < level.getSeaLevel() - SHALLOW) {
				return UNFIT;
			}
			BlockState top = level.getBlockState(new BlockPos(x, y, z));
			if (!Ground.soil(top)) {
				return UNFIT;
			}
			sum += y;
		}
		return Math.floorDiv(sum, 256);
	}

	/** The average along the edge, where the town has to meet the land around it. */
	int ground(ServerLevel level) {
		int x0 = minX * 16 - 1;
		int x1 = maxX * 16 + 16;
		int z0 = minZ * 16 - 1;
		int z1 = maxZ * 16 + 16;
		long sum = 0;
		int points = 0;
		for (int x = x0 + 4; x < x1; x += 4) {
			sum += Ground.top(level, x, z0, false) + Ground.top(level, x, z1, false);
			points += 2;
		}
		for (int z = z0 + 4; z < z1; z += 4) {
			sum += Ground.top(level, x0, z, false) + Ground.top(level, x1, z, false);
			points += 2;
		}
		return (int) Math.floorDiv(sum, points);
	}
}
