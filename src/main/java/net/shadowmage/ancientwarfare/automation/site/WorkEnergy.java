package net.shadowmage.ancientwarfare.automation.site;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;

import java.util.Set;

/** What work costs, for all work sites. Decision X-04: upgrades save a part of the cost, as 1.12.2 meant and did not do. */
public final class WorkEnergy {
	/** No upgrades and no settings make work cheaper than this part of the full price, so that nothing is ever free. */
	public static final double LIMIT = 0.95D;

	private WorkEnergy() {}

	/** What the upgrades save together, from 0 to {@link #LIMIT}. */
	public static double efficiency(Set<SiteUpgrade> upgrades) {
		double sum = 0.0D;
		for (SiteUpgrade u : upgrades) {
			ModConfigSpec.DoubleValue saving = AWAutomationConfig.EFFICIENCY.get(u);
			sum += saving == null ? 0.0D : saving.get();
		}
		return Math.min(sum, AWAutomationConfig.MOST_EFFICIENCY.get());
	}

	/** @param share of the ordinary cost, at most 1 */
	public static double cost(Set<SiteUpgrade> upgrades, double share) {
		return cost(AWCoreConfig.ENERGY_PER_WORK_UNIT.get() * share, share, efficiency(upgrades), AWAutomationConfig.LEGACY_EFFICIENCY.get(), AWAutomationConfig.ENERGY_MULTIPLIER.get());
	}

	/**
	 * @param base what it costs without upgrades. 0 or less: nobody works, as in 1.12.2 with energy_per_work_unit = 0
	 * @param share only for the old way, which took the same number off before it divided
	 */
	public static double cost(double base, double share, double efficiency, boolean legacy, double multiplier) {
		if (!(base > 0.0D) || !(share > 0.0D) || !(multiplier > 0.0D)) {
			return Double.POSITIVE_INFINITY;
		}
		double saved = efficiency > 0.0D ? Math.min(efficiency, LIMIT) : 0.0D;
		double cost = legacy ? base - saved * share : base * (1.0D - saved);
		return Math.max(cost, base * (1.0D - LIMIT)) * multiplier;
	}
}
