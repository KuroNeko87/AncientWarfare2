package net.shadowmage.ancientwarfare.core.replace;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.neoforged.fml.ModList;
import org.apache.maven.artifact.versioning.InvalidVersionSpecificationException;
import org.apache.maven.artifact.versioning.VersionRange;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** One datapack rule. The file format is documented in docs/datapack-reference.md. */
public record ReplacementRule(String source, int priority, ReplacementType type, String original, Pattern pattern, Map<String, String> originalProperties,
		boolean whenPresent, Conditions when, List<Option> options, @Nullable Option fallback, boolean perBlock, boolean pickFirst, boolean discardContents) {

	private static final Set<String> KEYS = Set.of("original", "type", "original_properties", "when_present", "when", "replacements", "fallback", "per", "pick",
			"contents", "priority", "comment");
	private static final Set<String> OPTION_KEYS = Set.of("id", "block", "item", "entity", "weight", "required_mod", "required_mods", "properties", "property_map",
			"feature", "extra", "any_facing", "faction", "comment");

	/** One possible replacement. {@code extra} are further blocks it needs, with x pointing right of its facing. {@code faction}: whom one of our people belongs to. */
	public record Option(ResourceLocation id, int weight, Map<String, VersionRange> mods, Map<String, String> properties,
			Map<String, Map<String, Map<String, String>>> propertyMap, String feature, List<Extra> extra, boolean anyFacing, String faction) {

		boolean modsLoaded() {
			return mods.entrySet().stream().allMatch(e -> ModList.get().getModContainerById(e.getKey())
					.map(m -> e.getValue().containsVersion(m.getModInfo().getVersion())).orElse(false));
		}
	}

	public record Extra(Vec3i offset, @Nullable ResourceLocation block, Map<String, String> properties) {}

	/** Empty lists match everything. Names may use * as a wildcard. */
	public record Conditions(List<String> structures, List<String> categories, List<String> factions, List<String> biomes, List<String> dimensions,
			List<String> difficulties, int minTier, int maxTier) {
		private static final Set<String> KEYS = Set.of("structures", "categories", "factions", "biomes", "dimensions", "difficulties", "min_tier", "max_tier");

		static Conditions fromJson(JsonObject json) {
			unknownKeys(json, KEYS, "when");
			return new Conditions(strings(json, "structures"), strings(json, "categories"), strings(json, "factions"), strings(json, "biomes"),
					strings(json, "dimensions"), strings(json, "difficulties"), GsonHelper.getAsInt(json, "min_tier", Integer.MIN_VALUE),
					GsonHelper.getAsInt(json, "max_tier", Integer.MAX_VALUE));
		}

		boolean test(ReplacementContext c) {
			return any(structures, String.valueOf(c.structure())) && any(categories, c.category()) && any(factions, c.faction())
					&& (biomes.isEmpty() || biomes.stream().anyMatch(c::biomeMatches)) && any(dimensions, String.valueOf(c.dimension()))
					&& any(difficulties, c.difficulty()) && c.tier() >= minTier && c.tier() <= maxTier;
		}

		private static boolean any(List<String> wanted, String value) {
			return wanted.isEmpty() || wanted.stream().anyMatch(w -> glob(w).matcher(value).matches());
		}
	}

	public boolean matches(ResourceLocation id, Map<String, String> properties) {
		return pattern.matcher(id.toString()).matches() && properties.entrySet().containsAll(originalProperties.entrySet());
	}

	public static Pattern glob(String text) {
		StringBuilder out = new StringBuilder();
		for (String part : text.split("\\*", -1)) {
			out.append(out.isEmpty() ? "" : ".*").append(part.isEmpty() ? "(?:)" : Pattern.quote(part));
		}
		return Pattern.compile(out.toString());
	}

	/** A file is one rule, or {"priority": n, "rules": [...]}. */
	public static List<ReplacementRule> parseFile(ResourceLocation file, JsonElement json) {
		JsonObject root = GsonHelper.convertToJsonObject(json, "replacement file");
		if (!root.has("rules")) {
			return List.of(fromJson(file.toString(), 0, root));
		}
		unknownKeys(root, Set.of("rules", "priority", "comment", DataFiles.CONDITIONS), "file");
		int priority = GsonHelper.getAsInt(root, "priority", 0);
		List<ReplacementRule> out = new ArrayList<>();
		JsonArray rules = GsonHelper.getAsJsonArray(root, "rules");
		for (int i = 0; i < rules.size(); i++) {
			try {
				out.add(fromJson(file + "#" + i, priority, GsonHelper.convertToJsonObject(rules.get(i), "rule")));
			}
			catch (RuntimeException e) {
				throw new JsonParseException("rule " + i + ": " + e.getMessage(), e);
			}
		}
		return out;
	}

	private static ReplacementRule fromJson(String source, int defaultPriority, JsonObject json) {
		if (json.has(DataFiles.CONDITIONS)) {
			json = json.deepCopy();
			json.remove(DataFiles.CONDITIONS); // already handled by the loader
		}
		unknownKeys(json, KEYS, "rule");
		ReplacementType type = ReplacementType.byKey(GsonHelper.getAsString(json, "type"));
		String original = GsonHelper.getAsString(json, "original");
		if (!original.contains("*") && ResourceLocation.tryParse(original) == null) {
			throw new JsonParseException("original '" + original + "' is not a valid id");
		}
		List<Option> options = new ArrayList<>();
		for (JsonElement e : GsonHelper.getAsJsonArray(json, "replacements", new JsonArray())) {
			options.add(option(e));
		}
		Option fallback = null;
		if (!json.has("fallback")) {
			throw new JsonParseException("needs a fallback; use \"none\" to leave the place empty on purpose");
		}
		if (!(json.get("fallback") instanceof JsonPrimitive p && p.getAsString().equals("none"))) {
			fallback = option(json.get("fallback"));
		}
		return new ReplacementRule(source, GsonHelper.getAsInt(json, "priority", defaultPriority), type, original, glob(original),
				stringMap(GsonHelper.getAsJsonObject(json, "original_properties", new JsonObject())), GsonHelper.getAsBoolean(json, "when_present", false),
				Conditions.fromJson(GsonHelper.getAsJsonObject(json, "when", new JsonObject())), List.copyOf(options), fallback,
				choice(json, "per", "structure", "block"), choice(json, "pick", "weighted", "first"), choice(json, "contents", "keep_items", "discard"));
	}

	private static boolean choice(JsonObject json, String key, String normal, String other) {
		String value = GsonHelper.getAsString(json, key, normal);
		if (!value.equals(normal) && !value.equals(other)) {
			throw new JsonParseException(key + " must be " + normal + " or " + other);
		}
		return value.equals(other);
	}

	private static Option option(JsonElement element) {
		if (element.isJsonPrimitive()) {
			return new Option(id(element.getAsString()), 1, Map.of(), Map.of(), Map.of(), "", List.of(), false, "");
		}
		JsonObject json = GsonHelper.convertToJsonObject(element, "replacement");
		unknownKeys(json, OPTION_KEYS, "replacement");
		String name = null;
		for (String key : List.of("id", "block", "item", "entity")) {
			if (json.has(key)) {
				if (name != null) {
					throw new JsonParseException("a replacement needs exactly one of id, block, item or entity");
				}
				name = GsonHelper.getAsString(json, key);
			}
		}
		if (name == null) {
			throw new JsonParseException("a replacement needs an id");
		}
		int weight = GsonHelper.getAsInt(json, "weight", 1);
		if (weight < 1) {
			throw new JsonParseException("weight must be at least 1");
		}
		Map<String, VersionRange> mods = new LinkedHashMap<>();
		if (json.has("required_mod")) {
			mods.put(GsonHelper.getAsString(json, "required_mod"), range("[0,)"));
		}
		GsonHelper.getAsJsonObject(json, "required_mods", new JsonObject()).entrySet().forEach(e -> mods.put(e.getKey(), range(e.getValue().getAsString())));
		Map<String, Map<String, Map<String, String>>> map = new LinkedHashMap<>();
		GsonHelper.getAsJsonObject(json, "property_map", new JsonObject()).entrySet().forEach(e -> {
			Map<String, Map<String, String>> values = new LinkedHashMap<>();
			e.getValue().getAsJsonObject().entrySet().forEach(v -> values.put(v.getKey(), stringMap(v.getValue().getAsJsonObject())));
			map.put(e.getKey(), values);
		});
		List<Extra> extra = new ArrayList<>();
		for (JsonElement e : GsonHelper.getAsJsonArray(json, "extra", new JsonArray())) {
			JsonObject o = e.getAsJsonObject();
			unknownKeys(o, Set.of("offset", "block", "properties"), "extra");
			JsonArray at = GsonHelper.getAsJsonArray(o, "offset");
			extra.add(new Extra(new Vec3i(at.get(0).getAsInt(), at.get(1).getAsInt(), at.get(2).getAsInt()),
					o.has("block") ? id(GsonHelper.getAsString(o, "block")) : null, stringMap(GsonHelper.getAsJsonObject(o, "properties", new JsonObject()))));
		}
		return new Option(id(name), weight, Map.copyOf(mods), stringMap(GsonHelper.getAsJsonObject(json, "properties", new JsonObject())), map,
				GsonHelper.getAsString(json, "feature", ""), List.copyOf(extra), GsonHelper.getAsBoolean(json, "any_facing", false), GsonHelper.getAsString(json, "faction", ""));
	}

	static ResourceLocation id(String text) {
		ResourceLocation id = ResourceLocation.tryParse(text);
		if (id == null) {
			throw new JsonParseException("'" + text + "' is not a valid id");
		}
		return id;
	}

	private static VersionRange range(String text) {
		try {
			return VersionRange.createFromVersionSpec(text);
		}
		catch (InvalidVersionSpecificationException e) {
			throw new JsonParseException("'" + text + "' is not a version range");
		}
	}

	private static Map<String, String> stringMap(JsonObject json) {
		Map<String, String> out = new LinkedHashMap<>();
		json.entrySet().forEach(e -> out.put(e.getKey(), e.getValue().getAsString()));
		return out;
	}

	private static List<String> strings(JsonObject json, String key) {
		List<String> out = new ArrayList<>();
		GsonHelper.getAsJsonArray(json, key, new JsonArray()).forEach(e -> out.add(e.getAsString()));
		return List.copyOf(out);
	}

	/** A misspelt key would otherwise be ignored without anyone noticing. "$schema" is for editors and may stand anywhere. */
	public static void unknownKeys(JsonObject json, Set<String> known, String where) {
		for (String key : json.keySet()) {
			if (!known.contains(key) && !key.equals("$schema")) {
				throw new JsonParseException("unknown key '" + key + "' in " + where);
			}
		}
	}
}
