package net.shadowmage.ancientwarfare.automation.site;

import net.minecraft.core.Direction;

import java.util.Locale;

/** The parts of a site's storage, and the sides of the block that lead to them. */
public enum Store {
	NONE, MAIN, PLANTS, TOOLS;

	/** Sides as seen by the block. */
	public enum Side {
		TOP, BOTTOM, FRONT, REAR, LEFT, RIGHT;

		static Side of(Direction facing, Direction side) {
			return side == Direction.UP ? TOP : side == Direction.DOWN ? BOTTOM : side == facing ? FRONT : side == facing.getOpposite() ? REAR : side == facing.getClockWise() ? RIGHT : LEFT;
		}

		public String key() {
			return "gui.ancientwarfareautomation.side." + name().toLowerCase(Locale.ROOT);
		}
	}

	public String key() {
		return "gui.ancientwarfareautomation.store." + name().toLowerCase(Locale.ROOT);
	}
}
