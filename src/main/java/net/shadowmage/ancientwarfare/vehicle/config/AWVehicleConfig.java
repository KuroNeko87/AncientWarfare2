package net.shadowmage.ancientwarfare.vehicle.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** ancientwarfare-vehicle-server.toml and -client.toml. Health, speed, armor and upgrades are in datapack files. */
public final class AWVehicleConfig {
	public static final ModConfigSpec SERVER;
	public static final ModConfigSpec CLIENT;
	public static final ModConfigSpec.BooleanValue TEAR_UP_GRASS;
	public static final ModConfigSpec.BooleanValue SETUP_TIME;
	public static final ModConfigSpec.IntValue SETUP_TICKS;
	public static final ModConfigSpec.BooleanValue OVERSIZED;
	public static final ModConfigSpec.BooleanValue ACCURACY;
	public static final ModConfigSpec.BooleanValue EXACT_AIM;
	public static final ModConfigSpec.BooleanValue SOLDIERS_NEED_AMMUNITION;
	public static final ModConfigSpec.BooleanValue BREAK_BLOCKS;
	public static final ModConfigSpec.BooleanValue BREAK_EVENTS;
	public static final ModConfigSpec.BooleanValue FIRES;
	public static final ModConfigSpec.BooleanValue FRIENDLY_FIRE;
	public static final ModConfigSpec.BooleanValue RAM_BREAKS;
	public static final ModConfigSpec.IntValue RAM_CHANCE;
	public static final ModConfigSpec.BooleanValue MOUSE_AIM;
	public static final ModConfigSpec.BooleanValue OVERLAY;
	public static final ModConfigSpec.BooleanValue ADVANCED_OVERLAY;
	public static final ModConfigSpec.BooleanValue FIRST_PERSON;
	public static final ModConfigSpec.BooleanValue NAMEPLATES;
	public static final ModConfigSpec.BooleanValue NAMEPLATE_HEALTH;

	static {
		ModConfigSpec.Builder b = new ModConfigSpec.Builder();
		TEAR_UP_GRASS = b.comment("Vehicles that drive turn grass into dirt and break plants in their way, where their driver may change blocks.").define("vehicles_tear_up_grass", true);
		SETUP_TIME = b.comment("A vehicle that was just put down has to be set up before anybody can use it.").define("use_vehicle_setup_time", true);
		SETUP_TICKS = b.comment("How long that takes.").defineInRange("setup_ticks", 100, 1, 72000);
		OVERSIZED = b.comment("Catapults and trebuchets may be loaded with shots that are heavier than they were built for. They fly less far.").define("oversize_ammo_enabled", true);
		ACCURACY = b.comment("Shots stray, the less accurate the vehicle the more. Switched off, all of them go where one aims.").define("adjust_missiles_for_accuracy", true);
		EXACT_AIM = b.comment("Catapults and trebuchets find the power that reaches what one aims at. Switched off, they calculate as in 1.12.2, and mostly fall short.").define("exact_aim", true);
		SOLDIERS_NEED_AMMUNITION = b.comment("Hired siege engineers shoot what is loaded. Switched off, they never run out. Those of factions never do.").define("owned_soldiers_use_ammo", true);
		BREAK_BLOCKS = b.comment("Shots break blocks, where whoever shoots may do so.").define("shots_destroys_blocks", true);
		FIRES = b.comment("Shots may leave fire and lava, where whoever shoots may change blocks.").define("block_fires", true);
		BREAK_EVENTS = b.comment("Tell other mods about each block that a shot or a ram breaks, and leave it if one of them objects.", "Claims of FTB Chunks and Open Parties and Claims are asked in any case.").define("fire_block_break_events", true);
		FRIENDLY_FIRE = b.comment("What siege engineers shoot hurts their own people too. Explosions always do, and shots of players.").define("allow_friendly_fire", false);
		RAM_BREAKS = b.comment("Battering rams break blocks. In 1.12.2 they never did, by a mistake in the calculation.").define("battering_ram_breaks_blocks", true);
		RAM_CHANCE = b.comment("How likely each of the seven blocks in front of it breaks with a blow, in percent.").defineInRange("battering_ram_block_break_percentage_chance", 20, 1, 100);
		SERVER = b.build();
		ModConfigSpec.Builder c = new ModConfigSpec.Builder();
		MOUSE_AIM = c.comment("The weapon follows your look. A key switches this too.").define("mouse_aim", true);
		OVERLAY = c.comment("Show aim, ammunition and speed while you drive.").define("render_overlay", true);
		ADVANCED_OVERLAY = c.comment("Show where the shot will fly, and a few more numbers.").define("render_adv_overlay", true);
		FIRST_PERSON = c.comment("Draw the vehicle you sit on fully while you look through your own eyes. Switched off, it is nearly transparent.").define("render_vehicles_in_first_person", true);
		NAMEPLATES = c.comment("Names above vehicles.").define("render_vehicle_nameplates", true);
		NAMEPLATE_HEALTH = c.comment("And their health beside it.").define("render_vehicle_nameplate_health", true);
		CLIENT = c.build();
	}

	private AWVehicleConfig() {}
}
