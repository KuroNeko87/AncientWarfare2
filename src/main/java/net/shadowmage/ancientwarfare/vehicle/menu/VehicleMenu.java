package net.shadowmage.ancientwarfare.vehicle.menu;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Bay;
import net.shadowmage.ancientwarfare.vehicle.entity.Vehicle;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/** Storage above, then the bays for ammunition, upgrades and armor, as in 1.12.2. */
public class VehicleMenu extends AbstractContainerMenu {
	public static final int PACK = 0;
	public static final int PAGE = 27;
	@Nullable
	public final Vehicle vehicle;
	/** First slot and the one after the last, in this menu. */
	private final Map<Bay, int[]> range = new EnumMap<>(Bay.class);
	public final int storageY = 34;
	public final int bayY;
	public final int playerY;
	/** Only the client turns pages. */
	private int page;
	private boolean shown = true;

	public static void open(ServerPlayer player, Vehicle vehicle) {
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new VehicleMenu(id, inventory, vehicle), vehicle.getDisplayName()), buf -> write(buf, vehicle));
	}

	private static void write(RegistryFriendlyByteBuf buf, Vehicle vehicle) {
		buf.writeVarInt(vehicle.getId());
		for (Bay bay : Bay.values()) {
			buf.writeVarInt(vehicle.bay(bay).getSlots());
		}
	}

	public VehicleMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, read(inventory, buf));
	}

	/** The server may still hold things in places that the kind of vehicle no longer has. */
	@Nullable
	private static Vehicle read(Inventory inventory, FriendlyByteBuf buf) {
		Vehicle vehicle = inventory.player.level().getEntity(buf.readVarInt()) instanceof Vehicle v ? v : null;
		for (Bay bay : Bay.values()) {
			int size = buf.readVarInt();
			if (vehicle != null) {
				vehicle.sizeForWindow(bay, size);
			}
		}
		return vehicle;
	}

	public VehicleMenu(int id, Inventory inventory, @Nullable Vehicle vehicle) {
		super(AncientWarfareVehicle.VEHICLE_MENU.get(), id);
		this.vehicle = vehicle;
		int rows = Math.min(3, (size(Bay.STORAGE) + 8) / 9);
		bayY = storageY + (rows == 0 ? 0 : 10 + rows * 18);
		playerY = bayY + 50;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Shown(inventory, 9 + row * 9 + col, 8 + col * 18, playerY + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Shown(inventory, col, 8 + col * 18, playerY + 58));
		}
		for (Bay bay : Bay.values()) {
			int first = slots.size();
			for (int i = 0; i < size(bay); i++) {
				if (bay == Bay.STORAGE) {
					addSlot(new InBay(bay, i, 8 + i % 9 * 18, storageY + i % PAGE / 9 * 18));
				} else if (i < 6) {
					addSlot(new InBay(bay, i, 8 + bay.ordinal() * 59 + i % 3 * 18, bayY + i / 3 * 18));
				}
			}
			range.put(bay, new int[] {first, slots.size()});
		}
	}

	public int size(Bay bay) {
		return vehicle == null ? 0 : vehicle.bay(bay).getSlots();
	}

	public int pages() {
		return Math.max(1, (size(Bay.STORAGE) + PAGE - 1) / PAGE);
	}

	public int page() {
		return page;
	}

	public void turn(int by) {
		page = Math.clamp(page + by, 0, pages() - 1);
	}

	public void showSlots(boolean show) {
		shown = show;
	}

	private class Shown extends Slot {
		Shown(Inventory inventory, int index, int x, int y) {
			super(inventory, index, x, y);
		}

		@Override
		public boolean isActive() {
			return shown;
		}
	}

	private class InBay extends SlotItemHandler {
		private final Bay bay;

		InBay(Bay bay, int index, int x, int y) {
			super(vehicle.bay(bay), index, x, y);
			this.bay = bay;
		}

		@Override
		public boolean isActive() {
			return shown && (bay != Bay.STORAGE || getSlotIndex() / PAGE == page);
		}
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (id == PACK && vehicle != null && stillValid(player)) {
			if (!vehicle.level().isClientSide) {
				player.closeContainer();
				vehicle.pack();
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean stillValid(Player player) {
		return vehicle != null && !vehicle.isRemoved() && !vehicle.isSettingUp() && player.distanceToSqr(vehicle) < 64.0D + vehicle.getBbWidth() * vehicle.getBbWidth() && (player.level().isClientSide || vehicle.mayUse(player));
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot from = slots.get(index);
		ItemStack stack = from.getItem();
		if (stack.isEmpty()) {
			return ItemStack.EMPTY;
		}
		ItemStack before = stack.copy();
		boolean moved = false;
		if (index >= 36) {
			moved = moveItemStackTo(stack, 0, 36, true);
		} else {
			for (Bay bay : Bay.values()) { // storage last
				int[] to = range.get(bay);
				moved |= !stack.isEmpty() && to[0] < to[1] && moveItemStackTo(stack, to[0], to[1], false);
			}
		}
		if (!moved) {
			return ItemStack.EMPTY;
		}
		from.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
		return before;
	}
}
