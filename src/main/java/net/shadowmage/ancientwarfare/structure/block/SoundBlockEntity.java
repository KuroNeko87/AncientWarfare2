package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;
import java.util.List;

/** The settings are the {@code tuneData} of 1.12.2. Whether a sound was already heard is remembered by each client until it leaves the world. */
public class SoundBlockEntity extends SyncedBlockEntity {
	public record Entry(ResourceLocation sound, float volume) {}

	private CompoundTag tunes = new CompoundTag();
	private List<Entry> entries = List.of();
	private boolean silenced;
	@Nullable
	private BlockState disguise;
	/** Client side: what is playing and how often it did. */
	@Nullable
	public Object playing;
	public int wait;
	public int index = -1;
	public int played;
	public long lastNear = -1;

	public SoundBlockEntity(BlockPos pos, BlockState state) {
		super(AWStructureRegistries.SOUND_BLOCK_BE.get(), pos, state);
	}

	public CompoundTag tunes() {
		return tunes;
	}

	public List<Entry> entries() {
		return entries;
	}

	public boolean silenced() {
		return silenced;
	}

	/** When a building is taken. */
	public void conquered() {
		if (tunes.getBoolean("protectionFlagTurnOff")) {
			silenced = true;
			changed();
		}
	}

	@Nullable
	public BlockState disguise() {
		return disguise;
	}

	public void setDisguise(BlockState state) {
		disguise = state;
		changed();
	}

	/** New settings. A sound block that fell silent when its building was taken plays again. */
	public void configure(CompoundTag settings, boolean keepDisguise) {
		read(settings);
		silenced = false;
		disguise = keepDisguise ? disguise : null;
		changed();
	}

	private void read(CompoundTag settings) {
		if (!settings.equals(tunes)) { // starts over
			index = -1;
			wait = 0;
			played = 0;
			lastNear = -1;
		}
		tunes = settings;
		entries = tunes.getList("entries", Tag.TAG_COMPOUND).stream().map(t -> new Entry(ResourceLocation.tryParse(((CompoundTag) t).getString("name")), ((CompoundTag) t).getInt("volume") / 100.0F))
				.filter(e -> e.sound != null && !e.sound.getPath().isEmpty()).toList();
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		read(tag.getCompound("tuneData"));
		silenced = tag.getBoolean("stoppedForAll");
		disguise = tag.contains("disguise") ? NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("disguise")) : null;
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.put("tuneData", tunes);
		tag.putBoolean("stoppedForAll", silenced);
		if (disguise != null) {
			tag.put("disguise", NbtUtils.writeBlockState(disguise));
		}
	}
}
