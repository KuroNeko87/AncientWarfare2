package net.shadowmage.ancientwarfare.vehicle.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** What vehicles are, from datapacks. Speeds are blocks a second and degrees a second. */
public final class Vehicles {
	public static final DataFolder<Kind> KINDS = new DataFolder<>("aw_vehicles", Vehicles::kind);
	public static final DataFolder<Material> MATERIALS = new DataFolder<>("aw_vehicle_materials", Vehicles::material);
	public static final DataFolder<Upgrade> UPGRADES = new DataFolder<>("aw_vehicle_upgrades", Vehicles::upgrade);
	/** By the item. */
	public static final DataFolder<Ammunition> AMMUNITION = new DataFolder<>("aw_ammunition", Ammunition::read);
	public static final List<DataFolder<?>> FOLDERS = List.of(MATERIALS, UPGRADES, AMMUNITION, KINDS);

	private Vehicles() {}

	public enum Mechanism {
		BALLISTA, CATAPULT, TREBUCHET, CANNON, ROCKETS, RAM
	}

	public enum Aims {
		NOTHING, PITCH, POWER
	}

	public enum Bay {
		AMMUNITION, UPGRADE, ARMOR, STORAGE;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** As seen from above, looking ahead. */
	public record Spot(float forward, float side, float up) {
		static final Spot ZERO = new Spot(0, 0, 0);
	}

	public record Sound(ResourceLocation sound, float volume) {}

	/** @param damage of the blow of a ram @param turret how far it turns to each side, 0 if it does not @param pivot where it turns @param muzzle where the missile leaves it, seen from there */
	public record Weapon(Mechanism mechanism, float pitchMin, float pitchMax, Aims aims, float turret, float launchSpeed, float accuracy, float mostWeight, float damage, int reload, Spot pivot, Spot muzzle, @Nullable Sound fire, @Nullable Sound reloading) {}

	public record Engineers(boolean mayUse, List<ResourceLocation> ammunition) {}

	/** @param looks whose model and pictures it has */
	public record Kind(ResourceLocation id, ResourceLocation looks, ResourceLocation material, boolean boat, float width, float height, float health, float weight, float speed, float turning, Spot rider, boolean stands, boolean turnsWithTurret,
			int[] bays, @Nullable Weapon weapon, List<ResourceLocation> ammunition, List<ResourceLocation> oversized, List<ResourceLocation> upgrades, Engineers engineers, List<String> traits) {
		public int bay(Bay bay) {
			return bays[bay.ordinal()];
		}

		public Level level(int level) {
			Material m = MATERIALS.get(material);
			return m == null || m.levels.isEmpty() ? Level.PLAIN : m.levels.get(Math.clamp(level, 0, m.levels.size() - 1));
		}

		public int levels() {
			Material m = MATERIALS.get(material);
			return m == null ? 1 : Math.max(1, m.levels.size());
		}
	}

	/** Factors. */
	public record Level(float health, float speed, float turning, float weight, float accuracy) {
		static final Level PLAIN = new Level(1, 1, 1, 1, 1);
	}

	public record Material(List<Level> levels) {}

	/** @param vehicles that take it, beside those whose own file names it @param speed blocks a second @param accuracy percent @param reload percent of the time @param protection percent, for general, fire and explosion */
	public record Upgrade(Bay bay, float speed, float turning, float accuracy, float reload, float launchSpeed, float pitch, float pitchRange, float weight, float[] protection, List<ResourceLocation> vehicles) {}

	/** For things whose file was taken away: they keep what they hold, but do nothing. */
	public static Kind unknown(ResourceLocation id) {
		return new Kind(id, id, AncientWarfareVehicle.id("wood"), false, 2, 2, 100, 1000, 0, 0, Spot.ZERO, false, false, new int[4], null, List.of(), List.of(), List.of(), new Engineers(false, List.of()), List.of());
	}

	// ---- reading

