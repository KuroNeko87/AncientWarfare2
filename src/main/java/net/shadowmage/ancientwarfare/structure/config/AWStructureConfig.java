package net.shadowmage.ancientwarfare.structure.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class AWStructureConfig {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.IntValue MAX_VOLUME;
	public static final ForgeConfigSpec.IntValue PERMISSION_LEVEL;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.push("authoring");
		MAX_VOLUME = b.comment("Largest building, in blocks including air, that can be recorded, previewed or placed at once.")
				.defineInRange("max_volume", 4_000_000, 1, 64_000_000);
		PERMISSION_LEVEL = b.comment("Operator level needed to record, export, preview, place and undo buildings.").defineInRange("permission_level", 2, 1, 4);
		b.pop();
		SPEC = b.build();
	}

	private AWStructureConfig() {}
}
