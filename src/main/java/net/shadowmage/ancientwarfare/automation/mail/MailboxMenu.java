package net.shadowmage.ancientwarfare.automation.mail;

import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.IItemHandler;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.automation.network.AWAutomationNetwork;

public class MailboxMenu extends AbstractContainerMenu {
	/** With a text for NAME and TARGET, and a number for SIDE. */
	public enum Request { NAME, TARGET, SECRET, SIDE }

	/** What the client is told: how the box is called, where it sends to, and which names there are. */
	public record Names(String name, String target, List<String> all) {
		public static final Names NONE = new Names("", "", List.of());
	}

	@Nullable
	private final MailboxBlockEntity box;
	private final Player player;
	private final DataSlot[] sides = new DataSlot[MailboxBlockEntity.SIDES];
	private final DataSlot secret;
	private Names names = Names.NONE;
	private boolean sent;

	public MailboxMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof MailboxBlockEntity box ? box : null);
	}

	MailboxMenu(int id, Inventory inventory, @Nullable MailboxBlockEntity box) {
		super(Mailboxes.MAILBOX_MENU.get(), id);
		this.box = box;
		this.player = inventory.player;
		for (int half = 0; half < 2; half++) {
			boolean arrived = half == 1;
			IItemHandler places = box == null ? new ItemStackHandler(MailboxBlockEntity.PLACES) : arrived ? box.arrived : box.outgoing; // the client may hear of the window before the block
			for (int i = 0; i < MailboxBlockEntity.PLACES; i++) {
				addSlot(new SlotItemHandler(places, i, 8 + half * 120 + i % 6 * 18, 64 + i / 6 * 18) {
					@Override
					public boolean mayPlace(ItemStack stack) {
						return !arrived && super.mayPlace(stack);
					}
				});
			}
		}
		for (int i = 0; i < 36; i++) {
			addSlot(new Slot(inventory, i < 27 ? i + 9 : i - 27, 41 + i % 9 * 18, 130 + i / 9 * 18 + (i < 27 ? 0 : 4)));
		}
		boolean server = !player.level().isClientSide && box != null;
		for (int i = 0; i < sides.length; i++) {
			int which = i;
			sides[i] = addDataSlot(!server ? DataSlot.standalone() : new DataSlot() {
				@Override
				public int get() {
					return box.side(which).ordinal();
				}

				@Override
				public void set(int value) {}
			});
		}
		secret = addDataSlot(!server ? DataSlot.standalone() : new DataSlot() {
			@Override
			public int get() {
				return box.secret() ? 1 : 0;
			}

			@Override
			public void set(int value) {}
		});
	}

	public MailboxBlockEntity.Side side(int which) {
		return MailboxBlockEntity.Side.values()[Math.floorMod(sides[which].get(), 3)];
	}

	public boolean secret() {
		return secret.get() != 0;
	}

	public Names names() {
		return names;
	}

	/** Client. */
	public void show(Names names) {
		this.names = names;
	}

	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		if (box != null && player instanceof ServerPlayer to) {
			Names now = new Names(box.name(), box.target(), PostOffice.of(to.server).names(box.secret() ? box.owner() : null));
			if (!sent || !now.equals(names)) {
				sent = true;
				names = now;
				PacketDistributor.sendToPlayer(to, new AWAutomationNetwork.MailNames(containerId, now));
			}
		}
	}

	/** Server. */
	public void request(Request what, int number, String text) {
		if (box == null || !stillValid(player)) {
			return;
		}
		switch (what) {
			case NAME -> box.call(PostOffice.clean(text));
			case TARGET -> box.sendTo(PostOffice.clean(text));
			case SECRET -> box.setSecret(!box.secret());
			case SIDE -> {
				if (number >= 0 && number < MailboxBlockEntity.SIDES) {
					box.setSide(number, MailboxBlockEntity.Side.values()[(box.side(number).ordinal() + 1) % 3]);
				}
			}
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return player.level().isClientSide || box != null && !box.isRemoved() && player.canInteractWithBlock(box.getBlockPos(), 4.0D) && box.mayUse(player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		int all = 2 * MailboxBlockEntity.PLACES;
		if (stack.isEmpty() || !(index < all ? moveItemStackTo(stack, all, slots.size(), true) : moveItemStackTo(stack, 0, MailboxBlockEntity.PLACES, false))) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		if (box != null) {
			box.setChanged(); // what was added to a stack there told nobody
		}
		return before;
	}
}
