package net.shadowmage.ancientwarfare.vehicle.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** ancientwarfare-vehicle-server.toml and -client.toml. Health, speed, armor and upgrades are in datapack files. */
public final class AWVehicleConfig {
	public static final ModConfigSpec SERVER;
	public static final ModConfigSpec CLIENT;
	public static final ModConfigSpec.BooleanValue TEAR_UP_GRASS;
	public static final ModConfigSpec.BooleanValue SETUP_TIME;
	public static final ModConfigSpec.IntValue SETUP_TICKS;
	public static final ModConfigSpec.BooleanValue FIRST_PERSON;
	public static final ModConfigSpec.BooleanValue NAMEPLATES;
	public static final ModConfigSpec.BooleanValue NAMEPLATE_HEALTH;

	static {
		ModConfigSpec.Builder b = new ModConfigSpec.Builder();
		TEAR_UP_GRASS = b.comment("Vehicles that drive turn grass into dirt and break plants in their way, where their driver may change blocks.").define("vehicles_tear_up_grass", true);
		SETUP_TIME = b.comment("A vehicle that was just put down has to be set up before anybody can use it.").define("use_vehicle_setup_time", true);
		SETUP_TICKS = b.comment("How long that takes.").defineInRange("setup_ticks", 100, 1, 72000);
		SERVER = b.build();
		ModConfigSpec.Builder c = new ModConfigSpec.Builder();
		FIRST_PERSON = c.comment("Draw the vehicle you sit on fully while you look through your own eyes. Switched off, it is nearly transparent.").define("render_vehicles_in_first_person", true);
		NAMEPLATES = c.comment("Names above vehicles.").define("render_vehicle_nameplates", true);
		NAMEPLATE_HEALTH = c.comment("And their health beside it.").define("render_vehicle_nameplate_health", true);
		CLIENT = c.build();
	}

	private AWVehicleConfig() {}
}
