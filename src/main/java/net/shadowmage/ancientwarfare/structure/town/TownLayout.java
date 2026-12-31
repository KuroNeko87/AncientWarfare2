package net.shadowmage.ancientwarfare.structure.town;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.town.TownType.Choice;
import net.shadowmage.ancientwarfare.structure.town.TownType.Part;
import net.shadowmage.ancientwarfare.structure.town.TownType.Style;

/**
 * The plan of one town, only numbers, nothing of the world: four quarters around a cross of streets, quarters cut into blocks with streets
 * between them, blocks into plots. Buildings take plots from the middle outwards. As in 1.12.2, down to the odd sizes at the edges.
 */
public final class TownLayout {
	/** Left free around the outskirts, for the slope. */
	private static final int EDGE = 8;

	/** The chunks of a town and the height of its ground. */
	public record Area(int minX, int minZ, int maxX, int maxZ, int ground) {
		public int width() {
			return maxX - minX + 1;
		}

		public int length() {
			return maxZ - minZ + 1;
		}

		public int centerX() {
			return Math.floorDiv(minX * 16 + maxX * 16 + 15, 2);
		}

		public int centerZ() {
			return Math.floorDiv(minZ * 16 + maxZ * 16 + 15, 2);
		}

		public BoundingBox box() {
			return new BoundingBox(minX * 16, ground - 3, minZ * 16, maxX * 16 + 15, ground + 37, maxZ * 16 + 15);
		}
	}

	/** What is known of a building before it is placed. Null for one that does not exist here. */
	public record Plan(BuildingDefinition building, Vec3i size) {}

	public record Piece(ResourceLocation building, Spot spot, BoundingBox box) {}

	/** A rectangle on the ground, both ends included. */
	public record Rect(int minX, int minZ, int maxX, int maxZ) {
		int width() {
			return maxX - minX + 1;
		}

		int length() {
			return maxZ - minZ + 1;
		}

		/** What counted as the middle in 1.12.2. */
		int centerX() {
			return minX + width() / 2 - 1;
		}

		int centerZ() {
			return minZ + length() / 2 - 1;
		}

		static Rect of(int x1, int z1, int x2, int z2) {
			return new Rect(Math.min(x1, x2), Math.min(z1, z2), Math.max(x1, x2), Math.max(z1, z2));
		}

		public boolean contains(int x, int z) {
			return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
		}
	}

	public final List<Piece> walls = new ArrayList<>();
	public final List<Piece> buildings = new ArrayList<>();
	public final List<Piece> lamps = new ArrayList<>();
	public final List<Rect> streets = new ArrayList<>();
	/** Halls the town should have but found no plot for. */
	public final List<ResourceLocation> left = new ArrayList<>();
	/** All that is levelled. */
	public final Rect outer;
	public final Rect wall;
	public final Rect inner;

	private final TownType type;
	private final Function<ResourceLocation, Plan> plans;
	private final int y;
	private final Rect whole;
	private final Random random;
	private final Random other;
	private int last = -1;
	private final List<BlockPos> doors = new ArrayList<>();

	public TownLayout(TownType type, Area area, long seed, Function<ResourceLocation, Plan> plans) {
		this.type = type;
		this.plans = plans;
		y = area.ground() + 1;
		long mixed = seed ^ area.centerX() * 341873128712L ^ area.centerZ() * 132897987541L;
		random = new Random(mixed);
		other = new Random(mixed);
		BoundingBox b = area.box();
		whole = new Rect(b.minX(), b.minZ(), b.maxX(), b.maxZ());
		outer = new Rect(b.minX() - 1 + EDGE, b.minZ() - 1 + EDGE, b.maxX() - 1 - EDGE, b.maxZ() - 1 - EDGE);
		wall = inset(outer, type.outskirts() * 16);
		inner = inset(wall, type.walls().size());
		quarters();
		walls();
		List<Block> blocks = new ArrayList<>();
		for (Quarter q : quarters) {
			blocks.addAll(q.blocks);
		}
		blocks.sort(Comparator.comparingDouble(k -> k.distance));
		// The corners of a thin wall reach into the town.
		blocks.forEach(k -> k.plots.stream().filter(p -> walls.stream().anyMatch(w -> w.box.intersects(p.own.minX, p.own.minZ, p.own.maxX, p.own.maxZ))).forEach(p -> p.taken = true));
		unique(blocks);
		main(blocks);
		houses(blocks);
		decoration(blocks);
		surroundings();
		streets();
		lamps(blocks);
	}

