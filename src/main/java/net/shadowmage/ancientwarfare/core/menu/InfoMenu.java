package net.shadowmage.ancientwarfare.core.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.item.InfoToolItem;

/** One's own things, to click on one and hear its name. Nothing moves. */
public class InfoMenu extends AbstractContainerMenu {
	public InfoMenu(int id, Inventory inventory) {
		super(AWCoreRegistries.INFO_MENU.get(), id);
		for (int i = 0; i < 36; i++) {
			addSlot(new Slot(inventory, i < 27 ? i + 9 : i - 27, 8 + i % 9 * 18, 20 + i / 9 * 18 + (i < 27 ? 0 : 4)));
		}
	}

	@Override
	public void clicked(int slot, int button, ClickType type, Player player) {
		ItemStack tool = tool(player);
		if (slot >= 0 && slot < slots.size() && !player.level().isClientSide && type == ClickType.PICKUP && !tool.isEmpty()) {
			InfoToolItem.tell(player, InfoToolItem.mode(tool), getSlot(slot).getItem());
		}
	}

	private static ItemStack tool(Player player) {
		return player.getMainHandItem().getItem() instanceof InfoToolItem ? player.getMainHandItem() : player.getOffhandItem().getItem() instanceof InfoToolItem ? player.getOffhandItem() : ItemStack.EMPTY;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return !tool(player).isEmpty();
	}
}
