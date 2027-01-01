package net.shadowmage.ancientwarfare.structure.worldgen;

import net.minecraft.world.level.biome.Biome;
import net.minecraft.core.Holder;
import net.shadowmage.ancientwarfare.structure.library.LibraryConfig;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.building.BuildJobs;
import net.shadowmage.ancientwarfare.structure.building.BuildPlan;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;
import net.shadowmage.ancientwarfare.structure.town.Towns;
import net.shadowmage.ancientwarfare.structure.worldgen.Territories.Territory;

/**
 * Puts buildings into land that has just been made. As in 1.12.2 this happens after the land is there and not while it is made: every new chunk
 * throws the dice, and where a building shall come its surroundings are fetched, looked at, levelled, and it is built over some ticks. The game
 * is never made to wait for a chunk. What is not finished when the server stops goes on when it starts again.
 */
@EventBusSubscriber(modid = AncientWarfareStructure.MOD_ID)
public final class WorldGenerator {
	private static final TicketType<ChunkPos> TICKET = TicketType.create("ancientwarfare_worldgen", java.util.Comparator.comparingLong(ChunkPos::toLong));
	/** When the server stops it waits no longer than this for our chunks, in nanoseconds. */
	private static final long STOPPING = 30_000_000_000L;
	/** Time per tick for throwing dice, in nanoseconds. */
	private static final long DICE = 2_000_000L;
	/** So many buildings may wait to be built before the next place is looked for. */
	private static final int WAITING = 3;
	/** After so many ticks without its chunks a place is given up. */
	private static final int PATIENCE = 1200;
	private static final double CLUSTER = 150.0D;

	/** What this dimension is busy with. */
	private static final class Work {
		@Nullable
		private Attempt attempt;
		private final Statistics statistics = new Statistics();
	}

	/** A chunk that was chosen, then a building for it. */
	private static final class Attempt {
		private final ChunkPos chunk;
		private final RandomSource random;
		private final long begun;
		private List<ChunkPos> tickets = List.of();
		@Nullable
		private Site site;

		private Attempt(ChunkPos chunk, RandomSource random, long begun) {
			this.chunk = chunk;
			this.random = random;
			this.begun = begun;
		}

		private void need(ServerLevel level, List<ChunkPos> chunks) {
			release(level); // first: a chunk in both has only one ticket
			chunks.forEach(c -> level.getChunkSource().addRegionTicket(TICKET, c, 0, c));
			tickets = chunks;
		}

		private void release(ServerLevel level) {
			tickets.forEach(c -> level.getChunkSource().removeRegionTicket(TICKET, c, 0, c));
			tickets = List.of();
		}

		private boolean ready(ServerLevel level) {
			return tickets.stream().allMatch(c -> level.getChunkSource().getChunkNow(c.x, c.z) != null);
		}
	}

	/** Since the server started. */
	public static final class Statistics {
		public int chunks;
		public int chosen;
		public final Map<String, Integer> built = new TreeMap<>();
		public final Map<Site.Refusal, Integer> refused = new EnumMap<>(Site.Refusal.class);
		public final Map<String, Map<Site.Refusal, Integer>> refusedByBuilding = new TreeMap<>();
		public int nothing;
		public long slowest;

		private void refuse(Catalog.Candidate c, Site.Refusal why) {
			refused.merge(why, 1, Integer::sum);
			refusedByBuilding.computeIfAbsent(c.id().toString(), k -> new EnumMap<>(Site.Refusal.class)).merge(why, 1, Integer::sum);
		}
	}

	private static final Map<ServerLevel, Work> WORK = new WeakHashMap<>();

	private WorldGenerator() {}

	private static Work work(ServerLevel level) {
		return WORK.computeIfAbsent(level, l -> new Work());
	}

	public static Statistics statistics(ServerLevel level) {
		return work(level).statistics;
	}

	public static boolean on(ServerLevel level) {
		return AWStructureConfig.WORLDGEN.get() && level.getServer().getWorldData().worldGenOptions().generateStructures() && (single() || Towns.on(level));
	}

