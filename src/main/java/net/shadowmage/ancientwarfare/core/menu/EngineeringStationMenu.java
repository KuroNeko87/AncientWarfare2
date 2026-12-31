package net.shadowmage.ancientwarfare.core.menu;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.shadowmage.ancientwarfare.core.blockentity.EngineeringStationBlockEntity;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;

/** Its storage is 18 places in the bench. */
public class EngineeringStationMenu extends CraftingMenu<EngineeringStationBlockEntity> {
	public static final int PLAYER_START = 29, PLAYER_END = 65;

	public EngineeringStationMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, find(EngineeringStationBlockEntity.class, inventory, buf));
	}

	public EngineeringStationMenu(int id, Inventory inventory, EngineeringStationBlockEntity station) {
		super(AWCoreRegistries.ENGINEERING_STATION_MENU.get(), id, inventory, station, station.matrix, station.storage, 126);
	}

	@Override
	protected boolean takeFromStorage(ItemStack wanted) {
		for (int i = 0; i < station.storage.getSlots(); i++) {
			if (ItemStack.isSameItemSameComponents(wanted, station.storage.getStackInSlot(i))) {
				return !station.storage.extractItem(i, 1, false).isEmpty();
			}
		}
		return false;
	}

	@Override
	protected ItemStack putAway(ItemStack stack) {
		return ItemHandlerHelper.insertItemStacked(station.storage, stack, false);
	}

	@Override
	protected Shelf shelf() {
		return Shelf.of(station.storage);
	}
}
