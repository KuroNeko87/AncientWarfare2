package net.shadowmage.ancientwarfare.structure.worldgen;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;
import net.shadowmage.ancientwarfare.structure.worldgen.WorldgenSettings.Matcher;

/**
 * What buildings with "swap_biome_blocks" are made of in some biomes, from data/&lt;namespace&gt;/aw_biome_blocks/&lt;name&gt;.json. In 1.12.2 this was
 * fixed, and other mods could change it as they did for villages.
 */
public class BiomeBlocks extends SimpleJsonResourceReloadListener {
	private record Swap(List<Matcher> biomes, Map<ResourceLocation, ResourceLocation> blocks) {}

	private static volatile List<Swap> all = List.of();
	private final ICondition.IContext conditions;

	public BiomeBlocks(ICondition.IContext conditions) {
		super(new Gson(), "aw_biome_blocks");
		this.conditions = conditions;
	}

	public static void clear() {
		all = List.of();
	}

	/** By file name; the first file that has something for a block counts. */
	public static void addTo(Map<ResourceLocation, ResourceLocation> blocks, Holder<Biome> biome) {
		for (Swap swap : all) {
			if (swap.biomes.stream().anyMatch(m -> m.fits(biome))) {
				swap.blocks.forEach(blocks::putIfAbsent);
			}
		}
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		List<Swap> loaded = new ArrayList<>();
		new TreeMap<>(files).forEach((id, json) -> {
			try {
				if (!DataFiles.active(json, "biome blocks", conditions)) {
					return;
				}
				JsonObject o = json.getAsJsonObject();
				ReplacementRule.unknownKeys(o, Set.of(DataFiles.CONDITIONS, "comment", "biomes", "blocks"), "biome blocks");
				List<Matcher> biomes = new ArrayList<>();
				GsonHelper.getAsJsonArray(o, "biomes", new JsonArray()).forEach(b -> biomes.add(Matcher.parse(b.getAsString())));
				Map<ResourceLocation, ResourceLocation> blocks = new LinkedHashMap<>();
				GsonHelper.getAsJsonObject(o, "blocks").entrySet().forEach(e -> blocks.put(ResourceLocation.parse(e.getKey()), ResourceLocation.parse(e.getValue().getAsString())));
				if (biomes.isEmpty()) {
					throw new JsonParseException("no biomes");
				}
				loaded.add(new Swap(List.copyOf(biomes), blocks));
			}
			catch (RuntimeException e) {
				AncientWarfareCore.LOG.error("Biome blocks {}: {}", id, e.getMessage());
			}
		});
		all = List.copyOf(loaded);
	}
}
