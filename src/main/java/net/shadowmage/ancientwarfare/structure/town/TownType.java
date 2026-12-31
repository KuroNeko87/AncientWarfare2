package net.shadowmage.ancientwarfare.structure.town;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;
import net.shadowmage.ancientwarfare.structure.worldgen.WorldgenSettings;

/**
 * A kind of town, from data/&lt;namespace&gt;/aw_towns/&lt;name&gt;.json: how it is laid out and which buildings stand in it.
 *
 * @param settings where it comes, how often, and what it costs its territory; the same keys as in the part "worldgen" of a building
 * @param minSize what both sides must have at least, in chunks
 * @param maxSize the longest a side gets is one chunk more than this, as in 1.12.2
 * @param blockSize between two streets, in blocks
 * @param plotSize what buildings are lined up to
 * @param margin what is left free beside a building
 * @param outskirts how far the land outside the walls goes, in chunks
 * @param emptyPlots chance of a hundred that a plot for a house stays empty
 * @param villagers of the game, for each chunk
 * @param unique one of these, in the middle
 * @param main each of these once, if there is room
 */
public record TownType(ResourceLocation id, WorldgenSettings settings, int minSize, int maxSize, int blockSize, int plotSize, int margin, int outskirts, int emptyPlots, float villagers,
		List<BlockState> streets, @Nullable ResourceLocation lamp, Walls walls, List<ResourceLocation> unique, List<ResourceLocation> main, List<Choice> houses, List<Choice> decoration, List<Choice> surroundings) {
	/** One of several. */
	public record Choice(ResourceLocation building, int weight) {}

	public enum Style {
		NONE, CORNERS, RANDOM, PATTERN
	}

	public enum Part {
		WALL, CORNER, GATE, LEFT_GATE, RIGHT_GATE
	}

	public record Section(ResourceLocation building, Part part, int weight) {}

	/** @param size how thick, in blocks @param patterns by length in sections; first and last are the corners */
	public record Walls(Style style, int size, Map<String, Section> sections, Map<Integer, List<String>> patterns) {
		static final Walls NONE = new Walls(Style.NONE, 0, Map.of(), Map.of());

		List<Section> parts(Part part) {
			return sections.values().stream().filter(s -> s.part == part).toList();
		}
	}

	private static final Set<String> PLACE = Set.of("territory", "weight", "cluster_value", "set_biome", "prevent_hostile_spawns", "min_distance_from_spawn", "biomes", "excluded_biomes", "dimensions",
			"excluded_dimensions", "legacy_biomes", "legacy_excluded_biomes", "legacy_dimensions", "legacy_excluded_dimensions");
	private static final Set<String> KEYS = Set.of(DataFiles.CONDITIONS, "comment", "enabled", "territory", "weight", "cluster_value", "set_biome", "prevent_hostile_spawns", "min_distance_from_spawn", "biomes", "excluded_biomes",
			"dimensions", "excluded_dimensions", "legacy_biomes", "legacy_excluded_biomes", "legacy_dimensions", "legacy_excluded_dimensions", "min_size", "max_size", "block_size", "plot_size", "margin", "outskirts", "empty_plots", "villagers_per_chunk",
			"streets", "lamp", "walls", "unique", "main", "houses", "decoration", "surroundings");


	/** Every building it may have. */
	public Set<ResourceLocation> buildings() {
		Set<ResourceLocation> out = new LinkedHashSet<>(unique);
		out.addAll(main);
		List.of(houses, decoration, surroundings).forEach(l -> l.forEach(c -> out.add(c.building)));
		walls.sections.values().forEach(s -> out.add(s.building));
		if (lamp != null) {
			out.add(lamp);
		}
		return out;
	}

	public static TownType parse(ResourceLocation id, JsonObject json) {
		ReplacementRule.unknownKeys(json, KEYS, "town");
		JsonObject place = new JsonObject();
		json.entrySet().stream().filter(e -> PLACE.contains(e.getKey())).forEach(e -> place.add(e.getKey(), e.getValue()));
		place.addProperty("enabled", GsonHelper.getAsBoolean(json, "enabled", true));
		WorldgenSettings settings = WorldgenSettings.parse(place, "", 0);
		int min = number(json, "min_size", 8, 4, 32);
		int max = number(json, "max_size", 16, min, 32);
		int outskirts = number(json, "outskirts", 0, 0, 8);
		Walls walls = json.has("walls") ? walls(GsonHelper.getAsJsonObject(json, "walls")) : Walls.NONE;
		if (min * 16 - 16 - 2 * outskirts * 16 - 2 * walls.size < 16) {
			throw new JsonParseException("min_size leaves no room for a town within its walls and outskirts");
		}
		List<BlockState> streets = new ArrayList<>();
		for (JsonElement e : GsonHelper.getAsJsonArray(json, "streets", new JsonArray())) {
			try {
				streets.add(BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), e.getAsString(), false).blockState());
			}
			catch (CommandSyntaxException x) {
				throw new JsonParseException("streets: " + x.getMessage());
			}
		}
		if (streets.isEmpty()) {
			streets.add(net.minecraft.world.level.block.Blocks.GRAVEL.defaultBlockState());
		}
		return new TownType(id, settings, min, max, number(json, "block_size", 48, 4, 256), number(json, "plot_size", 3, 1, 64), number(json, "margin", 0, 0, 32), outskirts,
				number(json, "empty_plots", 0, 0, 100), Math.max(0.0F, Math.min(16.0F, GsonHelper.getAsFloat(json, "villagers_per_chunk", 0.0F))), List.copyOf(streets),
				json.has("lamp") ? ResourceLocation.parse(GsonHelper.getAsString(json, "lamp")) : null, walls, ids(json, "unique"), ids(json, "main"),
				choices(json, "houses"), choices(json, "decoration"), choices(json, "surroundings"));
	}

	private static Walls walls(JsonObject json) {
		ReplacementRule.unknownKeys(json, Set.of("comment", "style", "size", "sections", "patterns"), "walls");
		Style style = one(Style.class, GsonHelper.getAsString(json, "style", "random"), "style");
		Map<String, Section> sections = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(json, "sections", new JsonObject()).entrySet()) {
			JsonObject s = GsonHelper.convertToJsonObject(e.getValue(), e.getKey());
			ReplacementRule.unknownKeys(s, Set.of("building", "part", "weight"), "sections");
			sections.put(e.getKey(), new Section(ResourceLocation.parse(GsonHelper.getAsString(s, "building")), one(Part.class, GsonHelper.getAsString(s, "part", "wall"), "part"), number(s, "weight", 1, 0, 1_000_000)));
		}
		Map<Integer, List<String>> patterns = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(json, "patterns", new JsonObject()).entrySet()) {
			List<String> pattern = List.of(GsonHelper.convertToString(e.getValue(), e.getKey()).trim().split("\\s+"));
			int length;
			try {
				length = Integer.parseInt(e.getKey());
			}
			catch (NumberFormatException x) {
				throw new JsonParseException("patterns are named by their length, not \"" + e.getKey() + "\"");
			}
			if (pattern.size() != length) {
				throw new JsonParseException("the pattern for " + length + " sections has " + pattern.size());
			}
			for (String s : pattern) {
				if (!sections.containsKey(s)) {
					throw new JsonParseException("the pattern for " + length + " sections names " + s + ", which is not one of the sections");
				}
			}
			patterns.put(length, pattern);
		}
		return new Walls(style, style == Style.NONE ? 0 : number(json, "size", 16, 1, 16), java.util.Collections.unmodifiableMap(sections), Map.copyOf(patterns));
	}

	private static <E extends Enum<E>> E one(Class<E> of, String name, String what) {
		try {
			return Enum.valueOf(of, name.toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException e) {
			throw new JsonParseException(what + " must be one of " + java.util.Arrays.toString(of.getEnumConstants()).toLowerCase(Locale.ROOT));
		}
	}

	private static int number(JsonObject json, String key, int usual, int min, int max) {
		int n = GsonHelper.getAsInt(json, key, usual);
		if (n < min || n > max) {
			throw new JsonParseException(key + " must be " + min + " to " + max);
		}
		return n;
	}

	private static List<ResourceLocation> ids(JsonObject json, String key) {
		List<ResourceLocation> out = new ArrayList<>();
		GsonHelper.getAsJsonArray(json, key, new JsonArray()).forEach(e -> out.add(ResourceLocation.parse(e.getAsString())));
		return List.copyOf(out);
	}

	private static List<Choice> choices(JsonObject json, String key) {
		List<Choice> out = new ArrayList<>();
		GsonHelper.getAsJsonObject(json, key, new JsonObject()).entrySet().forEach(e -> {
			int weight = GsonHelper.convertToInt(e.getValue(), e.getKey());
			if (weight < 0 || weight > 1000) {
				throw new JsonParseException(key + ": weights must be 0 to 1000");
			}
			out.add(new Choice(ResourceLocation.parse(e.getKey()), weight));
		});
		return List.copyOf(out);
	}
}
