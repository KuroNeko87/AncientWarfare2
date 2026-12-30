package net.shadowmage.ancientwarfare.core.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.core.item.ResearchBookItem;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

public abstract class StationBlockEntity extends BlockEntity implements MenuProvider {
	/** Only accepts books that belong to someone. */
	public final ItemStackHandler book = new ItemStackHandler(1) {
		@Override
		public boolean isItemValid(int slot, ItemStack stack) {
			return ResearchBookItem.researcher(stack) != null;
		}

		@Override
		protected void onContentsChanged(int slot) {
			contentsChanged();
			bookChanged();
		}
	};
	private int revision;

	protected StationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	protected ItemStackHandler inventory(int size) {
		return new ItemStackHandler(size) {
			@Override
			protected void onContentsChanged(int slot) {
				contentsChanged();
			}
		};
	}

	protected void contentsChanged() {
		revision++;
		setChanged();
	}

	protected void bookChanged() {}

	/** Goes up whenever any slot changes, so menus know when to recalculate. */
	public int revision() {return revision;}

	@Nullable
	public UUID researcher() {return ResearchBookItem.researcher(book.getStackInSlot(0));}

	protected abstract List<ItemStackHandler> inventories();

	public void dropContents() {
		if (level == null) {
			return;
		}
		for (ItemStackHandler handler : inventories()) {
			for (int i = 0; i < handler.getSlots(); i++) {
				ItemStack stack = handler.getStackInSlot(i);
				handler.setStackInSlot(i, ItemStack.EMPTY);
				Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
			}
		}
	}

	public boolean stillValid(Player player) {
		return level != null && level.getBlockEntity(worldPosition) == this
				&& player.distanceToSqr(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D) <= 64.0D;
	}

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}
}
