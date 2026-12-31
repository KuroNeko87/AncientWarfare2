package net.shadowmage.ancientwarfare.structure.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** The "worldgen" part of a building as it is filled in at the scanner. The names are those of the file. */
public final class WorldgenForm {
	/** With the values a new form starts with. They are left out of the file where they mean the same as nothing. */
	public static final Map<String, Integer> NUMBERS = new LinkedHashMap<>();
	public static final List<String> FLAGS = List.of("enabled", "unique", "keep_terrain", "swap_biome_blocks", "prevent_hostile_spawns");
	public static final List<String> TEXTS = List.of("terrain", "territory", "set_biome");
	public static final List<String> LISTS = List.of("biomes", "excluded_biomes", "dimensions");
	/** Only in the form: an empty list of exceptions means everywhere, and no list nowhere. */
	public static final String EVERYWHERE = "everywhere";
	private static final int MOST = 64;

	static {
		NUMBERS.put("weight", 10);
		NUMBERS.put("cluster_value", 10);
		NUMBERS.put("min_duplicate_distance", 500);
		NUMBERS.put("border", 4);
		NUMBERS.put("leveling", 4);
		NUMBERS.put("fill", 4);
		NUMBERS.put("min_height", -2048);
		NUMBERS.put("max_height", 2048);
		NUMBERS.put("min_water_depth", 0);
		NUMBERS.put("max_water_depth", 0);
		NUMBERS.put("min_depth", 0);
		NUMBERS.put("max_depth", 0);
		NUMBERS.put("min_cover", 0);
		NUMBERS.put("flying_height", 0);
		NUMBERS.put("min_distance_from_spawn", 0);
	}

	private WorldgenForm() {}

	public static CompoundTag fresh() {
		CompoundTag tag = new CompoundTag();
		NUMBERS.forEach(tag::putInt);
		tag.putString("terrain", "ground");
		return tag;
	}

	/** Only what belongs into a form, and not too much of it: it comes from a player. */
	public static CompoundTag clean(CompoundTag from) {
		CompoundTag out = new CompoundTag();
		if (from.isEmpty()) {
			return out;
		}
		NUMBERS.forEach((k, usual) -> out.putInt(k, from.contains(k, Tag.TAG_ANY_NUMERIC) ? from.getInt(k) : usual));
		FLAGS.forEach(k -> out.putBoolean(k, from.getBoolean(k)));
		out.putBoolean(EVERYWHERE, from.getBoolean(EVERYWHERE));
		TEXTS.forEach(k -> out.putString(k, cut(from.getString(k))));
		for (String k : LISTS) {
			ListTag list = new ListTag();
			for (Tag t : from.getList(k, Tag.TAG_COMPOUND)) {
				String id = cut(((CompoundTag) t).getString("id"));
				if (!id.isEmpty() && list.size() < MOST) {
					CompoundTag line = new CompoundTag();
					line.putString("id", id);
					list.add(line);
				}
			}
			out.put(k, list);
		}
		return out;
	}

	private static String cut(String s) {
		return s.trim().substring(0, Math.min(160, s.trim().length()));
	}

	/** Not checked; {@link WorldgenSettings#parse} says what is wrong with it. */
	public static JsonObject toJson(CompoundTag form) {
		JsonObject json = new JsonObject();
		if (form.isEmpty()) {
			return json;
		}
		FLAGS.stream().filter(form::getBoolean).forEach(k -> json.addProperty(k, true));
		TEXTS.stream().filter(k -> !form.getString(k).isEmpty()).forEach(k -> json.addProperty(k, form.getString(k)));
		NUMBERS.keySet().stream().filter(k -> form.getInt(k) != (k.equals("min_height") ? -2048 : k.equals("max_height") ? 2048 : 0) || k.equals("weight") || k.equals("fill")).forEach(k -> json.addProperty(k, form.getInt(k)));
		for (String k : LISTS) {
			JsonArray list = new JsonArray();
			form.getList(k, Tag.TAG_COMPOUND).forEach(t -> list.add(((CompoundTag) t).getString("id")));
			if (!list.isEmpty() || k.equals("excluded_biomes") && form.getBoolean(EVERYWHERE)) {
				json.add(k, list);
			}
		}
		if (form.getBoolean(EVERYWHERE)) {
			json.remove("biomes");
		}
		return json;
	}
}
