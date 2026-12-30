package net.shadowmage.ancientwarfare.npc.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** ancientwarfare-npc-client.toml: what is written over the heads of NPCs, and what orders show. */
public final class AWNpcClientConfig {
	public static final ModConfigSpec SPEC;
	public static final ModConfigSpec.BooleanValue TASKS;
	public static final ModConfigSpec.BooleanValue ORDER_POINTS;
	public static final ModConfigSpec.BooleanValue FRIENDLY_NAMES;
	public static final ModConfigSpec.BooleanValue HOSTILE_NAMES;
	public static final ModConfigSpec.BooleanValue FRIENDLY_HEALTH;
	public static final ModConfigSpec.BooleanValue HOSTILE_HEALTH;
	public static final ModConfigSpec.BooleanValue TEAM_COLORS;

	static {
		ModConfigSpec.Builder b = new ModConfigSpec.Builder();
		b.push("overhead");
		TASKS = b.comment("Icons for what your own people are doing.").define("tasks", true);
		FRIENDLY_NAMES = b.comment("Names of all NPCs that are not hostile to you. Off: only of the one you look at, if it has a name of its own.").define("friendly_names", false);
		HOSTILE_NAMES = b.comment("Names of hostile NPCs, in red.").define("hostile_names", false);
		FRIENDLY_HEALTH = b.comment("Health behind these names.").define("friendly_health", true);
		HOSTILE_HEALTH = b.define("hostile_health", true);
		TEAM_COLORS = b.comment("Names of other players' people in the colour of the owner's scoreboard team.").define("team_colors", true);
		b.pop();
		ORDER_POINTS = b.comment("Show the places of a written order, with their numbers, while you hold it.").define("render_work_points", true);
		SPEC = b.build();
	}

	private AWNpcClientConfig() {}
}