	private static Rect inset(Rect r, int by) {
		return new Rect(r.minX + by, r.minZ + by, r.maxX - by, r.maxZ - by);
	}

	// ---- the grid

	private final class Plot {
		private final Block block;
		private final int x;
		private final int z;
		private final boolean[] street = new boolean[4];
		private final Rect own;
		private Rect rect;
		private int x0;
		private int z0;
		private int x1;
		private int z1;
		private boolean taken;
		private boolean empty;

		private Plot(Block block, int x, int z, Rect rect) {
			this.block = block;
			this.x = x0 = x1 = x;
			this.z = z0 = z1 = z;
			own = this.rect = rect;
		}

		private boolean atStreet() {
			return street[0] || street[1] || street[2] || street[3];
		}

		/** Takes in neighbours until it is large enough; stays as it was if that cannot be. */
		private boolean grow(int width, int length) {
			while (rect.width() < width) {
				if (!spread(-1, 0) && !spread(1, 0)) {
					return shrink();
				}
			}
			while (rect.length() < length) {
				if (!spread(0, -1) && !spread(0, 1)) {
					return shrink();
				}
			}
			return true;
		}

		private boolean shrink() {
			x0 = x1 = x;
			z0 = z1 = z;
			rect = own;
			return false;
		}

		private boolean spread(int dx, int dz) {
			int nx0 = dx == 0 ? x0 : dx < 0 ? x0 - 1 : x1 + 1;
			int nx1 = dx == 0 ? x1 : nx0;
			int nz0 = dz == 0 ? z0 : dz < 0 ? z0 - 1 : z1 + 1;
			int nz1 = dz == 0 ? z1 : nz0;
			for (int px = nx0; px <= nx1; px++) {
				for (int pz = nz0; pz <= nz1; pz++) {
					Plot p = block.plot(px, pz);
					if (p == null || p.taken) {
						return false;
					}
				}
			}
			Rect more = block.plot(nx0, nz0).own;
			x0 = Math.min(x0, nx0);
			x1 = Math.max(x1, nx1);
			z0 = Math.min(z0, nz0);
			z1 = Math.max(z1, nz1);
			rect = new Rect(Math.min(rect.minX, dx < 0 ? more.minX : rect.minX), Math.min(rect.minZ, dz < 0 ? more.minZ : rect.minZ), dx > 0 ? more.maxX : rect.maxX, dz > 0 ? more.maxZ : rect.maxZ);
			return true;
		}

		private void take() {
			for (int px = x0; px <= x1; px++) {
				for (int pz = z0; pz <= z1; pz++) {
					block.plot(px, pz).taken = true;
				}
			}
		}
	}

	private final class Block {
		private final Rect rect;
		private final Quarter quarter;
		/** South, west, north, east. */
		private final boolean[] street;
		private final double distance;
		private final int width;
		private final int length;
		private final Plot[] grid;
		/** From the corner nearest to the middle of the town. */
		private final List<Plot> plots = new ArrayList<>();

