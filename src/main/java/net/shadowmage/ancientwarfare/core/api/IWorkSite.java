package net.shadowmage.ancientwarfare.core.api;

import javax.annotation.Nullable;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.minecraft.world.entity.player.Player;

/** A block entity that players (and later NPC workers) can put work into. */
public interface IWorkSite extends Owned {
	enum WorkType {MINING, FARMING, FORESTRY, CRAFTING, RESEARCH}

	WorkType getWorkType();

	boolean hasWork();

	void addEnergyFromPlayer(Player player);

	/** @param effectiveness 1 for somebody without experience or a good tool */
	void addEnergyFromWorker(double effectiveness);

	/** For whom the site works; null: for nobody, and nobody comes to work there. */
	@Nullable
	@Override
	Owner owner();
}
