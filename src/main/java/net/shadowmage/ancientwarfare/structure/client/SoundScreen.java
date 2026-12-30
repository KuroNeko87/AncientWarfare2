package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

import java.util.List;

/** What a sound block plays, and when. */
class SoundScreen extends SettingsScreen {
	SoundScreen(BlockSettings settings) {
		super("sound", settings);
		CompoundTag t = child(tag, "tunes");
		if (!t.contains("playerEntry")) { // a new block: the values of 1.12.2
			t.putBoolean("playerEntry", false);
			t.putInt("playerRange", 20);
			t.putInt("repetitions", 1);
			t.putInt("soundRange", 16);
			t.putInt("minDelay", 0);
			t.putInt("maxDelay", 0);
		}
		if (!t.contains("soundRange")) {
			t.putInt("soundRange", 64);
		}
	}

	@Override
	void form() {
		CompoundTag t = child(tag, "tunes");
		cycle(0, 310, "sound.when", new String[] {"repeat", "arrival"}, t.getBoolean("playerEntry") ? 1 : 0, i -> t.putBoolean("playerEntry", i == 1));
		next(20);
		if (t.getBoolean("playerEntry")) {
			numberRow(0, 153, "sound.within", t, "playerRange");
			toggle(157, 153, "sound.once", t, "playOnce", false);
			next(20);
		} else {
			numberRow(0, 153, "sound.min", t, "minDelay");
			numberRow(157, 153, "sound.max", t, "maxDelay");
			next(20);
			toggle(0, 153, "sound.near", t, "whenInRange", true);
			if (t.getBoolean("whenInRange")) {
				numberRow(157, 153, "sound.within", t, "playerRange");
			}
			next(20);
			toggle(0, 153, "sound.limited", t, "limitedRepetitions", true);
			if (t.getBoolean("limitedRepetitions")) {
				numberRow(157, 153, "sound.times", t, "repetitions");
			}
			next(20);
		}
		cycle(0, 153, "sound.time", new String[] {"any", "day", "night"}, Math.floorMod(t.getInt("timeOfDay"), 3), i -> t.putInt("timeOfDay", i));
		numberRow(157, 153, "sound.range", t, "soundRange");
		next(20);
		toggle(0, 153, "sound.random", t, "random", false);
		toggle(157, 153, "sound.flag", t, "protectionFlagTurnOff", false);
		next(20);
		if (tag.getBoolean("disguised")) {
			toggle(0, 310, "sound.disguised", tag, "disguised", false);
		} else {
			caption(0, "sound.disguise");
		}
		next(26);
		ListTag entries = list(t, "entries");
		for (int i = 0; i < entries.size(); i++) {
			int at = i;
			CompoundTag entry = entries.getCompound(i);
			choice(0, 206, "sound.sound", "settings.choose", entry.getString("name"), sounds(), id -> entry.putString("name", id));
			number(210, 34, entry, "volume");
			caption(247, Component.literal("%"));
			if (i > 0) {
				button(258, 30, text("sound.up"), () -> {
					Tag above = entries.get(at - 1);
					entries.set(at - 1, entries.get(at));
					entries.set(at, above);
					rebuildWidgets();
				});
			}
			remove(292, entries, i);
			next(20);
		}
		button(0, 120, text("sound.add"), () -> {
			CompoundTag entry = new CompoundTag();
			entry.putString("name", "");
			entry.putInt("volume", 100);
			entries.add(entry);
			rebuildWidgets();
		});
		next(20);
	}

	private static List<String> sounds() {
		return BuiltInRegistries.SOUND_EVENT.keySet().stream().map(ResourceLocation::toString).sorted().toList();
	}
}
