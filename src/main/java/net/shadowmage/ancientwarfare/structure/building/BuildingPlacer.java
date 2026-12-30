package net.shadowmage.ancientwarfare.structure.building;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.Replacements.Status;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;
import net.shadowmage.ancientwarfare.structure.encounter.EncounterMobs;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Places a building for testing or by command, and can take it back. */
public final class BuildingPlacer {
	private static final int UNDO_STEPS = 5;
	private static final Map<UUID, Deque<Undo>> UNDO = new HashMap<>();

	/** Where and how a building goes. {@code entrance} is the block its entrance lands on. */
	public record Spot(BlockPos entrance, Rotation rotation, Mirror mirror) {
		/** So that the entrance faces someone looking in {@code look}. */
		public static Spot facing(BuildingDefinition building, BlockPos at, Direction look, Mirror mirror) {
			Direction front = building.entrance() == null ? Direction.SOUTH : mirror.mirror(building.entrance().facing());
			for (Rotation rotation : Rotation.values()) {
				if (rotation.rotate(front) == look.getOpposite()) {
					return new Spot(at, rotation, mirror);
				}
			}
			return new Spot(at, Rotation.NONE, mirror);
		}
	}

	/** Without a recorded entrance the middle of the front edge at the bottom layer is used. */
	public static BlockPos entrance(BuildingDefinition building, Vec3i size) {
		return building.entrance() != null ? building.entrance().pos() : new BlockPos(size.getX() / 2, 0, size.getZ() - 1);
	}

	public static StructurePlaceSettings settings(Spot spot) {
		return new StructurePlaceSettings().setRotation(spot.rotation).setMirror(spot.mirror);
	}

	public static BlockPos origin(BuildingDefinition building, Vec3i size, Spot spot) {
		return spot.entrance.subtract(StructureTemplate.calculateRelativePosition(settings(spot), entrance(building, size)));
	}

	/** A building cut off at the bottom or top of the world could not be undone or used properly. */
	public static boolean fitsWorld(ServerLevel level, BuildingDefinition building, Vec3i size, Spot spot) {
		BoundingBox box = box(building, size, spot);
		return box.minY() >= level.getMinBuildHeight() && box.maxY() < level.getMaxBuildHeight();
	}

	public static BuildingResolver.Resolved resolve(ServerLevel level, BuildingDefinition building, BlockPos entrance) throws IOException {
		CompoundTag raw = Buildings.readRaw(level.getServer(), building);
		return BuildingResolver.resolve(building, raw,
				ReplacementContext.of(level, entrance, building.id(), building.category(), building.faction(), building.tier()));
	}

	public static BoundingBox box(BuildingDefinition building, Vec3i size, Spot spot) {
		BlockPos origin = origin(building, size, spot);
		StructurePlaceSettings settings = settings(spot);
		BlockPos a = StructureTemplate.calculateRelativePosition(settings, BlockPos.ZERO).offset(origin);
		BlockPos b = StructureTemplate.calculateRelativePosition(settings, new BlockPos(size.getX() - 1, size.getY() - 1, size.getZ() - 1)).offset(origin);
		return BoundingBox.fromCorners(a, b);
	}

	public static boolean large(Vec3i size) {
		return (long) size.getX() * size.getY() * size.getZ() > Math.min(AWStructureConfig.INSTANT_VOLUME.get(), AWStructureConfig.MAX_VOLUME.get());
	}

	/** Those who come into the world while a building is placed. Asking the world would miss whoever stands in a part that is not awake yet. */
	@Nullable
	private static List<UUID> arrived;

	/** Whether a block that goes now goes because a building is taken back, and not because somebody broke it. */
	public static boolean takingBack() {
		return Snapshot.restoring();
	}

	public static void arrives(Entity entity) {
		if (arrived != null) {
			arrived.add(entity.getUUID());
		}
	}

