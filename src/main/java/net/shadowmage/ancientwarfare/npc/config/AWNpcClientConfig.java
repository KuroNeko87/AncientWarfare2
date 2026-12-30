package net.shadowmage.ancientwarfare.npc.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** ancientwarfare-npc-client.toml: what is written over the heads of NPCs. */
public final class AWNpcClientConfig {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.BooleanValue TASKS;
	public static final ForgeConfigSpec.BooleanValue FRIENDLY_NAMES;
	public static final ForgeConfigSpec.BooleanValue HOSTILE_NAMES;
	public static final ForgeConfigSpec.BooleanValue FRIENDLY_HEALTH;
	public static final ForgeConfigSpec.BooleanValue HOSTILE_HEALTH;
	public static final ForgeConfigSpec.BooleanValue TEAM_COLORS;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.push("overhead");
		TASKS = b.comment("Icons for what your own people are doing.").define("tasks", true);
		FRIENDLY_NAMES = b.comment("Names of all NPCs that are not hostile to you. Off: only of the one you look at, if it has a name of its own.").define("friendly_names", false);
		HOSTILE_NAMES = b.comment("Names of hostile NPCs, in red.").define("hostile_names", false);
		FRIENDLY_HEALTH = b.comment("Health behind these names.").define("friendly_health", true);
		HOSTILE_HEALTH = b.define("hostile_health", true);
		TEAM_COLORS = b.comment("Names of other players' people in the colour of the owner's scoreboard team.").define("team_colors", true);
		b.pop();
		SPEC = b.build();
	}

	private AWNpcClientConfig() {}
}
