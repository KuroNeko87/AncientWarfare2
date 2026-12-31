package net.shadowmage.ancientwarfare.automation.torque;

import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;

import java.util.Locale;

public enum TorqueTier {
	LIGHT, MEDIUM, HEAVY;

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** What a machine passes on in a tick and holds on each side. */
	public double flow() {
		return AWAutomationConfig.TORQUE_FLOW.get(this).get();
	}

	/** The part of its energy a machine still has a tick later. */
	public double keep() {
		return AWAutomationConfig.TORQUE_KEPT.get(this).get();
	}

	/** What one block of a flywheel stores. */
	public double wheel() {
		return AWAutomationConfig.TORQUE_WHEEL.get(this).get();
	}
}