		private Block(Quarter quarter, Rect rect, boolean[] street) {
			this.quarter = quarter;
			this.rect = rect;
			this.street = street;
			distance = Math.hypot(rect.centerX() - whole.centerX(), rect.centerZ() - whole.centerZ());
			int size = type.plotSize();
			width = Mth.positiveCeilDiv(rect.width(), size);
			length = Mth.positiveCeilDiv(rect.length(), size);
			grid = new Plot[width * length];
			for (int i = 0; i < width; i++) {
				int xa = quarter.east ? rect.minX + i * size : rect.maxX - i * size;
				int xb = quarter.east ? Math.min(xa + size - 1, rect.maxX) : Math.max(xa - size + 1, rect.minX);
				int x = quarter.east ? i : width - 1 - i;
				for (int k = 0; k < length; k++) {
					int za = quarter.south ? rect.minZ + k * size : rect.maxZ - k * size;
					int zb = quarter.south ? Math.min(za + size - 1, rect.maxZ) : Math.max(za - size + 1, rect.minZ);
					int z = quarter.south ? k : length - 1 - k;
					Plot plot = new Plot(this, x, z, Rect.of(xa, za, xb, zb));
					plot.street[0] = street[0] && z == length - 1;
					plot.street[1] = street[1] && x == 0;
					plot.street[2] = street[2] && z == 0;
					plot.street[3] = street[3] && x == width - 1;
					grid[z * width + x] = plot;
					plots.add(plot);
				}
			}
		}

		@Nullable
		private Plot plot(int x, int z) {
			return x < 0 || z < 0 || x >= width || z >= length ? null : grid[z * width + x];
		}
	}

	private final class Quarter {
		private final Rect rect;
		private final boolean east;
		private final boolean south;
		private final boolean[] street;
		private final List<Block> blocks = new ArrayList<>();

		private Quarter(Rect rect, boolean east, boolean south, boolean grid, int size) {
			this.rect = rect;
			this.east = east;
			this.south = south;
			street = grid ? new boolean[] {!south, east, south, !east} : new boolean[4];
			int dx = east ? 1 : -1;
			int dz = south ? 1 : -1;
			int across = Math.max(0, Mth.positiveCeilDiv(Math.max(0, rect.width() - 2), size + 2));
			int along = Math.max(0, Mth.positiveCeilDiv(Math.max(0, rect.length() - 2), size + 2));
			for (int i = 0; i < across; i++) {
				int x = (east ? rect.minX + 1 : rect.maxX - 1) + dx * i * (size + 2);
				int xSize = Math.min(size, rect.width() - 1 - i * (size + 2));
				for (int k = 0; k < along; k++) {
					int z = (south ? rect.minZ + 1 : rect.maxZ - 1) + dz * k * (size + 2);
					int zSize = Math.min(size, rect.length() - 1 - k * (size + 2));
					boolean[] sides = grid ? new boolean[] {!south || k < along - 1, east || i < across - 1, south || k < along - 1, !east || i < across - 1} : new boolean[4];
					blocks.add(new Block(this, Rect.of(x, z, x + dx * (xSize - 1), z + dz * (zSize - 1)), sides));
				}
			}
		}
	}

	private final List<Quarter> quarters = new ArrayList<>();
	private final List<Quarter> outside = new ArrayList<>();

	private void quarters() {
		int cx = whole.centerX();
		int cz = whole.centerZ();
		int size = type.blockSize();
		quarters.add(new Quarter(new Rect(inner.minX, inner.minZ, cx - 2, cz - 2), false, false, true, size));
		quarters.add(new Quarter(new Rect(cx + 1, inner.minZ, inner.maxX, cz - 2), true, false, true, size));
		quarters.add(new Quarter(new Rect(cx + 1, cz + 1, inner.maxX, inner.maxZ), true, true, true, size));
		quarters.add(new Quarter(new Rect(inner.minX, cz + 1, cx - 2, inner.maxZ), false, true, true, size));
		if (type.outskirts() > 0) {
			int o = type.outskirts() * 16;
			outside.add(new Quarter(new Rect(outer.minX, outer.minZ, cx - 3, wall.minZ - 1), false, false, false, o));
			outside.add(new Quarter(new Rect(cx + 2, outer.minZ, outer.maxX, wall.minZ - 1), true, false, false, o));
			outside.add(new Quarter(new Rect(outer.minX, wall.minZ, wall.minX - 1, cz - 3), false, false, false, o));
			outside.add(new Quarter(new Rect(wall.maxX + 1, wall.minZ, outer.maxX, cz - 3), true, false, false, o));
			outside.add(new Quarter(new Rect(outer.minX, cz + 2, wall.minX - 1, wall.maxZ), false, false, false, o));
			outside.add(new Quarter(new Rect(wall.maxX + 1, cz + 2, outer.maxX, wall.maxZ), true, false, false, o));
			outside.add(new Quarter(new Rect(outer.minX, wall.maxZ + 1, cx - 3, outer.maxZ), false, true, false, o));
			outside.add(new Quarter(new Rect(cx + 2, wall.maxZ + 1, outer.maxX, outer.maxZ), true, true, false, o));
		}
	}

