package net.shadowmage.ancientwarfare.core.crafting;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.ArrayList;
import java.util.List;

/** Lets recipes read a 3x3 item handler directly. */
public record HandlerCraftingContainer(IItemHandlerModifiable handler) implements CraftingContainer {
	@Override
	public int getWidth() {return 3;}

	@Override
	public int getHeight() {return 3;}

	@Override
	public List<ItemStack> getItems() {
		List<ItemStack> items = new ArrayList<>(9);
		for (int i = 0; i < 9; i++) {
			items.add(getItem(i));
		}
		return items;
	}

	@Override
	public int getContainerSize() {return 9;}

	@Override
	public boolean isEmpty() {return getItems().stream().allMatch(ItemStack::isEmpty);}

	@Override
	public ItemStack getItem(int slot) {return handler.getStackInSlot(slot);}

	@Override
	public ItemStack removeItem(int slot, int amount) {return handler.extractItem(slot, amount, false);}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {return handler.extractItem(slot, Integer.MAX_VALUE, false);}

	@Override
	public void setItem(int slot, ItemStack stack) {handler.setStackInSlot(slot, stack);}

	@Override
	public void setChanged() {}

	@Override
	public boolean stillValid(Player player) {return true;}

	@Override
	public void clearContent() {
		for (int i = 0; i < 9; i++) {
			setItem(i, ItemStack.EMPTY);
		}
	}

	@Override
	public void fillStackedContents(StackedContents contents) {getItems().forEach(contents::accountSimpleStack);}
}
