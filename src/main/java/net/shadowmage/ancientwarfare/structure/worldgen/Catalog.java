package net.shadowmage.ancientwarfare.structure.worldgen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.library.LibraryConfig;

/** Which buildings come into the world by themselves, sorted by territory and biome. Made anew when the datapacks were read again. */
public final class Catalog {
	/** @param weight how often it is chosen, with the frequencies of its pack, times a hundred */
	public record Candidate(BuildingDefinition building, WorldgenSettings settings, int weight) {
		public Candidate(BuildingDefinition building, WorldgenSettings settings) {
			this(building, settings, (int) Math.min(100_000_000L, Math.round(settings.weight() * 100.0D * LibraryConfig.frequency(building.id()))));
		}

		public ResourceLocation id() {
			return building.id();
		}
	}

	@Nullable
	private static Map<ResourceLocation, BuildingDefinition> madeFrom;
	private static Catalog current = new Catalog(Map.of());

	/** By name of the territory. */
	private final Map<String, List<Candidate>> territories = new TreeMap<>();
	private final Map<Key, List<String>> namesByBiome = new HashMap<>();

	private record Key(ResourceLocation dimension, Holder<Biome> biome) {}

	private Catalog(Map<ResourceLocation, BuildingDefinition> buildings) {
		buildings.values().forEach(b -> {
			if (b.worldgen().size() == 0) {
				return;
			}
			try {
				WorldgenSettings s = b.worldgenSettings();
				Candidate c = new Candidate(b, s);
				if (s.enabled() && c.weight > 0) {
					territories.computeIfAbsent(s.territory().isEmpty() ? TerritoryTypes.GENERIC : s.territory(), k -> new ArrayList<>()).add(c);
				}
			}
			catch (RuntimeException e) {
				AncientWarfareCore.LOG.error("Building {} does not come into the world by itself: {}", b.id(), e.getMessage());
			}
		});
	}

	public static synchronized Catalog get() {
		if (madeFrom != Buildings.all()) {
			madeFrom = Buildings.all();
			current = new Catalog(madeFrom);
		}
		return current;
	}

	/** Tags and settings may have changed. Those come from another thread. */
	public static synchronized void clear() {
		madeFrom = null;
		current = new Catalog(Map.of());
	}

	public Map<String, List<Candidate>> territories() {
		return territories;
	}

	public boolean isEmpty() {
		return territories.isEmpty();
	}

	private static boolean allowed(String name) {
		return TerritoryTypes.get(name).enabled() && !AWStructureConfig.DISABLED_TERRITORIES.get().contains(name);
	}

	/** The territories that have a building for this biome. */
	public synchronized List<String> names(ResourceKey<Level> dimension, Holder<Biome> biome) {
		return namesByBiome.computeIfAbsent(new Key(dimension.location(), biome), k -> territories.entrySet().stream()
				.filter(e -> allowed(e.getKey()) && e.getValue().stream().anyMatch(c -> c.settings.fits(k.dimension) && c.settings.fits(biome))).map(Map.Entry::getKey).toList());
	}

	/** The more buildings, the more often. */
	public int weight(String name) {
		int own = territories.getOrDefault(name, List.of()).size();
		int others = name.equals(TerritoryTypes.GENERIC) ? 0 : territories.getOrDefault(TerritoryTypes.GENERIC, List.of()).size();
		return (int) Math.max(TerritoryTypes.get(name).weight() > 0 ? 1 : 0, (own + others) * TerritoryTypes.get(name).weight());
	}

	/** Those of the territory and those that stand anywhere. */
	public List<Candidate> candidates(String territory, ResourceLocation dimension, Holder<Biome> biome) {
		List<Candidate> out = new ArrayList<>();
		for (String name : territory.equals(TerritoryTypes.GENERIC) ? List.of(territory) : List.of(territory, TerritoryTypes.GENERIC)) {
			territories.getOrDefault(name, List.of()).stream().filter(c -> c.settings.fits(dimension) && c.settings.fits(biome)).forEach(out::add);
		}
		return out;
	}
}
