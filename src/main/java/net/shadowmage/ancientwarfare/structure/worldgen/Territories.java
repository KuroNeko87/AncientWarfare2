package net.shadowmage.ancientwarfare.structure.worldgen;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongFunction;
import java.util.function.ToIntFunction;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.saveddata.SavedData;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;

/**
 * Who has which part of a dimension, how much is built there, and which chunks are still to be looked at. A territory grows from the first chunk
 * of nobody that somebody comes to, over neighbouring chunks with biomes it has buildings for.
 */
public class Territories extends SavedData {
	private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	public static final class Territory {
		public final int id;
		public final String name;
		private int used;
		private final LongArrayList chunks = new LongArrayList();
		private double sumX;
		private double sumZ;

		private Territory(int id, String name) {
			this.id = id;
			this.name = name;
		}

		private void add(long chunk) {
			chunks.add(chunk);
			sumX += middle(ChunkPos.getX(chunk));
			sumZ += middle(ChunkPos.getZ(chunk));
		}

		public int size() {
			return chunks.size();
		}

		public double centerX() {
			return sumX / chunks.size();
		}

		public double centerZ() {
			return sumZ / chunks.size();
		}

		public int used() {
			return used;
		}

		/** What may still be built. */
		public int left() {
			return (int) (TerritoryTypes.get(name).value() * AWStructureConfig.CLUSTER_VALUE.get() * chunks.size()) - used;
		}
	}

	private final Map<Integer, Territory> territories = new HashMap<>();
	private final Long2ObjectMap<Territory> owners = new Long2ObjectOpenHashMap<>();
	private int next = 1;
	/** Buildings of which there is only one. */
	private final Set<String> uniques = new HashSet<>();
	/** New chunks nobody has thrown the dice for yet. */
	final LongLinkedOpenHashSet fresh = new LongLinkedOpenHashSet();
	/** Chunks where a building shall come. */
	final LongLinkedOpenHashSet chosen = new LongLinkedOpenHashSet();
	/** Chunks that were only made because a building needed to know its surroundings. They count as new when somebody comes. */
	final LongOpenHashSet later = new LongOpenHashSet();

	public static Territories of(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(new Factory<>(Territories::new, Territories::read), "ancientwarfare_territories");
	}

	public Territories() {}

	public static Territories read(CompoundTag tag, HolderLookup.Provider registries) {
		Territories t = new Territories();
		t.next = Math.max(1, tag.getInt("next"));
		for (Tag e : tag.getList("territories", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) e;
			Territory one = new Territory(c.getInt("id"), c.getString("name"));
			one.used = c.getInt("used");
			for (long chunk : c.getLongArray("chunks")) {
				one.add(chunk);
				t.owners.put(chunk, one);
			}
			if (one.size() > 0) {
				t.territories.put(one.id, one);
			}
		}
		tag.getList("uniques", Tag.TAG_STRING).forEach(u -> t.uniques.add(u.getAsString()));
		for (long c : tag.getLongArray("fresh")) {
			t.fresh.add(c);
		}
		for (long c : tag.getLongArray("chosen")) {
			t.chosen.add(c);
		}
		for (long c : tag.getLongArray("later")) {
			t.later.add(c);
		}
		return t;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putInt("next", next);
		ListTag list = new ListTag();
		for (Territory t : territories.values()) {
			CompoundTag c = new CompoundTag();
			c.putInt("id", t.id);
			c.putString("name", t.name);
			c.putInt("used", t.used);
			c.putLongArray("chunks", t.chunks.toLongArray());
			list.add(c);
		}
		tag.put("territories", list);
		ListTag names = new ListTag();
		uniques.forEach(u -> names.add(StringTag.valueOf(u)));
		tag.put("uniques", names);
		tag.putLongArray("fresh", fresh.toLongArray());
		tag.putLongArray("chosen", chosen.toLongArray());
		tag.putLongArray("later", later.toLongArray());
		return tag;
	}

	private static double middle(int chunk) {
		return chunk * 16 + 8;
	}

	public Collection<Territory> all() {
		return Collections.unmodifiableCollection(territories.values());
	}

	@Nullable
	public Territory at(int chunkX, int chunkZ) {
		return owners.get(ChunkPos.asLong(chunkX, chunkZ));
	}

	public boolean stands(String unique) {
		return uniques.contains(unique);
	}