	private static Kind kind(ResourceLocation id, JsonObject o) {
		ReplacementRule.unknownKeys(o, Set.of(DataFiles.CONDITIONS, "comment", "looks_like", "material", "moves_on", "width", "height", "health", "weight", "speed", "turning", "rider", "bays", "weapon", "ammunition", "oversized_ammunition", "upgrades",
				"engineers", "traits"), "vehicle");
		JsonObject rider = part(o, "rider");
		ReplacementRule.unknownKeys(rider, Set.of("forward", "side", "up", "stands", "turns_with_turret"), "rider");
		JsonObject b = part(o, "bays");
		ReplacementRule.unknownKeys(b, Set.of("ammunition", "upgrade", "armor", "storage"), "bays");
		int[] bays = new int[Bay.values().length];
		for (Bay bay : Bay.values()) {
			bays[bay.ordinal()] = (int) in(b, bay.key(), 0, 0, bay == Bay.STORAGE ? 540 : 6);
		}
		JsonObject e = part(o, "engineers");
		ReplacementRule.unknownKeys(e, Set.of("may_use", "ammunition"), "engineers");
		String on = GsonHelper.getAsString(o, "moves_on", "land");
		if (!on.equals("land") && !on.equals("water")) {
			throw new JsonParseException("moves_on is land or water, not " + on);
		}
		Weapon weapon = o.has("weapon") ? weapon(GsonHelper.getAsJsonObject(o, "weapon")) : null;
		List<String> traits = new ArrayList<>();
		GsonHelper.getAsJsonArray(o, "traits", new JsonArray()).forEach(t -> traits.add(t.getAsString()));
		return new Kind(id, o.has("looks_like") ? id(o, "looks_like") : id, id(o, "material"), on.equals("water"), in(o, "width", 2, 0.5F, 8), in(o, "height", 2, 0.5F, 8), in(o, "health", 100, 1, 1.0E6F),
				in(o, "weight", 1000, 1, 1.0E6F), in(o, "speed", 0, 0, 40), in(o, "turning", 0, 0, 360), spot(rider), GsonHelper.getAsBoolean(rider, "stands", false), GsonHelper.getAsBoolean(rider, "turns_with_turret", false), bays, weapon,
				ids(o, "ammunition"), ids(o, "oversized_ammunition"), ids(o, "upgrades"), new Engineers(GsonHelper.getAsBoolean(e, "may_use", weapon != null), ids(e, "ammunition")), List.copyOf(traits));
	}

	private static Weapon weapon(JsonObject o) {
		ReplacementRule.unknownKeys(o, Set.of("mechanism", "pitch", "aims", "turret", "launch_speed", "accuracy", "most_weight", "damage", "reload_ticks", "pivot", "muzzle", "fire", "reload"), "weapon");
		JsonArray pitch = GsonHelper.getAsJsonArray(o, "pitch");
		if (pitch.size() != 2 || pitch.get(0).getAsFloat() > pitch.get(1).getAsFloat() || Math.abs(pitch.get(0).getAsFloat()) > 90 || Math.abs(pitch.get(1).getAsFloat()) > 90) {
			throw new JsonParseException("pitch must be [lowest, highest], from -90 to 90");
		}
		return new Weapon(one(Mechanism.class, GsonHelper.getAsString(o, "mechanism"), "mechanism"), pitch.get(0).getAsFloat(), pitch.get(1).getAsFloat(), one(Aims.class, GsonHelper.getAsString(o, "aims", "nothing"), "aims"), in(o, "turret", 0, 0, 180),
				in(o, "launch_speed", 0, 0, 200), in(o, "accuracy", 1, 0, 1), in(o, "most_weight", 10, 0, 1000), in(o, "damage", 0, 0, 1.0E6F), (int) in(o, "reload_ticks", 100, 1, 72000), place(o, "pivot"), place(o, "muzzle"), sound(o, "fire"), sound(o, "reload"));
	}

