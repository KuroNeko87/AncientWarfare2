package net.shadowmage.ancientwarfare.structure.config;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;
import net.shadowmage.ancientwarfare.structure.gate.GateType;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class AWStructureConfig {
	public static final ModConfigSpec SPEC;
	public static final ModConfigSpec.IntValue MAX_VOLUME;
	public static final ModConfigSpec.IntValue PERMISSION_LEVEL;
	public static final ModConfigSpec.IntValue BLOCKS_PER_TICK;
	public static final ModConfigSpec.BooleanValue TOWNS;
	public static final ModConfigSpec.DoubleValue TOWN_CHANCE;
	public static final ModConfigSpec.IntValue TOWN_DISTANCE;
	public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_TOWNS;
	public static final ModConfigSpec.IntValue INSTANT_VOLUME;
	public static final ModConfigSpec.IntValue LARGE_UNDO;
	public static final ModConfigSpec.IntValue GATE_SIZE;
	public static final ModConfigSpec.BooleanValue GATE_GUARDS;
	public static final Map<GateType, ModConfigSpec.IntValue> GATE_HEALTH = new EnumMap<>(GateType.class);
	public static final ModConfigSpec.IntValue SITE_INTERVAL;
	public static final ModConfigSpec.BooleanValue SITE_FREE;
	public static final ModConfigSpec.BooleanValue SITE_CLEARS;
	public static final ModConfigSpec.IntValue SPAWNER_INTERVAL;
	public static final ModConfigSpec.IntValue SPAWNER_CHECKS;
	public static final ModConfigSpec.IntValue SPAWNER_SPAWNS;
	public static final ModConfigSpec.IntValue RESIDENTS_RANGE;
	public static final ModConfigSpec.IntValue LEGACY_REARM;
	public static final ModConfigSpec.DoubleValue COUNT_PER_PLAYER;
	public static final ModConfigSpec.DoubleValue HEALTH_PER_PLAYER;
	private static final Map<String, ModConfigSpec.DoubleValue> HEALTH = new HashMap<>();
	private static final Map<String, ModConfigSpec.DoubleValue> DAMAGE = new HashMap<>();
	public static final ModConfigSpec.IntValue CONQUEST_THRESHOLD;
	public static final ModConfigSpec.IntValue NORMAL_RESISTANCE;
	public static final ModConfigSpec.IntValue ELITE_RESISTANCE;
	public static final ModConfigSpec.IntValue BOSS_RESISTANCE;
	public static final ModConfigSpec.IntValue SPAWNER_RESISTANCE;
	public static final ModConfigSpec.IntValue HIGHLIGHT;
	public static final ModConfigSpec.BooleanValue CHEST_PROTECTION;
	public static final ModConfigSpec.BooleanValue ALLOW_STEALING;
	public static final ModConfigSpec.BooleanValue BLOCK_PROTECTION;
	public static final ModConfigSpec.DoubleValue BLOCK_PROTECTION_FACTOR;
	public static final ModConfigSpec.EnumValue<PerPlayer> LOOT_PER_PLAYER;
	public static final ModConfigSpec.BooleanValue LOOTR_HANDOVER;
	public static final ModConfigSpec.BooleanValue LOOT_TRAPS;

	public static final ModConfigSpec.ConfigValue<List<? extends String>> SCANNER_SKIPPED;
	public static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_ENTITIES;
	public static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_LOOT;

	public static final ModConfigSpec.BooleanValue WORLDGEN;
	public static final ModConfigSpec.BooleanValue WORLDGEN_BUILDINGS;
	public static final ModConfigSpec.DoubleValue GENERATION_CHANCE;
	public static final ModConfigSpec.DoubleValue CLUSTER_VALUE;
	public static final ModConfigSpec.IntValue SPAWN_PROTECTION;
	public static final ModConfigSpec.ConfigValue<List<? extends String>> MOD_DISTANCE;
	public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_TERRITORIES;

	/** Whether each player finds their own loot in Ancient Warfare containers. */
	public enum PerPlayer { AUTO, ALWAYS, NEVER }

	static {
		ModConfigSpec.Builder b = new ModConfigSpec.Builder();
		b.push("authoring");
		MAX_VOLUME = b.comment("Largest building, in blocks including air, that can be recorded, previewed or placed at once.")
				.defineInRange("max_volume", 4_000_000, 1, 64_000_000);
		PERMISSION_LEVEL = b.comment("Operator level needed to record, export, preview, place and undo buildings.").defineInRange("permission_level", 2, 1, 4);
		BLOCKS_PER_TICK = b.comment("Blocks placed per tick while a large building goes up. Lower it if the server lags during placement.").defineInRange("blocks_per_tick", 4096, 16, 1_000_000);
		INSTANT_VOLUME = b.comment("Buildings up to this many blocks (width x height x depth) are placed at once and can be undone. Larger ones go up over time.").defineInRange("instant_volume", 250_000, 0, 4_000_000);
		LARGE_UNDO = b.comment("How many larger buildings per dimension can be taken back, also after a restart. What stood there before is kept in the world folder under data/ancientwarfare_undo. 0: none.").defineInRange("remember_large_buildings", 10, 0, 1000);
		SCANNER_SKIPPED = ids(b.comment("Blocks that are recorded as air when a building is exported, for example some that crash when they are copied. Ids, or patterns with *."), "scanner_skipped_blocks");
		b.pop();
		b.comment("Gates").push("gates");
		GATE_SIZE = b.comment("Longest side of a gate that players may place.").defineInRange("max_size", 21, 1, 64);
		GATE_GUARDS = b.comment("People of a faction open their own gates when they walk up to them, and close them behind them. Drawbridges only move for players and redstone.").define("guards_open_gates", true);
		b.push("health");
		for (GateType type : GateType.values()) {
			GATE_HEALTH.put(type, b.defineInRange(type.key(), 80, 1, 100_000));
		}
		b.pop(2);
		b.comment("Building in survival, with materials.").push("construction");
		SITE_INTERVAL = b.comment("Ticks between two blocks of a construction site.").defineInRange("ticks_per_block", 5, 1, 1200);
		SITE_FREE = b.comment("Construction sites need no materials.").define("free", false);
		SITE_CLEARS = b.comment("Construction sites dig away what is in the way. What they dig up drops. Off: they wait until a player has cleared the place.").define("clear_ground", true);
		b.pop();
		b.comment("Advanced spawners. The defaults repeat 1.12.2.").push("spawners");
		SPAWNER_INTERVAL = b.comment("Ticks between searches for spawners near players.").defineInRange("search_interval", 5, 1, 100);
		SPAWNER_CHECKS = b.comment("Most spawners worked on per tick, per dimension. The rest wait for the next tick.").defineInRange("checks_per_tick", 32, 1, 10_000);
		RESIDENTS_RANGE = b.comment("People who belong to a building, and come once, are there when a player is at least this near, in blocks, so that nobody sees them appear. Spawners with a larger range keep it. An ambush by enemies, with a range below 8, stays one. 0: as the buildings say, as in 1.12.2.").defineInRange("residents_range", 40, 0, 128);
		SPAWNER_SPAWNS = b.comment("Most creatures spawned per tick, per dimension. A single wave may go over it.").defineInRange("spawns_per_tick", 24, 1, 10_000);
		LEGACY_REARM = b.comment("Ticks until a used-up spawner of an old building starts again, except single guards. 0: never, as in 1.12.2. 24000 is one day.",
				"Spawners with an encounter file use the setting in that file.").defineInRange("rearm_old_spawners", 0, 0, Integer.MAX_VALUE);
		COUNT_PER_PLAYER = b.comment("Share of extra creatures per additional player nearby. 0.5 means half as many again. Single guards and bosses stay single.").defineInRange("extra_count_per_player", 0.0D, 0.0D, 10.0D);
		HEALTH_PER_PLAYER = b.comment("Share of extra health per additional player nearby.").defineInRange("extra_health_per_player", 0.0D, 0.0D, 10.0D);
		EXCLUDED_ENTITIES = ids(b.comment("Creatures that no spawner or trap may bring, and that the settings windows do not offer. Their spawners stay as they are. Ids, or patterns with *.",
				"To put another creature in their place use a replacement rule with \"when_present\"."), "excluded_entities");
		b.push("difficulty");
		for (String d : List.of("easy", "normal", "hard")) {
			HEALTH.put(d, b.defineInRange(d + "_health", 1.0D, 0.1D, 100.0D));
			DAMAGE.put(d, b.defineInRange(d + "_damage", 1.0D, 0.0D, 100.0D));
		}
		b.pop(2);
		b.comment("Claiming a building. Each living defender and each unused spawner adds its resistance; the total must stay below the threshold.").push("conquest");
		CONQUEST_THRESHOLD = b.defineInRange("threshold", 5, 1, 100_000);
		NORMAL_RESISTANCE = b.defineInRange("normal", 1, 0, 1000);
		ELITE_RESISTANCE = b.defineInRange("elite", 2, 0, 1000);
		BOSS_RESISTANCE = b.defineInRange("boss", 5, 0, 1000);
		SPAWNER_RESISTANCE = b.comment("For each spawner of enemies that has not been used up, whatever would come out of it. An encounter file can set its own.").defineInRange("spawner", 1, 0, 1000);
		HIGHLIGHT = b.comment("How long those glow who keep you from taking a building or opening a chest, in ticks. 6000 is five minutes.").defineInRange("highlight_duration", 6000, 0, 1_000_000);
		b.pop();
		b.comment("What belongs to a building until somebody takes it at its flag.").push("property");
		CHEST_PROTECTION = b.comment("Containers that came with a building cannot simply be opened.").define("loot_chest_protection", true);
		ALLOW_STEALING = b.comment("On: they open while nobody of the building sees you. Off: only after the building is taken and nobody who fights is left. Means nothing without loot_chest_protection.").define("allow_stealing", true);
		BLOCK_PROTECTION = b.comment("Walls and loot containers of a building with a flag are slow to dig through.").define("block_protection", true);
		BLOCK_PROTECTION_FACTOR = b.comment("How many times as long it takes.").defineInRange("block_protection_multiplier", 100.0D, 1.0D, 1_000_000.0D);
		b.pop();
		b.push("loot");
		LOOT_PER_PLAYER = b.comment("AUTO: each player gets their own loot if Lootr is installed.").defineEnum("per_player", PerPlayer.AUTO);
		LOOTR_HANDOVER = b.comment("Turn loot chests without traps or messages into vanilla chests when a building is placed, so that Lootr takes them over completely.").define("hand_chests_to_lootr", true);
		EXCLUDED_LOOT = ids(b.comment("Loot tables that the settings window of a loot chest does not offer. Tables of blocks are never offered. Ids, or patterns with *."), "excluded_loot_tables");
		LOOT_TRAPS = b.comment("Allow potion traps and creatures in loot containers.").define("traps", true);
		b.pop();
		b.comment("Buildings that come into new land by themselves. Which, and where, is in their files. A world made without structures gets none.").push("worldgen");
		WORLDGEN = b.comment("Off: nothing of Ancient Warfare comes into the world by itself.").define("enabled", true);
		WORLDGEN_BUILDINGS = b.comment("Single buildings.").define("buildings", true);
		GENERATION_CHANCE = b.comment("The chance that a building is tried in a new chunk. Most tries fail, because the ground does not suit it or its territory has enough already.").defineInRange("generation_chance", 0.075D, 0.0D, 1.0D);
		CLUSTER_VALUE = b.comment("How much a territory may build for each of its chunks. Every building has its price, the cluster_value in its file. Files of territories multiply this.").defineInRange("chunk_cluster_value", 1.0D, 0.0D, 1000.0D);
		TOWNS = b.comment("Whole towns, with walls, streets and houses. What they are made of is in data/<namespace>/aw_towns.").define("towns", true);
		TOWN_CHANCE = b.comment("The chance that a town is tried in a new chunk. Few places are flat and wide enough, and town_distance keeps them apart, so far fewer come.").defineInRange("town_chance", 0.125D, 0.0D, 1.0D);
		TOWN_DISTANCE = b.comment("From the middle of one town to the next, in blocks.").defineInRange("town_distance", 1440, 0, 1_000_000);
		DISABLED_TOWNS = ids(b.comment("Kinds of towns that never come. /aw worldgen towns names them. Ids, or patterns with *."), "disabled_towns");
		SPAWN_PROTECTION = b.comment("No buildings this near to where the world begins, in blocks.").defineInRange("spawn_protection_radius", 400, 0, 1_000_000);
		MOD_DISTANCE = b.comment("How far from the beginning of the world buildings come that were made with things of a certain mod, as \"mod=blocks\".")
				.defineListAllowEmpty(List.of("mod_distance_from_spawn"), () -> List.of("iceandfire=1000", "ebwizardry=500"), () -> "mod=500", o -> o instanceof String t && t.matches("\\s*[a-z0-9_.-]+\\s*=\\s*[0-9]{1,8}\\s*"));
		DISABLED_TERRITORIES = b.comment("Territories that never come, with all their buildings. /aw worldgen list names them.").defineListAllowEmpty(List.of("disabled_territories"), List::of, () -> "empire", o -> o instanceof String);
		b.pop();
		SPEC = b.build();
	}

	private AWStructureConfig() {}

	private static ModConfigSpec.ConfigValue<List<? extends String>> ids(ModConfigSpec.Builder b, String name) {
		return b.defineListAllowEmpty(List.of(name), List::of, o -> o instanceof String);
	}

	public static boolean lists(ModConfigSpec.ConfigValue<List<? extends String>> setting, ResourceLocation id) {
		for (String text : setting.get()) {
			if (text.equals(id.toString()) || text.contains("*") && ReplacementRule.glob(text).matcher(id.toString()).matches()) {
				return true;
			}
		}
		return false;
	}

	public static double healthFactor(String difficulty) {
		return HEALTH.containsKey(difficulty) ? HEALTH.get(difficulty).get() : 1.0D;
	}

	public static double damageFactor(String difficulty) {
		return DAMAGE.containsKey(difficulty) ? DAMAGE.get(difficulty).get() : 1.0D;
	}
}