	public void built(@Nullable Territory where, String building, int value, boolean unique) {
		if (where != null) {
			where.used += value;
		}
		if (unique) {
			uniques.add(building);
		}
		setDirty();
	}

	/** The territory there; a new one if nobody has the chunk. Null in a biome without buildings. */
	@Nullable
	public Territory claim(ServerLevel level, int chunkX, int chunkZ) {
		Catalog catalog = Catalog.get();
		return claim(chunkX, chunkZ, RandomSource.create(level.getSeed() ^ chunkX * 341873128712L ^ chunkZ * 132897987541L ^ 0x41573254L), c -> Ground.biome(level, (int) middle(ChunkPos.getX(c)), (int) middle(ChunkPos.getZ(c))),
				b -> catalog.names(level.dimension(), b), catalog::weight);
	}

	/** @param names the territories a biome can have */
	@Nullable
	public Territory claim(int chunkX, int chunkZ, RandomSource random, LongFunction<Holder<Biome>> biomes, java.util.function.Function<Holder<Biome>, List<String>> names, ToIntFunction<String> weight) {
		long first = ChunkPos.asLong(chunkX, chunkZ);
		Territory owner = owners.get(first);
		if (owner != null) {
			return owner;
		}
		String name = pick(names.apply(biomes.apply(first)), weight, random);
		if (name == null) {
			return null;
		}
		double farthest = TerritoryTypes.get(name).farthestSqr();
		Territory grown = new Territory(next, name);
		LongLinkedOpenHashSet open = new LongLinkedOpenHashSet();
		LongOpenHashSet seen = new LongOpenHashSet();
		open.add(first);
		seen.add(first);
		while (!open.isEmpty()) { // always the chunk nearest to the middle, which moves
			double cx = grown.size() == 0 ? middle(chunkX) : grown.centerX();
			double cz = grown.size() == 0 ? middle(chunkZ) : grown.centerZ();
			long nearest = first;
			double best = Double.MAX_VALUE;
			for (var it = open.iterator(); it.hasNext();) {
				long c = it.nextLong();
				double d = square(middle(ChunkPos.getX(c)) - cx) + square(middle(ChunkPos.getZ(c)) - cz);
				if (d < best) {
					best = d;
					nearest = c;
				}
			}
			open.remove(nearest);
			if (best >= farthest) {
				seen.remove(nearest); // the middle may come nearer
				continue;
			}
			grown.add(nearest);
			for (int[] s : SIDES) {
				int x = ChunkPos.getX(nearest) + s[0];
				int z = ChunkPos.getZ(nearest) + s[1];
				long c = ChunkPos.asLong(x, z);
				if (!owners.containsKey(c) && !seen.contains(c) && square(middle(x) - cx) + square(middle(z) - cz) < 1.1D * farthest && names.apply(biomes.apply(c)).contains(name)) {
					seen.add(c);
					open.add(c);
				}
			}
		}
		if (grown.size() < 3) { // a corner between others goes to one of them
			for (int[] s : SIDES) {
				Territory neighbour = owners.get(ChunkPos.asLong(chunkX + s[0], chunkZ + s[1]));
				if (neighbour != null) {
					for (long c : grown.chunks) {
						neighbour.add(c);
						owners.put(c, neighbour);
					}
					setDirty();
					return neighbour;
				}
			}
		}
		next++;
		territories.put(grown.id, grown);
		grown.chunks.forEach(c -> owners.put(c, grown));
		setDirty();
		return grown;
	}

	private static double square(double d) {
		return d * d;
	}

	@Nullable
	public static <T> T pick(List<T> from, ToIntFunction<T> weight, RandomSource random) {
		long total = from.stream().mapToLong(weight::applyAsInt).sum();
		if (total <= 0) {
			return null;
		}
		long n = total <= Integer.MAX_VALUE ? random.nextInt((int) total) : Math.floorMod(random.nextLong(), total);
		for (T t : from) {
			n -= weight.applyAsInt(t);
			if (n < 0) {
				return t;
			}
		}
		return null;
	}

	/** For the map of the command. */
	public List<Territory> near(int chunkX, int chunkZ, int radius) {
		Set<Territory> out = new java.util.LinkedHashSet<>();
		for (int x = chunkX - radius; x <= chunkX + radius; x++) {
			for (int z = chunkZ - radius; z <= chunkZ + radius; z++) {
				Territory t = at(x, z);
				if (t != null) {
					out.add(t);
				}
			}
		}
		return new ArrayList<>(out);
	}
}
