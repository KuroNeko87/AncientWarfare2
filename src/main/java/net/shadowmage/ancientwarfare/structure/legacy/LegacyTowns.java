package net.shadowmage.ancientwarfare.structure.legacy;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.shadowmage.ancientwarfare.structure.building.PackWriter;
import net.shadowmage.ancientwarfare.structure.town.TownType;

/** The town files of 1.12.2 (.awt) become files in aw_towns. Buildings are found by the names their templates had. */
final class LegacyTowns {
	/** Slips in the files that came with 1.12.2: these buildings exist, under the name on the right. */
	private static final Map<String, String> SPELLED = Map.of("EmpireCityWallBallstaeWallTower", "EmpireCityWallBallistaeWallTower", "EmpireCityGenWatchCommandersTower", "EmpireCityGenWatchCommanderTower",
			"EmpireTownStockBarn", "EmpireTownGenStockBarn", "NorskaTownGenCraftsmanGlasWorker", "NorskaTownGenCraftsmanGlassWorker", "SmingolTownGenLargeInvasionForce", "NoggTownGenSmingolLargeInvasionForce");
	private static final Map<String, String> PARTS = Map.of("wall", "wall", "corner", "corner", "gate", "gate", "lgate", "left_gate", "rgate", "right_gate");
	private static final String[] STYLES = {"none", "corners", "random", "pattern"};

	private final Function<String, ResourceLocation> buildings;
	private final LegacyStates states;
	private final Map<String, List<String>> sections = new HashMap<>();
	private final Map<String, String> header = new HashMap<>();
	final TreeSet<String> notes = new TreeSet<>();

	/** @param buildings by the name of the template; null if there is none */
	LegacyTowns(Function<String, ResourceLocation> buildings, LegacyStates states) {
		this.buildings = buildings;
		this.states = states;
	}

	/** @return the id of the town */
	ResourceLocation convert(Path file, Path pack, String namespace, boolean overwrite) throws IOException {
		String name = file.getFileName().toString().replaceAll("(?i)\\.awt$", "");
		read(Files.readString(file, StandardCharsets.UTF_8));
		JsonObject json = json();
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath(namespace, LegacyConverter.cleanName(name));
		try {
			TownType.parse(id, json);
		}
		catch (RuntimeException e) {
			throw new IOException(e.getMessage(), e);
		}
		Path to = pack.resolve("data").resolve(namespace).resolve("aw_towns").resolve(id.getPath() + ".json");
		if (Files.exists(to) && !overwrite) {
			throw new IOException(id.getPath() + ".json exists already");
		}
		PackWriter.text(to, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(json) + "\n");
		PackWriter.meta(pack, "Towns: " + namespace);
		return id;
	}

	private void read(String text) throws IOException {
		String section = null;
		for (String raw : text.split("\\R")) {
			String line = raw.trim();
			if (line.isEmpty() || line.startsWith("#")) {
				continue;
			}
			if (line.toLowerCase(Locale.ROOT).startsWith(":end")) {
				section = null;
			} else if (section == null) {
				if (!line.endsWith(":")) {
					throw new IOException("\"" + line + "\" stands in no section");
				}
				section = line.substring(0, line.length() - 1).toLowerCase(Locale.ROOT);
				sections.put(section, new ArrayList<>());
			} else if (section.equals("header")) {
				String[] p = line.split("=", 2);
				header.put(p[0].trim().toLowerCase(Locale.ROOT), p.length < 2 ? "" : p[1].trim());
			} else {
				sections.get(section).add(line);
			}
		}
		if (!sections.containsKey("header")) {
			throw new IOException("there is no header");
		}
	}

	private String text(String key) {
		return header.getOrDefault(key.toLowerCase(Locale.ROOT), "");
	}

	private int number(String key, int usual, int min, int max) throws IOException {
		String t = text(key);
		try {
			int n = t.isEmpty() ? usual : Integer.parseInt(t);
			if (n < min || n > max) {
				notes.add(key + " " + n + " became " + Math.max(min, Math.min(max, n)));
			}
			return Math.max(min, Math.min(max, n));
		}
		catch (NumberFormatException e) {
			throw new IOException(key + " is no number: " + t);
		}
	}

	@Nullable
	private String building(String old) {
		ResourceLocation id = buildings.apply(old);
		if (id == null && SPELLED.containsKey(old)) {
			id = buildings.apply(SPELLED.get(old));
			notes.add(old + " is a slip for " + SPELLED.get(old));
		}
		if (id == null) {
			notes.add("no building " + old);
		}
		return id == null ? null : id.toString();
	}

	private static JsonArray list(String text) {
		JsonArray out = new JsonArray();
		for (String s : text.split(",")) {
			if (!s.isBlank()) {
				out.add(s.trim());
			}
		}
		return out;
	}

