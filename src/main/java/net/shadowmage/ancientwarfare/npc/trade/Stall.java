package net.shadowmage.ancientwarfare.npc.trade;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.shadowmage.ancientwarfare.core.item.BackpackItem;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.item.Shop;
import net.shadowmage.ancientwarfare.npc.item.Wanted;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

/** The trade of a player's trader: from his backpack, by his trade order. Goods and payment are the very things, with their wear and their enchantments. */
public final class Stall implements Trader {
	private final HiredNpc npc;
	private Offers offers = new Offers();
	/** What the offers were made of. */
	private List<Shop.Deal> deals = List.of();
	@Nullable
	private Player customer;

	public Stall(HiredNpc npc) {
		this.npc = npc;
	}

	private ItemStack backpack() {
		return npc.getMainHandItem();
	}

	private static int count(IItemHandler in, ItemStack like) {
		int n = 0;
		for (int i = 0; i < in.getSlots(); i++) {
			ItemStack stack = in.getStackInSlot(i);
			n += !stack.isEmpty() && Trading.same(stack, like) ? stack.getCount() : 0;
		}
		return n;
	}

	private static List<ItemStack> total(List<Wanted> side) {
		return Trading.total(side.stream().map(Wanted::stack).toList());
	}

	/** Takes the goods out and lays the price in. @return the goods, or null if they are not all there or the price does not fit; the backpack is spoiled then */
	@Nullable
	private static List<ItemStack> exchange(ItemStack backpack, Shop.Deal deal, List<ItemStack> price) {
		IItemHandler in = BackpackItem.handler(backpack);
		List<ItemStack> goods = new ArrayList<>();
		for (ItemStack wanted : total(deal.goods())) {
			int left = wanted.getCount();
			for (int i = 0; i < in.getSlots() && left > 0; i++) {
				if (Trading.same(in.getStackInSlot(i), wanted)) {
					ItemStack taken = in.extractItem(i, left, false);
					left -= taken.getCount();
					goods.add(taken);
				}
			}
			if (left > 0) {
				return null;
			}
		}
		for (ItemStack paid : price) {
			ItemStack rest = paid.copy();
			while (!rest.isEmpty()) {
				ItemStack part = rest.split(rest.getMaxStackSize());
				if (!ItemHandlerHelper.insertItemStacked(in, part, false).isEmpty()) {
					return null;
				}
			}
		}
		return goods;
	}

	private int stock(Shop.Deal deal) {
		ItemStack backpack = backpack();
		if (!(backpack.getItem() instanceof BackpackItem) || exchange(backpack.copy(), deal, total(deal.price())) == null) {
			return 0;
		}
		IItemHandler in = BackpackItem.handler(backpack);
		return total(deal.goods()).stream().mapToInt(g -> count(in, g) / g.getCount()).min().orElse(0);
	}

	@Override
	public Offers offers() {
		return offers;
	}

	@Override
	public boolean restock(long now) {
		Shop shop = Shop.read(npc.paper(HiredNpc.ORDERS));
		List<Shop.Deal> open = shop == null ? List.of() : shop.deals().stream().filter(Shop.Deal::open).toList();
		boolean changed = !open.equals(deals);
		if (changed) {
			deals = open;
			offers = new Offers();
			for (Shop.Deal deal : open) {
				Offer offer = Offer.read(new CompoundTag(), npc.registryAccess());
				for (int i = 0; i < deal.price().size(); i++) {
					offer.price().set(i, deal.price().get(i).stack());
				}
				for (int i = 0; i < deal.goods().size(); i++) {
					offer.goods().set(i, deal.goods().get(i).stack());
				}
				offer.setRestockTicks(-1);
				offers.list().add(offer);
			}
		}
		for (int i = 0; i < deals.size(); i++) {
			int stock = stock(deals.get(i));
			if (offers.list().get(i).stock() != stock) {
				offers.list().get(i).setMost(stock);
				changed = true;
			}
		}
		return changed;
	}

	@Override
	public int trade(ServerPlayer player, int index, boolean repeat) {
		if (index < 0 || index >= deals.size() || !player.isAlive() || player.isSpectator() || npc.hungry()) {
			return 0;
		}
		Shop.Deal deal = deals.get(index);
		Offer offer = offers.list().get(index);
		int done = 0;
		while (done < (repeat ? Trading.AT_ONCE : 1) && backpack().getItem() instanceof BackpackItem && Trading.canPay(player, offer)) {
			if (exchange(backpack().copy(), deal, total(deal.price())) == null) {
				break;
			}
			List<ItemStack> paid = Trading.pay(player, offer);
			ItemStack after = backpack().copy();
			List<ItemStack> goods = exchange(after, deal, paid);
			if (goods == null) { // worn tools take up more room than new ones that stack
				paid.forEach(s -> Trading.give(player, s));
				break;
			}
			backpack().set(DataComponents.CONTAINER, after.get(DataComponents.CONTAINER));
			goods.forEach(s -> Trading.give(player, s));
			npc.addExperience(AWNpcConfig.XP_PER_TRADE.get());
			done++;
		}
		if (done > 0) {
			player.inventoryMenu.broadcastChanges();
			npc.level().playSound(null, npc, AWStructureRegistries.COIN_STACK_INTERACT.get(), SoundSource.NEUTRAL, 0.6F, 1.0F);
		}
		return done;
	}

	@Nullable
	@Override
	public Player customer() {
		if (customer != null && (customer.isRemoved() || !(customer.containerMenu instanceof TradeMenu menu && menu.with(npc)))) {
			customer = null;
		}
		return customer;
	}

	/** Says why not, if not. */
	public void open(ServerPlayer player) {
		restock(npc.level().getGameTime());
		Player now = customer();
		String no = now != null && now != player ? "trader_busy" : npc.hungry() ? "trader_hungry" : offers.isEmpty() || !(backpack().getItem() instanceof BackpackItem) ? "trader_empty" : null;
		if (no != null) {
			player.displayClientMessage(Component.translatable("message.ancientwarfarenpc." + no, npc.getDisplayName()), true);
			return;
		}
		customer = player;
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new TradeMenu(id, inventory, npc, this), npc.getDisplayName()), buf -> {
			buf.writeVarInt(npc.getId());
			buf.writeBoolean(false);
		});
		customer = player.containerMenu instanceof TradeMenu ? player : null; // closing the last window of the same player set it to null
	}

	@Override
	public void endTrade(Player player) {
		if (customer == player) {
			customer = null;
		}
	}

	/** Other orders: what the customer sees is not on sale any more. */
	public void close() {
		if (customer() instanceof ServerPlayer player) {
			player.closeContainer();
		}
	}
}