	private static boolean single() {
		return AWStructureConfig.WORLDGEN_BUILDINGS.get() && !Catalog.get().isEmpty();
	}

	// ---- new land

	@SubscribeEvent
	public static void chunkLoaded(ChunkEvent.Load event) {
		if (!(event.getLevel() instanceof ServerLevel level)) {
			return;
		}
		long c = event.getChunk().getPos().toLong();
		level.getServer().execute(() -> { // not from within the loading
			if (!on(level)) {
				return;
			}
			Territories territories = Territories.of(level);
			boolean ours = ours(level, c);
			if (event.isNewChunk() && ours) {
				territories.later.add(c);
			} else if (event.isNewChunk() || !ours && territories.later.remove(c)) {
				territories.fresh.add(c);
			} else {
				return;
			}
			territories.setDirty();
		});
	}

	/** Somebody comes to a chunk that was made for a building beside it. */
	@SubscribeEvent
	public static void chunkSeen(ChunkWatchEvent.Watch event) {
		Territories territories = Territories.of(event.getLevel());
		if (territories.later.remove(event.getPos().toLong())) {
			territories.fresh.add(event.getPos().toLong());
			territories.setDirty();
		}
	}

	private static boolean ours(ServerLevel level, long chunk) {
		Work work = WORK.get(level);
		return work != null && work.attempt != null && work.attempt.tickets.stream().anyMatch(t -> t.toLong() == chunk) || BuildJobs.of(level).holds(chunk) || Towns.of(level).holds(chunk);
	}

	@SubscribeEvent
	public static void datapacks(OnDatapackSyncEvent event) {
		if (event.getPlayer() == null) {
			Catalog.clear();
		}
	}

	/**
	 * Minecraft 1.21.1 hangs for ever when it stops ("Saving world") while a chunk nobody wants any more is still being loaded: it goes round
	 * and round over the chunks to unload, and the loading waits for the same thread. So our chunks are given back before, and what was begun
	 * with them ends here. A building that was looked for is looked for again after the next start.
	 */
	@SubscribeEvent
	public static void serverStopping(ServerStoppingEvent event) {
		long until = System.nanoTime() + STOPPING;
		for (ServerLevel level : event.getServer().getAllLevels()) {
			List<ChunkPos> ours = new ArrayList<>(BuildJobs.of(level).letGo(level));
			ours.addAll(Towns.of(level).letGo(level));
			Work work = WORK.get(level);
			if (work != null && work.attempt != null) {
				ours.addAll(work.attempt.tickets);
				work.attempt.release(level);
				work.attempt = null;
			}
			level.getChunkSource().pollTask();
			while (!ours.stream().allMatch(c -> ended(level, c)) && System.nanoTime() - until < 0) {
				if (!level.getChunkSource().pollTask()) {
					LockSupport.parkNanos(100_000L);
				}
			}
		}
	}

	/** Nothing works on it, or others want it. */
	private static boolean ended(ServerLevel level, ChunkPos c) {
		ChunkHolder holder = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(c.toLong());
		return holder == null || holder.getGenerationRefCount() == 0 || ChunkLevel.isLoaded(holder.getTicketLevel());
	}

	@SubscribeEvent
	public static void serverStopped(ServerStoppedEvent event) {
		WORK.clear();
		Catalog.clear();
		TerritoryTypes.clear();
	}

	// ---- work

