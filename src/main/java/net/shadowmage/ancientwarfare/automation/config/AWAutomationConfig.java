package net.shadowmage.ancientwarfare.automation.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** ancientwarfare-automation-server.toml and -client.toml */
public final class AWAutomationConfig {
	public static final ModConfigSpec SERVER;
	public static final ModConfigSpec CLIENT;
	public static final ModConfigSpec.BooleanValue BREAK_EVENTS;
	public static final ModConfigSpec.BooleanValue SHOW_AREAS;

	static {
		ModConfigSpec.Builder b = new ModConfigSpec.Builder();
		BREAK_EVENTS = b.comment("Tell other mods each time a work site breaks a block, in the name of its owner, and leave the block if one of them objects.",
				"Claims of FTB Chunks and Open Parties and Claims are asked in any case.").define("fire_block_break_events", true);
		SERVER = b.build();
		b = new ModConfigSpec.Builder();
		SHOW_AREAS = b.comment("Show the area of work sites while you hold a hammer, an upgrade or a work order.").define("render_work_bounds", true);
		CLIENT = b.build();
	}

	private AWAutomationConfig() {}
}
