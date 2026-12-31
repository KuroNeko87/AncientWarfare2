package net.shadowmage.ancientwarfare.automation.site;

import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;

import javax.annotation.Nullable;

/** Storage of a site. Area, fields and sides are asked for by number and shown when the block says that they changed. */
public class WorkSiteMenu extends AbstractContainerMenu {
	/** With a number: a direction, 0 and 1 for x and z, a field, a side, or twice a setting and one more for upwards. */
	public enum Request { MOVE, LARGER, SMALLER, FIELD, SIDE, SETTING, BACK }

	@Nullable
	public final WorkSiteBlockEntity site;
	private final Player player;
	private final int stores;
	private final DataSlot energy;
	private final DataSlot status;

	public WorkSiteMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof WorkSiteBlockEntity site ? site : null);
	}

	public WorkSiteMenu(int id, Inventory inventory, @Nullable WorkSiteBlockEntity site) {
		super(AncientWarfareAutomation.SITE_MENU.get(), id);
		this.site = site;
		this.player = inventory.player;
		if (site != null) {
			part(site.main, 8, 32);
			if (site.uses(Store.PLANTS)) {
				part(site.plants, 8, 100);
			}
			if (site.uses(Store.TOOLS)) {
				part(site.tools, 116, 100);
			}
		}
		stores = slots.size();
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Page(inventory, 9 + row * 9 + col, 8 + col * 18, 134 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Page(inventory, col, 8 + col * 18, 192));
		}
		energy = addDataSlot(site == null || player.level().isClientSide ? DataSlot.standalone() : new DataSlot() {
			@Override
			public int get() {
				return (int) site.energy();
			}

			@Override
			public void set(int value) {}
		});
		status = addDataSlot(site == null || player.level().isClientSide ? DataSlot.standalone() : new DataSlot() {
			@Override
			public int get() {
				return site.status();
			}

			@Override
			public void set(int value) {}
		});
	}

	public int status() {
		return status.get();
	}

	/** On the client, slots are there only on the page that shows them. */
	private boolean shown = true;

	public void showSlots(boolean show) {
		shown = show;
	}

	private class Page extends Slot {
		Page(Inventory inventory, int index, int x, int y) {
			super(inventory, index, x, y);
		}

		@Override
		public boolean isActive() {
			return shown;
		}
	}

	private void part(ItemStackHandler part, int x, int y) {
		for (int i = 0; i < part.getSlots(); i++) {
			addSlot(new SlotItemHandler(part, i, x + i % 9 * 18, y + i / 9 * 18) {
				@Override
				public boolean isActive() {
					return shown;
				}
			});
		}
	}

	public int energy() {
		return energy.get();
	}

	@Override
	public boolean stillValid(Player player) {
		return site != null && !site.isRemoved() && player.distanceToSqr(site.getBlockPos().getCenter()) <= 64.0D && (player.level().isClientSide || site.mayUse(player));
	}

	public void request(ServerPlayer from, Request what, int number) {
		if (from != player || !stillValid(from)) {
			return;
		}
		switch (what) {
			case MOVE -> site.move(Direction.from3DDataValue(number));
			case LARGER, SMALLER -> site.resize(number == 0 ? Direction.Axis.X : Direction.Axis.Z, what == Request.LARGER);
			case FIELD -> site.turnField(number);
			case BACK -> from.openMenu(site, site.getBlockPos()); // to the window of the warehouse
			case SETTING -> site.adjust(number >> 1, (number & 1) == 1);
			case SIDE -> {
				if (number >= 0 && number < Store.Side.values().length) {
					site.nextStore(Store.Side.values()[number]);
				}
			}
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot from = slots.get(index);
		ItemStack stack = from.getItem();
		ItemStack before = stack.copy();
		if (stack.isEmpty()) {
			return ItemStack.EMPTY;
		}
		// Seeds and bone meal to their own places first, the rest into the storage.
		boolean moved = index < stores ? moveItemStackTo(stack, stores, slots.size(), true) : moveItemStackTo(stack, 27, stores, false) | (!stack.isEmpty() && moveItemStackTo(stack, 0, 27, false));
		if (!moved) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			from.set(ItemStack.EMPTY);
		} else {
			from.setChanged();
		}
		return before;
	}
}