	public static void tick(ServerLevel level) {
		if (!on(level)) {
			return;
		}
		Territories territories = Territories.of(level);
		Work work = work(level);
		if (!territories.fresh.isEmpty()) {
			long until = System.nanoTime() + DICE;
			do {
				long c = territories.fresh.removeFirstLong();
				if (dice(level, territories, ChunkPos.getX(c), ChunkPos.getZ(c))) {
					territories.chosen.add(c);
					work.statistics.chosen++;
				}
				work.statistics.chunks++;
			} while (!territories.fresh.isEmpty() && System.nanoTime() < until);
			territories.setDirty();
		}
		if (work.attempt == null) {
			if (territories.chosen.isEmpty() || BuildJobs.of(level).wild() >= WAITING) {
				return;
			}
			long next = next(territories, Towns.of(level));
			if (next == ChunkPos.INVALID_CHUNK_POS) {
				return;
			}
			ChunkPos c = new ChunkPos(next);
			work.attempt = new Attempt(c, random(level, c.x, c.z, 1), level.getGameTime());
			work.attempt.need(level, List.of(c));
		}
		Attempt a = work.attempt;
		if (level.getGameTime() - a.begun > PATIENCE) {
			AncientWarfareCore.LOG.warn("The land around {} did not come in time, no building there", a.chunk);
			end(level, work, territories);
			return;
		}
		if (!a.ready(level)) {
			return;
		}
		long start = System.nanoTime();
		try {
			if (a.site == null) {
				a.site = choose(level, territories, a, work.statistics);
				if (a.site == null) {
					end(level, work, territories);
				} else {
					BoundingBox b = a.site.area();
					a.need(level, chunks(b));
				}
			} else {
				Site.Refusal why = build(level, territories, a.site, a.random, territories.at(a.chunk.x, a.chunk.z));
				if (why != null) {
					work.statistics.refuse(a.site.candidate, why);
				} else {
					work.statistics.built.merge(a.site.candidate.id().toString(), 1, Integer::sum);
				}
				end(level, work, territories);
			}
		}
		catch (IOException | RuntimeException e) { // one broken file must not stop the others, nor the server
			AncientWarfareCore.LOG.error("No building in {}{}", a.chunk, a.site == null ? "" : ", it should have been " + a.site.candidate.id(), e);
			end(level, work, territories);
		}
		work.statistics.slowest = Math.max(work.statistics.slowest, System.nanoTime() - start);
	}

	/** The first of them where no town can come any more. Only some are looked at, because this is asked every tick. */
	private static long next(Territories territories, Towns towns) {
		int looked = 0;
		for (var it = territories.chosen.iterator(); it.hasNext() && looked < 16; looked++) {
			long c = it.nextLong();
			if (!towns.undecided(c)) {
				return c;
			}
		}
		return ChunkPos.INVALID_CHUNK_POS;
	}

	public static List<ChunkPos> chunks(BoundingBox b) {
		return ChunkPos.rangeClosed(new ChunkPos(b.minX() >> 4, b.minZ() >> 4), new ChunkPos(b.maxX() >> 4, b.maxZ() >> 4)).toList();
	}

	private static void end(ServerLevel level, Work work, Territories territories) {
		territories.chosen.remove(work.attempt.chunk.toLong());
		territories.setDirty();
		work.attempt.release(level);
		work.attempt = null;
	}

	private static RandomSource random(ServerLevel level, int x, int z, int what) {
		return RandomSource.create(level.getSeed() + what * 0x9E3779B97F4A7C15L ^ x * 341873128712L + z * 132897987541L);
	}

	private static boolean dice(ServerLevel level, Territories territories, int x, int z) {
		BlockPos spawn = level.getSharedSpawnPos();
		if (Mth.square(x * 16.0D - spawn.getX()) + Mth.square(z * 16.0D - spawn.getZ()) < Mth.square((double) AWStructureConfig.SPAWN_PROTECTION.get())) {
			return false;
		}
		Towns.of(level).offer(level, x, z);
		Territory t = single() ? territories.claim(level, x, z) : null;
		return t != null && random(level, x, z, 0).nextFloat() < AWStructureConfig.GENERATION_CHANCE.get() * TerritoryTypes.get(t.name).chance() * LibraryConfig.territory(t.name);
	}

	// ---- one building