	// ---- walls

	private void walls() {
		TownType.Walls w = type.walls();
		if (w.style() == Style.NONE) {
			return;
		}
		Direction[] faces = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
		int[][] corners = {{wall.minX, wall.minZ}, {wall.maxX, wall.minZ}, {wall.maxX, wall.maxZ}, {wall.minX, wall.maxZ}};
		for (int side = 0; side < 4; side++) {
			section(pick(w.parts(Part.CORNER)), faces[side], corners[side][0], corners[side][1]);
		}
		if (w.style() == Style.CORNERS) {
			return;
		}
		for (int side = 0; side < 4; side++) {
			int length = (side % 2 == 0 ? wall.width() : wall.length()) / 16;
			Direction along = faces[side].getCounterClockWise();
			for (int i = 1; i < length - 1; i++) {
				section(w.style() == Style.PATTERN ? patterned(length, i) : anyWall(length, i), faces[side], corners[side][0] + along.getStepX() * 16 * i, corners[side][1] + along.getStepZ() * 16 * i);
			}
		}
	}

	@Nullable
	private ResourceLocation patterned(int length, int i) {
		List<String> pattern = type.walls().patterns().get(length);
		return pattern == null ? anyWall(length, i) : type.walls().sections().get(pattern.get(i)).building();
	}

	private ResourceLocation anyWall(int length, int i) {
		int middle = length / 2;
		Part part = length % 2 == 1 ? i == middle ? Part.GATE : Part.WALL : i == middle ? Part.LEFT_GATE : i == middle - 1 ? Part.RIGHT_GATE : Part.WALL;
		return pick(type.walls().parts(part));
	}

	@Nullable
	private ResourceLocation pick(List<TownType.Section> from) {
		int total = from.stream().mapToInt(TownType.Section::weight).sum();
		if (total <= 0) {
			return null;
		}
		int roll = random.nextInt(total);
		for (TownType.Section s : from) {
			roll -= s.weight();
			if (roll < 0) {
				return s.building();
			}
		}
		return null;
	}

	/** {@code x} and {@code z} are the outer corner where the section begins; it goes on to the left of who looks into the town. */
	private void section(@Nullable ResourceLocation building, Direction face, int x, int z) {
		Plan plan = building == null ? null : plans.apply(building);
		if (plan == null) {
			return;
		}
		Direction along = face.getCounterClockWise();
		Spot spot = Spot.facing(plan.building, new BlockPos(x, y, z), face, Mirror.NONE);
		BoundingBox b = BuildingPlacer.box(plan.building, plan.size, spot);
		// Its own first corner comes to lie on the given one, whatever its entrance is.
		int dx = along.getStepX() > 0 || along.getStepX() == 0 && face.getStepX() > 0 ? x - b.minX() : x - b.maxX();
		int dz = along.getStepZ() > 0 || along.getStepZ() == 0 && face.getStepZ() > 0 ? z - b.minZ() : z - b.maxZ();
		add(walls, plan, spot, dx, dz);
	}

	private Piece add(List<Piece> to, Plan plan, Spot spot, int dx, int dz) {
		Spot moved = new Spot(spot.entrance().offset(dx, 0, dz), spot.rotation(), spot.mirror());
		Piece piece = new Piece(plan.building.id(), moved, BuildingPlacer.box(plan.building, plan.size, moved));
		to.add(piece);
		return piece;
	}

	// ---- buildings

	/** One of them, on the first plot in the middle where it fits. */
	private void unique(List<Block> blocks) {
		List<ResourceLocation> open = new ArrayList<>(type.unique());
		open.removeIf(id -> plans.apply(id) == null);
		while (!open.isEmpty()) {
			if (anywhere(blocks, open.remove(random.nextInt(open.size())))) {
				return;
			}
		}
		type.unique().stream().filter(id -> plans.apply(id) != null).findFirst().ifPresent(left::add);
	}

