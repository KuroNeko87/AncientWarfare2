package net.shadowmage.ancientwarfare.npc.menu;

import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;
import net.shadowmage.ancientwarfare.npc.entity.Songs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.Npc;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;
import net.shadowmage.ancientwarfare.npc.item.OrderItem;

import javax.annotation.Nullable;
import java.util.function.IntSupplier;

/**
 * What an NPC carries. The slots are the hands and body of the NPC itself, not a copy, so several players can have the window open. Whether a
 * player still may is asked again all the time.
 */
public class NpcMenu extends AbstractContainerMenu {
	public static final EquipmentSlot[] BODY = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final int LONGEST_NAME = 48;

	/** What the buttons ask for. */
	public enum Request { NAME, SKIN, SLIM, HOME, NO_HOME, FOLLOW, STAND_GROUND, PACK_UP, SONGS }

	/** Where the slots of the NPC live. Reading and writing goes straight to it. */
	private record Gear(Npc npc) implements Container {
		@Override
		public int getContainerSize() {
			return BODY.length + (npc instanceof HiredNpc ? 2 : 0);
		}

		@Override
		public boolean isEmpty() {
			return false;
		}

		@Override
		public ItemStack getItem(int slot) {
			return slot < BODY.length ? npc.getItemBySlot(BODY[slot]) : npc instanceof HiredNpc hired ? hired.paper(slot - BODY.length) : ItemStack.EMPTY;
		}

		@Override
		public void setItem(int slot, ItemStack stack) {
			if (slot < BODY.length) {
				npc.setItemSlot(BODY[slot], stack);
				npc.dressed();
			} else if (npc instanceof HiredNpc hired) {
				hired.setPaper(slot - BODY.length, stack);
			}
		}

		@Override
		public ItemStack removeItem(int slot, int amount) {
			ItemStack here = getItem(slot);
			if (here.isEmpty() || amount <= 0) {
				return ItemStack.EMPTY;
			}
			ItemStack rest = here.copy();
			ItemStack taken = rest.split(amount);
			setItem(slot, rest.isEmpty() ? ItemStack.EMPTY : rest);
			return taken;
		}

		@Override
		public ItemStack removeItemNoUpdate(int slot) {
			ItemStack here = getItem(slot);
			setItem(slot, ItemStack.EMPTY);
			return here;
		}

		@Override
		public void setChanged() {}

		@Override
		public boolean stillValid(Player player) {
			return npc.isAlive() && !npc.isRemoved();
		}

		@Override
		public void clearContent() {}
	}

	private static final class GearSlot extends Slot {
		private final Npc npc;

		private GearSlot(Gear gear, int index, int x, int y) {
			super(gear, index, x, y);
			npc = gear.npc;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			if (stack.getItem() instanceof NpcContractItem || !npc.isAlive()) {
				return false;
			}
			int i = getContainerSlot();
			if (i >= BODY.length) {
				return stack.getItem() instanceof OrderItem order && npc instanceof HiredNpc hired
						&& (i == BODY.length ? order.kind == hired.kind().order() : order.kind == OrderItem.Kind.UPKEEP);
			}
			return BODY[i].getType() == EquipmentSlot.Type.HAND || stack.canEquip(BODY[i], npc);
		}

		/** One is worn, but the hands can hold a stack: torches, or arrows with special tips. */
		@Override
		public int getMaxStackSize() {
			return getContainerSlot() < 2 ? 64 : 1;
		}
	}

	@Nullable
	public final Npc npc;
	private final Player player;
	private final int gear;
	private final DataSlot[] numbers;

