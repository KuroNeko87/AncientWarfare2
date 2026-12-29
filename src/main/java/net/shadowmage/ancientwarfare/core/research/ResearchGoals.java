package net.shadowmage.ancientwarfare.core.research;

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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Loads data/&lt;namespace&gt;/aw_research/*.json. A reload with any error keeps the previous good set.
 * On the very first load there is nothing to keep, so broken goals (and goals that need them) are left out.
 */
public class ResearchGoals extends SimpleJsonResourceReloadListener {
	private static volatile Map<ResourceLocation, ResearchGoal> goals = Map.of();

	private final ICondition.IContext conditions;

	public ResearchGoals(ICondition.IContext conditions) {
		super(new Gson(), "aw_research");
		this.conditions = conditions;
	}

	public static Map<ResourceLocation, ResearchGoal> all() {
		return goals;
	}

	public static void clear() {
		goals = Map.of();
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		List<String> errors = new ArrayList<>();
		Map<ResourceLocation, JsonElement> active = new TreeMap<>();
		files.forEach((id, json) -> {
			try {
				if (CraftingHelper.processConditions(GsonHelper.convertToJsonObject(json, "research goal"), "conditions", conditions)) {
					active.put(id, json);
				}
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		});
		Map<ResourceLocation, ResearchGoal> loaded = build(active, errors);
		errors.forEach(e -> AncientWarfareCore.LOG.error("Research goal {}", e));
		if (!errors.isEmpty() && !goals.isEmpty()) {
			AncientWarfareCore.LOG.error("Kept the previous {} research goals because of the errors above", goals.size());
			return;
		}
		goals = loaded;
		AncientWarfareCore.LOG.info("Loaded {} research goals", loaded.size());
	}

	/** Parses and validates; the result only holds goals whose whole dependency tree is valid. */
	public static Map<ResourceLocation, ResearchGoal> build(Map<ResourceLocation, JsonElement> files, List<String> errors) {
		Map<ResourceLocation, ResearchGoal> parsed = new LinkedHashMap<>();
		files.forEach((id, json) -> {
			try {
				parsed.put(id, ResearchGoal.fromJson(id, GsonHelper.convertToJsonObject(json, "research goal")));
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		});
		Map<ResourceLocation, ResearchGoal> valid = new LinkedHashMap<>();
		boolean changed = true;
		while (changed) {
			changed = false;
			for (ResearchGoal goal : parsed.values()) {
				if (!valid.containsKey(goal.id()) && valid.keySet().containsAll(goal.dependencies())) {
					valid.put(goal.id(), goal);
					changed = true;
				}
			}
		}
		for (ResearchGoal goal : parsed.values()) {
			if (!valid.containsKey(goal.id())) {
				Set<ResourceLocation> bad = new HashSet<>(goal.dependencies());
				bad.removeAll(valid.keySet());
				errors.add(goal.id() + ": dependencies are missing, broken or circular: " + bad);
			}
		}
		return Collections.unmodifiableMap(valid);
	}
}
