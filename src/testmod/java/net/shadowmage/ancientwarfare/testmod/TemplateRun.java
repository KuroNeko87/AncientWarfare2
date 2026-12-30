package net.shadowmage.ancientwarfare.testmod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.structure.building.BuildJobs;
import net.shadowmage.ancientwarfare.structure.building.BuildPlan;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.UUID;

/**
 * Places every building of a namespace, compares it with its file, takes it back, compares the ground with what it was, and writes one line for
 * each into templates.csv in the server's folder. Goes on from the given number, so that a run can be split.
 */
final class TemplateRun {
	private static final UUID WHO = UUID.nameUUIDFromBytes("templates".getBytes());
	private static ServerLevel level;
	private static List<BuildingDefinition> all;
	private static int next;
	private static int stage;
	private static BoundingBox box;
	private static BuildingPlacer.Spot spot;
	private static int[] before;
	private static int waited;
	private static long started;
	private static String wrong;
	private static int blocks;
	private static int people;
	private static boolean large;

	private TemplateRun() {}

	/** A number for all that stands between two corners. */
	static int look(ServerLevel level, BlockPos a, BlockPos b) {
		long[] sum = look(level, BoundingBox.fromCorners(a, b));
		java.util.stream.StreamSupport.stream(BlockPos.betweenClosed(a, b).spliterator(), false).filter(p -> level.getBlockState(p) != ground(p)).limit(25).forEach(p -> System.out.println("AWODD " + p.toShortString() + " " + level.getBlockState(p)));
		System.out.println("AWLOOK " + Long.toHexString(sum[0]) + " blocks " + sum[1]);
		return 1;
	}

