package net.shadowmage.ancientwarfare.npc.faction;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Factions are known by the bare file name, as in old templates. A pack replaces one by a file at the same path. */
public class Factions extends SimpleJsonResourceReloadListener {
	private static final Faction NONE = Faction.of("", new JsonObject(), new JsonObject());
	private static volatile Map<String, Faction> all = Map.of();
	private final ICondition.IContext conditions;

	public Factions(ICondition.IContext conditions) {
		super(new Gson(), "aw_factions");
		this.conditions = conditions;
	}

	public static Map<String, Faction> all() {
		return all;
	}

	/** Never null; an unknown faction has no enemies and ordinary people. */
	public static Faction get(String name) {
		return all.getOrDefault(name, NONE);
	}

	public static void clear() {
		all = Map.of();
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		List<String> errors = new ArrayList<>();
		Map<String, Faction> loaded = parse(files, conditions, errors);
		errors.forEach(e -> AncientWarfareCore.LOG.error("Faction {}", e));
		all = loaded;
		AncientWarfareCore.LOG.info("Loaded {} factions", loaded.size());
	}

	public static Map<String, Faction> parse(Map<ResourceLocation, JsonElement> files, ICondition.IContext conditions, List<String> errors) {
		JsonElement shared = files.get(new ResourceLocation("ancientwarfarenpc", "_defaults"));
		JsonObject defaults = shared == null ? new JsonObject() : shared.getAsJsonObject();
		Map<String, Faction> out = new TreeMap<>();
		files.forEach((id, json) -> {
			if (id.getPath().equals("_defaults")) {
				return;
			}
			try {
				if (CraftingHelper.processConditions(GsonHelper.convertToJsonObject(json, "faction"), "conditions", conditions)
						&& out.put(id.getPath(), Faction.of(id.getPath(), defaults, json.getAsJsonObject())) != null) {
					errors.add(id + ": another pack already has a faction of this name");
				}
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		});
		return out;
	}
}
