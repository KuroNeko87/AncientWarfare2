package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

import javax.annotation.Nullable;

/** One place for fuel, the energy and how long the fire still burns. */
public class StirlingMenu extends AbstractContainerMenu {
	@Nullable
	private final StirlingBlockEntity engine;
	private final ContainerData numbers;

	public StirlingMenu(int id, Inventory inventory) {
		this(id, inventory, null);
	}

	StirlingMenu(int id, Inventory inventory, @Nullable StirlingBlockEntity engine) {
		super(Machines.STIRLING_MENU.get(), id);
		this.engine = engine;
		IItemHandler fuel = engine == null ? new ItemStackHandler(1) : engine.fuel;
		addSlot(new SlotItemHandler(fuel, 0, 80, 44));
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(inventory, 9 + row * 9 + col, 8 + col * 18, 72 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(inventory, col, 8 + col * 18, 130));
		}
		numbers = engine == null ? new SimpleContainerData(2) : new ContainerData() {
			@Override
			public int get(int i) {
				return i == 0 ? (int) (engine.total() * 10.0D) : engine.burning();
			}

			@Override
			public void set(int i, int value) {}

			@Override
			public int getCount() {
				return 2;
			}
		};
		addDataSlots(numbers);
	}

	/** In tenths. */
	public int energy() {
		return numbers.get(0);
	}

	/** From 0 to 1000. */
	public int burning() {
		return numbers.get(1);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		if (stack.isEmpty() || !(index == 0 ? moveItemStackTo(stack, 1, slots.size(), true) : moveItemStackTo(stack, 0, 1, false))) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return before;
	}

	@Override
	public boolean stillValid(Player player) {
		return engine == null || !engine.isRemoved() && player.canInteractWithBlock(engine.getBlockPos(), 4.0D);
	}
}
