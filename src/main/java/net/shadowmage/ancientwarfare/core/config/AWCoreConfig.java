package net.shadowmage.ancientwarfare.core.config;

import net.minecraftforge.common.ForgeConfigSpec;
import net.shadowmage.ancientwarfare.core.access.Integration;

import java.util.EnumMap;
import java.util.Map;

/** Per-world rules. Forge sends these to connected clients. Legacy keys are listed in docs/config-map.csv. */
public final class AWCoreConfig {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.BooleanValue USE_RESEARCH_SYSTEM;
	public static final ForgeConfigSpec.BooleanValue USE_RESEARCH_RESOURCES;
	public static final ForgeConfigSpec.DoubleValue ENERGY_PER_WORK_UNIT;
	public static final ForgeConfigSpec.DoubleValue ENERGY_PER_RESEARCH_UNIT;
	public static final ForgeConfigSpec.DoubleValue RESEARCH_PER_TICK;

	public static final Map<Integration, ForgeConfigSpec.EnumValue<Integration.Mode>> INTEGRATIONS = new EnumMap<>(Integration.class);

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.push("research");
		USE_RESEARCH_SYSTEM = b.comment("If false, gated recipes need no research and also work in a normal crafting table.",
				"Takes effect immediately. Default: true").define("use_research_system", true);
		USE_RESEARCH_RESOURCES = b.comment("If false, starting research consumes no items. Takes effect immediately. Default: true")
				.define("use_research_resources", true);
		ENERGY_PER_RESEARCH_UNIT = b.comment("Energy (torque units) spent per tick of research progress. Default: 1.0")
				.defineInRange("energy_per_research_unit", 1.0D, 0.0D, 1600.0D);
		RESEARCH_PER_TICK = b.comment("Energy a Research Bench gains each tick for every player who has it open.",
				"0 means only quills, workers and torque power it. Default: 1.0").defineInRange("research_per_tick", 1.0D, 0.0D, 100.0D);
		b.pop();
		b.push("work");
		ENERGY_PER_WORK_UNIT = b.comment("Energy a work site gains from one use of a quill or hammer. Default: 50.0")
				.defineInRange("energy_per_work_unit", 50.0D, 0.0D, 1600.0D);
		b.pop();
		b.comment("What this mod uses of others. AUTO: if it is installed. ON: the same, and a missing mod is reported as an error. OFF: never.",
				"/aw compat integrations shows what works and why not. Takes effect immediately.").push("integrations");
		for (Integration i : Integration.values()) {
			String off = i.protects ? " OFF while the mod is installed: people and machines touch no block at all, because nobody can say whose land it is." : "";
			INTEGRATIONS.put(i, b.comment(i.purpose + "." + off).defineEnum(i.key(), Integration.Mode.AUTO));
		}
		b.pop();
		SPEC = b.build();
	}

	private AWCoreConfig() {}

	/** Config may be asked for before a world is loaded (recipe viewers); defaults apply then. */
	public static boolean researchEnabled() {
		return !SPEC.isLoaded() || USE_RESEARCH_SYSTEM.get();
	}
}
