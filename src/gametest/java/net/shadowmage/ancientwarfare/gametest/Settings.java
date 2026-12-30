package net.shadowmage.ancientwarfare.gametest;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Changes a setting in memory only. {@link ModConfigSpec.ConfigValue#set} also writes the file, and a moment later Forge reads the file again
 * on another thread, which brought old values back in the middle of a test.
 */
final class Settings {
	private Settings() {}

	static <T> void set(ModConfigSpec.ConfigValue<T> setting, T value) {
		try {
			var field = ModConfigSpec.ConfigValue.class.getDeclaredField("cachedValue");
			field.setAccessible(true);
			field.set(setting, value);
		}
		catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