	public NpcMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, inventory.player.level().getEntity(buf.readVarInt()) instanceof Npc npc ? npc : null);
	}

	public NpcMenu(int id, Inventory inventory, @Nullable Npc npc) {
		super(AncientWarfareNpc.NPC_MENU.get(), id);
		this.npc = npc;
		this.player = inventory.player;
		if (npc != null) {
			Gear carried = new Gear(npc);
			for (int i = 0; i < BODY.length; i++) {
				addSlot(new GearSlot(carried, i, 8, 18 + i * 18));
			}
			if (npc instanceof HiredNpc hired) {
				if (hired.kind().order() != null) {
					addSlot(new GearSlot(carried, BODY.length, 80, 90));
				}
				addSlot(new GearSlot(carried, BODY.length + 1, 80, 108));
			}
		}
		gear = slots.size();
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(inventory, 9 + row * 9 + col, 26 + col * 18, 140 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(inventory, col, 26 + col * 18, 198));
		}
		HiredNpc hired = npc instanceof HiredNpc h ? h : null;
		boolean server = !player.level().isClientSide;
		numbers = new DataSlot[] {number(server && hired != null, () -> Math.min(Short.MAX_VALUE, hired.food() / 20)), number(server && hired != null, () -> hired.appetite() / 20),
				number(server && npc != null, () -> npc.levels().level()), number(server && npc != null, () -> npc.levels().level(npc.trade())), number(server && npc != null, () -> npc.levels().progress(npc.trade())),
				number(server && hired != null, () -> (hired.needsFood() ? 1 : 0) | (hired.home() != null ? 2 : 0) | (player.getUUID().equals(hired.following()) ? 4 : 0) | (hired.standsGround() ? 8 : 0)
						| (mayPack() ? 16 : 0) | (hired.townHall() != null ? 32 : 0))};
	}

	private DataSlot number(boolean known, IntSupplier source) {
		return addDataSlot(!known ? DataSlot.standalone() : new DataSlot() {
			@Override
			public int get() {
				return source.getAsInt();
			}

			@Override
			public void set(int value) {}
		});
	}

	/** In seconds. */
	public int food() {
		return numbers[0].get();
	}

	public int appetite() {
		return numbers[1].get();
	}

	public int level() {
		return numbers[2].get();
	}

	public int skill() {
		return numbers[3].get();
	}

	public int progress() {
		return numbers[4].get();
	}

	private boolean flag(int bit) {
		return (numbers[5].get() & bit) != 0;
	}

	public boolean needsFood() {
		return flag(1);
	}

	public boolean hasHome() {
		return flag(2);
	}

	public boolean follows() {
		return flag(4);
	}

	public boolean standsGround() {
		return flag(8);
	}

	public boolean canPack() {
		return flag(16);
	}

	public boolean hasTownHall() {
		return flag(32);
	}

	public static void open(ServerPlayer player, Npc npc) {
		if (npc.isAlive() && npc.mayDress(player)) {
			player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new NpcMenu(id, inventory, npc), npc.getDisplayName()), buf -> buf.writeVarInt(npc.getId()));
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return npc != null && npc.isAlive() && !npc.isRemoved() && npc.level() == player.level() && player.distanceToSqr(npc) <= 100.0D && (player.level().isClientSide || npc.mayDress(player));
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot from = slots.get(index);
		if (!from.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = from.getItem().copy();
		ItemStack before = stack.copy();
		boolean moved = index < gear ? moveItemStackTo(stack, gear, slots.size(), true) : moveItemStackTo(stack, 0, gear, false);
		if (!moved) {
			return ItemStack.EMPTY;
		}
		from.set(stack.isEmpty() ? ItemStack.EMPTY : stack);
		return before;
	}

	private boolean mayPack() {
		return npc instanceof HiredNpc && (!AWNpcConfig.PACK_CREATIVE_ONLY.get() || player.getAbilities().instabuild);
	}

	/** A button was pressed. */
	public void request(ServerPlayer from, Request what, String text) {
		if (from != player || !stillValid(from)) {
			return;
		}
		switch (what) {
			case NAME -> {
				String name = net.minecraft.util.StringUtil.filterText(text).strip();
				npc.setCustomName(name.isEmpty() ? null : Component.literal(name.substring(0, Math.min(LONGEST_NAME, name.length()))));
			}
			case SKIN -> {
				String[] parts = text.split("/", 2); // kind/one of its skins, the name of a player, or nothing for the usual one
				CompoundTag skin = new CompoundTag();
				if (parts.length == 2 && parts[0].matches("[a-z0-9_.]{1,64}") && parts[1].matches("[a-z0-9_.:-]{1,128}")) {
					skin.putString("skinTypeSelected", "npc_type");
					skin.putString("npcTypeName", parts[0]);
					skin.putString("npcTypeSkin", parts[1]);
					skin.putBoolean("random", false);
				} else if (text.matches("[A-Za-z0-9_]{1,16}")) { // arms as that player has them
					skin.putString("skinTypeSelected", "player");
					skin.putString("playerName", text);
					npc.setSkin(skin);
					return;
				}
				skin.putBoolean("isAlexModel", npc.slim());
				npc.setSkin(skin);
			}
			case SLIM -> {
				CompoundTag skin = npc.skin().copy();
				skin.putBoolean("isAlexModel", !npc.slim());
				npc.setSkin(skin);
			}
			case SONGS -> {
				if (npc.songs() != null) {
					AWNpcNetwork.send(from, new AWNpcNetwork.ShowSongs(containerId, npc.songs().save()));
				}
			}
			default -> {
				if (npc instanceof HiredNpc hired) {
					request(from, hired, what);
				}
			}
		}
	}

	public void setSongs(ServerPlayer from, Songs songs) {
		if (from == player && stillValid(from) && npc.songs() != null) {
			npc.setSongs(songs);
		}
	}

	private void request(ServerPlayer from, HiredNpc hired, Request what) {
		switch (what) {
			case HOME -> hired.setHome(hired.blockPosition());
			case NO_HOME -> hired.setHome(null);
			case FOLLOW -> {
				hired.follow(from.getUUID().equals(hired.following()) ? null : from);
				from.closeContainer();
			}
			case STAND_GROUND -> hired.setStandGround(!hired.standsGround());
			case PACK_UP -> {
				if (mayPack()) {
					ItemStack contract = hired.packUp();
					from.closeContainer();
					ItemHandlerHelper.giveItemToPlayer(from, contract);
				}
			}
			default -> {}
		}
	}
}
