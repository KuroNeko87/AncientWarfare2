package net.shadowmage.ancientwarfare.gametest;

import com.electronwill.nightconfig.core.file.FileWatcher;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Tests change server settings for a moment. Forge watches the files on another thread and may read a half-finished change back in
 * after the test has restored it, so watching is off while tests run.
 */
@EventBusSubscriber(modid = "ancientwarfare")
public final class TestConfigs {
	private TestConfigs() {}

	@SubscribeEvent
	public static void started(ServerStartedEvent event) {
		// Players of the neighbouring tests would wake everybody; EncounterGameTests looks at it alone.
		Settings.set(net.shadowmage.ancientwarfare.structure.config.AWStructureConfig.RESIDENTS_RANGE, 0);
		// Hired people sleep at night, and with enough tests it became night while they worked.
		event.getServer().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, event.getServer());
		event.getServer().overworld().setDayTime(1000L);
		net.neoforged.fml.config.ModConfigs.getFileMap().values().forEach(config -> {
			if (config.getFileName().startsWith("ancientwarfare") && config.getLoadedConfig() != null) {
				FileWatcher.defaultInstance().removeWatch(config.getFullPath());
			}
		});
	}
}
