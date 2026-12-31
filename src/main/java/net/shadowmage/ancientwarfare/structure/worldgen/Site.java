package net.shadowmage.ancientwarfare.structure.worldgen;

import java.io.IOException;
import java.util.Locale;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.worldgen.WorldgenSettings.Terrain;

/** One building at one place: whether the land there suits it, and getting the land ready. The rules for each terrain are those of 1.12.2. */
public final class Site {
	/** Why nothing was built. */
	public enum Refusal {
		TOO_CLOSE_TO_SPAWN, ONLY_ONE, NO_BUDGET, SAME_NEARBY, WRONG_GROUND, OTHER_BUILDING, OUTSIDE_WORLD, HEIGHT, SURROUNDINGS;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public final Catalog.Candidate candidate;
	private final WorldgenSettings s;
	private final Vec3i size;
	private final int offset;
	private BuildingPlacer.Spot spot;
	private BoundingBox box;

	private Site(Catalog.Candidate candidate, Vec3i size, BuildingPlacer.Spot spot) {
		this.candidate = candidate;
		this.s = candidate.settings();
		this.size = size;
		this.offset = BuildingPlacer.entrance(candidate.building(), size).getY();
		move(spot.entrance(), spot.rotation());
	}

	private void move(BlockPos entrance, Rotation rotation) {
		spot = new BuildingPlacer.Spot(entrance, rotation, Mirror.NONE);
		box = BuildingPlacer.box(candidate.building(), size, spot);
	}

	public BuildingPlacer.Spot spot() {
		return spot;
	}

	public BoundingBox box() {
		return box;
	}

	/** Everything that is looked at or changed. */
	BoundingBox area() {
		int more = s.border() + 3;
		return new BoundingBox(box.minX() - more, box.minY(), box.minZ() - more, box.maxX() + more, box.maxY(), box.maxZ() + more);
	}

	/** Whether the ground at this one place is right. Only the chunk itself has to be loaded, for a harbor also the one where its far end is. @param y the block above the ground */
	static boolean suits(ServerLevel level, Catalog.Candidate c, int x, int y, int z, Rotation rotation) throws IOException {
		WorldgenSettings s = c.settings();
		BlockState ground = level.getBlockState(new BlockPos(x, y - 1, z));
		return switch (s.terrain()) {
			case GROUND -> Ground.soil(ground);
			case WATER -> Ground.water(ground);
			case LAVA -> Ground.lava(ground);
			case ISLAND, UNDERWATER -> {
				int depth = y - 1 - Ground.top(level, x, z, true);
				yield depth >= s.minWater() && depth <= s.maxWater();
			}
			case HARBOR -> !Ground.water(ground) && Ground.soil(ground);
			case UNDERGROUND -> {
				int above = above(level, c);
				yield Ground.top(level, x, z, true) - level.getMinBuildHeight() > s.minDepth() + above + s.minCover();
			}
			case SKY -> y < level.getMaxBuildHeight() - s.flyingHeight() - above(level, c);
		};
	}

	private static int above(ServerLevel level, Catalog.Candidate c) throws IOException {
		Vec3i size = Buildings.fullSize(level.getServer(), c.building());
		return size.getY() - BuildingPlacer.entrance(c.building(), size).getY();
	}

	static Site at(ServerLevel level, Catalog.Candidate c, int x, int y, int z, Rotation rotation) throws IOException {
		return new Site(c, Buildings.fullSize(level.getServer(), c.building()), new BuildingPlacer.Spot(new BlockPos(x, y, z), rotation, Mirror.NONE));
	}

	/** Away from the visitor. */
	private Direction rear() {
		return spot.rotation().rotate(candidate.building().entrance() == null ? Direction.SOUTH : candidate.building().entrance().facing()).getOpposite();
	}

