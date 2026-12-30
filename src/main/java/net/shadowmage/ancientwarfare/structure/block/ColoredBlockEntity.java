package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

/** Colour of altar cloths and candles. */
public class ColoredBlockEntity extends SyncedBlockEntity {
	private int color = 0xFFFFFF;
	private int flame = -1;
	private boolean smoke;

	public ColoredBlockEntity(BlockPos pos, BlockState state) {
		super(AWStructureRegistries.COLORED_BE.get(), pos, state);
	}

	public int color() {
		return color;
	}

	/** Colour of the candle flame, or -1 for an ordinary one. */
	public int flame() {
		return flame;
	}

	/** An extinguished candle. */
	public boolean smoke() {
		return smoke;
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		color = tag.contains("color") ? tag.getInt("color") : 0xFFFFFF;
		flame = tag.contains("flameColor") ? tag.getInt("flameColor") : -1;
		smoke = tag.getBoolean("flameSmoke");
		if (level != null && level.isClientSide) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8); // the colour is part of the chunk mesh
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putInt("color", color);
		if (flame >= 0) {
			tag.putInt("flameColor", flame);
		}
		if (smoke) {
			tag.putBoolean("flameSmoke", true);
		}
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		offerTo(components, "color", "flameColor", "flameSmoke");
	}
}
