package net.shadowmage.ancientwarfare.structure.loot;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;

public class AdvancedLootChestBlockEntity extends ChestBlockEntity implements LootContainer {
	private final LootSettings loot = new LootSettings();
	private final PersonalLoot personal = new PersonalLoot();

	public AdvancedLootChestBlockEntity(BlockPos pos, BlockState state) {
		super(AWStructureRegistries.LOOT_CHEST_BE.get(), pos, state);
	}

	@Override
	public LootSettings loot() {
		return loot;
	}

	void open(ServerPlayer player) {
		personal.open(this, player, getDisplayName());
	}

	@Override
	public void spill(@Nullable ServerPlayer player) {
		LootContainer.super.spill(player);
		if (level instanceof ServerLevel server) {
			personal.spill(server, this, player);
		}
	}

	/** Vanilla counts only players looking at the common inventory, and would close the lid on the others. */
	@Override
	public void recheckOpen() {
		if (level != null && level.getEntitiesOfClass(ServerPlayer.class, new AABB(worldPosition).inflate(8.0D)).stream()
				.anyMatch(p -> p.containerMenu instanceof ChestMenu menu && menu.getContainer() instanceof PersonalLoot.View view && view.block == this)) {
			level.scheduleTick(worldPosition, getBlockState().getBlock(), 5);
		} else {
			super.recheckOpen();
		}
	}

	@Override
	public void clearContent() {
		super.clearContent();
		loot.clear();
		personal.clear();
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		loot.read(tag);
		personal.read(tag, registries);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		loot.write(tag);
		personal.write(tag, registries);
	}
}
