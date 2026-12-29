package net.shadowmage.ancientwarfare.structure.encounter;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Finds the spawners that matter. Loaded spawners sit in a map by chunk and cost nothing while no player is near. Every few ticks the chunks
 * around each player are searched, and those that are due join a queue which is worked off within a budget per tick.
 */
public final class SpawnerScheduler {
	private static final Map<ServerLevel, SpawnerScheduler> LEVELS = new WeakHashMap<>();

	private final Long2ObjectMap<Set<AdvancedSpawnerBlockEntity>> chunks = new Long2ObjectOpenHashMap<>();
	private final Set<AdvancedSpawnerBlockEntity> queued = new LinkedHashSet<>();
	private final ArrayDeque<AdvancedSpawnerBlockEntity> queue = new ArrayDeque<>();
	private int maxRange;
	private int count;

	private SpawnerScheduler() {}

	private static SpawnerScheduler of(ServerLevel level) {
		return LEVELS.computeIfAbsent(level, l -> new SpawnerScheduler());
	}

	static void add(ServerLevel level, AdvancedSpawnerBlockEntity spawner) {
		SpawnerScheduler s = of(level);
		if (s.chunks.computeIfAbsent(ChunkPos.asLong(spawner.getBlockPos()), c -> new LinkedHashSet<>()).add(spawner)) {
			s.count++;
		}
		s.maxRange = Math.max(s.maxRange, spawner.range());
	}

	static void remove(ServerLevel level, AdvancedSpawnerBlockEntity spawner) {
		SpawnerScheduler s = LEVELS.get(level);
		if (s == null) {
			return;
		}
		long key = ChunkPos.asLong(spawner.getBlockPos());
		Set<AdvancedSpawnerBlockEntity> chunk = s.chunks.get(key);
		if (chunk != null && chunk.remove(spawner)) {
			s.count--;
			if (chunk.isEmpty()) {
				s.chunks.remove(key);
			}
		}
	}

	public static void clear() {
		LEVELS.clear();
	}

	/** Loaded spawners and how many are waiting for their turn. */
	public static int[] stats(ServerLevel level) {
		SpawnerScheduler s = LEVELS.get(level);
		return s == null ? new int[2] : new int[] {s.count, s.queue.size()};
	}

	/** Loaded spawners inside a box. */
	public static List<AdvancedSpawnerBlockEntity> inside(ServerLevel level, BoundingBox box) {
		SpawnerScheduler s = LEVELS.get(level);
		List<AdvancedSpawnerBlockEntity> out = new ArrayList<>();
		if (s != null) {
			for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
				for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
					Set<AdvancedSpawnerBlockEntity> chunk = s.chunks.get(ChunkPos.asLong(x, z));
					if (chunk != null) {
						chunk.stream().filter(b -> box.isInside(b.getBlockPos())).forEach(out::add);
					}
				}
			}
		}
		return out;
	}

	public static void tick(ServerLevel level) {
		SpawnerScheduler s = LEVELS.get(level);
		if (s != null && s.count > 0) {
			s.run(level);
		}
	}

	private void run(ServerLevel level) {
		long now = level.getGameTime();
		if (now % AWStructureConfig.SPAWNER_INTERVAL.get() == 0) {
			search(level, now);
		}
		int checks = AWStructureConfig.SPAWNER_CHECKS.get();
		int spawns = AWStructureConfig.SPAWNER_SPAWNS.get();
		while (checks > 0 && spawns > 0 && !queue.isEmpty()) {
			AdvancedSpawnerBlockEntity spawner = queue.poll();
			queued.remove(spawner);
			if (!spawner.isRemoved() && spawner.due(now) && level.isPositionEntityTicking(spawner.getBlockPos())) {
				checks--;
				spawns -= spawner.activate(level, now);
			}
		}
	}

	private void search(ServerLevel level, long now) {
		for (ServerPlayer player : level.players()) {
			if (!player.isAlive()) {
				continue;
			}
			int px = player.getBlockX();
			int pz = player.getBlockZ();
			for (int x = px - maxRange - 2 >> 4; x <= px + maxRange + 2 >> 4; x++) {
				for (int z = pz - maxRange - 2 >> 4; z <= pz + maxRange + 2 >> 4; z++) {
					Set<AdvancedSpawnerBlockEntity> chunk = chunks.get(ChunkPos.asLong(x, z));
					if (chunk == null) {
						continue;
					}
					for (AdvancedSpawnerBlockEntity spawner : chunk) {
						int range = spawner.range() + 2;
						if (spawner.due(now) && Math.abs(spawner.getBlockPos().getX() - px) <= range && Math.abs(spawner.getBlockPos().getZ() - pz) <= range
								&& Math.abs(spawner.getBlockPos().getY() - player.getBlockY()) <= range + 2 && queued.add(spawner)) {
							queue.add(spawner);
						}
					}
				}
			}
		}
	}
}
