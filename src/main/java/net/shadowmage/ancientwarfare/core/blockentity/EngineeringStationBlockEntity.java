package net.shadowmage.ancientwarfare.core.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.ItemStackHandler;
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
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.put("book", book.serializeNBT());
		tag.put("matrix", matrix.serializeNBT());
		tag.put("storage", storage.serializeNBT());
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		book.deserializeNBT(tag.getCompound("book"));
		matrix.deserializeNBT(tag.getCompound("matrix"));
		storage.deserializeNBT(tag.getCompound("storage"));
	}
}
