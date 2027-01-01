package net.shadowmage.ancientwarfare.structure.town;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.building.BuildJobs;
import net.shadowmage.ancientwarfare.structure.building.BuildPlan;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;
import net.shadowmage.ancientwarfare.structure.town.TownLayout.Area;
import net.shadowmage.ancientwarfare.structure.town.TownLayout.Piece;
import net.shadowmage.ancientwarfare.structure.town.TownLayout.Rect;
import net.shadowmage.ancientwarfare.structure.worldgen.BiomeChange;
import net.shadowmage.ancientwarfare.structure.worldgen.Ground;
import net.shadowmage.ancientwarfare.structure.worldgen.Leveling;
import net.shadowmage.ancientwarfare.structure.worldgen.Territories;
import net.shadowmage.ancientwarfare.structure.worldgen.WorldGenerator;

/**
 * The towns of a dimension: those that stand, and the one that is being looked for or built. Looking for a place asks the generator how high the
 * land will be, beside the game; only a place that may do is made. Building goes step by step over many ticks and goes on after a restart.
 */
public class Towns extends SavedData {
	private static final TicketType<ChunkPos> TICKET = TicketType.create("ancientwarfare_town", Comparator.comparingLong(ChunkPos::toLong));
	/** A thread of its own: the game makes land with few threads, on small computers with one, and looking would keep it from that. */
	private static final Executor BESIDE = Executors.newSingleThreadExecutor(r -> {
		Thread thread = new Thread(r, "Ancient Warfare town search");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		return thread;
	});
	/** Time per tick for looking and for digging, in nanoseconds. */
	private static final long LOOKING = 2_000_000L;
	private static final long DIGGING = 8_000_000L;
	/** After so many ticks without its chunks a place is given up. */
	private static final int PATIENCE = 6000;
	/** Space to other buildings, in blocks: the slope and a little more. */
	private static final int SLOPE = 20;
	private static final int DISTANCE = SLOPE + 5;
	/** More places than this need not wait for their turn. */
	private static final int WAITING = 2000;
	private static final int DEEP = 5;
	/** How far a town may reach from where it was tried, in chunks. */
	private static final int NEAR = 20;

	/** Why there is no town. */
	public enum Refusal {
		TOO_CLOSE_TO_TOWN, NO_TYPE, TOO_SMALL, OTHER_BUILDING, NO_BUDGET, NO_LAND
	}

	private enum Phase {
		SLOPE, LAND, BIOME, WALLS, STREETS, BUILDINGS, LAMPS, LAST
	}

	public record Town(ResourceLocation type, BoundingBox box) {
		public int x() {
			return (box.minX() + box.maxX()) / 2;
		}

		public int z() {
			return (box.minZ() + box.maxZ()) / 2;
		}
	}

	/** Since the server started. */
	public static final class Statistics {
		public int chosen;
		public final Map<Refusal, Integer> refused = new EnumMap<>(Refusal.class);
		public long slowest;
	}

	private static final class Search {
		private final ChunkPos start;
		private final RandomSource random;
		/** Asking the generator takes long, so it is done beside the game. Null where not even the first chunk will do. */
		private final CompletableFuture<Optional<TownSite>> looking;
		private TownSite site;
		@Nullable
		private TownType type;
		private List<ChunkPos> tickets = List.of();
		private long since;
		private int measured;
		private final Long2IntOpenHashMap heights = new Long2IntOpenHashMap();

		private Search(ServerLevel level, ChunkPos start, TownSite.Guess guess, List<Map.Entry<String, BoundingBox>> standing) {
			this.start = start;
			looking = CompletableFuture.supplyAsync(() -> {
				int height = guess.applyAsInt(start.toLong());
				if (height == TownSite.UNFIT) {
					return Optional.empty();
				}
				TownSite found = new TownSite(level, start.x, start.z, height);
				found.grow(c -> free(standing, c) ? guess.applyAsInt(c) : TownSite.UNFIT, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
				return Optional.of(found);
			}, BESIDE);
			random = RandomSource.create(level.getSeed() ^ start.x * 341873128712L ^ start.z * 132897987541L ^ 0x546F776EL);
		}
	}