	/** Goes to the height it belongs. The area has to be loaded. */
	private void settle(ServerLevel level, RandomSource random) {
		BlockPos e = spot.entrance();
		int y = switch (s.terrain()) {
			case UNDERWATER -> Ground.top(level, e.getX(), e.getZ(), true) + 1;
			case UNDERGROUND -> Ground.top(level, e.getX(), e.getZ(), true) - s.minCover() - s.minDepth() - random.nextInt(Math.max(1, s.maxDepth() - s.minDepth() + 1)) - (size.getY() - offset);
			case SKY -> e.getY() + s.flyingHeight() + random.nextInt(Math.max(1, Math.min(255, s.maxHeight()) - Math.max(0, s.minHeight()) + 1));
			case HARBOR -> {
				BlockPos far = edge(rear());
				yield Ground.top(level, far.getX(), far.getZ(), false) + 1;
			}
			default -> e.getY();
		};
		move(new BlockPos(e.getX(), y, e.getZ()), spot.rotation());
	}

	/** On the wall on that side, straight from the entrance. */
	private BlockPos edge(Direction side) {
		BlockPos e = spot.entrance();
		return switch (side) {
			case NORTH -> new BlockPos(e.getX(), e.getY(), box.minZ());
			case SOUTH -> new BlockPos(e.getX(), e.getY(), box.maxZ());
			case WEST -> new BlockPos(box.minX(), e.getY(), e.getZ());
			default -> new BlockPos(box.maxX(), e.getY(), e.getZ());
		};
	}

	/** Looks at everything. The area has to be loaded. @return null if it can stand there */
	@Nullable
	Refusal examine(ServerLevel level, RandomSource random) {
		settle(level, random);
		if (box.minY() <= level.getMinBuildHeight() || box.maxY() >= level.getMaxBuildHeight()) {
			return Refusal.OUTSIDE_WORLD;
		}
		int y = spot.entrance().getY();
		int low = y - s.fill() - 1;
		int high = y + s.leveling();
		boolean fits = switch (s.terrain()) {
			case GROUND -> {
				if (y < s.minHeight() || y > s.maxHeight()) {
					yield false;
				}
				yield border(level, low, high, false, Ground::soil);
			}
			case WATER -> border(level, level.getMinBuildHeight(), low, true, Ground::soil);
			case LAVA -> border(level, level.getMinBuildHeight(), level.getSeaLevel() - 1, false, Ground::lava);
			case UNDERWATER -> border(level, low, high, true, Ground::soil);
			case ISLAND -> border(level, y - s.maxWater(), y - s.minWater(), true, Ground::soil);
			case SKY -> border(level, level.getMinBuildHeight(), y - s.flyingHeight(), false, state -> true);
			case UNDERGROUND -> {
				for (int x = box.minX(); x <= box.maxX(); x++) {
					for (int z = box.minZ(); z <= box.maxZ(); z++) {
						if (Ground.top(level, x, z, true) <= box.minY() + offset + s.minCover()) {
							yield false;
						}
					}
				}
				yield true;
			}
			case HARBOR -> {
				Direction rear = rear();
				BlockPos far = edge(rear);
				if (!Ground.water(level.getBlockState(new BlockPos(far.getX(), Ground.top(level, far.getX(), far.getZ(), false), far.getZ())))) {
					yield false;
				}
				yield side(level, rear, low, high, Ground::water) && side(level, rear.getOpposite(), low, high, Ground::soil) && side(level, rear.getClockWise(), low, high, Ground::soil)
						&& side(level, rear.getCounterClockWise(), low, high, Ground::soil);
			}
		};
		return fits ? null : s.terrain() == Terrain.GROUND && (y < s.minHeight() || y > s.maxHeight()) ? Refusal.HEIGHT : Refusal.SURROUNDINGS;
	}

	private boolean side(ServerLevel level, Direction side, int low, int high, Predicate<BlockState> right) {
		boolean alongX = side.getAxis() == Direction.Axis.Z;
		int fixed = switch (side) {
			case NORTH -> box.minZ();
			case SOUTH -> box.maxZ();
			case WEST -> box.minX();
			default -> box.maxX();
		};
		for (int i = alongX ? box.minX() : box.minZ(); i <= (alongX ? box.maxX() : box.maxZ()); i++) {
			if (!column(level, alongX ? i : fixed, alongX ? fixed : i, low, high, false, right)) {
				return false;
			}
		}
		return true;
	}

