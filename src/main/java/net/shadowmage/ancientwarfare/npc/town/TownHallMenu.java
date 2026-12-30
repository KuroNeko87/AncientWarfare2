package net.shadowmage.ancientwarfare.npc.town;

import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;

import javax.annotation.Nullable;

/** The stores of a town hall and the list of the dead. */
public class TownHallMenu extends AbstractContainerMenu {
	public enum Request { NAME, WIDER, NARROWER, FORGET }

	@Nullable
	public final TownHallBlockEntity hall;
	private final Player player;
	private final int stores;
	private final DataSlot range;
	private int sent = -1;
	/** On the client. */
	private ListTag dead = new ListTag();
	private String name = "";

	public TownHallMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof TownHallBlockEntity hall ? hall : null);
	}

	public TownHallMenu(int id, Inventory inventory, @Nullable TownHallBlockEntity hall) {
		super(AncientWarfareNpc.TOWN_HALL_MENU.get(), id);
		this.hall = hall;
		this.player = inventory.player;
		if (hall != null) {
			for (int i = 0; i < hall.stores.getSlots(); i++) {
				addSlot(new SlotItemHandler(hall.stores, i, 26 + i % 9 * 18, 26 + i / 9 * 18));
			}
		}
		stores = slots.size();
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(inventory, 9 + row * 9 + col, 26 + col * 18, 146 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(inventory, col, 26 + col * 18, 204));
		}
		range = addDataSlot(hall == null || player.level().isClientSide ? DataSlot.standalone() : new DataSlot() {
			@Override
			public int get() {
				return hall.range();
			}

			@Override
			public void set(int value) {}
		});
	}

	public int range() {
		return range.get();
	}

	public ListTag dead() {
		return dead;
	}

	public String name() {
		return name;
	}

	public void show(ListTag dead, String name) {
		this.dead = dead;
		this.name = name;
	}

	@Override
	public boolean stillValid(Player player) {
		return hall != null && !hall.isRemoved() && player.distanceToSqr(hall.getBlockPos().getCenter()) <= 64.0D && (player.level().isClientSide || hall.mayUse(player));
	}

	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		if (hall != null && player instanceof ServerPlayer visitor && sent != hall.revision()) {
			sent = hall.revision();
			AWNpcNetwork.send(visitor, new AWNpcNetwork.TownHallMessage(containerId, hall.list(), hall.name()));
		}
	}

	public void request(ServerPlayer from, Request what, String text) {
		if (from != player || !stillValid(from)) {
			return;
		}
		switch (what) {
			case NAME -> hall.setName(text);
			case WIDER -> hall.setRange(hall.range() + 8);
			case NARROWER -> hall.setRange(hall.range() - 8);
			case FORGET -> hall.forget();
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot from = slots.get(index);
		ItemStack stack = from.getItem();
		ItemStack before = stack.copy();
		if (stack.isEmpty() || !(index < stores ? moveItemStackTo(stack, stores, slots.size(), true) : moveItemStackTo(stack, 0, stores, false))) {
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
