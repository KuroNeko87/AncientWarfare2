package net.shadowmage.ancientwarfare.core.menu;

import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The window of a thing in somebody's hand. It cannot be moved while it is open, and if it goes away in another way the window closes. */
public abstract class HeldMenu extends AbstractContainerMenu {
	protected final Player player;
	/** Its place in the inventory. */
	public final int held;
	protected final ItemStack thing;

	protected HeldMenu(@Nullable MenuType<?> type, int id, Inventory inventory, int held) {
		this(type, id, inventory, held, inventory.getItem(held));
	}

	/** For a client, which may hear of the window before the thing. */
	protected HeldMenu(@Nullable MenuType<?> type, int id, Inventory inventory, int held, ItemStack thing) {
		super(type, id);
		this.player = inventory.player;
		this.held = held;
		this.thing = thing;
	}

	protected final void playerSlots(Inventory inventory, int x, int y) {
		for (int i = 0; i < 36; i++) {
			addSlot(new Slot(inventory, i < 27 ? i + 9 : i - 27, x + i % 9 * 18, y + i / 9 * 18 + (i < 27 ? 0 : 4)) {
				@Override
				public boolean mayPickup(Player player) {
					return getContainerSlot() != held;
				}

				@Override
				public boolean mayPlace(ItemStack stack) {
					return getContainerSlot() != held;
				}
			});
		}
	}

	@Override
	public void clicked(int slot, int button, ClickType type, Player player) {
		if (type != ClickType.SWAP || button != held) { // a number key, or the key that changes hands
			super.clicked(slot, button, type, player);
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return player.level().isClientSide || player.getInventory().getItem(held) == thing && !thing.isEmpty();
	}
}
