package net.shadowmage.ancientwarfare.structure.building;

import net.shadowmage.ancientwarfare.structure.worldgen.WorldgenSettings;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Optional extra information about a structure NBT file, from data/&lt;namespace&gt;/aw_buildings/&lt;name&gt;.json. The ID comes from the path.
 * A structure without such a file still works; it only lacks an entrance, properties and construction.
 */
public record BuildingDefinition(ResourceLocation id, ResourceLocation template, @Nullable Tiles tiles, String title, String author, String category,
		String faction, int tier, @Nullable Entrance entrance, List<String> requiredMods, boolean constructionEnabled, Foundation foundation,
		List<Palette> palettes, @Nullable ResourceLocation lootTable, JsonObject worldgen) {

	private static final Set<String> KEYS = Set.of(DataFiles.CONDITIONS, "comment", "template", "tiles", "title", "author", "category", "faction", "tier",
			"entrance", "required_mods", "construction", "foundation", "biome_palettes", "loot_table", "worldgen");

	/** A building larger than one file: pieces are named template/x_y_z and start at multiples of {@code tile}. */
	public record Tiles(Vec3i size, int tile) {}

	/** The block a visitor stands on when entering; {@code facing} points out of the building. Its height is the first layer above ground. */
	public record Entrance(BlockPos pos, Direction facing) {}

	/** Fills the gap under the building down to solid ground. */
	public record Foundation(int depth, @Nullable ResourceLocation block) {
		public static final Foundation NONE = new Foundation(0, null);
	}

	/** Swaps blocks when the entrance is in one of these biomes (ids or #tags). */
	public record Palette(List<String> biomes, Map<ResourceLocation, ResourceLocation> blocks) {}

	public static BuildingDefinition bare(ResourceLocation template) {
		return new BuildingDefinition(template, template, null, template.toString(), "", "", "", 0, null, List.of(), false, Foundation.NONE, List.of(), null,
				new JsonObject());
	}

	public static BuildingDefinition fromJson(ResourceLocation id, JsonObject json) {
		ReplacementRule.unknownKeys(json, KEYS, "building");
		Tiles tiles = null;
		if (json.has("tiles")) {
			JsonObject t = GsonHelper.getAsJsonObject(json, "tiles");
			ReplacementRule.unknownKeys(t, Set.of("size", "tile"), "tiles");
			tiles = new Tiles(vec(t, "size"), GsonHelper.getAsInt(t, "tile"));
			if (tiles.tile < 1 || tiles.size.getX() < 1 || tiles.size.getY() < 1 || tiles.size.getZ() < 1) {
				throw new JsonParseException("tiles need a positive size");
			}
		}
		Entrance entrance = null;
		if (json.has("entrance")) {
			JsonObject e = GsonHelper.getAsJsonObject(json, "entrance");
			ReplacementRule.unknownKeys(e, Set.of("pos", "facing"), "entrance");
			Direction facing = Direction.byName(GsonHelper.getAsString(e, "facing"));
			if (facing == null || facing.getAxis().isVertical()) {
				throw new JsonParseException("entrance facing must be north, south, east or west");
			}
			entrance = new Entrance(new BlockPos(vec(e, "pos")), facing);
		}
		Foundation foundation = Foundation.NONE;
		if (json.has("foundation")) {
			JsonObject f = GsonHelper.getAsJsonObject(json, "foundation");
			ReplacementRule.unknownKeys(f, Set.of("depth", "block"), "foundation");
			foundation = new Foundation(range(GsonHelper.getAsInt(f, "depth"), 0, 64, "foundation depth"), f.has("block") ? id(f, "block") : null);
		}
		List<Palette> palettes = new ArrayList<>();
		for (JsonElement e : GsonHelper.getAsJsonArray(json, "biome_palettes", new JsonArray())) {
			JsonObject p = GsonHelper.convertToJsonObject(e, "biome palette");
			ReplacementRule.unknownKeys(p, Set.of("biomes", "blocks"), "biome palette");
			Map<ResourceLocation, ResourceLocation> blocks = new LinkedHashMap<>();
			GsonHelper.getAsJsonObject(p, "blocks").entrySet().forEach(b -> blocks.put(ResourceLocation.parse(b.getKey()), ResourceLocation.parse(b.getValue().getAsString())));
			palettes.add(new Palette(strings(p, "biomes"), blocks));
		}
		JsonObject construction = GsonHelper.getAsJsonObject(json, "construction", new JsonObject());
		ReplacementRule.unknownKeys(construction, Set.of("enabled"), "construction");
		return new BuildingDefinition(id, json.has("template") ? id(json, "template") : id, tiles, GsonHelper.getAsString(json, "title", id.toString()),
				GsonHelper.getAsString(json, "author", ""), GsonHelper.getAsString(json, "category", ""), GsonHelper.getAsString(json, "faction", ""),
				GsonHelper.getAsInt(json, "tier", 0), entrance, strings(json, "required_mods"), GsonHelper.getAsBoolean(construction, "enabled", false), foundation,
				List.copyOf(palettes), json.has("loot_table") ? id(json, "loot_table") : null, GsonHelper.getAsJsonObject(json, "worldgen", new JsonObject()));
	}

	/** Read each time; the lists of {@link net.shadowmage.ancientwarfare.structure.worldgen.Catalog} keep it. */
	public WorldgenSettings worldgenSettings() {
		return WorldgenSettings.parse(worldgen, faction, foundation.depth);
	}

	public JsonObject toJson() {
		JsonObject json = new JsonObject();
		json.addProperty("template", template.toString());
		if (tiles != null) {
			JsonObject t = new JsonObject();
			t.add("size", array(tiles.size));
			t.addProperty("tile", tiles.tile);
			json.add("tiles", t);
		}
		json.addProperty("title", title);
		text(json, "author", author);
		text(json, "category", category);
		text(json, "faction", faction);
		if (tier != 0) {
			json.addProperty("tier", tier);
		}
		if (entrance != null) {
			JsonObject e = new JsonObject();
			e.add("pos", array(entrance.pos));
			e.addProperty("facing", entrance.facing.getName());
			json.add("entrance", e);
		}
		if (!requiredMods.isEmpty()) {
			JsonArray mods = new JsonArray();
			requiredMods.forEach(mods::add);
			json.add("required_mods", mods);
		}
		JsonObject construction = new JsonObject();
		construction.addProperty("enabled", constructionEnabled);
		json.add("construction", construction);
		if (foundation.depth > 0) {
			JsonObject f = new JsonObject();
			f.addProperty("depth", foundation.depth);
			if (foundation.block != null) {
				f.addProperty("block", foundation.block.toString());
			}
			json.add("foundation", f);
		}
		if (!palettes.isEmpty()) {
			JsonArray list = new JsonArray();
			for (Palette palette : palettes) {
				JsonObject p = new JsonObject();
				JsonArray biomes = new JsonArray();
				palette.biomes.forEach(biomes::add);
				p.add("biomes", biomes);
				JsonObject blocks = new JsonObject();
				palette.blocks.forEach((a, b) -> blocks.addProperty(a.toString(), b.toString()));
				p.add("blocks", blocks);
				list.add(p);
			}
			json.add("biome_palettes", list);
		}
		if (lootTable != null) {
			json.addProperty("loot_table", lootTable.toString());
		}
		if (worldgen.size() > 0) {
			json.add("worldgen", worldgen);
		}
		return json;
	}

	private static void text(JsonObject json, String key, String value) {
		if (!value.isEmpty()) {
			json.addProperty(key, value);
		}
	}

	private static JsonArray array(Vec3i v) {
		JsonArray a = new JsonArray();
		a.add(v.getX());
		a.add(v.getY());
		a.add(v.getZ());
		return a;
	}

	private static Vec3i vec(JsonObject json, String key) {
		JsonArray a = GsonHelper.getAsJsonArray(json, key);
		if (a.size() != 3) {
			throw new JsonParseException(key + " needs three numbers");
		}
		return new Vec3i(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
	}

	private static int range(int value, int min, int max, String what) {
		if (value < min || value > max) {
			throw new JsonParseException(what + " must be " + min + " to " + max);
		}
		return value;
	}

	private static ResourceLocation id(JsonObject json, String key) {
		String text = GsonHelper.getAsString(json, key);
		ResourceLocation id = ResourceLocation.tryParse(text);
		if (id == null) {
			throw new JsonParseException(key + " '" + text + "' is not a valid id");
		}
		return id;
	}

	private static List<String> strings(JsonObject json, String key) {
		List<String> out = new ArrayList<>();
		GsonHelper.getAsJsonArray(json, key, new JsonArray()).forEach(e -> out.add(e.getAsString()));
		return List.copyOf(out);
	}
}
