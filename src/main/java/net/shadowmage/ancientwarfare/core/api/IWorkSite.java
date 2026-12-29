package net.shadowmage.ancientwarfare.core.api;

import net.minecraft.world.entity.player.Player;

/** A block entity that players (and later NPC workers) can put work into. */
public interface IWorkSite {
	enum WorkType {MINING, FARMING, FORESTRY, CRAFTING, RESEARCH}

	WorkType getWorkType();

	boolean hasWork();

	void addEnergyFromPlayer(Player player);
}
