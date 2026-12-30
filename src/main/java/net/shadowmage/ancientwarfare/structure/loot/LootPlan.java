package net.shadowmage.ancientwarfare.structure.loot;

import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;
import net.shadowmage.ancientwarfare.structure.encounter.Encounter.Range;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Loot of a container beyond a single table, from data/&lt;namespace&gt;/aw_loot/&lt;name&gt;.json: pools of loot tables of which one each is picked
 * by weight, refilling, loot per player, a trap and a message.
 */
public record LootPlan(List<List<Table>> pools, int refill, @Nullable Boolean perPlayer, @Nullable ResourceLocation trap, String message) {
	/** {@code table} null: nothing. */
	public record Table(@Nullable ResourceLocation table, int weight, Range rolls, Set<String> difficulties, Set<String> factions, int minDistance) {}

	static LootPlan fromJson(JsonObject json) {
		ReplacementRule.unknownKeys(json, Set.of(DataFiles.CONDITIONS, "comment", "pools", "refill", "per_player", "trap", "message"), "loot plan");
		List<List<Table>> pools = new ArrayList<>();
		for (JsonElement p : GsonHelper.getAsJsonArray(json, "pools")) {
			List<Table> tables = new ArrayList<>();
			for (JsonElement e : GsonHelper.convertToJsonArray(p, "pool")) {
				JsonObject t = GsonHelper.convertToJsonObject(e, "table");
				ReplacementRule.unknownKeys(t, Set.of("table", "weight", "rolls", "difficulties", "factions", "min_distance_from_spawn", "comment"), "table");
				int weight = GsonHelper.getAsInt(t, "weight", 1);
				if (weight < 1) {
					throw new JsonParseException("weight must be at least 1");
				}
				tables.add(new Table(t.has("table") ? id(GsonHelper.getAsString(t, "table")) : null, weight, t.has("rolls") ? Range.parse(t.get("rolls")) : new Range(1, 1),
						texts(t, "difficulties"), texts(t, "factions"), GsonHelper.getAsInt(t, "min_distance_from_spawn", 0)));
			}
			pools.add(List.copyOf(tables));
		}
		if (pools.isEmpty()) {
			throw new JsonParseException("needs at least one pool");
		}
		return new LootPlan(List.copyOf(pools), Math.max(0, GsonHelper.getAsInt(json, "refill", 0)), json.has("per_player") ? GsonHelper.getAsBoolean(json, "per_player") : null,
				json.has("trap") ? id(GsonHelper.getAsString(json, "trap")) : null, GsonHelper.getAsString(json, "message", ""));
	}

	private static Set<String> texts(JsonObject json, String key) {
		Set<String> out = new HashSet<>();
		GsonHelper.getAsJsonArray(json, key, new JsonArray()).forEach(e -> out.add(e.getAsString()));
		return out;
	}

	private static ResourceLocation id(String text) {
		ResourceLocation id = ResourceLocation.tryParse(text);
		if (id == null) {
			throw new JsonParseException("'" + text + "' is not a valid id");
		}
		return id;
	}

	List<Table> pick(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player) {
		List<Table> out = new ArrayList<>();
		StructureRecords.Entry building = StructureRecords.of(level).at(pos);
		String faction = building == null ? "" : building.faction;
		double distance = Math.sqrt(pos.distSqr(level.getSharedSpawnPos()));
		for (List<Table> pool : pools) {
			List<Table> usable = pool.stream().filter(t -> (t.difficulties.isEmpty() || t.difficulties.contains(level.getDifficulty().getKey()))
					&& (t.factions.isEmpty() || t.factions.contains(faction)) && distance >= t.minDistance).toList();
			int total = usable.stream().mapToInt(Table::weight).sum();
			if (total == 0) {
				continue;
			}
			int roll = level.random.nextInt(total);
			for (Table t : usable) {
				if ((roll -= t.weight) < 0) {
					if (t.table != null) {
						out.add(t);
					}
					break;
				}
			}
		}
		return out;
	}
}
