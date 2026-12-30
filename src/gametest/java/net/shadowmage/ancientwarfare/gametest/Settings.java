package net.shadowmage.ancientwarfare.gametest;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Changes a setting in memory only. {@link ForgeConfigSpec.ConfigValue#set} also writes the file, and a moment later Forge reads the file again
 * on another thread, which brought old values back in the middle of a test.
 */
final class Settings {
	private Settings() {}

	static <T> void set(ForgeConfigSpec.ConfigValue<T> setting, T value) {
		try {
			var field = ForgeConfigSpec.ConfigValue.class.getDeclaredField("cachedValue");
			field.setAccessible(true);
			field.set(setting, value);
		}
		catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