	private void main(List<Block> blocks) {
		for (ResourceLocation id : type.main()) {
			if (plans.apply(id) != null && !anywhere(blocks, id)) {
				left.add(id);
			}
		}
	}

	private boolean anywhere(List<Block> blocks, ResourceLocation id) {
		for (Block block : blocks) {
			for (Plot plot : block.plots) {
				if (!plot.taken && plot.atStreet() && build(plot, id, false)) {
					return true;
				}
			}
		}
		return false;
	}

	private List<ResourceLocation> hat(List<Choice> choices) {
		List<ResourceLocation> out = new ArrayList<>();
		choices.stream().filter(c -> plans.apply(c.building()) != null).forEach(c -> java.util.stream.IntStream.range(0, c.weight()).forEach(i -> out.add(c.building())));
		return out;
	}

	/** Rarely the same twice in a row. */
	private ResourceLocation draw(List<ResourceLocation> hat) {
		int n = other.nextInt(hat.size());
		for (int i = 0; i < 10 && hat.size() > 1 && n == last; i++) {
			n = other.nextInt(hat.size());
		}
		last = n;
		return hat.get(n);
	}

	private void houses(List<Block> blocks) {
		List<ResourceLocation> hat = hat(type.houses());
		if (hat.isEmpty()) {
			return;
		}
		for (Block block : blocks) {
			for (Plot plot : block.plots) {
				if (plot.taken || !plot.atStreet()) {
					continue;
				}
				if (type.emptyPlots() > 0 && random.nextInt(100) < type.emptyPlots()) {
					plot.empty = true; // a neighbour may still spread over it
				} else {
					build(plot, draw(hat), false);
				}
			}
		}
	}

	private void decoration(List<Block> blocks) {
		List<ResourceLocation> hat = hat(type.decoration());
		if (hat.isEmpty()) {
			return;
		}
		for (Block block : blocks) {
			for (Plot plot : block.plots) {
				if (!plot.taken && !plot.empty) {
					build(plot, draw(hat), true);
				}
			}
		}
	}

	/** The farther from the walls, the fewer. */
	private void surroundings() {
		List<ResourceLocation> hat = hat(type.surroundings());
		if (hat.isEmpty()) {
			return;
		}
		double least = Math.min(wall.width() / 2.0D, wall.length() / 2.0D);
		double most = Math.hypot(outer.width() / 2.0D, outer.length() / 2.0D);
		for (Quarter q : outside) {
			for (Block block : q.blocks) {
				for (Plot plot : block.plots) {
					if (plot.taken) {
						continue;
					}
					double d = Math.hypot(plot.rect.centerX() - whole.centerX(), plot.rect.centerZ() - whole.centerZ()) - least;
					if (random.nextFloat() < Mth.square(1.0D - d / (most - least))) {
						build(plot, draw(hat), true);
					}
				}
			}
		}
	}

	private boolean build(Plot plot, ResourceLocation id, boolean middle) {
		Plan plan = plans.apply(id);
		int side = random.nextInt(4);
		for (int i = 0; i < 4; i++) {
			side = side + 1 & 3;
			if (plot.street[side]) {
				break;
			}
		}
		Direction face = Direction.from2DDataValue(side).getOpposite(); // who stands on the street looks into the building
		boolean upright = face.getAxis() == Direction.Axis.Z;
		int width = upright ? plan.size.getX() : plan.size.getZ();
		int length = upright ? plan.size.getZ() : plan.size.getX();
		if (!plot.grow(width + (upright ? type.margin() : 0), length + (upright ? 0 : type.margin()))) {
			return false;
		}
		plot.take();
		int freeX = plot.rect.width() - width;
		int freeZ = plot.rect.length() - length;
		int x = plot.rect.minX + (middle || upright ? freeX / 2 : face == Direction.WEST ? freeX : 0);
		int z = plot.rect.minZ + (middle || !upright ? freeZ / 2 : face == Direction.NORTH ? freeZ : 0);
		Spot spot = Spot.facing(plan.building, new BlockPos(x, y, z), face, Mirror.NONE);
		BoundingBox b = BuildingPlacer.box(plan.building, plan.size, spot);
		doors.add(add(buildings, plan, spot, x - b.minX(), z - b.minZ()).spot.entrance());
		return true;
	}

