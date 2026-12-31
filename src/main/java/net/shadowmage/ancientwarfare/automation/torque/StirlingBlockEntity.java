package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;

/** Burns what a furnace burns. */
public class StirlingBlockEntity extends SingleCellBlockEntity implements MenuProvider {
	public final ItemStackHandler fuel = new ItemStackHandler(1) {
		@Override
		public boolean isItemValid(int slot, ItemStack stack) {
			return stack.getBurnTime(RecipeType.SMELTING) > 0;
		}

		@Override
		protected void onContentsChanged(int slot) {
			setChanged();
		}
	};
	private int burns;
	private int burnsFrom;

	public StirlingBlockEntity(BlockPos pos, BlockState state) {
		super(Machines.STIRLING_ENTITY.get(), pos, state);
	}

	@Override
	protected TorqueCell cell() {
		return new TorqueCell(() -> 0.0D, () -> 4.0D, () -> 1600.0D, TorqueTier.MEDIUM::keep);
	}

	@Override
	protected void work(ServerLevel level) {
		super.work(level);
		if (burns > 0) {
			burns--;
			cell.set(cell.energy() + AWAutomationConfig.STIRLING.get());
			setChanged();
		} else if (cell.free() > 0.0D) {
			ItemStack stack = fuel.getStackInSlot(0);
			int ticks = stack.getBurnTime(RecipeType.SMELTING);
			if (ticks > 0) {
				ItemStack left = stack.getCraftingRemainingItem();
				fuel.extractItem(0, 1, false);
				burns = burnsFrom = ticks;
				if (!left.isEmpty()) {
					if (fuel.getStackInSlot(0).isEmpty()) {
						fuel.setStackInSlot(0, left); // an empty bucket
					} else {
						Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1.0D, worldPosition.getZ(), left);
					}
				}
			}
		}
	}

	/** From 0 to 1000. */
	int burning() {
		return burnsFrom > 0 ? (int) (1000L * burns / burnsFrom) : 0;
	}

	@Override
	public boolean takesTorque(Direction side) {
		return false;
	}

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new StirlingMenu(id, inventory, this);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putInt("burnTicks", burns);
		tag.putInt("burnTicksBase", burnsFrom);
		tag.put("inventory", fuel.serializeNBT(registries));
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		burns = Math.max(0, tag.getInt("burnTicks"));
		burnsFrom = Math.max(burns, tag.getInt("burnTicksBase"));
		if (tag.getCompound("inventory").getInt("Size") == 1) {
			fuel.deserializeNBT(registries, tag.getCompound("inventory"));
		}
	}
}
