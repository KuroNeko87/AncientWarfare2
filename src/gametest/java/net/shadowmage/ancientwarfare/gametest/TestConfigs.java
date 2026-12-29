package net.shadowmage.ancientwarfare.gametest;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.file.FileWatcher;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ConfigTracker;

/**
 * Tests change server settings for a moment. Forge watches the files on another thread and may read a half-finished change back in
 * after the test has restored it, so watching is off while tests run.
 */
@Mod.EventBusSubscriber(modid = "ancientwarfare")
public final class TestConfigs {
	private TestConfigs() {}

	@SubscribeEvent
	public static void started(ServerStartedEvent event) {
		ConfigTracker.INSTANCE.fileMap().values().forEach(config -> {
			if (config.getFileName().startsWith("ancientwarfare") && config.getConfigData() instanceof CommentedFileConfig file) {
				FileWatcher.defaultInstance().removeWatch(file.getNioPath());
			}
		});
	}
}