	private JsonObject json() throws IOException {
		JsonObject o = new JsonObject();
		if (!text("territoryName").isEmpty()) {
			o.addProperty("territory", text("territoryName").toLowerCase(Locale.ROOT));
		}
		o.addProperty("weight", number("selectionWeight", 10, 0, 1_000_000));
		o.addProperty("cluster_value", number("clusterValue", 50, 0, 1_000_000));
		o.addProperty("min_size", number("minSize", 3, 4, 32));
		o.addProperty("max_size", number("maxSize", 9, 4, 32));
		o.addProperty("block_size", number("townBlockSize", 24, 4, 256));
		o.addProperty("plot_size", number("townPlotSize", 8, 1, 64));
		if (number("buildingExpansion", 0, 0, 32) > 0) {
			o.addProperty("margin", number("buildingExpansion", 0, 0, 32));
		}
		o.addProperty("outskirts", number("exteriorSize", 0, 0, 8));
		if (number("interiorEmptyPlotChance", 0, 0, 100) > 0) {
			o.addProperty("empty_plots", number("interiorEmptyPlotChance", 0, 0, 100));
		}
		if (!text("randomVillagersPerChunk").isEmpty() && Float.parseFloat(text("randomVillagersPerChunk")) > 0) {
			o.addProperty("villagers_per_chunk", Float.parseFloat(text("randomVillagersPerChunk")));
		}
		o.addProperty("prevent_hostile_spawns", Boolean.parseBoolean(text("preventNaturalHostileSpawns")));
		String biome = text("biomeReplacement");
		if (!biome.isEmpty() && !biome.endsWith(":")) {
			o.addProperty("set_biome", biome);
		}
		o.add(Boolean.parseBoolean(text("biomeWhiteList")) ? "legacy_biomes" : "legacy_excluded_biomes", list(text("biomeList")));
		o.add(Boolean.parseBoolean(text("dimensionWhiteList")) ? "legacy_dimensions" : "legacy_excluded_dimensions", list(text("dimensionList")));
		JsonArray streets = new JsonArray();
		for (String s : (text("roadBlocks").isEmpty() ? "{\"name\":\"minecraft:gravel\"}" : text("roadBlocks")).split("\\|")) {
			streets.add(block(s));
		}
		o.add("streets", streets);
		String lamp = text("lamp");
		if (!lamp.isEmpty() && !lamp.equals("0") && building(lamp) != null) {
			o.addProperty("lamp", building(lamp));
		}
		walls(o);
		o.add("unique", names("uniquestructures"));
		o.add("main", names("mainstructures"));
		o.add("houses", weights("housestructures"));
		o.add("decoration", weights("cosmeticstructures"));
		o.add("surroundings", weights("exteriorstructures"));
		return o;
	}

	private String block(String text) throws IOException {
		try {
			JsonObject json = JsonParser.parseString(text).getAsJsonObject();
			CompoundTag old = new CompoundTag();
			old.putString("blockName", GsonHelper.getAsString(json, "name"));
			CompoundTag properties = new CompoundTag();
			GsonHelper.getAsJsonObject(json, "properties", new JsonObject()).entrySet().forEach(e -> properties.putString(e.getKey(), e.getValue().getAsString()));
			if (properties.contains("variant") && old.getString("blockName").equals("minecraft:dirt")) {
				properties.putString("snowy", "false"); // the files leave it out, and without it Minecraft does not know the block
			}
			old.put("properties", properties);
			CompoundTag now = states.block(old);
			CompoundTag p = now.getCompound("Properties");
			// The usual state of a block is said by its name alone.
			return now.getString("Name") + (p.isEmpty() || now.getString("Name").equals("minecraft:dirt_path") ? "" : p.getAllKeys().stream().sorted().map(k -> k + "=" + p.getString(k)).collect(java.util.stream.Collectors.joining(",", "[", "]")));
		}
		catch (RuntimeException e) {
			throw new IOException("roadBlocks: " + text, e);
		}
	}

	private void walls(JsonObject o) throws IOException {
		int style = number("wallStyle", 0, 0, 3);
		if (style == 0) {
			return;
		}
		JsonObject walls = new JsonObject();
		walls.addProperty("style", STYLES[style]);
		walls.addProperty("size", number("wallSize", 16, 1, 16));
		JsonObject parts = new JsonObject();
		for (String line : sections.getOrDefault("walls", List.of())) {
			String[] p = line.split(":");
			String building = p.length < 4 ? null : building(p[0].trim());
			if (building != null) {
				JsonObject s = new JsonObject();
				s.addProperty("building", building);
				s.addProperty("part", PARTS.getOrDefault(p[1].trim().toLowerCase(Locale.ROOT), "wall"));
				s.addProperty("weight", Integer.parseInt(p[3].trim()));
				parts.add(p[2].trim(), s);
			}
		}
		walls.add("sections", parts);
		JsonObject patterns = new JsonObject();
		for (String line : sections.getOrDefault("wallpatterns", List.of())) {
			String[] p = line.split(":", 2);
			String[] row = p.length < 2 ? new String[0] : p[1].trim().split("-");
			if (row.length != Integer.parseInt(p[0].trim()) || !java.util.Arrays.stream(row).allMatch(parts::has)) {
				notes.add("wall pattern left out: " + line);
			} else {
				patterns.addProperty(p[0].trim(), String.join(" ", row));
			}
		}
		if (patterns.size() > 0) {
			walls.add("patterns", patterns);
		}
		o.add("walls", walls);
	}

	private JsonArray names(String section) {
		JsonArray out = new JsonArray();
		for (String line : sections.getOrDefault(section, List.of())) {
			String id = building(line.split(":")[0].trim());
			if (id != null) {
				out.add(id);
			}
		}
		return out;
	}

	/** The same name twice adds up, as it did. */
	private JsonObject weights(String section) {
		Map<String, Integer> sum = new LinkedHashMap<>();
		for (String line : sections.getOrDefault(section, List.of())) {
			String[] p = line.split(":");
			String id = building(p[0].trim());
			if (id != null) {
				sum.merge(id, p.length < 2 ? 1 : Integer.parseInt(p[1].trim()), Integer::sum);
			}
		}
		JsonObject out = new JsonObject();
		sum.forEach(out::addProperty);
		return out;
	}
}
