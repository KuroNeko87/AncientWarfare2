package net.shadowmage.ancientwarfare.structure.marker;

import net.minecraft.util.StringRepresentable;

public enum MarkerKind implements StringRepresentable {
	/** Gives the container below a loot table. */
	LOOT("loot"),
	/** Spawns a creature or NPC. The id may belong to a mod that is not installed; replacement rules apply. */
	ENTITY("entity"),
	/** Creatures that take up their post when the first player comes near. */
	GUARD("guard"),
	/** A faction trader; the id is a trade list. */
	TRADER("trader"),
	/** An advanced spawner running an encounter file. */
	ENCOUNTER("encounter");

	private final String name;

	MarkerKind(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