	/** All around, at the outer end of the border. */
	private boolean border(ServerLevel level, int low, int high, boolean belowWater, Predicate<BlockState> right) {
		int b = s.border();
		for (int x = box.minX() - b; x <= box.maxX() + b; x++) {
			if (!dry(level, x, box.minZ() - b) || !dry(level, x, box.maxZ() + b) || !column(level, x, box.minZ() - b, low, high, belowWater, right) || !column(level, x, box.maxZ() + b, low, high, belowWater, right)) {
				return false;
			}
		}
		for (int z = box.minZ() - b + 1; z < box.maxZ() + b; z++) {
			if (!dry(level, box.minX() - b, z) || !dry(level, box.maxX() + b, z) || !column(level, box.minX() - b, z, low, high, belowWater, right) || !column(level, box.maxX() + b, z, low, high, belowWater, right)) {
				return false;
			}
		}
		return true;
	}

	/** Not across a river, unless it is meant for rivers. */
	private boolean dry(ServerLevel level, int x, int z) {
		if ((x & 3) != 0 && (z & 3) != 0) {
			return true; // biomes come in fours
		}
		var biome = Ground.biome(level, x, z);
		return !biome.is(BiomeTags.IS_RIVER) || !s.biomes().isEmpty() && s.fits(biome);
	}

	private static boolean column(ServerLevel level, int x, int z, int low, int high, boolean belowWater, Predicate<BlockState> right) {
		int y = Ground.top(level, x, z, belowWater);
		return y >= low && y <= high && y >= level.getMinBuildHeight() && right.test(level.getBlockState(new BlockPos(x, y, z)));
	}

	/** Slopes, holes below and trees above, before the first block is placed. */
	void prepare(ServerLevel level) {
		if (s.keepTerrain()) {
			return;
		}
		int ground = box.minY() + offset - 1;
		switch (s.terrain()) {
			case GROUND, UNDERWATER, HARBOR -> {
				if (s.border() > 0 && s.terrain() != Terrain.HARBOR) {
					Leveling.apply(level, box, s.border(), ground, pos -> {
						if (s.terrain() == Terrain.UNDERWATER) {
							Ground.set(level, pos, Blocks.WATER.defaultBlockState());
						} else {
							Ground.clear(level, pos);
						}
					});
				}
				if (s.terrain() == Terrain.GROUND) {
					clearAbove(level);
				}
				if (s.terrain() != Terrain.HARBOR) {
					fillBelow(level);
				}
			}
			case ISLAND -> fillBelow(level);
			default -> {}
		}
	}

	private void clearAbove(ServerLevel level) {
		for (int x = box.minX(); x <= box.maxX(); x++) {
			for (int z = box.minZ(); z <= box.maxZ(); z++) {
				for (int y = Math.min(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), box.maxY() + 50 + s.leveling()); y > box.maxY(); y--) {
					Ground.clear(level, new BlockPos(x, y, z));
				}
				// Whoever stands in the way of the walls goes as a whole, with what hangs over the garden.
				for (int y = box.maxY(); y > box.minY() + offset - 1; y--) {
					BlockPos pos = new BlockPos(x, y, z);
					if (level.getBlockState(pos).is(net.minecraft.tags.BlockTags.LOGS)) {
						Ground.clear(level, pos);
					}
				}
			}
		}
	}

	private void fillBelow(ServerLevel level) {
		for (int x = box.minX(); x <= box.maxX(); x++) {
			for (int z = box.minZ(); z <= box.maxZ(); z++) {
				int top = Ground.top(level, x, z, true);
				if (top < level.getMinBuildHeight() || top >= box.minY() - 1) {
					continue;
				}
				BlockState fill = Ground.filling(level, x, top, z);
				for (int y = top; y < box.minY(); y++) {
					Ground.set(level, new BlockPos(x, y, z), fill);
				}
			}
		}
	}

	/** What the building's file leaves empty below the water line is water again, as the old builder did it. */
	@Nullable
	BlockState flood() {
		return switch (s.terrain()) {
			case WATER, ISLAND, UNDERWATER, HARBOR -> Blocks.WATER.defaultBlockState();
			case LAVA -> Blocks.LAVA.defaultBlockState();
			default -> null;
		};
	}

	/** Up to where. */
	int floodTop() {
		return s.terrain() == Terrain.UNDERWATER ? box.maxY() : box.minY() + offset - 1;
	}
}
