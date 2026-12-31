package net.shadowmage.ancientwarfare.npc.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;

/**
 * What a bard plays, and when. Saved in the words of 1.12.2.
 *
 * @param arrival only while a player is near
 * @param minDelay the shortest pause between two songs, in ticks
 */
public record Songs(boolean random, boolean arrival, int minDelay, int maxDelay, List<Song> list) {
	public static final int MOST = 32;
	public static final int LONGEST_PAUSE = 20 * 60 * 60;
	public static final float LONGEST_SONG = 3600.0F;
	public static final Songs NONE = new Songs(false, false, 0, 0, List.of());

	/** @param sound its id, kept also if there is no such sound at present @param length in seconds @param volume in percent; 100 is heard 48 blocks away */
	public record Song(String sound, float length, int volume) {
		public Song {
			sound = sound.length() > 256 ? "" : sound;
			length = Float.isFinite(length) ? Mth.clamp(length, 0.5F, LONGEST_SONG) : 5.0F;
			volume = Mth.clamp(volume, 0, 300);
		}
	}

	public Songs {
		minDelay = Mth.clamp(minDelay, 0, LONGEST_PAUSE);
		maxDelay = Mth.clamp(maxDelay, minDelay, LONGEST_PAUSE);
		list = List.copyOf(list.size() > MOST ? list.subList(0, MOST) : list);
	}

	public static Songs read(CompoundTag tag) {
		List<Song> list = new ArrayList<>();
		for (Tag t : tag.getList("entries", Tag.TAG_COMPOUND)) {
			CompoundTag song = (CompoundTag) t;
			String name = song.getString("name");
			list.add(new Song(name.startsWith("minecraft:records.") || name.startsWith("minecraft:record.") ? "minecraft:music_disc." + name.substring(name.indexOf('.') + 1) : name, song.getFloat("length"), song.getInt("volume")));
		}
		return new Songs(tag.getBoolean("random"), tag.getBoolean("playerEntry"), tag.getInt("minDelay"), tag.getInt("maxDelay"), list);
	}

	public CompoundTag save() {
		CompoundTag tag = new CompoundTag();
		tag.putBoolean("random", random);
		tag.putBoolean("playerEntry", arrival);
		tag.putInt("minDelay", minDelay);
		tag.putInt("maxDelay", maxDelay);
		ListTag entries = new ListTag();
		for (Song s : list) {
			CompoundTag t = new CompoundTag();
			t.putString("name", s.sound);
			t.putFloat("length", s.length);
			t.putInt("volume", s.volume);
			entries.add(t);
		}
		tag.put("entries", entries);
		return tag;
	}

	public Songs with(List<Song> list) {
		return new Songs(random, arrival, minDelay, maxDelay, list);
	}
}
