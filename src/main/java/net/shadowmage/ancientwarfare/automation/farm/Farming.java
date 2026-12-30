package net.shadowmage.ancientwarfare.automation.farm;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** What crop farms know beyond ordinary crops, from data/&lt;namespace&gt;/aw_farming. Ordinary crops need no file. */
public class Farming extends SimpleJsonResourceReloadListener {
	public enum Kind {
		/** Harvested above the lowest block, like sugar cane. */
		KEEP_BOTTOM,
		/** Several blocks high and harvested as a whole. */
		TALL,
		/** Ripe when it has certain properties. */
		RIPE,
		/** Taken as it stands, and never planted. */
		TAKE,
		/** No crop: ground that something can be planted on, or that can be tilled. */
		SOIL,
		/** Left alone. */
		IGNORE;

		String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** @param block an id, or a #tag */
	public record Entry(Kind kind, String block, int height, Map<String, String> ripe, @Nullable Block tilled) {
		boolean matches(BlockState state) {
			return block.startsWith("#") ? state.is(TagKey.create(Registries.BLOCK, ResourceLocation.parse(block.substring(1)))) : BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(block);
		}

		public boolean isRipe(BlockState state) {
			return ripe.entrySet().stream().allMatch(e -> {
				Property<?> p = state.getBlock().getStateDefinition().getProperty(e.getKey());
				return p != null && name(state, p).equals(e.getValue());
			});
		}

		private static <T extends Comparable<T>> String name(BlockState state, Property<T> p) {
			return p.getName(state.getValue(p));
		}
	}

	private static volatile List<Entry> crops = List.of();
	private static volatile List<Entry> soils = List.of();
	private final ICondition.IContext conditions;

	public Farming(ICondition.IContext conditions) {
		super(new Gson(), "aw_farming");
		this.conditions = conditions;
	}

	public static void clear() {
		crops = List.of();
		soils = List.of();
	}

	/** Null for ordinary crops and everything that is no crop. */
	@Nullable
	public static Entry crop(BlockState state) {
		return find(crops, state);
	}

	@Nullable
	public static Entry soil(BlockState state) {
		return find(soils, state);
	}

	@Nullable
	private static Entry find(List<Entry> list, BlockState state) {
		for (Entry e : list) {
			if (e.matches(state)) {
				return e;
			}
		}
		return null;
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		List<String> errors = new ArrayList<>();
		use(parse(files, conditions, errors));
		errors.forEach(e -> AncientWarfareCore.LOG.error("Farming file {}", e));
		AncientWarfareCore.LOG.info("Loaded {} special crops and {} kinds of soil", crops.size(), soils.size());
	}

	public static void use(List<Entry> entries) {
		// A block that is named goes before a tag that has it, whatever the files are called.
		List<Entry> sorted = entries.stream().sorted(java.util.Comparator.comparing(e -> e.block.startsWith("#"))).toList();
		crops = sorted.stream().filter(e -> e.kind != Kind.SOIL).toList();
		soils = sorted.stream().filter(e -> e.kind == Kind.SOIL).toList();
	}

	public static List<Entry> parse(Map<ResourceLocation, JsonElement> files, ICondition.IContext conditions, List<String> errors) {
		List<Entry> out = new ArrayList<>();
		new TreeMap<>(files).forEach((id, json) -> {
			try {
				if (DataFiles.active(json, "farming file", conditions)) {
					out.add(fromJson(json.getAsJsonObject()));
				}
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		});
		return out;
	}

	private static Entry fromJson(JsonObject json) {
		ReplacementRule.unknownKeys(json, Set.of(DataFiles.CONDITIONS, "comment", "kind", "block", "height", "ripe", "tilled"), "farming file");
		String name = GsonHelper.getAsString(json, "kind");
		Kind kind = java.util.Arrays.stream(Kind.values()).filter(k -> k.key().equals(name)).findFirst().orElseThrow(() -> new JsonParseException("unknown kind " + name));
		String block = GsonHelper.getAsString(json, "block");
		boolean tag = block.startsWith("#");
		ResourceLocation id = ResourceLocation.parse(tag ? block.substring(1) : block);
		if (!tag && !BuiltInRegistries.BLOCK.containsKey(id)) {
			throw new JsonParseException("there is no block " + id + "; name its mod in the conditions if it may be missing");
		}
		int height = GsonHelper.getAsInt(json, "height", 1);
		if (height < 1 || height > 16 || kind == Kind.TALL && !json.has("height")) {
			throw new JsonParseException("height must be from 1 to 16");
		}
		Map<String, String> ripe = new HashMap<>();
		if (kind == Kind.RIPE) {
			GsonHelper.getAsJsonObject(json, "ripe").entrySet().forEach(e -> ripe.put(e.getKey(), e.getValue().getAsString()));
		}
		Block tilled = null;
		if (json.has("tilled")) {
			ResourceLocation to = ResourceLocation.parse(GsonHelper.getAsString(json, "tilled"));
			tilled = BuiltInRegistries.BLOCK.getOptional(to).orElseThrow(() -> new JsonParseException("there is no block " + to));
		}
		return new Entry(kind, (tag ? "#" : "") + id, height, Map.copyOf(ripe), tilled);
	}
}