	/** Places everything at once. The caller has checked permissions and {@link BuildingResolver.Resolved#refusal()}. */
	public static void place(ServerLevel level, BuildingResolver.Resolved resolved, Spot spot, @Nullable UUID undoFor) {
		BuildingDefinition building = resolved.building();
		BlockPos origin = origin(building, resolved.size(), spot);
		BoundingBox box = box(building, resolved.size(), spot);
		int foundation = building.foundation().depth();
		BoundingBox touched = new BoundingBox(box.minX(), box.minY() - foundation, box.minZ(), box.maxX(), box.maxY(), box.maxZ());
		Undo undo = undoFor == null ? null : new Undo(level, touched);

		StructureTemplate template = new StructureTemplate();
		template.load(level.holderLookup(Registries.BLOCK), resolved.nbt());
		StructurePlaceSettings settings = settings(spot);
		RandomSource random = RandomSource.create(level.getSeed() ^ origin.asLong());
		arrived = new ArrayList<>();
		try {
			template.placeInWorld(level, origin, origin, settings, random, Block.UPDATE_CLIENTS);
			if (undo != null) {
				undo.spawned.addAll(arrived);
			}
		}
		finally {
			arrived = null;
		}
		keep(level, resolved, origin, settings);
		settle(level, resolved, origin, settings);
		if (foundation > 0) {
			foundation(level, building, box);
		}
		StructureRecords.Entry record = StructureRecords.of(level).add(level, building.id(), box, building.faction());
		if (undo != null) {
			undo.record = record;
			undo.finish(level);
			Deque<Undo> steps = UNDO.computeIfAbsent(undoFor, u -> new ArrayDeque<>());
			steps.push(undo);
			while (steps.size() > UNDO_STEPS) {
				steps.removeLast();
			}
		}
	}