	private static long[] look(ServerLevel level, BoundingBox box) {
		long sum = 0;
		long count = 0;
		for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
			BlockState state = level.getBlockState(p);
			sum = sum * 31 + net.minecraft.world.level.block.Block.getId(state);
			if (!state.isAir()) {
				count++;
			}
			BlockEntity be = state.hasBlockEntity() ? level.getBlockEntity(p) : null;
			if (be != null) {
				sum = sum * 31 + be.saveWithoutMetadata(be.getLevel().registryAccess()).hashCode();
			}
		}
		return new long[] {sum, count};
	}

	static int start(ServerLevel in, String namespace, int first) {
		level = in;
		all = Buildings.all().values().stream().filter(b -> b.id().getNamespace().equals(namespace)).sorted(java.util.Comparator.comparing(b -> b.id().toString())).toList();
		next = first;
		stage = 0;
		// Since 1.21 only a few chunks around the spawn are active; sand that falls would hang in the air elsewhere.
		// And without a player or a forced chunk nothing falls at all after 300 ticks.
		level.setChunkForced(0, 0, true);
		level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_SPAWN_CHUNK_RADIUS).set(20, level.getServer());
		System.out.println("AWTEMPLATES " + all.size());
		return all.size();
	}

	/** With a rim of eight blocks, to see what has run over the edge. */
	private static Iterable<BlockPos> rim() {
		return BlockPos.betweenClosed(box.minX() - 8, box.minY(), box.minZ() - 8, box.maxX() + 8, box.maxY(), box.maxZ() + 8);
	}

	private static BlockState ground(BlockPos p) {
		return (p.getY() == -64 ? Blocks.BEDROCK : p.getY() < -61 ? Blocks.DIRT : p.getY() == -61 ? Blocks.GRASS_BLOCK : Blocks.AIR).defaultBlockState();
	}

	private static int[] states() {
		int[] out = new int[(box.getXSpan() + 16) * box.getYSpan() * (box.getZSpan() + 16)];
		int i = 0;
		for (BlockPos p : rim()) {
			out[i++] = net.minecraft.world.level.block.Block.getId(level.getBlockState(p));
		}
		return out;
	}

	/** Whether something is still running that was not there before. Lava takes its time. */
	private static boolean wet() {
		int i = 0;
		for (BlockPos p : rim()) {
			BlockState now = level.getBlockState(p);
			if (net.minecraft.world.level.block.Block.getId(now) != before[i++] && !now.getFluidState().isEmpty()) {
				return true;
			}
		}
		return false;
	}

	private static void differences() {
		int i = 0;
		int inside = 0;
		int outside = 0;
		String example = "";
		for (BlockPos p : rim()) {
			BlockState now = level.getBlockState(p);
			int was = before[i++];
			if (net.minecraft.world.level.block.Block.getId(now) != was) {
				if (example.isEmpty()) {
					example = net.minecraft.world.level.block.Block.stateById(was) + " became " + now + " at " + p.toShortString();
				}
				if (box.isInside(p)) {
					inside++;
				} else {
					outside++;
				}
			}
		}
		if (inside + outside > 0) {
			wrong += " not as before: " + inside + " inside, " + outside + " beside, first: " + example + ";";
		}
	}

	private static List<Entity> creatures() {
		return level.getEntities((Entity) null, AABB.of(box).inflate(2), e -> !(e instanceof net.minecraft.world.entity.player.Player));
	}

	private static boolean idle() {
		return BuildJobs.of(level).describe().get(0).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().endsWith("no_jobs");
	}

	static void tick() {
		if (all == null) {
			return;
		}
		// No pause until the next tick: thousands of ticks are spent waiting for things to fall and dry.
		if (!level.getServer().tickRateManager().isSprinting()) {
			level.getServer().tickRateManager().requestGameToSprint(1_000_000);
		}
		if (next >= all.size()) {
			System.out.println("AWTEMPLATES DONE");
			level.getServer().tickRateManager().stopSprinting();
			all = null;
			return;
		}
		BuildingDefinition building = all.get(next);
		try {
			switch (stage) {
				case 0 -> {
					started = System.nanoTime();
					wrong = "";
					Vec3i size = Buildings.fullSize(level.getServer(), building);
					large = BuildingPlacer.large(size);
					spot = new BuildingPlacer.Spot(new BlockPos(0, -40, 0), Rotation.NONE, Mirror.NONE);
					BoundingBox b = BuildingPlacer.box(building, size, spot);
					// Its lowest layer goes to the same height, whatever the entrance; as high as the world allows.
					int low = Math.min(-59, level.getMaxBuildHeight() - 1 - size.getY());
					spot = new BuildingPlacer.Spot(new BlockPos(0, -40 + low - b.minY(), 0), Rotation.NONE, Mirror.NONE);
					b = BuildingPlacer.box(building, size, spot);
					if (b.minY() < level.getMinBuildHeight() || b.maxY() >= level.getMaxBuildHeight()) {
						line(building, size, "too high for the world");
						return;
					}
					box = new BoundingBox(b.minX(), Math.max(level.getMinBuildHeight(), b.minY() - building.foundation().depth()), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
					java.util.stream.StreamSupport.stream(level.getAllEntities().spliterator(), false).filter(e -> !(e instanceof net.minecraft.world.entity.player.Player)).toList().forEach(Entity::discard); // some walk over from the last one
					for (BlockPos p : rim()) { // starts clean, whatever the last one left behind
						if (level.getBlockState(p) != ground(p)) {
							level.setBlock(p, ground(p), 18);
						}
					}
					before = states();
					waited = 0;
					if (large) {
						BuildJobs.of(level).add(level, new BuildPlan(level, building, spot), WHO);
					} else {
						BuildingPlacer.place(level, BuildingPlacer.resolve(level, building, spot.entrance()), spot, WHO);
					}
					stage = 1;
				}
				case 1 -> {
					// Sand that stands on air sinks, column by column, which may take longer than the building.
					if (idle() && ++waited >= 40 && (waited >= 1000 || level.getEntities(net.minecraft.world.entity.EntityType.FALLING_BLOCK, e -> true).isEmpty())) {
						waited = 0;
						compare(building);
						people = creatures().size();
						BuildingPlacer.takeBack(level, WHO);
						stage = 2;
					}
				}
				default -> {
					if (idle() && waited++ >= 50 && waited % 50 == 0 && (waited >= 1000 || !wet())) {
						differences();
						int left = creatures().size();
						if (left > 0) {
							wrong += " " + left + " creatures or items left: " + creatures().stream().limit(3).map(e -> net.minecraft.world.entity.EntityType.getKey(e.getType()).toString()).toList() + ";";
						}
						line(building, new Vec3i(box.getXSpan(), box.getYSpan(), box.getZSpan()), wrong.isEmpty() ? "ok" : wrong.trim());
					}
				}
			}
		}
		catch (Exception e) {
			e.printStackTrace();
			line(building, Vec3i.ZERO, "FAILED " + e);
		}
	}

	/** Every block that the resolved file asks for is there, or something that a rule names in its place. States may differ, as fences connect. */
	private static void compare(BuildingDefinition building) throws java.io.IOException {
		blocks = 0;
		int missing = 0;
		String example = "";
		BlockPos corner = new BlockPos(box.minX(), box.maxY() - Buildings.fullSize(level.getServer(), building).getY() + 1, box.minZ());
		for (int i = 0; i < Buildings.pieceCount(building); i++) {
			Buildings.Piece piece = Buildings.piece(level.getServer(), building, i);
			BuildingResolver.Resolved r = BuildingResolver.resolve(building, piece.raw(), ReplacementContext.of(level, spot.entrance(), building.id(), building.category(), building.faction(), building.tier()));
			var palette = r.nbt().getList("palette", Tag.TAG_COMPOUND);
			for (Tag t : r.nbt().getList("blocks", Tag.TAG_COMPOUND)) {
				BlockState wanted = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(((CompoundTag) t).getInt("state")));
				if (wanted.isAir() || wanted.is(Blocks.STRUCTURE_VOID)) {
					continue;
				}
				blocks++;
				BlockPos relative = TemplateBuilder.pos((CompoundTag) t).offset(piece.at());
				BlockState there = level.getBlockState(corner.offset(relative));
				if (!there.is(wanted.getBlock()) && !r.alternatives().containsKey(TemplateBuilder.pos((CompoundTag) t)) && missing++ == 0) {
					example = wanted.getBlock() + " became " + there.getBlock() + " at " + relative.toShortString();
				}
			}
		}
		if (missing > 0) {
			wrong += " " + missing + " blocks are not there, first: " + example + ";";
		}
	}

	private static void line(BuildingDefinition building, Vec3i size, String result) {
		try {
			Path file = Path.of("templates.csv");
			String text = (Files.exists(file) ? "" : "number,building,size,over_time,blocks,creatures,seconds,result\n") + next + "," + building.id() + ",\"" + size.toShortString().replace(" ", "") + "\"," + large + "," + blocks + "," + people + ","
					+ (System.nanoTime() - started) / 1_000_000_000L + ",\"" + result.replace("\"", "'") + "\"\n";
			Files.writeString(file, text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		}
		catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		next++;
		stage = 0;
		if (next % 50 == 0) {
			System.out.println("AWTEMPLATES " + next + " of " + all.size());
		}
	}
}
