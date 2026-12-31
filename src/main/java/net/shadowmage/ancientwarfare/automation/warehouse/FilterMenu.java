package net.shadowmage.ancientwarfare.automation.warehouse;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.SlotItemHandler;

import javax.annotation.Nullable;

/** For interface, stock viewer and stock linker. */
public class FilterMenu extends FilteredMenu {
	private final int places;

	public FilterMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof PartBlockEntity part ? part : null);
	}

	FilterMenu(int id, Inventory inventory, @Nullable PartBlockEntity part) {
		super(Storages.FILTER_MENU.get(), id, inventory, part);
		if (part instanceof InterfaceBlockEntity door) {
			for (int i = 0; i < 9; i++) {
				addSlot(new SlotItemHandler(door.places, i, 8 + i * 18, 118));
			}
		}
		places = slots.size();
		playerSlots(inventory, 140);
	}

	@Override
	protected BlockEntity block() {
		return part;
	}

	@Override
	protected boolean mayUse(Player player) {
		return part.mayUse(player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		if (stack.isEmpty() || places == 0 || !(index < places ? moveItemStackTo(stack, places, slots.size(), true) : moveItemStackTo(stack, 0, places, false))) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		part.touched(); // what was added to a stack there told nobody
		return before;
	}
}
