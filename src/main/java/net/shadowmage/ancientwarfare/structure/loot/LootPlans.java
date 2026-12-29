package net.shadowmage.ancientwarfare.structure.loot;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Loot plan files. */
public class LootPlans extends SimpleJsonResourceReloadListener {
	private static volatile Map<ResourceLocation, LootPlan> all = Map.of();
	private final ICondition.IContext conditions;

	public LootPlans(ICondition.IContext conditions) {
		super(new Gson(), "aw_loot");
		this.conditions = conditions;
	}

	public static Map<ResourceLocation, LootPlan> all() {
		return all;
	}

	@Nullable
	public static LootPlan get(ResourceLocation id) {
		return all.get(id);
	}

	public static void clear() {
		all = Map.of();
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		List<String> errors = new ArrayList<>();
		Map<ResourceLocation, LootPlan> loaded = parse(files, conditions, errors);
		errors.forEach(e -> AncientWarfareCore.LOG.error("Loot plan {}", e));
		if (!errors.isEmpty() && !all.isEmpty()) {
			AncientWarfareCore.LOG.error("Kept the previous loot plans because of the errors above");
			return;
		}
		all = loaded;
		AncientWarfareCore.LOG.info("Loaded {} loot plans", loaded.size());
	}

	public static Map<ResourceLocation, LootPlan> parse(Map<ResourceLocation, JsonElement> files, ICondition.IContext conditions, List<String> errors) {
		Map<ResourceLocation, LootPlan> loaded = new TreeMap<>();
		files.forEach((id, json) -> {
			try {
				if (CraftingHelper.processConditions(GsonHelper.convertToJsonObject(json, "loot plan"), "conditions", conditions)) {
					loaded.put(id, LootPlan.fromJson(json.getAsJsonObject()));
				}
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		});
		return loaded;
	}
}