	/**
	 * Vanilla drops whatever has nothing to hold on to, such as a vine that was recorded without its tree, or a torch on the side of a stair.
	 * In 1.12.2 it stayed until something beside it changed, and so it does here.
	 */
	private static void keep(ServerLevel level, BuildingResolver.Resolved resolved, BlockPos origin, StructurePlaceSettings settings) {
		net.minecraft.nbt.ListTag palette = resolved.nbt().getList("palette", net.minecraft.nbt.Tag.TAG_COMPOUND);
		for (net.minecraft.nbt.Tag t : resolved.nbt().getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
			CompoundTag block = (CompoundTag) t;
			BlockState wanted = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(block.getInt("state")));
			if (wanted.isAir() || wanted.is(Blocks.STRUCTURE_VOID)) {
				continue;
			}
			BlockPos pos = StructureTemplate.calculateRelativePosition(settings, TemplateBuilder.pos(block)).offset(origin);
			if (level.getBlockState(pos).isAir()) {
				level.setBlock(pos, wanted.mirror(settings.getMirror()).rotate(level, pos, settings.getRotation()), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
	}

	private static void settle(ServerLevel level, BuildingResolver.Resolved resolved, BlockPos origin, StructurePlaceSettings settings) {
		resolved.alternatives().forEach((relative, alternatives) -> settle(level, StructureTemplate.calculateRelativePosition(settings, relative).offset(origin), alternatives, settings, resolved.report()));
	}

	/** Replacements that cannot stand where the original stood make way for the next choice that can. */
	static void settle(ServerLevel level, BlockPos pos, List<BlockState> alternatives, StructurePlaceSettings settings, PlacementReport report) {
		BlockState placed = level.getBlockState(pos);
		if (!placed.isAir() && placed.canSurvive(level, pos)) {
			return;
		}
		for (BlockState next : alternatives) {
			BlockState turned = next.mirror(settings.getMirror()).rotate(level, pos, settings.getRotation());
			if (!turned.isAir() && turned.canSurvive(level, pos)) {
				level.setBlock(pos, turned, Block.UPDATE_CLIENTS);
				report.note("another choice was used where the first could not stand: " + BuiltInRegistries.BLOCK.getKey(turned.getBlock()));
				return;
			}
		}
		if (!placed.isAir()) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		report.add(Status.REMOVED, "block", "where no choice of its rule could stand", "");
	}

	static void foundation(ServerLevel level, BuildingDefinition building, BoundingBox box) {
		for (int x = box.minX(); x <= box.maxX(); x++) {
			for (int z = box.minZ(); z <= box.maxZ(); z++) {
				BlockPos bottom = new BlockPos(x, box.minY(), z);
				if (!level.getBlockState(bottom).isCollisionShapeFullBlock(level, bottom)) {
					continue;
				}
				BlockState fill = building.foundation().block() == null ? natural(level.getBlockState(bottom))
						: BuiltInRegistries.BLOCK.get(building.foundation().block()).defaultBlockState();
				BlockPos.MutableBlockPos pos = bottom.mutable();
				for (int i = 0; i < building.foundation().depth() && pos.getY() > level.getMinBuildHeight(); i++) {
					pos.move(Direction.DOWN);
					BlockState there = level.getBlockState(pos);
					if (!there.canBeReplaced() && there.getFluidState().isEmpty() && !there.is(net.minecraft.tags.BlockTags.LEAVES)) {
						break;
					}
					level.setBlock(pos, fill, Block.UPDATE_CLIENTS);
				}
			}
		}
	}

	/** The building's own lowest layer continues downward; grass would look odd there. */
	private static BlockState natural(BlockState bottom) {
		return bottom.is(Blocks.GRASS_BLOCK) || bottom.is(Blocks.PODZOL) || bottom.is(Blocks.MYCELIUM) || bottom.is(Blocks.DIRT_PATH)
				? Blocks.DIRT.defaultBlockState() : bottom.hasBlockEntity() ? Blocks.STONE.defaultBlockState() : bottom.getBlock().defaultBlockState();
	}

	/** @return restored and kept block counts, or null if there is nothing to undo in this dimension */
	@Nullable
	public static int[] undo(ServerLevel level, UUID player) {
		Deque<Undo> steps = UNDO.get(player);
		if (steps == null || steps.isEmpty() || steps.peek().level != level) {
			return null;
		}
		return steps.pop().restore();
	}

	/** Undo data does not outlive the server, or it could be applied to another world. */
	public static void clearUndo() {
		UNDO.clear();
	}

	/** Takes back what this player has placed last, large or small. A large building needs some time. @return what to tell him */
	public static Component takeBack(ServerLevel level, UUID player) {
		Deque<Undo> steps = UNDO.get(player);
		Undo last = steps == null ? null : steps.peek();
		if (last == null || last.level != level || last.time < BuildJobs.of(level).newest(player)) {
			return BuildJobs.of(level).takeBack(level, player);
		}
		int[] n = undo(level, player);
		return Component.translatable("message.ancientwarfarestructure.undone", n[0], n[1]);
	}

	/** Whether a small building was placed here after this time and could still be taken back. */
	static boolean covered(ServerLevel level, BoundingBox area, long since) {
		return UNDO.values().stream().flatMap(Deque::stream).anyMatch(u -> u.level == level && u.time > since && u.box.intersects(area));
	}

	/** Guards that came out of the building's spawners go with the building. */
	static void removeGuards(ServerLevel level, BoundingBox box) {
		level.getEntities((Entity) null, AABB.of(box).inflate(32), e -> e.getPersistentData().contains(EncounterMobs.TAG)
				&& net.minecraft.nbt.NbtUtils.readBlockPos(EncounterMobs.mark(e), "spawner").filter(box::isInside).isPresent()).forEach(EncounterMobs::remove);
	}

	/** Puts everything back except where someone has built or stored something since. */
	private static final class Undo {
		private final ServerLevel level;
		private final BoundingBox box;
		private final long time = System.currentTimeMillis();
		private final long placed;
		private final Map<BlockPos, Snapshot> before = new LinkedHashMap<>();
		private final Map<BlockPos, Snapshot> after = new HashMap<>();
		/** Other than air, where the building changed nothing. */
		private final Map<BlockPos, BlockState> untouched = new HashMap<>();
		private final Set<UUID> entitiesBefore = new HashSet<>();
		private final List<UUID> spawned = new ArrayList<>();
		private StructureRecords.Entry record;

		private Undo(ServerLevel level, BoundingBox box) {
			this.level = level;
			this.box = box;
			placed = level.getGameTime();
			BlockPos.betweenClosedStream(box).forEach(p -> before.put(p.immutable(), Snapshot.take(level, p)));
			entities().forEach(e -> entitiesBefore.add(e.getUUID()));
		}

		private List<Entity> entities() {
			return level.getEntities((Entity) null, AABB.of(box).inflate(1), e -> !(e instanceof net.minecraft.world.entity.player.Player));
		}

		private void finish(ServerLevel level) {
			before.entrySet().removeIf(e -> {
				Snapshot now = Snapshot.take(level, e.getKey());
				if (now.equals(e.getValue())) {
					if (!now.state().isAir()) {
						untouched.put(e.getKey(), now.state());
					}
					return true;
				}
				after.put(e.getKey(), now);
				return false;
			});
			entities().forEach(e -> {
				if (!entitiesBefore.contains(e.getUUID())) {
					spawned.add(e.getUUID());
				}
			});
		}

		/** Everything that lies here, except what fell off right after the building was placed. */
		private Set<UUID> others() {
			Set<UUID> out = new HashSet<>();
			level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, AABB.of(box).inflate(2)).forEach(e -> {
				if (e.getOwner() != null || entitiesBefore.contains(e.getUUID()) || level.getGameTime() - e.tickCount > placed + 100) {
					out.add(e.getUUID());
				}
			});
			return out;
		}

		private int[] restore() {
			BuildJobs.of(level).sweep(level, box, others());
			int kept = 0;
			List<BlockPos> done = new ArrayList<>();
			// Sand that the building brought may have come to rest where the building itself put nothing.
			Set<net.minecraft.world.level.block.Block> falling = new HashSet<>();
			after.values().stream().map(s -> s.state().getBlock()).filter(b -> b instanceof net.minecraft.world.level.block.FallingBlock).forEach(falling::add);
			if (!falling.isEmpty()) {
				BlockPos.betweenClosedStream(box).filter(p -> !before.containsKey(p) && falling.contains(level.getBlockState(p).getBlock()) && !untouched.getOrDefault(p, Blocks.AIR.defaultBlockState()).is(level.getBlockState(p).getBlock()))
						.map(BlockPos::immutable).toList().forEach(p -> {
							level.setBlock(p, untouched.getOrDefault(p, Blocks.AIR.defaultBlockState()), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
							done.add(p);
						});
			}
			for (Map.Entry<BlockPos, Snapshot> e : before.entrySet()) {
				BlockPos pos = e.getKey();
				Snapshot now = Snapshot.take(level, pos);
				if (now.addedSince(after.get(pos)) && !falling.contains(now.state().getBlock())) {
					if (kept++ < 10) {
						net.shadowmage.ancientwarfare.core.AncientWarfareCore.LOG.info("Undo leaves {} at {}: placed {}, now {}", now.state(), pos.toShortString(), after.get(pos), now.nbt());
					}
					continue;
				}
				e.getValue().putBack(level, pos);
				done.add(pos);
			}
			done.forEach(p -> level.blockUpdated(p, level.getBlockState(p).getBlock()));
			spawned.stream().distinct().forEach(id -> BuildJobs.of(level).dismiss(level, id));
			removeGuards(level, box);
			StructureRecords.of(level).remove(record);
			return new int[] {done.size(), kept};
		}
	}
}
