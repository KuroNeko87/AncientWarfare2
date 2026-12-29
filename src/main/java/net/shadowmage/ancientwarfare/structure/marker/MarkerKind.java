package net.shadowmage.ancientwarfare.structure.marker;

import net.minecraft.util.StringRepresentable;

public enum MarkerKind implements StringRepresentable {
	/** Gives the container below a loot table. */
	LOOT("loot"),
	/** Spawns a creature or NPC. The id may belong to a mod that is not installed; replacement rules apply. */
	ENTITY("entity");

	private final String name;

	MarkerKind(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
