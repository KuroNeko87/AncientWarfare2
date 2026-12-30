package net.shadowmage.ancientwarfare.core.access;

/** From closest to unknown. */
public enum Relation {
	SAME, TEAM, ALLY, NONE,
	/** Somebody who should know could not say. Never enough for a right, and never a reason to attack. */
	UNKNOWN;

	public boolean mayCommand() {
		return this == SAME || this == TEAM;
	}

	public boolean friendly() {
		return this != NONE;
	}
}