	// ---- streets and lamps

	private void streets() {
		for (Quarter q : quarters) {
			border(q.rect, q.street);
			q.blocks.forEach(b -> border(b.rect, b.street));
		}
		int x = whole.centerX() - 2;
		int z = whole.centerZ() - 2;
		streets.add(new Rect(x, outer.minZ, x + 3, inner.minZ - 1));
		streets.add(new Rect(inner.maxX + 1, z, outer.maxX, z + 3));
		streets.add(new Rect(x, inner.maxZ + 1, x + 3, outer.maxZ));
		streets.add(new Rect(outer.minX, z, inner.minX - 1, z + 3));
	}

	private void border(Rect r, boolean[] at) {
		int minX = at[1] ? r.minX - 1 : r.minX;
		int maxX = at[3] ? r.maxX + 1 : r.maxX;
		int minZ = at[2] ? r.minZ - 1 : r.minZ;
		int maxZ = at[0] ? r.maxZ + 1 : r.maxZ;
		if (at[0]) {
			streets.add(new Rect(minX, maxZ, maxX, maxZ));
		}
		if (at[1]) {
			streets.add(new Rect(minX, minZ, minX, maxZ));
		}
		if (at[2]) {
			streets.add(new Rect(minX, minZ, maxX, minZ));
		}
		if (at[3]) {
			streets.add(new Rect(maxX, minZ, maxX, maxZ));
		}
	}

	private void lamps(List<Block> blocks) {
		Plan plan = type.lamp() == null ? null : plans.apply(type.lamp());
		if (plan == null) {
			return;
		}
		int size = Math.max(plan.size.getX(), plan.size.getZ());
		int step = 5 + size;
		int half = size / 2;
		for (Block b : blocks) {
			int across = (b.rect.width() - size) / step - (b.rect.width() % step == step - 1 ? 1 : 0); // no two of them at a corner
			int along = (b.rect.length() - size) / step - (b.rect.length() % step == step - 1 ? 1 : 0);
			for (int side = 0; side < 4; side++) {
				boolean upright = side % 2 == 1; // west and east
				if (!b.street[side] || b.rect.width() < size || b.rect.length() < size) {
					continue;
				}
				for (int i = 0; i <= (upright ? along : across); i++) {
					int x = upright ? side == 1 ? b.rect.minX + half : b.rect.maxX - half : b.quarter.east ? b.rect.minX + half + i * step : b.rect.maxX - half - i * step;
					int z = !upright ? side == 2 ? b.rect.minZ + half : b.rect.maxZ - half : b.quarter.south ? b.rect.minZ + half + i * step : b.rect.maxZ - half - i * step;
					lamp(plan, x, z);
				}
			}
		}
	}

	/** Not before a door and not twice at the corner of two streets. Whether something else is in the way is seen when it is placed. */
	private void lamp(Plan plan, int x, int z) {
		Spot spot = Spot.facing(plan.building, new BlockPos(x, y, z), Direction.SOUTH, Mirror.NONE);
		BoundingBox b = BuildingPlacer.box(plan.building, plan.size, spot);
		int dx = x - (plan.size.getX() - 1) / 2 - b.minX();
		int dz = z - (plan.size.getZ() - 1) / 2 - b.minZ();
		BoundingBox moved = b.moved(dx, 0, dz);
		BoundingBox near = new BoundingBox(moved.minX() - 1, Integer.MIN_VALUE, moved.minZ() - 1, moved.maxX() + 1, Integer.MAX_VALUE, moved.maxZ() + 1);
		if (doors.stream().noneMatch(near::isInside) && lamps.stream().noneMatch(l -> l.box.intersects(moved))) {
			add(lamps, plan, spot, dx, dz);
		}
	}
}