	/** Everything but the surroundings. */
	@Nullable
	private static Site choose(ServerLevel level, Territories territories, Attempt a, Statistics statistics) throws IOException {
		int x = a.chunk.getMinBlockX() + a.random.nextInt(16);
		int z = a.chunk.getMinBlockZ() + a.random.nextInt(16);
		int y = Ground.top(level, x, z, false) + 1;
		Territory territory = territories.at(a.chunk.x, a.chunk.z);
		if (y <= level.getMinBuildHeight() || territory == null) {
			statistics.nothing++;
			return null;
		}
		Rotation rotation = Rotation.getRandom(a.random);
		Map<String, Double> nearest = new HashMap<>();
		for (Map.Entry<String, BoundingBox> e : standing(level)) {
			nearest.merge(e.getKey(), distance(e.getValue(), x, z), Math::min);
		}
		List<Catalog.Candidate> possible = new ArrayList<>();
		for (Catalog.Candidate c : Catalog.get().candidates(territory.name, level.dimension().location(), Ground.biome(level, x, z))) {
			Site.Refusal why = refuse(level, territories, territory, c, x, z, nearest.getOrDefault(c.id().toString(), Double.MAX_VALUE));
			try {
				why = why == null && !Site.suits(level, c, x, y, z, rotation) ? Site.Refusal.WRONG_GROUND : why;
			}
			catch (IOException e) {
				AncientWarfareCore.LOG.error("Building {} cannot be read: {}", c.id(), e.getMessage());
				continue;
			}
			if (why == null) {
				possible.add(c);
			} else {
				statistics.refuse(c, why);
			}
		}
		Catalog.Candidate chosen = Territories.pick(possible, c -> weight(territory, c, x, z), a.random);
		if (chosen == null) {
			statistics.nothing++;
			return null;
		}
		return Site.at(level, chosen, x, y, z, rotation);
	}

	/** What costs much stands in the middle of a territory. */
	private static int weight(Territory t, Catalog.Candidate c, int x, int z) {
		int weight = c.weight();
		if (c.settings().value() <= 50) {
			return weight;
		}
		return Math.max(0, (int) (weight - (Mth.square(t.centerX() - x) + Mth.square(t.centerZ() - z)) / TerritoryTypes.get(t.name).farthestSqr() * weight));
	}

	@Nullable
	private static Site.Refusal refuse(ServerLevel level, Territories territories, Territory territory, Catalog.Candidate c, int x, int z, double same) {
		WorldgenSettings s = c.settings();
		if (s.unique() && territories.stands(c.id().toString())) {
			return Site.Refusal.ONLY_ONE;
		}
		double far = spawnDistance(s);
		if (far > 0 && level.getSharedSpawnPos().distToCenterSqr(x, level.getSharedSpawnPos().getY(), z) <= far * far) {
			return Site.Refusal.TOO_CLOSE_TO_SPAWN;
		}
		return s.value() > territory.left() ? Site.Refusal.NO_BUDGET : same < s.sameDistance() ? Site.Refusal.SAME_NEARBY : null;
	}

	/** The farthest that its own setting or one of the mods it was made with asks for. */
	static double spawnDistance(WorldgenSettings s) {
		int far = s.spawnDistance();
		for (String line : AWStructureConfig.MOD_DISTANCE.get()) {
			String[] parts = line.split("=", 2);
			if (parts.length == 2 && s.mods().contains(parts[0].trim())) {
				far = Math.max(far, Integer.parseInt(parts[1].trim()));
			}
		}
		return far;
	}

	/** Those that stand and those that are being built. */
	public static List<Map.Entry<String, BoundingBox>> standing(ServerLevel level) {
		List<Map.Entry<String, BoundingBox>> out = new ArrayList<>(BuildJobs.of(level).wildBoxes());
		StructureRecords.of(level).entries().forEach(e -> out.add(Map.entry(e.building.toString(), e.box)));
		return out;
	}

	private static double distance(BoundingBox b, int x, int z) {
		return Math.sqrt(Mth.square((b.minX() + b.maxX()) / 2.0D - x) + Mth.square((b.minZ() + b.maxZ()) / 2.0D - z));
	}

