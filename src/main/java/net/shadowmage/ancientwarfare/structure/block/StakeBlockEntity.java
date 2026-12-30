package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;

/** Who is tied to the stake. Same names as in 1.12.2; whether the stake burns is in the block state. */
public class StakeBlockEntity extends FigureBlockEntity {
	@Nullable
	private ResourceLocation creature;
	private boolean onFire;

	public StakeBlockEntity(BlockPos pos, BlockState state) {
		super(AWStructureRegistries.STAKE_BE.get(), pos, state);
	}

	@Nullable
	@Override
	public ResourceLocation creature() {
		return creature;
	}

	public boolean onFire() {
		return onFire;
	}

	public void configure(@Nullable ResourceLocation id, boolean fire) {
		creature = id;
		onFire = fire;
		changed();
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		creature = tag.getString("entityName").isEmpty() ? null : ResourceLocation.tryParse(tag.getString("entityName"));
		onFire = tag.getBoolean("entityOnFire");
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		if (creature != null) {
			tag.putString("entityName", creature.toString());
			tag.putBoolean("entityOnFire", onFire);
		}
	}

	/** Where its picture can be seen. */
	public AABB renderBox() {
		return new AABB(worldPosition).expandTowards(0.0D, 2.0D, 0.0D).inflate(1.0D);
	}
}
