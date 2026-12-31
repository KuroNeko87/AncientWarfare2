package net.shadowmage.ancientwarfare.structure.building;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A building going up one block after another. Only the piece being worked on is in memory, so size does not matter, and the two counters say
 * exactly where to go on after an interruption.
 */
public final class BuildPlan {
	/** One block to place, already turned into the world. */
	public record Cell(BlockPos pos, BlockState state, @Nullable CompoundTag nbt) {}

	public final BuildingDefinition building;
	public final BuildingPlacer.Spot spot;
	private final Vec3i size;
	private final BlockPos origin;
	private final StructurePlaceSettings settings;
	private int piece;
	private int index;
	private List<Cell> cells = List.of();
	@Nullable
	private BuildingResolver.Resolved resolved;
	public final PlacementReport report = new PlacementReport();
	/** Fills what the file leaves empty up to a height; null for buildings on land. */
	@Nullable
	private BlockState flood;
	private int floodTop;

	public BuildPlan(ServerLevel level, BuildingDefinition building, BuildingPlacer.Spot spot) throws IOException {
		this.building = building;
		this.spot = spot;
		size = Buildings.fullSize(level.getServer(), building);
		origin = BuildingPlacer.origin(building, size, spot);
		settings = BuildingPlacer.settings(spot);
	}

	/** For buildings in water or lava, before the first block. */
	public void flood(@Nullable BlockState with, int top) {
		flood = with;
		floodTop = top;
	}

	public CompoundTag save() {
		CompoundTag tag = new CompoundTag();
		if (flood != null) {
			tag.put("flood", NbtUtils.writeBlockState(flood));
			tag.putInt("floodTop", floodTop);
		}
		tag.putString("building", building.id().toString());
		tag.put("entrance", NbtUtils.writeBlockPos(spot.entrance()));
		tag.putInt("rotation", spot.rotation().ordinal());
		tag.putInt("mirror", spot.mirror().ordinal());
		tag.putInt("piece", piece);
		tag.putInt("index", index);
		return tag;
	}

