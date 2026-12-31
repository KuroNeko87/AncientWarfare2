package net.shadowmage.ancientwarfare.automation.warehouse;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.core.blockentity.StationBlockEntity;

import javax.annotation.Nullable;
import java.util.List;

/** Crafts from the warehouse whose control block it stands on. Anywhere else it is a grid with a book. */
public class WarehouseCraftingBlockEntity extends StationBlockEntity {
	public final ItemStackHandler matrix = inventory(9);

	public WarehouseCraftingBlockEntity(BlockPos pos, BlockState state) {
		super(Storages.CRAFTING_ENTITY.get(), pos, state);
	}

	@Nullable
	public WarehouseBlockEntity warehouse() {
		return level != null && level.getBlockEntity(worldPosition.below()) instanceof WarehouseBlockEntity w ? w : null;
	}

	@Override
	protected List<ItemStackHandler> inventories() {
		return List.of(book, matrix);
	}

	@Override
	public boolean stillValid(Player player) {
		return super.stillValid(player) && (player.level().isClientSide || warehouse() == null || warehouse().mayUse(player));
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		if (warehouse() != null && !warehouse().mayUse(player)) {
			player.displayClientMessage(warehouse().refusal(), true);
			return null;
		}
		return new WarehouseCraftingMenu(id, inventory, this);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.put("book", book.serializeNBT(registries));
		tag.put("matrix", matrix.serializeNBT(registries));
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		book.deserializeNBT(registries, tag.getCompound("book"));
		matrix.deserializeNBT(registries, tag.getCompound("matrix"));
	}
}
