package net.shadowmage.ancientwarfare.automation.warehouse;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/** The door of a warehouse for hoppers and pipes. People bring in what no filter keeps here, and bring what a filter asks for. */
public class InterfaceBlockEntity extends PartBlockEntity implements MenuProvider {
	public final ItemStackHandler places = new ItemStackHandler(9) {
		@Override
		protected void onContentsChanged(int slot) {
			touched();
		}
	};

	public InterfaceBlockEntity(BlockPos pos, BlockState state) {
		super(Storages.INTERFACE_ENTITY.get(), pos, state);
	}

	@Override
	public int mostFilters() {
		return 9;
	}

	@Override
	protected int firstAmount() {
		return 64;
	}

	/** How many of these belong here. */
	int wanted(ItemStack stack) {
		return (int) Math.min(Integer.MAX_VALUE, filters().stream().filter(f -> f.fits(stack)).mapToLong(Filter::amount).sum());
	}

	int count(ItemStack like) {
		int n = 0;
		for (int i = 0; i < places.getSlots(); i++) {
			n += ItemStack.isSameItemSameComponents(places.getStackInSlot(i), like) ? places.getStackInSlot(i).getCount() : 0;
		}
		return n;
	}

	void spill() {
		for (int i = 0; i < places.getSlots(); i++) {
			ItemStack stack = places.getStackInSlot(i);
			places.setStackInSlot(i, ItemStack.EMPTY);
			Block.popResource(level, worldPosition, stack);
		}
	}

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new FilterMenu(id, inventory, this);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.put("inventory", places.serializeNBT(registries));
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		if (tag.getCompound("inventory").getInt("Size") == places.getSlots()) {
			places.deserializeNBT(registries, tag.getCompound("inventory"));
		}
	}
}
