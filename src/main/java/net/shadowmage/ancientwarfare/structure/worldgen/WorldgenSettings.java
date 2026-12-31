package net.shadowmage.ancientwarfare.structure.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.biome.Biome;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;

/**
 * Where a building comes into the world by itself: the part "worldgen" of its file. The converter writes the names 1.12.2 used for biomes and
 * dimensions ("legacy_...") as they were; the biomes are looked up in the tags ancientwarfare:legacy/&lt;mod&gt;/&lt;biome&gt;.
 *
 * @param value what it takes from the budget of its territory
 * @param sameDistance blocks to the next of the same kind
 * @param leveling how much higher the ground around it may be
 * @param fill how much lower
 * @param keepTerrain the ground is not touched, and what the file leaves out stays as it is
 */
public record WorldgenSettings(boolean enabled, Terrain terrain, String territory, int weight, int value, int sameDistance, boolean unique, int border, int leveling, int fill,
		int minHeight, int maxHeight, int minWater, int maxWater, int minDepth, int maxDepth, int minCover, int flyingHeight, boolean keepTerrain, int spawnDistance, List<String> mods,
		boolean swapBlocks, boolean noHostileSpawns, String biome, boolean everywhere, List<Matcher> biomes, List<Matcher> notBiomes, List<ResourceLocation> dimensions, List<ResourceLocation> notDimensions) {
	public enum Terrain {
		GROUND, UNDERGROUND, SKY, WATER, UNDERWATER, HARBOR, ISLAND, LAVA
	}

	private static final Set<String> KEYS = Set.of("comment", "enabled", "terrain", "territory", "weight", "cluster_value", "min_duplicate_distance", "unique", "border", "leveling", "fill", "min_height",
			"max_height", "min_water_depth", "max_water_depth", "min_depth", "max_depth", "min_cover", "flying_height", "keep_terrain", "min_distance_from_spawn", "mods", "swap_biome_blocks", "prevent_hostile_spawns",
			"set_biome", "biomes", "excluded_biomes", "dimensions", "excluded_dimensions", "legacy_biomes", "legacy_excluded_biomes", "legacy_biome_groups", "legacy_dimensions", "legacy_excluded_dimensions");

	/** One line of a list of biomes: an id or a #tag. */
	public record Matcher(ResourceLocation id, boolean tag) {
		public static Matcher parse(String line) {
			return line.startsWith("#") ? new Matcher(ResourceLocation.parse(line.substring(1)), true) : new Matcher(ResourceLocation.parse(line), false);
		}

		public boolean fits(Holder<Biome> biome) {
			return tag ? biome.is(TagKey.create(Registries.BIOME, id)) : biome.is(id);
		}
	}

	/** @param fill from the foundation of the building, for files that do not say it here */
	public static WorldgenSettings parse(JsonObject json, String faction, int fill) {
		ReplacementRule.unknownKeys(json, KEYS, "worldgen");
		Terrain terrain;
		try {
			terrain = Terrain.valueOf(GsonHelper.getAsString(json, "terrain", "ground").toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException e) {
			throw new JsonParseException("terrain must be one of " + java.util.Arrays.toString(Terrain.values()).toLowerCase(Locale.ROOT));
		}
		List<Matcher> yes = biomes(json, "biomes", "legacy_biomes");
		List<Matcher> no = biomes(json, "excluded_biomes", "legacy_excluded_biomes");
		List<ResourceLocation> in = dimensions(json, "dimensions", "legacy_dimensions");
		List<ResourceLocation> out = dimensions(json, "excluded_dimensions", "legacy_excluded_dimensions");
		if (in.isEmpty() && out.isEmpty()) {
			in = List.of(ResourceLocation.withDefaultNamespace("overworld"));
		}
		List<String> mods = new ArrayList<>();
		GsonHelper.getAsJsonArray(json, "mods", new JsonArray()).forEach(m -> mods.add(m.getAsString()));
		return new WorldgenSettings(GsonHelper.getAsBoolean(json, "enabled", false), terrain, GsonHelper.getAsString(json, "territory", faction).toLowerCase(Locale.ROOT).trim(),
				number(json, "weight", 1, 0, 1_000_000), number(json, "cluster_value", 1, 0, 1_000_000), number(json, "min_duplicate_distance", 1, 0, 1_000_000), GsonHelper.getAsBoolean(json, "unique", false),
				number(json, "border", 0, 0, 64), number(json, "leveling", 0, 0, 384), number(json, "fill", fill, 0, 384), number(json, "min_height", -2048, -2048, 2048), number(json, "max_height", 2048, -2048, 2048),
				number(json, "min_water_depth", 0, 0, 384), number(json, "max_water_depth", 0, 0, 384), number(json, "min_depth", 0, 0, 384), number(json, "max_depth", 0, 0, 384), number(json, "min_cover", 0, 0, 384),
				number(json, "flying_height", 0, 0, 384), GsonHelper.getAsBoolean(json, "keep_terrain", false), number(json, "min_distance_from_spawn", 0, 0, 30_000_000), List.copyOf(mods),
				GsonHelper.getAsBoolean(json, "swap_biome_blocks", false), GsonHelper.getAsBoolean(json, "prevent_hostile_spawns", false), GsonHelper.getAsString(json, "set_biome", ""),
				yes.isEmpty() && (json.has("excluded_biomes") || json.has("legacy_excluded_biomes")), yes, no, in, out);
	}

	private static int number(JsonObject json, String key, int usual, int min, int max) {
		int n = GsonHelper.getAsInt(json, key, usual);
		if (n < min || n > max) {
			throw new JsonParseException(key + " must be " + min + " to " + max);
		}
		return n;
	}

	private static List<Matcher> biomes(JsonObject json, String key, String legacy) {
		List<Matcher> out = new ArrayList<>();
		GsonHelper.getAsJsonArray(json, key, new JsonArray()).forEach(e -> out.add(Matcher.parse(e.getAsString())));
		GsonHelper.getAsJsonArray(json, legacy, new JsonArray()).forEach(e -> {
			ResourceLocation old = ResourceLocation.tryParse(e.getAsString().trim().toLowerCase(Locale.ROOT));
			if (old != null) { // one of 1.12.2's lists names "byg:minecraft:swampland"
				out.add(new Matcher(ResourceLocation.fromNamespaceAndPath(AncientWarfareCore.MOD_ID, "legacy/" + old.getNamespace() + "/" + old.getPath()), true));
				out.add(new Matcher(old, false));
			}
		});
		return List.copyOf(out);
	}

	private static List<ResourceLocation> dimensions(JsonObject json, String key, String legacy) {
		List<ResourceLocation> out = new ArrayList<>();
		GsonHelper.getAsJsonArray(json, key, new JsonArray()).forEach(e -> out.add(ResourceLocation.parse(e.getAsString())));
		GsonHelper.getAsJsonArray(json, legacy, new JsonArray()).forEach(e -> {
			switch (e.getAsString().trim()) {
				case "0" -> out.add(ResourceLocation.withDefaultNamespace("overworld"));
				case "-1" -> out.add(ResourceLocation.withDefaultNamespace("the_nether"));
				case "1" -> out.add(ResourceLocation.withDefaultNamespace("the_end"));
				default -> {}
			}
		});
		return List.copyOf(out);
	}

	/** In a list, or not in the list of exceptions, which may be empty. A building that has neither list goes nowhere, as in 1.12.2. */
	public boolean fits(Holder<Biome> biome) {
		return biomes.isEmpty() ? everywhere && notBiomes.stream().noneMatch(m -> m.fits(biome)) : biomes.stream().anyMatch(m -> m.fits(biome)) && notBiomes.stream().noneMatch(m -> m.fits(biome));
	}

	public boolean fits(ResourceLocation dimension) {
		return dimensions.isEmpty() ? !notDimensions.contains(dimension) : dimensions.contains(dimension);
	}
}
