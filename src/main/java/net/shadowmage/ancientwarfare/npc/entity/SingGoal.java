package net.shadowmage.ancientwarfare.npc.entity;

import java.util.EnumSet;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

/** Plays one song after the other for everybody around, whatever else the bard is doing. Asleep he is silent. */
final class SingGoal extends Goal {
	static final double HEARS_FOOTSTEPS = 20.0D;
	private static final int LISTEN_EVERY = 10;
	private final Npc npc;
	private final Supplier<Songs> songs;
	private int index = -1;
	/** Until the song is over, then until the next begins. */
	private int left;
	private boolean playing;

	SingGoal(Npc npc, Supplier<Songs> songs) {
		this.npc = npc;
		this.songs = songs;
		setFlags(EnumSet.noneOf(Flag.class));
	}

	@Override
	public boolean canUse() {
		return !songs.get().list().isEmpty();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		Songs now = songs.get();
		if (left > 0 && --left > 0) {
			return;
		}
		if (playing) {
			playing = false;
			left = now.minDelay() + npc.getRandom().nextInt(now.maxDelay() - now.minDelay() + 1);
			if (left > 0) {
				return;
			}
		}
		if (npc.isSleeping() || now.arrival() && npc.level().getEntitiesOfClass(Player.class, npc.getBoundingBox().inflate(HEARS_FOOTSTEPS), EntitySelector.NO_SPECTATORS).isEmpty()) {
			left = LISTEN_EVERY;
			return;
		}
		int count = now.list().size();
		index = now.random() ? npc.getRandom().nextInt(count) : (index + 1) % count;
		Songs.Song song = now.list().get(index);
		ResourceLocation id = ResourceLocation.tryParse(song.sound());
		SoundEvent sound = id == null ? null : BuiltInRegistries.SOUND_EVENT.getOptional(id).orElse(null);
		if (sound != null) {
			npc.sang(song);
			npc.level().playSound(null, npc.getX(), npc.getY(), npc.getZ(), sound, SoundSource.NEUTRAL, song.volume() * 0.03F, 1.0F);
		}
		left = Math.max(1, (int) (song.length() * 20.0F)); // also without a sound, or a list of missing ones would run every tick
		playing = true;
	}
}