	private static final class Work {
		private final ResourceLocation type;
		private final BoundingBox box;
		private final BoundingBox ground;
		private final BlockState top;
		private final String biome;
		private final float villagers;
		private final List<BlockState> paving;
		private final List<Rect> streets;
		private final List<Piece> walls;
		private final List<Piece> buildings;
		private final List<Piece> lamps;
		private Phase phase = Phase.SLOPE;
		private int step;
		private boolean held;
		@Nullable
		private Leveling slope;

		private Work(ResourceLocation type, BoundingBox box, BoundingBox ground, BlockState top, String biome, float villagers, List<BlockState> paving, List<Rect> streets, List<Piece> walls, List<Piece> buildings, List<Piece> lamps) {
			this.type = type;
			this.box = box;
			this.ground = ground;
			this.top = top;
			this.biome = biome;
			this.villagers = villagers;
			this.paving = paving;
			this.streets = streets;
			this.walls = walls;
			this.buildings = buildings;
			this.lamps = lamps;
		}

		private void next() {
			step = 0;
			phase = Phase.values()[phase.ordinal() + 1];
		}

		private BoundingBox wide() {
			return new BoundingBox(box.minX() - 16, box.minY(), box.minZ() - 16, box.maxX() + 16, box.maxY(), box.maxZ() + 16);
		}
	}

	private final List<Town> towns = new ArrayList<>();
	/** Chunks where a town shall be tried. */
	private final LongLinkedOpenHashSet chosen = new LongLinkedOpenHashSet();
	@Nullable
	private Work work;
	@Nullable
	private Search search;
	@Nullable
	private TownSite.Guess guess;
	public final Statistics statistics = new Statistics();

	public static Towns of(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(new Factory<>(Towns::new, Towns::read), "ancientwarfare_towns");
	}

	// ---- kept

	private static int[] ints(BoundingBox b) {
		return new int[] {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()};
	}

