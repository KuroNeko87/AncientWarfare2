package net.shadowmage.ancientwarfare.automation.config;

import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.site.WorkEnergy;
import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/** ancientwarfare-automation-server.toml and -client.toml */
public final class AWAutomationConfig {
	public static final ModConfigSpec SERVER;
	public static final ModConfigSpec CLIENT;
	public static final ModConfigSpec.BooleanValue BREAK_EVENTS;
	public static final ModConfigSpec.BooleanValue SHOW_AREAS;
	public static final ModConfigSpec.BooleanValue LEGACY_EFFICIENCY;
	public static final ModConfigSpec.DoubleValue MOST_EFFICIENCY;
	public static final ModConfigSpec.DoubleValue ENERGY_MULTIPLIER;
	public static final Map<SiteUpgrade, ModConfigSpec.DoubleValue> EFFICIENCY = new EnumMap<>(SiteUpgrade.class);

	static {
		final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
		BREAK_EVENTS = b.comment("Tell other mods each time a work site breaks a block, in the name of its owner, and leave the block if one of them objects.",
				"Claims of FTB Chunks and Open Parties and Claims are asked in any case.").define("fire_block_break_events", true);
		b.comment("What work costs. A work site pays base * (1 - efficiency) * multiplier for each thing it does; the base follows from energy_per_work_unit in",
				"ancientwarfare-core-server.toml. Changes count at once.").push("energy");
		ENERGY_MULTIPLIER = b.comment("Multiplies what all work sites pay. 2: everything takes twice the work. Not more than 3, because a site stores no more energy than that needs.").defineInRange("consumption_multiplier", 1.0D, 0.01D, 3.0D);
		MOST_EFFICIENCY = b.comment("The largest saving of all upgrades together, as a part of the cost. 0.35: the best tools and the best enchantment. Raise this too if you raise the values below.")
				.defineInRange("max_efficiency", 0.35D, 0.0D, WorkEnergy.LIMIT);
		LEGACY_EFFICIENCY = b.comment("Count as 1.12.2 did by mistake: an upgrade takes 0.05 to 0.25 units off a cost of 50, which is next to nothing.").define("legacy_efficiency", false);
		b.comment("What each upgrade saves, as a part of the cost. 0.25: a quarter.").push("efficiency");
		Map.of(SiteUpgrade.TOOL_QUALITY_1, 0.05D, SiteUpgrade.TOOL_QUALITY_2, 0.15D, SiteUpgrade.TOOL_QUALITY_3, 0.25D, SiteUpgrade.ENCHANTED_TOOLS_1, 0.05D, SiteUpgrade.ENCHANTED_TOOLS_2, 0.1D).entrySet().stream()
				.sorted(Map.Entry.comparingByKey()).forEach(e -> EFFICIENCY.put(e.getKey(), b.defineInRange(e.getKey().getSerializedName(), e.getValue(), 0.0D, WorkEnergy.LIMIT)));
		b.pop(2);
		SERVER = b.build();
		ModConfigSpec.Builder c = new ModConfigSpec.Builder();
		SHOW_AREAS = c.comment("Show the area of work sites while you hold a hammer, an upgrade or a work order.").define("render_work_bounds", true);
		CLIENT = c.build();
	}

	private AWAutomationConfig() {}
}
