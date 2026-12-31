package net.shadowmage.ancientwarfare.npc.faction;

import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.EntityType;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A faction, from data/&lt;namespace&gt;/aw_factions/&lt;name&gt;.json. The file "_defaults.json" holds what all of them share.
 *
 * @param rivals who are pleased when one of these dies by a player's hand
 * @param startStanding what a new player starts with; below 0 means war
 */
public record Faction(String name, int color, int startStanding, boolean standingCanChange, int killChange, int tradeChange, Set<String> enemies, List<String> rivals, TagKey<EntityType<?>> targets, Map<NpcRole, NpcTraits> people) {
	private static final Set<String> KEYS = Set.of(DataFiles.CONDITIONS, "comment", "color", "standing", "enemies", "rivals", "targets", "all", "types");

	static Faction of(String name, JsonObject defaults, JsonObject json) {
		ReplacementRule.unknownKeys(json, KEYS, "faction");
		JsonObject standing = new JsonObject();
		for (JsonObject j : List.of(defaults, json)) {
			JsonObject s = GsonHelper.getAsJsonObject(j, "standing", new JsonObject());
			ReplacementRule.unknownKeys(s, Set.of("start", "can_change", "kill", "trade"), "standing");
			s.entrySet().forEach(e -> standing.add(e.getKey(), e.getValue()));
		}
		Set<String> enemies = new HashSet<>();
		GsonHelper.getAsJsonArray(json, "enemies", new JsonArray()).forEach(e -> enemies.add(e.getAsString()));
		List<String> rivals = new ArrayList<>();
		GsonHelper.getAsJsonArray(json, "rivals", new JsonArray()).forEach(e -> rivals.add(e.getAsString()));
		String targets = GsonHelper.getAsString(json, "targets", GsonHelper.getAsString(defaults, "targets", "#ancientwarfarenpc:targets/hostile"));
		if (!targets.startsWith("#")) {
			throw new JsonParseException("targets must be an entity type tag such as #ancientwarfarenpc:targets/hostile");
		}
		Map<NpcRole, NpcTraits> people = new EnumMap<>(NpcRole.class);
		JsonObject none = new JsonObject();
		JsonObject own = GsonHelper.getAsJsonObject(json, "types", none);
		own.keySet().stream().filter(k -> NpcRole.byName(k) == null).filter(k -> !k.startsWith("spellcaster.")).findAny().ifPresent(k -> {
			throw new JsonParseException("unknown type of NPC '" + k + "'");
		});
		for (NpcRole role : NpcRole.values()) {
			List<JsonObject> layers = new ArrayList<>();
			layers.add(GsonHelper.getAsJsonObject(defaults, "all", none));
			layers.add(GsonHelper.getAsJsonObject(GsonHelper.getAsJsonObject(defaults, "types", none), role.key(), none));
			layers.add(GsonHelper.getAsJsonObject(json, "all", none));
			layers.add(GsonHelper.getAsJsonObject(own, role.key(), none));
			people.put(role, NpcTraits.of(layers));
		}
		String color = GsonHelper.getAsString(json, "color", "#ffffff").replace("#", "");
		return new Faction(name, Integer.parseInt(color, 16), GsonHelper.getAsInt(standing, "start", 0), GsonHelper.getAsBoolean(standing, "can_change", true), GsonHelper.getAsInt(standing, "kill", 0),
				GsonHelper.getAsInt(standing, "trade", 0), Set.copyOf(enemies), List.copyOf(rivals), TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(targets.substring(1))), people);
	}
}
