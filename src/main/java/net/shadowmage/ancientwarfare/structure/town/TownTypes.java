package net.shadowmage.ancientwarfare.structure.town;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;

/** All kinds of towns. A datapack adds one with a new file, changes one with a file of the same name, and takes one away with "enabled": false. */
public class TownTypes extends SimpleJsonResourceReloadListener {
	private static volatile Map<ResourceLocation, TownType> all = Map.of();
	private final ICondition.IContext conditions;

	public TownTypes(ICondition.IContext conditions) {
		super(new Gson(), "aw_towns");
		this.conditions = conditions;
	}

	public static Map<ResourceLocation, TownType> all() {
		return all;
	}

	/** Those that may come by themselves. Without a single house or hall, because their pack is off, there is no town. */
	public static List<TownType> usable() {
		return all.values().stream().filter(t -> t.settings().enabled() && t.settings().weight() > 0 && !AWStructureConfig.lists(AWStructureConfig.DISABLED_TOWNS, t.id())
				&& (java.util.stream.Stream.concat(t.unique().stream(), t.main().stream()).anyMatch(TownTypes::known) || t.houses().stream().anyMatch(c -> known(c.building())))).toList();
	}

	private static boolean known(ResourceLocation building) {
		return Buildings.all().containsKey(building);
	}

	public static void clear() {
		all = Map.of();
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		List<String> errors = new ArrayList<>();
		all = parse(files, conditions, errors);
		errors.forEach(e -> AncientWarfareCore.LOG.error("Town {}", e));
	}

	public static Map<ResourceLocation, TownType> parse(Map<ResourceLocation, JsonElement> files, ICondition.IContext conditions, List<String> errors) {
		Map<ResourceLocation, TownType> loaded = new TreeMap<>();
		files.forEach((id, file) -> {
			try {
				if (DataFiles.active(file, "town", conditions)) {
					loaded.put(id, TownType.parse(id, file.getAsJsonObject()));
				}
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		});
		return loaded;
	}
}
