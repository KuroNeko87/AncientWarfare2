package net.shadowmage.ancientwarfare.core.menu;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.item.BackpackItem;

public class BackpackMenu extends HeldMenu {
	public final int rows;
	private final Inside inside;

	/** What is in it, written back at every change. */
	private final class Inside extends SimpleContainer {
		private ItemContainerContents known = ItemContainerContents.EMPTY;
		private boolean reading;

		private Inside(int size) {
			super(size);
		}

		/** Somebody else may have put in something: a magnet, a pipe. */
		private void read() {
			ItemContainerContents now = thing.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
			if (now.equals(known)) {
				return;
			}
			reading = true;
			NonNullList<ItemStack> all = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
			now.copyInto(all);
			for (int i = 0; i < all.size(); i++) {
				setItem(i, all.get(i));
			}
			known = now;
			reading = false;
		}

		@Override
		public void setChanged() {
			super.setChanged();
			if (!reading && !player.level().isClientSide) {
				known = ItemContainerContents.fromItems(getItems());
				thing.set(DataComponents.CONTAINER, known);
			}
		}

		@Override
		public boolean canPlaceItem(int slot, ItemStack stack) {
			return BackpackItem.takes(stack);
		}
	}

	public BackpackMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, buf.readVarInt(), buf.readVarInt());
	}

	public BackpackMenu(int id, Inventory inventory, int held) {
		this(id, inventory, held, inventory.getItem(held).getItem() instanceof BackpackItem item ? item.places / 9 : 0);
	}

	private BackpackMenu(int id, Inventory inventory, int held, int rows) {
		super(AWCoreRegistries.BACKPACK_MENU.get(), id, inventory, held);
		this.rows = rows;
		this.inside = new Inside(rows * 9);
		if (!player.level().isClientSide) {
			inside.read();
		}
		for (int i = 0; i < rows * 9; i++) {
			addSlot(new Slot(inside, i, 8 + i % 9 * 18, 18 + i / 9 * 18) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return BackpackItem.takes(stack);
				}
			});
		}
		playerSlots(inventory, 8, 32 + rows * 18);
	}

	@Override
	public void broadcastChanges() {
		inside.read();
		super.broadcastChanges();
	}

	@Override
	public boolean stillValid(Player player) {
		return rows > 0 && super.stillValid(player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		int size = rows * 9;
		if (stack.isEmpty() || !slot.mayPickup(player) || !(index < size ? moveItemStackTo(stack, size, slots.size(), true) : moveItemStackTo(stack, 0, size, false))) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return before;
	}
}