	/** Null if the building no longer exists. */
	@Nullable
	public static BuildPlan load(ServerLevel level, CompoundTag tag) throws IOException {
		ResourceLocation id = ResourceLocation.tryParse(tag.getString("building"));
		BuildingDefinition building = id == null ? null : Buildings.find(level.getServer(), id).orElse(null);
		if (building == null) {
			return null;
		}
		BuildPlan plan = new BuildPlan(level, building, new BuildingPlacer.Spot(NbtUtils.readBlockPos(tag, "entrance").orElseThrow(() -> new IOException("no entrance")), Rotation.values()[tag.getInt("rotation") & 3], Mirror.values()[tag.getInt("mirror") % 3]));
		plan.piece = tag.getInt("piece");
		plan.index = tag.getInt("index");
		if (tag.contains("flood")) {
			plan.flood(NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), tag.getCompound("flood")), tag.getInt("floodTop"));
		}
		return plan;
	}

	public BoundingBox box() {
		return BuildingPlacer.box(building, size, spot);
	}

	public Vec3i size() {
		return size;
	}

	public long volume() {
		return (long) size.getX() * size.getY() * size.getZ();
	}

	public int percent() {
		int pieces = Buildings.pieceCount(building);
		double part = cells.isEmpty() ? 0 : (double) index / cells.size();
		return (int) Math.min(100, Math.floor(100.0D * (piece + part) / pieces));
	}

	/** The next block, or null when everything stands. Loads the next piece when needed. */
	@Nullable
	public Cell peek(ServerLevel level) throws IOException {
		while (piece < Buildings.pieceCount(building)) {
			if (resolved == null) {
				open(level);
			}
			if (index < cells.size()) {
				return cells.get(index);
			}
			piece++;
			index = 0;
			resolved = null;
			cells = List.of();
		}
		return null;
	}

	/** What the rest costs, from the next block on. */
	public Materials remaining(ServerLevel level) throws IOException {
		Materials out = new Materials(new java.util.LinkedHashMap<>(), new java.util.TreeMap<>());
		if (peek(level) == null) {
			return out;
		}
		for (Cell cell : cells.subList(index, cells.size())) {
			List<net.minecraft.world.item.ItemStack> cost = Materials.cost(cell.state);
			if (cost != null && !(level.isLoaded(cell.pos) && level.getBlockState(cell.pos) == cell.state)) {
				cost.forEach(c -> out.items().merge(c.getItem(), c.getCount(), Integer::sum));
			}
		}
		ReplacementContext context = ReplacementContext.of(level, spot.entrance(), building.id(), building.category(), building.faction(), building.tier());
		for (int i = piece + 1; i < Buildings.pieceCount(building); i++) {
			out.add(BuildingResolver.resolve(building, Buildings.piece(level.getServer(), building, i).raw(), context).nbt(), level.registryAccess());
		}
		return out.sorted();
	}

	public void advance() {
		index++;
	}

	/** Whether the block just passed was the last of its piece, so that {@link #finishPiece} is due. */
	public boolean pieceDone() {
		return resolved != null && index >= cells.size();
	}

	private void open(ServerLevel level) throws IOException {
		Buildings.Piece p = Buildings.piece(level.getServer(), building, piece);
		resolved = BuildingResolver.resolve(building, p.raw(), ReplacementContext.of(level, spot.entrance(), building.id(), building.category(), building.faction(), building.tier()));
		report.addAll(resolved.report());
		ListTag palette = resolved.nbt().getList("palette", Tag.TAG_COMPOUND);
		BlockState[] states = new BlockState[palette.size()];
		for (int i = 0; i < states.length; i++) {
			BlockState state = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(i));
			states[i] = state.mirror(spot.mirror()).rotate(level, spot.entrance(), spot.rotation());
		}
		List<Cell> list = new ArrayList<>();
		for (Tag t : resolved.nbt().getList("blocks", Tag.TAG_COMPOUND)) {
			CompoundTag b = (CompoundTag) t;
			BlockPos pos = world(TemplateBuilder.pos(b).offset(p.at()));
			BlockState state = states[b.getInt("state")];
			list.add(new Cell(pos, flood != null && state.isAir() && pos.getY() <= floodTop ? flood : state, b.contains("nbt") ? b.getCompound("nbt") : null));
		}
		// Bottom up, and in every layer what others lean on first.
		list.sort(Comparator.<Cell>comparingInt(c -> c.pos.getY()).thenComparingInt(c -> c.state.getBlock().hasDynamicShape() || c.nbt != null ? 2 : c.state.canOcclude() || c.state.isAir() ? 0 : 1));
		cells = list;
	}

	private BlockPos world(BlockPos relative) {
		return StructureTemplate.calculateRelativePosition(settings, relative).offset(origin);
	}

	/** Puts a block down without waking its neighbours; {@link #finishPiece} does that for all at once. */
	public static void set(ServerLevel level, Cell cell) {
		if (cell.nbt != null) {
			Clearable.tryClear(level.getBlockEntity(cell.pos));
		}
		level.setBlock(cell.pos, cell.state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		if (cell.nbt != null) {
			BlockEntity be = level.getBlockEntity(cell.pos);
			if (be != null) {
				CompoundTag nbt = cell.nbt.copy();
				if (be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity && nbt.contains("LootTable")) {
					nbt.putLong("LootTableSeed", level.random.nextLong());
				}
				try {
					be.loadWithComponents(nbt, level.registryAccess());
				}
				catch (RuntimeException e) { // one block with data that its own mod cannot read is no reason to stop
					net.shadowmage.ancientwarfare.core.AncientWarfareCore.LOG.error("Data of {} at {} cannot be read", cell.state, cell.pos.toShortString(), e);
				}
				be.setChanged();
			}
		}
	}

	/** Connects fences and walls, looks for a stand-in where something cannot stay, and lets the creatures in. @return the creatures */
	public List<java.util.UUID> finishPiece(ServerLevel level, boolean entities) {
		int step = building.tiles() == null ? 0 : building.tiles().tile();
		for (Cell cell : cells) {
			if (cell.state.isAir() || whole(level, cell.pos, cell.state) && !(cell.state.getBlock() instanceof EntityBlock)) {
				continue;
			}
			connect(level, cell.pos);
			if (step > 0) { // the neighbour may belong to a piece that was finished before this one
				for (Direction d : Direction.values()) {
					BlockPos beside = cell.pos.relative(d);
					if (!whole(level, beside, level.getBlockState(beside)) && box().isInside(beside)) {
						connect(level, beside);
					}
				}
			}
		}
		Buildings.Piece place = Buildings.pieceAt(building, piece);
		resolved.alternatives().forEach((relative, alternatives) -> BuildingPlacer.settle(level, world(relative.offset(place.at())), alternatives, settings, report));
		List<java.util.UUID> creatures = new ArrayList<>();
		if (!entities) {
			return creatures;
		}
		for (Tag t : resolved.nbt().getList("entities", Tag.TAG_COMPOUND)) {
			CompoundTag e = (CompoundTag) t;
			ListTag p = e.getList("pos", Tag.TAG_DOUBLE);
			Vec3 at = StructureTemplate.transform(new Vec3(p.getDouble(0) + place.at().getX(), p.getDouble(1) + place.at().getY(), p.getDouble(2) + place.at().getZ()), settings.getMirror(), settings.getRotation(),
					settings.getRotationPivot()).add(Vec3.atLowerCornerOf(origin));
			CompoundTag nbt = e.getCompound("nbt").copy();
			withoutIdentity(nbt);
			ListTag pos = new ListTag();
			List.of(at.x, at.y, at.z).forEach(d -> pos.add(net.minecraft.nbt.DoubleTag.valueOf(d)));
			nbt.put("Pos", pos);
			if (nbt.contains("TileX")) { // frames and pictures say it twice, and the game complains if the two differ
				BlockPos tile = BlockPos.containing(at);
				nbt.putInt("TileX", tile.getX());
				nbt.putInt("TileY", tile.getY());
				nbt.putInt("TileZ", tile.getZ());
			}
			EntityType.create(nbt, level).ifPresent(entity -> {
				float turn = entity.rotate(settings.getRotation()) + entity.mirror(settings.getMirror()) - entity.getYRot();
				entity.moveTo(at.x, at.y, at.z, turn, entity.getXRot());
				if (entity instanceof Mob mob) {
					mob.setPersistenceRequired();
				}
				level.addFreshEntityWithPassengers(entity);
				entity.getSelfAndPassengers().forEach(one -> creatures.add(one.getUUID()));
			});
		}
		return creatures;
	}

	/** A building is placed more than once, but nobody lives twice. */
	public static void withoutIdentity(CompoundTag entity) {
		entity.remove("UUID");
		if (entity.getString("id").startsWith("ancientwarfarenpc:aw_npc_")) {
			entity.remove("person");
		}
		entity.getList("Passengers", Tag.TAG_COMPOUND).forEach(t -> withoutIdentity((CompoundTag) t));
	}

	/** A plain cube, which looks the same whatever is beside it. Walls, fences and stairs are none, although the game lets them hide faces. */
	private static boolean whole(ServerLevel level, BlockPos pos, BlockState state) {
		return state.isSolidRender(level, pos);
	}

	/** What has nothing to hold on to stays, as in 1.12.2, until something beside it changes. */
	private static void connect(ServerLevel level, BlockPos pos) {
		BlockState now = level.getBlockState(pos);
		BlockState fixed = Block.updateFromNeighbourShapes(now, level, pos);
		if (fixed != now && !fixed.isAir()) {
			level.setBlock(pos, fixed, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}
}
