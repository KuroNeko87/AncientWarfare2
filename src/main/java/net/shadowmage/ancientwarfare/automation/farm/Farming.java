package net.shadowmage.ancientwarfare.automation.farm;

import net.minecraft.world.item.ItemStack;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** What the farms know beyond the ordinary, from data/&lt;namespace&gt;/aw_farming. Crops that grow in stages, and trees of logs and leaves, need no file. */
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
		/** Picked when it is ripe, and grows again. */
		PICK,
		/** Sown and fertilized but not harvested: it turns into something else, or carries what is harvested above it. */
		GROW,
		/** No crop: ground that something can be planted on, or that can be tilled. */
		SOIL,
		/** Left alone by the crop farm. */
		IGNORE,
		/** For the tree farm: a trunk and the leaves that belong to it. */
		TREE,
		/** Ground for saplings. */
		TREE_SOIL,
		/** For the fruit farm: picked when ripe, and the plant stays. */
		FRUIT;

		String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** Where the next block of a tree may be, seen from one. */
	public enum Search {
		CONNECTED_UP_OR_LEVEL, CONNECTED_DOWN_OR_LEVEL, CONNECTED_AROUND, ALL_UP_OR_LEVEL, ALL_AROUND;

		String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		boolean takes(int x, int y, int z) {
			int steps = Math.abs(x) + Math.abs(y) + Math.abs(z);
			return steps > 0 && switch (this) {
				case CONNECTED_UP_OR_LEVEL -> steps == 1 && y >= 0;
				case CONNECTED_DOWN_OR_LEVEL -> steps == 1 && y <= 0;
				case CONNECTED_AROUND -> steps == 1;
				case ALL_UP_OR_LEVEL -> y >= 0;
				case ALL_AROUND -> true;
			};
		}
	}

	/** Ids and #tags. */
	public record Blocks(List<String> names) {
		boolean has(BlockState state) {
			for (String n : names) {
				if (n.startsWith("#") ? state.is(TagKey.create(Registries.BLOCK, ResourceLocation.parse(n.substring(1)))) : BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(n)) {
					return true;
				}
			}
			return false;
		}
	}

	/** @param leaves how far they may be from the trunk is in {@code height}; @param picked what the block looks like afterwards; @param drop instead of what the block drops; @param dropMost so many of them at most, one at least; @param keepsOne one goes back into the plant; @param inWater sown into water */
	public record Entry(Kind kind, Blocks block, int height, Map<String, String> ripe, @Nullable Block tilled, Blocks leaves, Search search, Map<String, String> picked, @Nullable Item drop, int dropMost, boolean keepsOne, boolean inWater) {
		ItemStack dropped(RandomSource random) {
			return new ItemStack(drop, 1 + random.nextInt(dropMost));
		}

		boolean matches(BlockState state) {
			return block.has(state);
		}

		/** As it is after picking. Properties the block does not have were refused when the file was read, or are left out for tags. */
		BlockState picked(BlockState state) {
			for (Map.Entry<String, String> e : picked.entrySet()) {
				Property<?> p = state.getBlock().getStateDefinition().getProperty(e.getKey());
				state = p == null ? state : with(state, p, e.getValue());
			}
			return state;
		}

		private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> p, String value) {
			return p.getValue(value).map(v -> state.setValue(p, v)).orElse(state);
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
	private static volatile List<Entry> trees = List.of();
	private static volatile List<Entry> treeSoils = List.of();
	private static volatile List<Entry> fruits = List.of();
	private final ICondition.IContext conditions;

	public Farming(ICondition.IContext conditions) {
		super(new Gson(), "aw_farming");
		this.conditions = conditions;
	}

	public static void clear() {
		use(List.of());
	}

	/** The tree this block is a trunk of, if a file names it. */
	@Nullable
	public static Entry tree(BlockState state) {
		return find(trees, state);
	}

	public static boolean isPartOfTree(BlockState state) {
		return trees.stream().anyMatch(t -> t.matches(state) || t.leaves.has(state));
	}

	public static boolean isTreeSoil(BlockState state) {
		return find(treeSoils, state) != null;
	}

	@Nullable
	public static Entry fruit(BlockState state) {
		return find(fruits, state);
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
		AncientWarfareCore.LOG.info("Loaded {} special crops, {} kinds of soil, {} of trees, {} of ground for trees, {} of fruit", crops.size(), soils.size(), trees.size(), treeSoils.size(), fruits.size());
	}

	public static void use(List<Entry> entries) {
		// A block that is named goes before a tag that has it, whatever the files are called.
		List<Entry> sorted = entries.stream().sorted(java.util.Comparator.comparing(e -> e.block.names.stream().anyMatch(n -> n.startsWith("#")))).toList();
		crops = only(sorted, EnumSet.of(Kind.KEEP_BOTTOM, Kind.TALL, Kind.RIPE, Kind.TAKE, Kind.IGNORE, Kind.PICK, Kind.GROW));
		soils = only(sorted, EnumSet.of(Kind.SOIL));
		trees = only(sorted, EnumSet.of(Kind.TREE));
		treeSoils = only(sorted, EnumSet.of(Kind.TREE_SOIL));
		fruits = only(sorted, EnumSet.of(Kind.FRUIT));
	}

	private static List<Entry> only(List<Entry> all, Set<Kind> kinds) {
		return all.stream().filter(e -> kinds.contains(e.kind)).toList();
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
		ReplacementRule.unknownKeys(json, Set.of(DataFiles.CONDITIONS, "comment", "kind", "block", "height", "ripe", "tilled", "leaves", "leaf_distance", "search", "picked", "drop", "drop_most", "keeps_one", "in_water"), "farming file");
		Kind kind = choice(json, "kind", Kind.values(), Kind::key, null);
		boolean tree = kind == Kind.TREE;
		boolean fruit = kind == Kind.FRUIT || kind == Kind.PICK;
		Blocks block = blocks(json, "block");
		int height = GsonHelper.getAsInt(json, tree ? "leaf_distance" : "height", tree ? 5 : 1);
		if (height < 1 || height > 16 || kind == Kind.TALL && !json.has("height")) {
			throw new JsonParseException((tree ? "leaf_distance" : "height") + " must be from 1 to 16");
		}
		Block tilled = null;
		if (json.has("tilled")) {
			ResourceLocation to = ResourceLocation.parse(GsonHelper.getAsString(json, "tilled"));
			tilled = BuiltInRegistries.BLOCK.getOptional(to).orElseThrow(() -> new JsonParseException("there is no block " + to));
		}
		Item drop = null;
		if (json.has("drop")) {
			ResourceLocation what = ResourceLocation.parse(GsonHelper.getAsString(json, "drop"));
			drop = BuiltInRegistries.ITEM.getOptional(what).orElseThrow(() -> new JsonParseException("there is no item " + what));
		}
		int most = GsonHelper.getAsInt(json, "drop_most", 1);
		if (most < 1 || most > 64 || most > 1 && drop == null) {
			throw new JsonParseException("drop_most must be from 1 to 64, and needs a drop");
		}
		return new Entry(kind, block, height, kind == Kind.RIPE || fruit ? properties(json, "ripe", block) : Map.of(), tilled, tree ? blocks(json, "leaves") : new Blocks(List.of()),
				tree ? choice(json, "search", Search.values(), Search::key, Search.CONNECTED_UP_OR_LEVEL) : Search.CONNECTED_UP_OR_LEVEL, fruit ? properties(json, "picked", block) : Map.of(), drop, most, GsonHelper.getAsBoolean(json, "keeps_one", false), GsonHelper.getAsBoolean(json, "in_water", false));
	}

	private static <T> T choice(JsonObject json, String key, T[] all, java.util.function.Function<T, String> name, @Nullable T otherwise) {
		if (otherwise != null && !json.has(key)) {
			return otherwise;
		}
		String text = GsonHelper.getAsString(json, key);
		return java.util.Arrays.stream(all).filter(k -> name.apply(k).equals(text)).findFirst().orElseThrow(() -> new JsonParseException("unknown " + key + " " + text));
	}

	/** One or a list. */
	private static Blocks blocks(JsonObject json, String key) {
		JsonElement e = json.get(key);
		if (e == null) {
			throw new JsonParseException(key + " is missing");
		}
		List<String> out = new ArrayList<>();
		for (JsonElement one : e.isJsonArray() ? e.getAsJsonArray() : List.of(e)) {
			String text = GsonHelper.convertToString(one, key);
			boolean tag = text.startsWith("#");
			ResourceLocation id = ResourceLocation.parse(tag ? text.substring(1) : text);
			if (!tag && !BuiltInRegistries.BLOCK.containsKey(id)) {
				throw new JsonParseException("there is no block " + id + "; name its mod in the conditions if it may be missing");
			}
			out.add((tag ? "#" : "") + id);
		}
		if (out.isEmpty()) {
			throw new JsonParseException(key + " is empty");
		}
		return new Blocks(List.copyOf(out));
	}

	/** Checked against the blocks that are named one by one. */
	private static Map<String, String> properties(JsonObject json, String key, Blocks blocks) {
		Map<String, String> out = new HashMap<>();
		GsonHelper.getAsJsonObject(json, key).entrySet().forEach(e -> out.put(e.getKey(), e.getValue().getAsString()));
		if (out.isEmpty()) {
			throw new JsonParseException(key + " is empty");
		}
		for (String name : blocks.names) {
			if (!name.startsWith("#")) {
				Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(name));
				out.forEach((k, v) -> {
					Property<?> p = block.getStateDefinition().getProperty(k);
					if (p == null || p.getValue(v).isEmpty()) {
						throw new JsonParseException(name + " has no " + k + " = " + v);
					}
				});
			}
		}
		return Map.copyOf(out);
	}
}
