package net.shadowmage.ancientwarfare.core.blockentity;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;

import java.util.List;

public class EngineeringStationBlockEntity extends StationBlockEntity {
	public final ItemStackHandler matrix = inventory(9);
	public final ItemStackHandler storage = inventory(18);

	public EngineeringStationBlockEntity(BlockPos pos, BlockState state) {
		super(AWCoreRegistries.ENGINEERING_STATION_BE.get(), pos, state);
	}

	@Override
	protected List<ItemStackHandler> inventories() {
		return List.of(book, matrix, storage);
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new EngineeringStationMenu(id, inventory, this);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.put("book", book.serializeNBT(registries));
		tag.put("matrix", matrix.serializeNBT(registries));
		tag.put("storage", storage.serializeNBT(registries));
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		book.deserializeNBT(registries, tag.getCompound("book"));
		matrix.deserializeNBT(registries, tag.getCompound("matrix"));
		storage.deserializeNBT(registries, tag.getCompound("storage"));
	}
}
