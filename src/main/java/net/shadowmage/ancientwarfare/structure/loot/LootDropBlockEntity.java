package net.shadowmage.ancientwarfare.structure.loot;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.shadowmage.ancientwarfare.structure.block.SyncedBlockEntity;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

/** Urns, coffins and gravestones: the loot falls out, there is nothing to put things into. */
public class LootDropBlockEntity extends SyncedBlockEntity implements LootContainer, Clearable {
	private final LootSettings loot = new LootSettings();
	/** Game time at which the lid began to move; -1 while shut. */
	private long openedAt = -1;

	public LootDropBlockEntity(BlockPos pos, BlockState state) {
		super(AWStructureRegistries.LOOT_DROP_BE.get(), pos, state);
	}

	@Override
	public LootSettings loot() {
		return loot;
	}

	public boolean isOpen() {
		return openedAt >= 0;
	}

	public long openedAt() {
		return openedAt;
	}

	void open(long now) {
		openedAt = now;
		changed();
	}

	@Override
	public void clearContent() {
		loot.clear();
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		loot.read(tag);
		openedAt = tag.contains("openedAt") ? tag.getLong("openedAt") : -1;
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		loot.write(tag);
		if (openedAt >= 0) {
			tag.putLong("openedAt", openedAt);
		}
	}

	/** Clients need to know nothing about what is inside. */
	@Override
	public CompoundTag getUpdateTag() {
		CompoundTag tag = new CompoundTag();
		if (openedAt >= 0) {
			tag.putLong("openedAt", openedAt);
		}
		return tag;
	}

	@Override
	public AABB getRenderBoundingBox() {
		return new AABB(worldPosition).inflate(3.0D);
	}
}
