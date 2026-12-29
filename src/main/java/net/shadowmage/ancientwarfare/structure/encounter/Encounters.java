package net.shadowmage.ancientwarfare.structure.encounter;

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

/** Encounter files. {@link #generation} changes with each reload, so spawners know when to look again. */
public class Encounters extends SimpleJsonResourceReloadListener {
	private static volatile Map<ResourceLocation, Encounter> all = Map.of();
	private static volatile int generation;
	private final ICondition.IContext conditions;

	public Encounters(ICondition.IContext conditions) {
		super(new Gson(), "aw_encounters");
		this.conditions = conditions;
	}

	public static Map<ResourceLocation, Encounter> all() {
		return all;
	}

	@Nullable
	public static Encounter get(ResourceLocation id) {
		return all.get(id);
	}

	public static int generation() {
		return generation;
	}

	public static void clear() {
		all = Map.of();
		generation++;
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		List<String> errors = new ArrayList<>();
		Map<ResourceLocation, Encounter> loaded = parse(files, conditions, errors);
		errors.forEach(e -> AncientWarfareCore.LOG.error("Encounter {}", e));
		if (!errors.isEmpty() && !all.isEmpty()) {
			AncientWarfareCore.LOG.error("Kept the previous encounters because of the errors above");
			return;
		}
		all = loaded;
		generation++;
		AncientWarfareCore.LOG.info("Loaded {} encounters", loaded.size());
	}

	public static Map<ResourceLocation, Encounter> parse(Map<ResourceLocation, JsonElement> files, ICondition.IContext conditions, List<String> errors) {
		Map<ResourceLocation, Encounter> loaded = new TreeMap<>();
		files.forEach((id, json) -> {
			try {
				if (CraftingHelper.processConditions(GsonHelper.convertToJsonObject(json, "encounter"), "conditions", conditions)) {
					loaded.put(id, Encounter.fromJson(json.getAsJsonObject()));
				}
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		});
		return loaded;
	}
}