	/** Not into another one, and rather close to one or far from it than somewhere in between, so that buildings stand in groups. */
	private static boolean crowded(ServerLevel level, Site site, RandomSource random) {
		BoundingBox b = site.box();
		int border = site.candidate.settings().border();
		BoundingBox wide = new BoundingBox(b.minX() - border, b.minY(), b.minZ() - border, b.maxX() + border, b.maxY(), b.maxZ() + border);
		double farthest = 0.0D;
		for (Map.Entry<String, BoundingBox> e : standing(level)) {
			if (wide.intersects(e.getValue())) {
				return true;
			}
			double d = distance(e.getValue(), (b.minX() + b.maxX()) / 2, (b.minZ() + b.maxZ()) / 2);
			if (d < CLUSTER && d > farthest) {
				farthest = d;
			}
		}
		for (ChunkPos c : chunks(wide)) { // villages and temples of the game and of other mods
			for (StructureStart start : level.structureManager().startsForStructure(c, s -> true)) {
				if (start.getPieces().stream().anyMatch(p -> p.getBoundingBox().intersects(wide))) {
					return true;
				}
			}
		}
		return farthest > 30.0D && random.nextFloat() * (CLUSTER - farthest) > 30.0D;
	}

	/** @param territory who pays for it; null if nobody does. @return why not, or null if it is on its way */
	@Nullable
	static Site.Refusal build(ServerLevel level, Territories territories, Site site, RandomSource random, @Nullable Territory territory) throws IOException {
		Site.Refusal why = site.examine(level, random);
		if (why != null) {
			return why;
		}
		if (crowded(level, site, random)) {
			return Site.Refusal.OTHER_BUILDING;
		}
		BuildPlan plan = new BuildPlan(level, site.candidate.building(), site.spot());
		plan.flood(site.flood(), site.floodTop());
		plan.peek(level); // reads the file; if it is broken, nothing has been changed yet
		site.prepare(level);
		BuildJobs.of(level).addWild(level, plan);
		territories.built(territory, site.candidate.id().toString(), site.candidate.settings().value(), site.candidate.settings().unique());
		return null;
	}

	/** For the command and for tests: at once, if the surroundings are loaded. */
	@Nullable
	public static Site.Refusal force(ServerLevel level, Catalog.Candidate c, BlockPos at, Rotation rotation) throws IOException {
		Site site = Site.at(level, c, at.getX(), Ground.top(level, at.getX(), at.getZ(), false) + 1, at.getZ(), rotation);
		if (!Site.suits(level, c, at.getX(), site.spot().entrance().getY(), at.getZ(), rotation)) {
			return Site.Refusal.WRONG_GROUND;
		}
		return build(level, Territories.of(level), site, random(level, at.getX(), at.getZ(), 2), Territories.of(level).at(at.getX() >> 4, at.getZ() >> 4));
	}

	/** Called when a building that came by itself stands. */
	public static void finished(ServerLevel level, BuildPlan plan) {
		BoundingBox b = plan.box();
		WorldgenSettings s = plan.building.worldgenSettings();
		AncientWarfareCore.LOG.info("{} stands at {} {} {} in {}", plan.building.id(), plan.spot.entrance().getX(), plan.spot.entrance().getY(), plan.spot.entrance().getZ(), level.dimension().location());
		Holder<Biome> biome = s.biome().isEmpty() ? null : BiomeChange.find(level, s.biome());
		if (biome != null) {
			BiomeChange.apply(level, b, biome);
		}
		if (s.terrain() != WorldgenSettings.Terrain.GROUND || s.keepTerrain()) {
			return;
		}
		for (int x = b.minX() - s.border(); x <= b.maxX() + s.border(); x++) {
			for (int z = b.minZ() - s.border(); z <= b.maxZ() + s.border(); z++) {
				snow(level, x, z);
			}
		}
	}

	/** On whatever has been put there, where it is cold enough. */
	public static void snow(ServerLevel level, int x, int z) {
		BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
		if (level.getBiome(top).value().shouldSnow(level, top)) {
			Ground.set(level, top, net.minecraft.world.level.block.Blocks.SNOW.defaultBlockState());
		}
	}
}
