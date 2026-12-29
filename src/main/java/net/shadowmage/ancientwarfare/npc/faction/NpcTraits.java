package net.shadowmage.ancientwarfare.npc.faction;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What a kind of NPC is like in one faction, put together from general to special. */
public record NpcTraits(boolean enabled, double health, double speed, double followRange, double damage, double armor, double armorToughness, double knockbackResistance, int experience,
		boolean canSwim, boolean canBreakDoors, boolean undead, boolean burnsInSun, String voice, ResourceLocation mount, @Nullable ResourceLocation lootTable, float minHeight, float maxHeight,
		float thinness, double healPerTry, Map<EquipmentSlot, ResourceLocation> equipment, List<ResourceLocation> spells) {
	private static final Set<String> KEYS = Set.of("enabled", "health", "speed", "follow_range", "damage", "armor", "armor_toughness", "knockback_resistance", "experience", "can_swim", "can_break_doors", "undead",
			"burns_in_sun", "voice", "mount", "loot_table", "height", "thinness", "heal_per_try", "equipment", "spells", "comment");

	/** @param layers later ones win; equipment is laid over slot by slot */
	static NpcTraits of(List<JsonObject> layers) {
		JsonObject all = new JsonObject();
		JsonObject equipment = new JsonObject();
		for (JsonObject layer : layers) {
			ReplacementRule.unknownKeys(layer, KEYS, "NPC");
			layer.entrySet().forEach(e -> all.add(e.getKey(), e.getValue()));
			GsonHelper.getAsJsonObject(layer, "equipment", new JsonObject()).entrySet().forEach(e -> equipment.add(e.getKey(), e.getValue()));
		}
		Map<EquipmentSlot, ResourceLocation> gear = new EnumMap<>(EquipmentSlot.class);
		equipment.entrySet().forEach(e -> gear.put(slot(e.getKey()), id(e.getValue().getAsString())));
		List<ResourceLocation> spells = new ArrayList<>();
		for (JsonElement e : GsonHelper.getAsJsonArray(all, "spells", new JsonArray())) {
			spells.add(id(e.getAsString()));
		}
		JsonArray height = GsonHelper.getAsJsonArray(all, "height", new JsonArray());
		float min = height.size() == 2 ? height.get(0).getAsFloat() : 1.8F;
		float max = height.size() == 2 ? height.get(1).getAsFloat() : min;
		if (min <= 0 || max < min || max > 40) {
			throw new JsonParseException("height is [smallest, largest], up to 40");
		}
		return new NpcTraits(GsonHelper.getAsBoolean(all, "enabled", true), GsonHelper.getAsDouble(all, "health", 20), GsonHelper.getAsDouble(all, "speed", 0.3D), GsonHelper.getAsDouble(all, "follow_range", 35),
				GsonHelper.getAsDouble(all, "damage", 1), GsonHelper.getAsDouble(all, "armor", 0), GsonHelper.getAsDouble(all, "armor_toughness", 0), GsonHelper.getAsDouble(all, "knockback_resistance", 0),
				GsonHelper.getAsInt(all, "experience", 0), GsonHelper.getAsBoolean(all, "can_swim", true), GsonHelper.getAsBoolean(all, "can_break_doors", true), GsonHelper.getAsBoolean(all, "undead", false),
				GsonHelper.getAsBoolean(all, "burns_in_sun", false), GsonHelper.getAsString(all, "voice", ""), id(GsonHelper.getAsString(all, "mount", "minecraft:horse")),
				all.has("loot_table") ? id(GsonHelper.getAsString(all, "loot_table")) : null, min, max, GsonHelper.getAsFloat(all, "thinness", 1.0F), GsonHelper.getAsDouble(all, "heal_per_try", 0.5D), gear, List.copyOf(spells));
	}

	private static EquipmentSlot slot(String name) {
		try {
			return EquipmentSlot.byName(name);
		}
		catch (IllegalArgumentException e) {
			throw new JsonParseException("unknown equipment slot '" + name + "'");
		}
	}

	private static ResourceLocation id(String text) {
		ResourceLocation id = ResourceLocation.tryParse(text);
		if (id == null) {
			throw new JsonParseException("'" + text + "' is not a valid id");
		}
		return id;
	}
}
