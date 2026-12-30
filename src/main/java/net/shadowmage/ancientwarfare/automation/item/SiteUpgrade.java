package net.shadowmage.ancientwarfare.automation.item;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;
import java.util.Set;

/** What makes a work site better. The order is that of the item's damage values in 1.12.2. */
public enum SiteUpgrade implements StringRepresentable {
	SIZE_MEDIUM, SIZE_LARGE, QUARRY_MEDIUM, QUARRY_LARGE, ENCHANTED_TOOLS_1, ENCHANTED_TOOLS_2, TOOL_QUALITY_1, TOOL_QUALITY_2, TOOL_QUALITY_3, BASIC_CHUNK_LOADER, QUARRY_CHUNK_LOADER;

	/** The lesser ones that this one takes the place of, and that are refused while it is there. */
	public boolean beats(SiteUpgrade other) {
		return switch (this) {
			case SIZE_LARGE -> other == SIZE_MEDIUM;
			case QUARRY_LARGE -> other == QUARRY_MEDIUM;
			case ENCHANTED_TOOLS_2 -> other == ENCHANTED_TOOLS_1;
			case TOOL_QUALITY_2 -> other == TOOL_QUALITY_1;
			case TOOL_QUALITY_3 -> other == TOOL_QUALITY_1 || other == TOOL_QUALITY_2;
			default -> false;
		};
	}

	public static int fortune(Set<SiteUpgrade> upgrades) {
		return upgrades.contains(ENCHANTED_TOOLS_2) ? 2 : upgrades.contains(ENCHANTED_TOOLS_1) ? 1 : 0;
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}
