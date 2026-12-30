package net.shadowmage.ancientwarfare.npc.entity;

import java.util.Locale;

/** What an NPC is busy with. Shown as icons over its head to those who may command it. */
public enum NpcTask {
	ATTACK, UPKEEP, HUNGRY, HOME, WORK, PATROL, GUARD, FOLLOW, MOVE, ALARM, FLEE, SLEEP;

	public int bit() {
		return 1 << ordinal();
	}

	public String icon() {
		return "textures/gui/task/" + name().toLowerCase(Locale.ROOT) + ".png";
	}
}
