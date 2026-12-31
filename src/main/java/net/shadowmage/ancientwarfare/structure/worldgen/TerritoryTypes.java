package net.shadowmage.ancientwarfare.structure.worldgen;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;

/** How large and how full territories are, from data/&lt;namespace&gt;/aw_territories/&lt;name&gt;.json. One without a file is like _defaults. */
public class TerritoryTypes extends SimpleJsonResourceReloadListener {
	/** Its buildings also stand in the territories of others. */
	public static final String GENERIC = "generic";
	private static final Type USUAL = new Type(true, 11, 1.0F, 1.0F, 1.0F);
	private static volatile Map<String, Type> all = Map.of();
	private final ICondition.IContext conditions;

	/** @param radius in chunks @param value per chunk, of what buildings cost @param chance multiplies the chance of a building in a chunk @param weight how often it is chosen */
	public record Type(boolean enabled, int radius, float value, float chance, float weight) {
		public double farthestSqr() {
			return radius * 16.0D * radius * 16.0D;
		}
	}

	public TerritoryTypes(ICondition.IContext conditions) {
		super(new Gson(), "aw_territories");
		this.conditions = conditions;
	}

	public static Type get(String name) {
		Map<String, Type> now = all;
		return now.getOrDefault(name, now.getOrDefault("_defaults", USUAL));
	}

	public static void clear() {
		all = Map.of();
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		List<String> errors = new ArrayList<>();
		all = parse(files, conditions, errors);
		errors.forEach(e -> AncientWarfareCore.LOG.error("Territory {}", e));
	}

	public static Map<String, Type> parse(Map<ResourceLocation, JsonElement> files, ICondition.IContext conditions, List<String> errors) {
		Map<String, Type> loaded = new HashMap<>();
		List<ResourceLocation> order = new ArrayList<>(files.keySet());
		order.sort(java.util.Comparator.<ResourceLocation, Boolean>comparing(id -> !id.getPath().equals("_defaults")).thenComparing(id -> id));
		for (ResourceLocation id : order) {
			try {
				if (DataFiles.active(files.get(id), "territory", conditions)) {
					JsonObject o = files.get(id).getAsJsonObject();
					ReplacementRule.unknownKeys(o, Set.of(DataFiles.CONDITIONS, "comment", "enabled", "max_radius", "value_per_chunk", "chance", "weight"), "territory");
					Type d = loaded.getOrDefault("_defaults", USUAL);
					Type t = new Type(GsonHelper.getAsBoolean(o, "enabled", d.enabled), GsonHelper.getAsInt(o, "max_radius", d.radius), GsonHelper.getAsFloat(o, "value_per_chunk", d.value),
							GsonHelper.getAsFloat(o, "chance", d.chance), GsonHelper.getAsFloat(o, "weight", d.weight));
					if (t.radius < 1 || t.radius > 64 || t.value < 0 || t.chance < 0 || t.weight < 0) {
						throw new JsonParseException("max_radius must be 1 to 64, and nothing below 0");
					}
					loaded.put(id.getPath(), t);
				}
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		}
		return loaded;
	}
}
