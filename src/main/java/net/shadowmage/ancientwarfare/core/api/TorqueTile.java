package net.shadowmage.ancientwarfare.core.api;

import net.minecraft.core.Direction;

/**
 * A machine that takes, moves or uses torque. Whoever has some pushes it on; nobody pulls. Sides are those of the machine that is asked. Call it on the
 * server thread, except for {@link #turned}.
 */
public interface TorqueTile {
	/** Whether something that gives torque connects here. That it takes none at the moment changes nothing about it. */
	boolean takesTorque(Direction side);

	boolean givesTorque(Direction side);

	/** How much {@link #addTorque} would take now. */
	double torqueRoom(Direction side);

	/** @return what was taken, from 0 to the amount */
	double addTorque(Direction side, double amount);

	double torqueStored(Direction side);

	double mostTorque(Direction side);

	/** Whether its axle on that side turns, so that the one of the neighbour turns with it. */
	default boolean turns(Direction side) {
		return false;
	}

	/** Client: how far that axle is turned, in radians. */
	default float turned(Direction side, float partial) {
		return 0.0F;
	}
}