	private static BoundingBox box(CompoundTag tag, String key) {
		int[] b = tag.getIntArray(key);
		return b.length == 6 ? new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]) : new BoundingBox(0, 0, 0, 0, 0, 0);
	}

	private static ListTag pieces(List<Piece> pieces) {
		ListTag out = new ListTag();
		for (Piece p : pieces) {
			CompoundTag t = new CompoundTag();
			t.putString("building", p.building().toString());
			t.putLong("entrance", p.spot().entrance().asLong());
			t.putByte("rotation", (byte) p.spot().rotation().ordinal());
			t.putIntArray("box", ints(p.box()));
			out.add(t);
		}
		return out;
	}

	private static List<Piece> pieces(CompoundTag tag, String key) {
		List<Piece> out = new ArrayList<>();
		for (Tag e : tag.getList(key, Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) e;
			out.add(new Piece(ResourceLocation.parse(t.getString("building")), new BuildingPlacer.Spot(BlockPos.of(t.getLong("entrance")), Rotation.values()[t.getByte("rotation") & 3], Mirror.NONE), box(t, "box")));
		}
		return out;
	}

	public static Towns read(CompoundTag tag, HolderLookup.Provider registries) {
		Towns out = new Towns();
		for (Tag e : tag.getList("towns", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) e;
			out.towns.add(new Town(ResourceLocation.parse(t.getString("type")), box(t, "box")));
		}
		for (long c : tag.getLongArray("chosen")) {
			out.chosen.add(c);
		}
		if (tag.contains("work")) {
			CompoundTag t = tag.getCompound("work");
			HolderLookup<net.minecraft.world.level.block.Block> blocks = registries.lookupOrThrow(Registries.BLOCK);
			List<BlockState> paving = new ArrayList<>();
			t.getList("paving", Tag.TAG_COMPOUND).forEach(p -> paving.add(NbtUtils.readBlockState(blocks, (CompoundTag) p)));
			List<Rect> streets = new ArrayList<>();
			int[] r = t.getIntArray("streets");
			for (int i = 0; i + 3 < r.length; i += 4) {
				streets.add(new Rect(r[i], r[i + 1], r[i + 2], r[i + 3]));
			}
			out.work = new Work(ResourceLocation.parse(t.getString("type")), box(t, "box"), box(t, "ground"), NbtUtils.readBlockState(blocks, t.getCompound("top")), t.getString("biome"), t.getFloat("villagers"), paving, streets,
					pieces(t, "walls"), pieces(t, "buildings"), pieces(t, "lamps"));
			for (Phase p : Phase.values()) {
				out.work.phase = p.name().toLowerCase(Locale.ROOT).equals(t.getString("phase")) ? p : out.work.phase;
			}
			out.work.step = t.getInt("step");
		}
		return out;
	}

	/** Asked for each time, because the counters move without telling anyone. */
	@Override
	public boolean isDirty() {
		return super.isDirty() || work != null;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		for (Town town : towns) {
			CompoundTag t = new CompoundTag();
			t.putString("type", town.type.toString());
			t.putIntArray("box", ints(town.box));
			list.add(t);
		}
		tag.put("towns", list);
		tag.putLongArray("chosen", chosen.toLongArray());
		if (work != null) {
			CompoundTag t = new CompoundTag();
			t.putString("type", work.type.toString());
			t.putIntArray("box", ints(work.box));
			t.putIntArray("ground", ints(work.ground));
			t.put("top", NbtUtils.writeBlockState(work.top));
			t.putString("biome", work.biome);
			t.putFloat("villagers", work.villagers);
			ListTag paving = new ListTag();
			work.paving.forEach(p -> paving.add(NbtUtils.writeBlockState(p)));
			t.put("paving", paving);
			t.putIntArray("streets", work.streets.stream().flatMapToInt(r -> java.util.stream.IntStream.of(r.minX(), r.minZ(), r.maxX(), r.maxZ())).toArray());
			t.put("walls", pieces(work.walls));
			t.put("buildings", pieces(work.buildings));
			t.put("lamps", pieces(work.lamps));
			t.putString("phase", work.phase.name().toLowerCase(Locale.ROOT));
			t.putInt("step", work.step);
			tag.put("work", t);
		}
		return tag;
	}

	// ---- asked by others

	public List<Town> all() {
		return Collections.unmodifiableList(towns);
	}

	public boolean building() {
		return work != null;
	}

	/** What it is doing, for the command: the kind of town, the step it is at, and a number of a hundred. Null if nothing. */
	@Nullable
	public String doing() {
		if (work == null) {
			return search == null ? null : "looking around " + search.start.getMiddleBlockX() + " " + search.start.getMiddleBlockZ();
		}
		return work.type + " " + work.phase.name().toLowerCase(Locale.ROOT) + (work.phase == Phase.BUILDINGS ? " " + work.step + "/" + work.buildings.size() : "");
	}

	/** Whether this chunk is only there because a town needs it. */
	public boolean holds(long chunk) {
		int x = ChunkPos.getX(chunk);
		int z = ChunkPos.getZ(chunk);
		if (work != null) {
			BoundingBox b = work.wide();
			return x >= b.minX() >> 4 && x <= b.maxX() >> 4 && z >= b.minZ() >> 4 && z <= b.maxZ() >> 4;
		}
		return search != null && search.tickets.stream().anyMatch(t -> t.x == x && t.z == z);
	}

	/** Whether a town may still come around this chunk. Single buildings wait for that, or there would be no wide land left. */
	public boolean undecided(long chunk) {
		int x = ChunkPos.getX(chunk);
		int z = ChunkPos.getZ(chunk);
		for (var it = chosen.iterator(); it.hasNext();) {
			long c = it.nextLong();
			if (Math.abs(ChunkPos.getX(c) - x) <= NEAR && Math.abs(ChunkPos.getZ(c) - z) <= NEAR) {
				return true;
			}
		}
		return false;
	}

	/** Gives back all chunks, because the server stops. What was looked for is tried again. @return which */
	public List<ChunkPos> letGo(ServerLevel level) {
		List<ChunkPos> out = new ArrayList<>();
		if (search != null) {
			out.addAll(search.tickets);
			search.tickets.forEach(c -> level.getChunkSource().removeRegionTicket(TICKET, c, 0, c));
			search = null;
		}
		if (work != null && work.held) {
			out.addAll(WorldGenerator.chunks(work.wide()));
			hold(level, false);
		}
		return out;
	}

	public static boolean on(ServerLevel level) {
		return AWStructureConfig.WORLDGEN.get() && AWStructureConfig.TOWNS.get() && !level.dimensionType().hasCeiling() && level.getServer().getWorldData().worldGenOptions().generateStructures();
	}

	private boolean near(int x, int z) {
		double least = AWStructureConfig.TOWN_DISTANCE.get();
		return towns.stream().anyMatch(t -> Mth.square((double) t.x() - x) + Mth.square((double) t.z() - z) < least * least);
	}

	/** A new chunk throws the dice. */
	public void offer(ServerLevel level, int x, int z) {
		if (!on(level) || AWStructureConfig.TOWN_CHANCE.get() <= 0.0D || chosen.size() >= WAITING) {
			return;
		}
		RandomSource random = RandomSource.create(level.getSeed() + 7 * 0x9E3779B97F4A7C15L ^ x * 341873128712L + z * 132897987541L);
		if (random.nextFloat() < AWStructureConfig.TOWN_CHANCE.get() && !near(x * 16, z * 16) && !TownTypes.usable().isEmpty()) {
			chosen.add(ChunkPos.asLong(x, z));
			statistics.chosen++;
			setDirty();
		}
	}

	private static List<TownType> fitting(ServerLevel level, int x, int z) {
		Holder<Biome> biome = Ground.biome(level, x, z);
		BlockPos spawn = level.getSharedSpawnPos();
		double away = Math.hypot((double) x - spawn.getX(), (double) z - spawn.getZ());
		return TownTypes.usable().stream().filter(t -> t.settings().fits(level.dimension().location()) && t.settings().fits(biome) && away >= t.settings().spawnDistance()).toList();
	}

	// ---- looking for a place

	public void tick(ServerLevel level) {
		if (work == null && search == null) {
			if (!chosen.isEmpty() && !on(level)) { // switched off since; nobody shall wait for them
				chosen.clear();
				setDirty();
			}
			if (chosen.isEmpty()) {
				return;
			}
		}
		long start = System.nanoTime();
		if (work != null) {
			try {
				build(level, work, start + DIGGING);
			}
			catch (RuntimeException e) {
				AncientWarfareCore.LOG.error("The town {} at {} stopped while it was at {} {}", work.type, work.box.getCenter().toShortString(), work.phase, work.step, e);
				done(level);
			}
		} else {
			try {
				look(level, start + LOOKING);
			}
			catch (RuntimeException e) {
				AncientWarfareCore.LOG.error("No town at {}", search == null ? "?" : search.start, e);
				give(level, Refusal.NO_LAND);
			}
		}
		statistics.slowest = Math.max(statistics.slowest, System.nanoTime() - start);
	}

	private void give(ServerLevel level, Refusal why) {
		statistics.refused.merge(why, 1, Integer::sum);
		if (search != null) {
			chosen.remove(search.start.toLong());
			setDirty();
			search.tickets.forEach(c -> level.getChunkSource().removeRegionTicket(TICKET, c, 0, c));
			search = null;
		}
	}

	private void look(ServerLevel level, long until) {
		if (guess == null) {
			guess = new TownSite.Guess(level);
		}
		while (search == null) {
			if (chosen.isEmpty() || System.nanoTime() - until > 0) {
				return;
			}
			ChunkPos c = new ChunkPos(chosen.firstLong());
			if (near(c.getMinBlockX(), c.getMinBlockZ())) {
				skip(c, Refusal.TOO_CLOSE_TO_TOWN);
				continue;
			}
			Territories.Territory territory = Territories.of(level).claim(level, c.x, c.z);
			if (territory == null || types(level, c, territory).isEmpty()) {
				skip(c, Refusal.NO_TYPE);
				continue;
			}
			search = new Search(level, c, guess, List.copyOf(WorldGenerator.standing(level)));
		}
		Search s = search;
		if (s.type == null) {
			if (!s.looking.isDone()) {
				return;
			}
			s.site = s.looking.join().orElse(null);
			if (s.site == null) {
				give(level, Refusal.NO_LAND);
				return;
			}
			s.type = choose(level, s);
			if (s.type == null) {
				AncientWarfareCore.LOG.debug("No town at {}: only {} by {} chunks are flat", s.start, s.site.width(), s.site.length());
				give(level, Refusal.TOO_SMALL);
				return;
			}
			s.site.shrink(s.type.maxSize());
			List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(s.site.minX - 2, s.site.minZ - 2), new ChunkPos(s.site.maxX + 2, s.site.maxZ + 2)).toList();
			s.tickets = chunks; // before they come, so that they are known to be ours
			chunks.forEach(c -> level.getChunkSource().addRegionTicket(TICKET, c, 0, c));
			s.since = level.getGameTime();
			return;
		}
		if (s.measured == 0) {
			if (level.getGameTime() - s.since > PATIENCE) {
				AncientWarfareCore.LOG.warn("The land around {} did not come in time, no town there", s.start);
				give(level, Refusal.NO_LAND);
				return;
			}
			if (level.getGameTime() % 10 != 0 || !s.tickets.stream().allMatch(c -> level.getChunkSource().getChunkNow(c.x, c.z) != null)) {
				return;
			}
		}
		while (s.measured < s.tickets.size()) {
			ChunkPos c = s.tickets.get(s.measured++);
			boolean inside = c.x >= s.site.minX && c.x <= s.site.maxX && c.z >= s.site.minZ && c.z <= s.site.maxZ;
			if (inside) {
				s.heights.put(c.toLong(), village(level, c) ? TownSite.UNFIT : TownSite.measure(level, c.toLong()));
			}
			if (System.nanoTime() - until > 0) {
				return;
			}
		}
		// Now with the land as it is: the largest flat part around the middle.
		int cx = (s.site.minX + s.site.maxX) / 2;
		int cz = (s.site.minZ + s.site.maxZ) / 2;
		int height = s.heights.get(ChunkPos.asLong(cx, cz));
		if (height == TownSite.UNFIT) {
			give(level, Refusal.NO_LAND);
			return;
		}
		List<Map.Entry<String, BoundingBox>> standing = WorldGenerator.standing(level);
		TownSite real = new TownSite(level, cx, cz, height);
		real.grow(c -> free(standing, c) ? s.heights.get(c) : TownSite.UNFIT, s.site.minX, s.site.minZ, s.site.maxX, s.site.maxZ);
		if (Math.min(real.width(), real.length()) < s.type.minSize()) {
			give(level, free(standing, ChunkPos.asLong(cx, cz)) ? Refusal.TOO_SMALL : Refusal.OTHER_BUILDING);
			return;
		}
		Area area = new Area(real.minX, real.minZ, real.maxX, real.maxZ, real.ground(level));
		Territories territories = Territories.of(level);
		Territories.Territory territory = territories.at(s.start.x, s.start.z);
		s.tickets.forEach(c -> level.getChunkSource().removeRegionTicket(TICKET, c, 0, c)); // first, because the town takes the same ones
		begin(level, s.type, area);
		territories.built(territory, s.type.id().toString(), s.type.settings().value(), false);
		chosen.remove(s.start.toLong());
		search = null;
	}

	private void skip(ChunkPos c, Refusal why) {
		chosen.remove(c.toLong());
		statistics.refused.merge(why, 1, Integer::sum);
		setDirty();
	}

	/** Those of the territory, or of no territory, that it can pay for. */
	private static List<TownType> types(ServerLevel level, ChunkPos c, Territories.Territory territory) {
		return fitting(level, c.getMinBlockX(), c.getMinBlockZ()).stream().filter(t -> (t.settings().territory().isEmpty() || t.settings().territory().equals(territory.name)) && territory.left() > t.settings().value()).toList();
	}

	@Nullable
	private static TownType choose(ServerLevel level, Search s) {
		Territories.Territory territory = Territories.of(level).at(s.start.x, s.start.z);
		int size = Math.min(s.site.width(), s.site.length());
		return territory == null ? null : Territories.pick(types(level, s.start, territory).stream().filter(t -> size >= t.minSize()).toList(), t -> t.settings().weight(), s.random);
	}

	private static boolean free(List<Map.Entry<String, BoundingBox>> standing, long chunk) {
		int x = ChunkPos.getX(chunk) * 16;
		int z = ChunkPos.getZ(chunk) * 16;
		return standing.stream().noneMatch(e -> e.getValue().intersects(x - DISTANCE, z - DISTANCE, x + 16 + DISTANCE, z + 16 + DISTANCE));
	}

	/** Villages and temples of the game and of other mods that reach the surface. */
	private static boolean village(ServerLevel level, ChunkPos c) {
		for (StructureStart start : level.structureManager().startsForStructure(c, s -> true)) {
			if (start.getPieces().stream().anyMatch(p -> p.getBoundingBox().maxY() >= level.getSeaLevel() - DEEP - 4 && p.getBoundingBox().intersects(c.getMinBlockX(), c.getMinBlockZ(), c.getMaxBlockX(), c.getMaxBlockZ()))) {
				return true;
			}
		}
		return false;
	}

	// ---- building

	public static TownLayout layout(ServerLevel level, TownType type, Area area) {
		Map<ResourceLocation, Optional<TownLayout.Plan>> known = new HashMap<>();
		return new TownLayout(type, area, level.getSeed(), id -> known.computeIfAbsent(id, k -> {
			BuildingDefinition building = Buildings.all().get(k);
			if (building == null) {
				return Optional.empty(); // its pack is off
			}
			try {
				return Optional.of(new TownLayout.Plan(building, Buildings.fullSize(level.getServer(), building)));
			}
			catch (IOException e) {
				AncientWarfareCore.LOG.error("Building {} of the town {} cannot be read: {}", k, type.id(), e.getMessage());
				return Optional.empty();
			}
		}).orElse(null));
	}

	/** Puts a town there, whatever stands there now. Its land must be loaded or will be. @return false while another one is being built */
	public boolean begin(ServerLevel level, TownType type, Area area) {
		if (work != null) {
			return false;
		}
		TownLayout plan = layout(level, type, area);
		plan.left.forEach(id -> AncientWarfareCore.LOG.info("No plot for {} in the town {}", id, type.id()));
		BoundingBox ground = new BoundingBox(plan.outer.minX(), area.ground(), plan.outer.minZ(), plan.outer.maxX(), area.ground(), plan.outer.maxZ());
		work = new Work(type.id(), area.box(), ground, surface(level, plan.outer), type.settings().biome(), type.villagers(), type.streets(), plan.streets, plan.walls, plan.buildings, plan.lamps);
		towns.add(new Town(type.id(), area.box()));
		StructureRecords.of(level).addTown(type.id(), type.settings().territory(), type.settings().noHostileSpawns(), area.box());
		hold(level, true);
		setDirty();
		AncientWarfareCore.LOG.info("The town {} begins at {} {} {}, {} by {} chunks with {} buildings", type.id(), area.centerX(), area.ground() + 1, area.centerZ(), area.width(), area.length(), plan.walls.size() + plan.buildings.size());
		return true;
	}

	/** What most of the ground there is made of. */
	private static BlockState surface(ServerLevel level, Rect r) {
		Map<BlockState, Integer> seen = new HashMap<>();
		for (int x = r.minX(); x <= r.maxX(); x += 8) {
			for (int z = r.minZ(); z <= r.maxZ(); z += 8) {
				if (level.hasChunk(x >> 4, z >> 4)) {
					BlockState state = level.getBlockState(new BlockPos(x, Ground.top(level, x, z, false), z)).getBlock().defaultBlockState();
					if (state.is(Ground.SOIL) && state.getFluidState().isEmpty() && !state.hasBlockEntity()) {
						seen.merge(state, 1, Integer::sum);
					}
				}
			}
		}
		return seen.entrySet().stream().max(Map.Entry.<BlockState, Integer>comparingByValue().thenComparing(e -> e.getKey().toString())).map(Map.Entry::getKey).orElse(Blocks.GRASS_BLOCK.defaultBlockState());
	}

	private void hold(ServerLevel level, boolean on) {
		Work w = Objects.requireNonNull(work);
		if (w.held != on) {
			w.held = on;
			WorldGenerator.chunks(w.wide()).forEach(c -> {
				if (on) {
					level.getChunkSource().addRegionTicket(TICKET, c, 0, c);
				} else {
					level.getChunkSource().removeRegionTicket(TICKET, c, 0, c);
				}
			});
		}
	}

	private void done(ServerLevel level) {
		hold(level, false);
		work = null;
		setDirty();
	}

	private void build(ServerLevel level, Work w, long until) {
		if (!w.held) { // after a restart
			hold(level, true);
		}
		if (w.slope == null && !WorldGenerator.chunks(w.wide()).stream().allMatch(c -> level.getChunkSource().getChunkNow(c.x, c.z) != null)) {
			return;
		}
		BoundingBox g = w.ground;
		switch (w.phase) {
			case SLOPE -> {
				if (w.slope == null) {
					w.slope = Leveling.begin(level, g, Math.min(Math.max(g.getXSpan(), g.getZSpan()) / 8, SLOPE), g.minY());
				}
				if (w.slope.step(until, p -> Ground.clear(level, p))) {
					w.next();
				}
			}
			case LAND -> columns(w, until, (x, z) -> land(level, w, x, z));
			case BIOME -> {
				Holder<Biome> biome = w.biome.isEmpty() || w.biome.endsWith(":") ? null : BiomeChange.find(level, w.biome);
				List<ChunkPos> chunks = WorldGenerator.chunks(g);
				if (biome == null || w.step >= chunks.size()) {
					w.next();
					return;
				}
				ChunkPos c = chunks.get(w.step++);
				BiomeChange.apply(level, new BoundingBox(Math.max(g.minX(), c.getMinBlockX()), g.minY() - 3, Math.max(g.minZ(), c.getMinBlockZ()), Math.min(g.maxX(), c.getMaxBlockX()), g.maxY(), Math.min(g.maxZ(), c.getMaxBlockZ())), biome);
			}
			case WALLS -> pieces(level, w, w.walls);
			case STREETS -> {
				while (w.step < w.streets.size() && System.nanoTime() - until < 0) {
					Rect r = w.streets.get(w.step++);
					for (int x = r.minX(); x <= r.maxX(); x++) {
						for (int z = r.minZ(); z <= r.maxZ(); z++) {
							Ground.set(level, new BlockPos(x, g.minY(), z), w.paving.get(level.random.nextInt(w.paving.size())));
							Ground.set(level, new BlockPos(x, g.minY() - 1, z), Blocks.COBBLESTONE.defaultBlockState());
						}
					}
				}
				if (w.step >= w.streets.size()) {
					w.next();
				}
			}
			case BUILDINGS -> pieces(level, w, w.buildings);
			case LAMPS -> {
				if (w.step == 0) { // only where nothing else stands
					w.lamps.removeIf(l -> !BlockPos.betweenClosedStream(l.box().minX(), Math.max(l.box().minY(), g.minY() + 1), l.box().minZ(), l.box().maxX(), l.box().maxY(), l.box().maxZ()).allMatch(level::isEmptyBlock));
				}
				pieces(level, w, w.lamps);
			}
			case LAST -> {
				if (w.step == 0 && w.villagers > 0.0F) {
					villagers(level, w);
				}
				int columns = g.getXSpan() * g.getZSpan();
				while (w.step < columns && System.nanoTime() - until < 0) {
					WorldGenerator.snow(level, g.minX() + w.step % g.getXSpan(), g.minZ() + w.step / g.getXSpan());
					w.step++;
				}
				if (w.step >= columns) {
					AncientWarfareCore.LOG.info("The town {} stands at {} {} {} in {}", w.type, w.box.getCenter().getX(), g.minY() + 1, w.box.getCenter().getZ(), level.dimension().location());
					done(level);
				}
			}
		}
	}

	private interface Column {
		void at(int x, int z);
	}

	private static void columns(Work w, long until, Column what) {
		int across = w.ground.getXSpan();
		int all = across * w.ground.getZSpan();
		while (w.step < all && System.nanoTime() - until < 0) {
			what.at(w.ground.minX() + w.step % across, w.ground.minZ() + w.step / across);
			w.step++;
		}
		if (w.step >= all) {
			w.next();
		}
	}

	/** One after another, a few at a time; the next step waits until all of them stand. */
	private static void pieces(ServerLevel level, Work w, List<Piece> pieces) {
		BuildJobs jobs = BuildJobs.of(level);
		while (w.step < pieces.size() && jobs.wild() < 4) {
			Piece p = pieces.get(w.step++);
			BuildingDefinition building = Buildings.all().get(p.building());
			if (building == null) {
				continue; // taken away since
			}
			try {
				jobs.addWild(level, new BuildPlan(level, building, p.spot()), true);
			}
			catch (IOException e) {
				AncientWarfareCore.LOG.error("Building {} of the town {} cannot be read: {}", p.building(), w.type, e.getMessage());
			}
		}
		if (w.step >= pieces.size() && !jobs.busy(w.wide())) {
			w.next();
		}
	}

	/** Flat, with the ground of the place on top and a layer of stone below, so that no cellar opens into a cave. */
	private static void land(ServerLevel level, Work w, int x, int z) {
		int ground = w.ground.minY();
		int solid = Ground.top(level, x, z, true);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z); y > ground; y--) {
			if (!level.getBlockState(pos.set(x, y, z)).isAir()) {
				Ground.clear(level, pos.immutable());
			}
		}
		BlockState under = Ground.under(w.top);
		for (int y = Math.max(level.getMinBuildHeight(), solid + 1); y < ground; y++) {
			Ground.set(level, pos.set(x, y, z).immutable(), under);
		}
		Ground.set(level, new BlockPos(x, ground, z), w.top);
		Ground.set(level, new BlockPos(x, ground - DEEP, z), Blocks.COBBLESTONE.defaultBlockState());
	}

	private static void villagers(ServerLevel level, Work w) {
		RandomSource random = level.random;
		for (ChunkPos c : WorldGenerator.chunks(w.ground)) {
			int n = Mth.floor(w.villagers) + (random.nextFloat() < Mth.frac(w.villagers) ? 1 : 0);
			for (int i = 0; i < n; i++) {
				for (int k = 0; k < 10; k++) {
					BlockPos at = new BlockPos(c.getMinBlockX() + random.nextInt(16), w.ground.minY() + 1, c.getMinBlockZ() + random.nextInt(16));
					if (level.isEmptyBlock(at) && level.isEmptyBlock(at.above()) && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP)) {
						Villager villager = EntityType.VILLAGER.create(level);
						if (villager != null) {
							villager.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, random.nextFloat() * 360.0F, 0.0F);
							villager.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
							level.addFreshEntity(villager);
						}
						break;
					}
				}
			}
		}
	}

	/** For the command and for tests: a square town of the smallest size around this place. @return false while another one is being built */
	public boolean force(ServerLevel level, TownType type, BlockPos middle, int size) {
		int x = (middle.getX() >> 4) - size / 2;
		int z = (middle.getZ() >> 4) - size / 2;
		return begin(level, type, new Area(x, z, x + size - 1, z + size - 1, Ground.top(level, middle.getX(), middle.getZ(), true)));
	}
}
