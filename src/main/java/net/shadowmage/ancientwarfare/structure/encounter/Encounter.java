package net.shadowmage.ancientwarfare.structure.encounter;

import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.shadowmage.ancientwarfare.core.item.ItemData;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * What an advanced spawner does. Read from data/&lt;namespace&gt;/aw_encounters/&lt;name&gt;.json, or built from the settings a 1.12.2 spawner carries.
 * Both go through the same code, so old spawners behave as before unless the config says otherwise.
 */
public record Encounter(List<Pool> pools, @Nullable Budget budget, Activation activation, Timing timing, Limits limits, int spawnRange, int yOffset,
		Scaling scaling, Rearm rearm, Conquest conquest, Reward reward) {

	public enum Rank { NORMAL, ELITE, BOSS }

	public enum Redstone { IGNORE, WHILE_POWERED, PULSE }

	/** How often a finished encounter comes back. */
	public enum RearmMode { NEVER, COOLDOWN }

	public record Range(int min, int max) {
		public int roll(RandomSource random) {
			return max <= min ? min : random.nextInt(min, max + 1);
		}

		/** A number, or [smallest, largest]. */
		public static Range parse(JsonElement e) {
			int min = e.isJsonArray() ? e.getAsJsonArray().get(0).getAsInt() : e.getAsInt();
			int max = e.isJsonArray() ? e.getAsJsonArray().get(1).getAsInt() : min;
			if (min < 0 || max < min) {
				throw new JsonParseException("a range is [smallest, largest] and not negative");
			}
			return new Range(min, max);
		}
	}

	/** {@code legacyCount}: the old spawner never quite reached the maximum. {@code total}: how many may ever come from this entry, negative for no limit. */
	public record Entry(ResourceLocation entity, int weight, Range count, boolean legacyCount, int total, int cost, Rank rank, String faction, String name,
			CompoundTag nbt, Map<EquipmentSlot, Gear> equipment, List<Spell> spells, Map<ResourceLocation, Double> attributes, boolean bossBar, boolean legacyNbt) {
		int roll(RandomSource random) {
			return legacyCount ? count.min + (count.max > count.min ? random.nextInt(count.max - count.min) : 0) : count.roll(random);
		}
	}

	public record Gear(ResourceLocation item, @Nullable CompoundTag components, float dropChance) {}

	public record Spell(ResourceLocation id, int level, int cooldown) {}

	public record Pool(int weight, List<Entry> entries, Set<String> difficulties, int minPlayers, int maxPlayers) {}

	/** With a budget, entries of the chosen pool are bought at random until the points run out. Without one, every entry of the pool comes. */
	public record Budget(int base, int perPlayer, Map<String, Double> difficulty) {
		int points(String difficultyKey, int players) {
			return Mth.floor((base + perPlayer * (double) Math.max(0, players - 1)) * difficulty.getOrDefault(difficultyKey, 1.0D));
		}
	}

	public record Activation(int playerRange, boolean lineOfSight, Redstone redstone, int maxLight, boolean creativeCounts, boolean ignoreFriends) {}

	public record Timing(Range delay, int firstDelay) {}

	/** {@code nearby} counts anything alive in {@code nearbyRange}; {@code alive} only what this spawner made. 0 means no limit. */
	public record Limits(int nearby, int nearbyRange, int alive) {}

	/** Extra strength per additional player nearby. Added to the server-wide values. */
	public record Scaling(double countPerPlayer, double healthPerPlayer, double damagePerPlayer) {}

	public record Rearm(RearmMode mode, int cooldown) {}

	/** {@code resistance}: weight of this spawner when someone tries to claim the building; -1 for the one in the settings. */
	public record Conquest(int resistance, boolean endsWhenConquered) {}

	public record Reward(int experience, @Nullable ResourceLocation lootTable) {}

	private static final Set<String> KEYS = Set.of("comment", DataFiles.CONDITIONS, "pools", "budget", "activation", "timing", "limits", "spawn", "scaling", "rearm",
			"conquest", "reward");

	public static Encounter fromJson(JsonObject json) {
		known(json, KEYS, "encounter");
		List<Pool> pools = new ArrayList<>();
		for (JsonElement e : GsonHelper.getAsJsonArray(json, "pools")) {
			pools.add(pool(GsonHelper.convertToJsonObject(e, "pool")));
		}
		if (pools.isEmpty()) {
			throw new JsonParseException("needs at least one pool");
		}
		Budget budget = null;
		if (json.has("budget")) {
			JsonObject b = object(json, "budget", Set.of("points", "per_player", "difficulty"));
			Map<String, Double> difficulty = new LinkedHashMap<>();
			object(b, "difficulty", Set.of("peaceful", "easy", "normal", "hard")).entrySet().forEach(d -> difficulty.put(d.getKey(), d.getValue().getAsDouble()));
			budget = new Budget(in(GsonHelper.getAsInt(b, "points"), 1, 10_000, "budget points"), GsonHelper.getAsInt(b, "per_player", 0), difficulty);
		}
		JsonObject a = object(json, "activation", Set.of("player_range", "line_of_sight", "redstone", "max_light", "creative_players", "ignore_friends"));
		Activation activation = new Activation(in(GsonHelper.getAsInt(a, "player_range", 16), 1, 128, "player_range"), GsonHelper.getAsBoolean(a, "line_of_sight", false),
				one(Redstone.class, GsonHelper.getAsString(a, "redstone", "ignore")), GsonHelper.getAsInt(a, "max_light", 15), GsonHelper.getAsBoolean(a, "creative_players", false),
				GsonHelper.getAsBoolean(a, "ignore_friends", true));
		JsonObject t = object(json, "timing", Set.of("delay", "first_delay"));
		Range delay = t.has("delay") ? Range.parse(t.get("delay")) : new Range(200, 400);
		JsonObject l = object(json, "limits", Set.of("nearby", "nearby_range", "alive"));
		JsonObject s = object(json, "spawn", Set.of("range", "y_offset"));
		JsonObject c = object(json, "scaling", Set.of("count_per_player", "health_per_player", "damage_per_player"));
		JsonObject r = object(json, "rearm", Set.of("mode", "cooldown"));
		JsonObject q = object(json, "conquest", Set.of("resistance", "ends_when_conquered"));
		JsonObject w = object(json, "reward", Set.of("experience", "loot_table"));
		return new Encounter(List.copyOf(pools), budget, activation, new Timing(delay, GsonHelper.getAsInt(t, "first_delay", 0)),
				new Limits(GsonHelper.getAsInt(l, "nearby", 0), GsonHelper.getAsInt(l, "nearby_range", 8), GsonHelper.getAsInt(l, "alive", 0)),
				in(GsonHelper.getAsInt(s, "range", 4), 0, 32, "spawn range"), GsonHelper.getAsInt(s, "y_offset", 0),
				new Scaling(GsonHelper.getAsDouble(c, "count_per_player", 0), GsonHelper.getAsDouble(c, "health_per_player", 0), GsonHelper.getAsDouble(c, "damage_per_player", 0)),
				new Rearm(one(RearmMode.class, GsonHelper.getAsString(r, "mode", "never")), in(GsonHelper.getAsInt(r, "cooldown", 24000), 20, Integer.MAX_VALUE, "cooldown")),
				new Conquest(q.has("resistance") ? in(GsonHelper.getAsInt(q, "resistance"), 0, 1000, "resistance") : -1, GsonHelper.getAsBoolean(q, "ends_when_conquered", true)),
				new Reward(GsonHelper.getAsInt(w, "experience", 0), w.has("loot_table") ? id(GsonHelper.getAsString(w, "loot_table")) : null));
	}

	private static Pool pool(JsonObject json) {
		known(json, Set.of("weight", "entries", "difficulties", "min_players", "max_players", "comment"), "pool");
		List<Entry> entries = new ArrayList<>();
		for (JsonElement e : GsonHelper.getAsJsonArray(json, "entries")) {
			entries.add(entry(GsonHelper.convertToJsonObject(e, "entry")));
		}
		if (entries.isEmpty()) {
			throw new JsonParseException("a pool needs entries");
		}
		List<String> difficulties = new ArrayList<>();
		GsonHelper.getAsJsonArray(json, "difficulties", new JsonArray()).forEach(d -> difficulties.add(d.getAsString()));
		return new Pool(in(GsonHelper.getAsInt(json, "weight", 1), 1, 1_000_000, "weight"), List.copyOf(entries), Set.copyOf(difficulties),
				GsonHelper.getAsInt(json, "min_players", 0), GsonHelper.getAsInt(json, "max_players", Integer.MAX_VALUE));
	}

	private static Entry entry(JsonObject json) {
		known(json, Set.of("entity", "weight", "count", "total", "cost", "rank", "faction", "name", "nbt", "equipment", "spells", "attributes", "boss_bar", "comment"), "entry");
		Rank rank = one(Rank.class, GsonHelper.getAsString(json, "rank", "normal"));
		Map<EquipmentSlot, Gear> gear = new EnumMap<>(EquipmentSlot.class);
		GsonHelper.getAsJsonObject(json, "equipment", new JsonObject()).entrySet().forEach(e -> {
			EquipmentSlot slot;
			try {
				slot = EquipmentSlot.byName(e.getKey());
			}
			catch (IllegalArgumentException x) {
				throw new JsonParseException("unknown equipment slot '" + e.getKey() + "'");
			}
			if (e.getValue().isJsonPrimitive()) {
				gear.put(slot, new Gear(id(e.getValue().getAsString()), null, 0.085F));
			} else {
				JsonObject g = e.getValue().getAsJsonObject();
				known(g, Set.of("item", "components", "drop_chance"), "equipment");
				gear.put(slot, new Gear(id(GsonHelper.getAsString(g, "item")), g.has("components") ? ItemData.components(g.get("components")) : null, GsonHelper.getAsFloat(g, "drop_chance", 0.085F)));
			}
		});
		List<Spell> spells = new ArrayList<>();
		for (JsonElement e : GsonHelper.getAsJsonArray(json, "spells", new JsonArray())) {
			JsonObject o = GsonHelper.convertToJsonObject(e, "spell");
			known(o, Set.of("spell", "level", "cooldown"), "spell");
			spells.add(new Spell(id(GsonHelper.getAsString(o, "spell")), in(GsonHelper.getAsInt(o, "level", 1), 1, 100, "spell level"), in(GsonHelper.getAsInt(o, "cooldown", 100), 20, 72000, "spell cooldown")));
		}
		Map<ResourceLocation, Double> attributes = new LinkedHashMap<>();
		GsonHelper.getAsJsonObject(json, "attributes", new JsonObject()).entrySet().forEach(e -> attributes.put(id(e.getKey()), e.getValue().getAsDouble()));
		return new Entry(id(GsonHelper.getAsString(json, "entity")), in(GsonHelper.getAsInt(json, "weight", 1), 1, 1_000_000, "weight"),
				json.has("count") ? Range.parse(json.get("count")) : new Range(1, 1), false, GsonHelper.getAsInt(json, "total", -1),
				in(GsonHelper.getAsInt(json, "cost", 1), 1, 10_000, "cost"), rank, GsonHelper.getAsString(json, "faction", ""), GsonHelper.getAsString(json, "name", ""),
				json.has("nbt") ? snbt(json.get("nbt")) : new CompoundTag(), gear, List.copyOf(spells), attributes, GsonHelper.getAsBoolean(json, "boss_bar", rank == Rank.BOSS), false);
	}

	/** The settings of a 1.12.2 advanced spawner, with its defaults and its quirks. */
	public static Encounter legacy(CompoundTag tag) {
		List<Pool> pools = new ArrayList<>();
		for (Tag g : tag.getList("spawnGroups", Tag.TAG_COMPOUND)) {
			CompoundTag group = (CompoundTag) g;
			List<Entry> entries = new ArrayList<>();
			for (Tag s : group.getList("settingsList", Tag.TAG_COMPOUND)) {
				CompoundTag e = (CompoundTag) s;
				ResourceLocation id = ResourceLocation.tryParse(e.getString("entityId"));
				if (id == null || id.getPath().isEmpty() || e.getInt("remainingSpawnCount") == 0) {
					continue;
				}
				CompoundTag custom = e.getCompound("customTag");
				String path = id.getPath();
				Rank rank = path.contains("leader") ? Rank.BOSS : path.contains("elite") ? Rank.ELITE : Rank.NORMAL;
				entries.add(new Entry(id, 1, new Range(Math.max(0, e.getInt("minToSpawn")), Math.max(e.getInt("minToSpawn"), e.getInt("maxToSpawn"))), true,
						e.getInt("remainingSpawnCount"), 1, rank, custom.getString("factionName"), "", custom, Map.of(), List.of(), Map.of(), false, true));
			}
			if (!entries.isEmpty()) {
				pools.add(new Pool(Math.max(1, group.getInt("groupWeight")), entries, Set.of(), 0, Integer.MAX_VALUE));
			}
		}
		Redstone redstone = !tag.getBoolean("respondToRedstone") ? Redstone.IGNORE : tag.getBoolean("redstoneMode") ? Redstone.PULSE : Redstone.WHILE_POWERED;
		int min = Math.max(10, tag.getInt("minDelay"));
		return new Encounter(pools, null, new Activation(tag.getInt("playerRange"), false, redstone, tag.getBoolean("lightSensitive") ? 7 : 15, tag.getBoolean("debugMode"),
						!tag.contains("ignoreFriends") || tag.getBoolean("ignoreFriends")),
				new Timing(new Range(min, Math.max(min, tag.getInt("maxDelay"))), Math.max(0, tag.getInt("spawnDelay"))),
				new Limits(tag.getInt("mobRange") > 0 ? tag.getInt("maxNearbyMonsters") : 0, tag.getInt("mobRange"), 0), Mth.clamp(tag.getInt("spawnRange"), 0, 32),
				tag.getInt("spawnYOffset"), new Scaling(0, 0, 0), new Rearm(RearmMode.NEVER, 24000), new Conquest(-1, true), new Reward(tag.getInt("xpToDrop"), null));
	}

	/** A guard post: one creature, once. The old spawner put these back if the creature despawned. */
	public boolean single() {
		return budget == null && pools.size() == 1 && pools.get(0).entries.size() == 1 && pools.get(0).entries.get(0).total == 1;
	}

	/** People of a faction who come once and live there, and not what comes again and again. */
	public boolean residents() {
		List<Entry> all = entries();
		return budget == null && !all.isEmpty() && all.stream().allMatch(e -> e.total > 0 && !e.faction.isEmpty());
	}

	public List<Entry> entries() {
		return pools.stream().flatMap(p -> p.entries.stream()).toList();
	}

	private static JsonObject object(JsonObject json, String key, Set<String> keys) {
		JsonObject o = GsonHelper.getAsJsonObject(json, key, new JsonObject());
		known(o, keys, key);
		return o;
	}

	private static void known(JsonObject json, Set<String> keys, String where) {
		ReplacementRule.unknownKeys(json, keys, where);
	}

	private static int in(int value, int min, int max, String what) {
		if (value < min || value > max) {
			throw new JsonParseException(what + " must be " + min + " to " + max);
		}
		return value;
	}

	private static <T extends Enum<T>> T one(Class<T> type, String text) {
		try {
			return Enum.valueOf(type, text.toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException e) {
			throw new JsonParseException("'" + text + "' must be one of " + List.of(type.getEnumConstants()).toString().toLowerCase(Locale.ROOT));
		}
	}

	private static ResourceLocation id(String text) {
		ResourceLocation id = ResourceLocation.tryParse(text);
		if (id == null) {
			throw new JsonParseException("'" + text + "' is not a valid id");
		}
		return id;
	}

	private static CompoundTag snbt(JsonElement e) {
		try {
			return TagParser.parseTag(e.isJsonPrimitive() ? e.getAsString() : e.toString());
		}
		catch (CommandSyntaxException x) {
			throw new JsonParseException("nbt cannot be read: " + x.getMessage());
		}
	}
}