	private static Material material(ResourceLocation id, JsonObject o) {
		ReplacementRule.unknownKeys(o, Set.of(DataFiles.CONDITIONS, "comment", "levels"), "material");
		List<Level> levels = new ArrayList<>();
		GsonHelper.getAsJsonArray(o, "levels").forEach(e -> {
			JsonObject l = GsonHelper.convertToJsonObject(e, "level");
			ReplacementRule.unknownKeys(l, Set.of("health", "speed", "turning", "weight", "accuracy"), "level");
			levels.add(new Level(in(l, "health", 1, 0.01F, 1000), in(l, "speed", 1, 0, 100), in(l, "turning", 1, 0, 100), in(l, "weight", 1, 0.01F, 1000), in(l, "accuracy", 1, 0, 100)));
		});
		if (levels.isEmpty() || levels.size() > 128) {
			throw new JsonParseException("levels: one to 128");
		}
		return new Material(List.copyOf(levels));
	}

	private static Upgrade upgrade(ResourceLocation id, JsonObject o) {
		ReplacementRule.unknownKeys(o, Set.of(DataFiles.CONDITIONS, "comment", "bay", "speed", "turning", "accuracy", "reload", "launch_speed", "pitch", "pitch_range", "weight", "protection", "vehicles"), "upgrade");
		Bay bay = one(Bay.class, GsonHelper.getAsString(o, "bay"), "bay");
		if (bay != Bay.UPGRADE && bay != Bay.ARMOR) {
			throw new JsonParseException("bay is upgrade or armor");
		}
		JsonObject p = part(o, "protection");
		ReplacementRule.unknownKeys(p, Set.of("general", "fire", "explosion"), "protection");
		return new Upgrade(bay, in(o, "speed", 0, -40, 40), in(o, "turning", 0, -360, 360), in(o, "accuracy", 0, -100, 100), in(o, "reload", 0, -99, 1000), in(o, "launch_speed", 0, -200, 200), in(o, "pitch", 0, -90, 90),
				in(o, "pitch_range", 0, -90, 90), in(o, "weight", 0, 0, 1.0E6F), new float[] {in(p, "general", 0, -1000, 100), in(p, "fire", 0, -1000, 100), in(p, "explosion", 0, -1000, 100)}, ids(o, "vehicles"));
	}

	static JsonObject part(JsonObject o, String key) {
		return GsonHelper.getAsJsonObject(o, key, new JsonObject());
	}

	static float in(JsonObject o, String key, float usual, float min, float max) {
		float v = GsonHelper.getAsFloat(o, key, usual);
		if (!(v >= min && v <= max)) {
			throw new JsonParseException(key + " must be from " + min + " to " + max);
		}
		return v;
	}

	static ResourceLocation id(JsonObject o, String key) {
		ResourceLocation id = ResourceLocation.tryParse(GsonHelper.getAsString(o, key));
		if (id == null) {
			throw new JsonParseException(key + " is no id");
		}
		return id;
	}

	static List<ResourceLocation> ids(JsonObject o, String key) {
		List<ResourceLocation> out = new ArrayList<>();
		GsonHelper.getAsJsonArray(o, key, new JsonArray()).forEach(e -> {
			ResourceLocation id = ResourceLocation.tryParse(e.getAsString());
			if (id == null) {
				throw new JsonParseException(key + ": " + e + " is no id");
			}
			out.add(id);
		});
		return List.copyOf(out);
	}

	static <E extends Enum<E>> E one(Class<E> of, String name, String key) {
		for (E e : of.getEnumConstants()) {
			if (e.name().toLowerCase(Locale.ROOT).equals(name)) {
				return e;
			}
		}
		throw new JsonParseException(key + " cannot be " + name);
	}

	private static Spot spot(JsonObject o) {
		return new Spot(in(o, "forward", 0, -32, 32), in(o, "side", 0, -32, 32), in(o, "up", 0, -32, 32));
	}

	private static Spot place(JsonObject weapon, String key) {
		JsonObject o = part(weapon, key);
		ReplacementRule.unknownKeys(o, Set.of("forward", "side", "up"), key);
		return spot(o);
	}

	@Nullable
	private static Sound sound(JsonObject weapon, String key) {
		if (!weapon.has(key)) {
			return null;
		}
		JsonObject o = GsonHelper.getAsJsonObject(weapon, key);
		ReplacementRule.unknownKeys(o, Set.of("sound", "volume"), key);
		return new Sound(id(o, "sound"), in(o, "volume", 1, 0, 16));
	}
}
