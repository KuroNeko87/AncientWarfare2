package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** A block entity whose whole content may be known to clients. */
public abstract class SyncedBlockEntity extends BlockEntity {
	protected SyncedBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	protected void changed() {
		setChanged();
		if (level != null && !level.isClientSide) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	/** What the item of this block keeps when it is taken up, for "copy_components" in its loot table. */
	protected final void offerTo(DataComponentMap.Builder item, String... keys) {
		if (level != null) {
			CompoundTag all = saveCustomOnly(level.registryAccess());
			CompoundTag tag = new CompoundTag();
			for (String key : keys) {
				if (all.contains(key)) {
					tag.put(key, all.get(key));
				}
			}
			if (!tag.isEmpty()) {
				BlockEntity.addEntityType(tag, getType());
				item.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(tag));
			}
		}
	}
}
