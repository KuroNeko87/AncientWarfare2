package net.shadowmage.ancientwarfare.npc.trade;

import net.shadowmage.ancientwarfare.npc.entity.Npc;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.List;

/** One customer at one trader. In creative mode the offers can be changed here as well. */
public class TradeMenu extends AbstractContainerMenu {
	@Nullable
	private final Npc npc;
	@Nullable
	private final Trader trader;
	/** Of a player: what is sold out comes back when somebody brings it. */
	public final boolean ofPlayer;
	private final Player player;
	public final boolean editable;
	private boolean sent;
	/** What the client was told; null until the first message. */
	@Nullable
	private Offers shown;
	private List<String> lists = List.of();

	public TradeMenu(int id, Inventory inventory, FactionNpc trader) {
		this(id, inventory, trader, trader, mayEdit(inventory.player));
	}

	TradeMenu(int id, Inventory inventory, HiredNpc npc, Stall stall) {
		this(id, inventory, npc, stall, false);
	}

	public TradeMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, inventory.player.level().getEntity(buf.readVarInt()) instanceof Npc npc ? npc : null, null, buf.readBoolean());
	}

	private TradeMenu(int id, Inventory inventory, @Nullable Npc npc, @Nullable Trader trader, boolean editable) {
		super(AncientWarfareNpc.TRADE_MENU.get(), id);
		this.npc = npc;
		this.trader = trader;
		this.ofPlayer = npc instanceof HiredNpc;
		this.player = inventory.player;
		this.editable = editable;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(inventory, 9 + row * 9 + col, 48 + col * 18, 148 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(inventory, col, 48 + col * 18, 206));
		}
	}

	/** Whether that is who one trades with here. */
	public boolean with(Npc npc) {
		return this.npc == npc;
	}

	public static boolean mayEdit(Player player) {
		return player.getAbilities().instabuild && player.mayBuild();
	}

	@Override
	public boolean stillValid(Player player) {
		return npc != null && npc.isAlive() && player.distanceToSqr(npc) <= 64.0D && (trader == null || trader.customer() == player);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		if (trader != null && !player.level().isClientSide) {
			trader.endTrade(player);
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		ItemStack stack = slots.get(index).getItem();
		ItemStack before = stack.copy();
		if (stack.isEmpty() || !(index < 27 ? moveItemStackTo(stack, 27, 36, false) : moveItemStackTo(stack, 0, 27, false))) {
			return ItemStack.EMPTY;
		}
		slots.get(index).setChanged();
		return before;
	}

	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		if (trader != null && player instanceof ServerPlayer customer && (trader.restock(npc.level().getGameTime()) || !sent)) {
			sent = true;
			AWNpcNetwork.send(customer, new AWNpcNetwork.OffersMessage(containerId, (ofPlayer || editable ? trader.offers() : Money.shown(trader.offers(), customer.registryAccess())).save(customer.registryAccess()), editable && lists.isEmpty() && npc instanceof FactionNpc f ? lists = TradeLists.names(f.faction()) : List.of()));
		}
	}

	// ---- requests of the client; every one of them is checked here

	private boolean valid(ServerPlayer from) {
		return trader != null && from == player && stillValid(from);
	}

	public void trade(ServerPlayer from, int index, boolean repeat) {
		if (valid(from) && trader.trade(from, index, repeat) > 0) {
			sent = false;
		}
	}

	/** Null if he may not change them. */
	@Nullable
	private FactionNpc changed(ServerPlayer from) {
		return valid(from) && mayEdit(from) && npc instanceof FactionNpc f ? f : null;
	}

	public void setOffers(ServerPlayer from, CompoundTag tag) {
		FactionNpc trader = changed(from);
		if (trader != null) {
			Offers offers = Offers.read(tag, player.registryAccess());
			offers.list().removeIf(Offer::blank);
			trader.setOffers(offers);
			sent = false;
		}
	}

	public void loadList(ServerPlayer from, ResourceLocation id) {
		TradeLists.TradeList list = TradeLists.all().get(id);
		FactionNpc trader = changed(from);
		if (list != null && trader != null && TradeLists.names(trader.faction()).contains(id.toString())) {
			trader.setOffers(list.create(player.registryAccess()));
			sent = false;
			long closed = trader.offers().list().stream().filter(o -> !o.usable()).count();
			if (closed > 0) {
				from.sendSystemMessage(Component.translatable("message.ancientwarfarenpc.offers_closed", closed).withStyle(ChatFormatting.YELLOW));
			}
		}
	}

	public void saveList(ServerPlayer from, String name, boolean factionOnly) {
		FactionNpc trader = changed(from);
		if (trader == null || !from.hasPermissions(2) || !name.matches("[a-z0-9_-]{1,48}")) {
			from.sendSystemMessage(Component.translatable("message.ancientwarfarenpc.list_not_saved").withStyle(ChatFormatting.RED));
			return;
		}
		try {
			ResourceLocation id = TradeLists.export(name, factionOnly ? trader.faction() : "", trader.offers(), player.registryAccess());
			lists = List.of();
			sent = false;
			from.sendSystemMessage(Component.translatable("message.ancientwarfarenpc.list_saved", id.toString()));
		}
		catch (IOException e) {
			AncientWarfareCore.LOG.error("Trade list {} could not be written", name, e);
			from.sendSystemMessage(Component.translatable("message.ancientwarfarenpc.list_not_saved").withStyle(ChatFormatting.RED));
		}
	}

	// ---- on the client

	public void show(CompoundTag offers, List<String> names) {
		shown = Offers.read(offers, player.registryAccess());
		if (!names.isEmpty()) {
			lists = names;
		}
	}

	@Nullable
	public Offers shown() {
		return shown;
	}

	public List<String> lists() {
		return lists;
	}
}
