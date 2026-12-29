package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.shadowmage.ancientwarfare.structure.block.SoundBlockEntity;

/** Decides when a sound block plays. One sound at a time, the next only after the last has ended. */
public final class SoundBlockPlayer {
	private static final int BETWEEN_VISITS = 6000;

	private SoundBlockPlayer() {}

	public static void tick(SoundBlockEntity be) {
		Minecraft mc = Minecraft.getInstance();
		Level level = be.getLevel();
		CompoundTag t = be.tunes();
		if (mc.player == null || level == null || be.entries().isEmpty()) {
			return;
		}
		if (be.playing instanceof SoundInstance sound) {
			if (be.silenced()) {
				mc.getSoundManager().stop(sound);
			} else if (mc.getSoundManager().isActive(sound)) {
				return;
			}
			be.playing = null;
			int min = t.getInt("minDelay") * 20;
			be.wait = t.getBoolean("playerEntry") ? 0 : min + level.random.nextInt(Math.max(1, t.getInt("maxDelay") * 20 - min));
		}
		int time = t.getInt("timeOfDay");
		boolean day = level.getDayTime() % 24000L < 13000L;
		boolean limited = t.getBoolean("limitedRepetitions") && be.played >= t.getInt("repetitions") || t.getBoolean("playerEntry") && t.getBoolean("playOnce") && be.played > 0;
		if (be.silenced() || limited || time == 1 && !day || time == 2 && day) {
			return;
		}
		boolean near = mc.player.distanceToSqr(be.getBlockPos().getCenter()) <= (double) t.getInt("playerRange") * t.getInt("playerRange");
		if (t.getBoolean("playerEntry")) {
			if (near) {
				boolean arrived = be.lastNear < 0 || level.getGameTime() - be.lastNear > BETWEEN_VISITS;
				be.lastNear = level.getGameTime();
				if (arrived) {
					play(mc, be, t);
				}
			}
		} else if ((near || !t.getBoolean("whenInRange")) && --be.wait <= 0) {
			play(mc, be, t);
		}
	}

	private static void play(Minecraft mc, SoundBlockEntity be, CompoundTag t) {
		int count = be.entries().size();
		be.index = t.getBoolean("random") ? be.getLevel().random.nextInt(count) : (be.index + 1) % count;
		SoundBlockEntity.Entry entry = be.entries().get(be.index);
		float range = (t.contains("soundRange") ? t.getInt("soundRange") : 64) / 16.0F;
		SoundInstance sound = new SimpleSoundInstance(entry.sound(), SoundSource.AMBIENT, range * Math.max(0.0F, entry.volume()), 1.0F, SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR,
				be.getBlockPos().getX() + 0.5D, be.getBlockPos().getY() + 0.5D, be.getBlockPos().getZ() + 0.5D, false);
		mc.getSoundManager().play(sound);
		be.playing = sound;
		be.played++;
	}
}
