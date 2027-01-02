package net.shadowmage.ancientwarfare.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.automation.mail.MailboxBlockEntity;
import net.shadowmage.ancientwarfare.automation.mail.Mailboxes;
import net.shadowmage.ancientwarfare.automation.mail.PostOffice;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.item.BackpackItem;
import net.shadowmage.ancientwarfare.core.menu.BackpackMenu;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.Handover;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.item.NpcComponents;
import net.shadowmage.ancientwarfare.npc.item.Route;
import net.shadowmage.ancientwarfare.npc.item.Shop;
import net.shadowmage.ancientwarfare.npc.item.Wanted;
import net.shadowmage.ancientwarfare.npc.trade.TradeMenu;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;

/** Backpacks, mail, couriers and traders of players. Whatever they carry, there is as much as before. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class CourierGameTests {
	private static final String EMPTY = "gametest/wide";

	@SuppressWarnings("unchecked")
	private static <T extends BlockEntity> T put(GameTestHelper h, int x, int y, int z, Block block) {
		h.setBlock(new BlockPos(x, y, z), block);
		return (T) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(x, y, z)));
	}

	private static ServerPlayer player(GameTestHelper h) {
		return new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(UUID.randomUUID(), "offlineCarrier"));
	}

	private static ItemStack backpack(int size, ItemStack... things) {
		ItemStack stack = new ItemStack(AWCoreRegistries.BACKPACKS.get(size).get());
		for (ItemStack t : things) {
			check(ItemHandlerHelper.insertItemStacked(BackpackItem.handler(stack), t, false).isEmpty(), "no room for " + t);
		}
		return stack;
	}

	private static int count(IItemHandler in, Item item) {
		return Handover.count(in, s -> s.is(item));
	}

	private static int count(ItemStack backpack, Item item) {
		return count(BackpackItem.handler(backpack), item);
	}

	private static Wanted want(Item item, int amount) {
		return new Wanted(new ItemStack(item), amount, null);
	}

	// ---- backpack

	@GameTest(template = EMPTY)
	public static void backpacksKeepWhatIsInThem(GameTestHelper h) {
		ServerPlayer player = player(h);
		ItemStack pack = backpack(1, new ItemStack(Items.STONE, 60));
		check(!BackpackItem.takes(backpack(0)) && BackpackItem.handler(pack).insertItem(5, backpack(0), true).getCount() == 1, "a backpack in a backpack");
		player.getInventory().setItem(3, pack);
		player.getInventory().setItem(10, new ItemStack(Items.STONE, 64));
		player.getInventory().selected = 3;
		BackpackMenu menu = new BackpackMenu(7, player.getInventory(), 3);
		player.containerMenu = menu;
		check(menu.rows == 2 && menu.stillValid(player), "window");
		int mine = menu.slots.size() - 36;
		menu.clicked(mine + 1, 0, ClickType.QUICK_MOVE, player);
		check(count(pack, Items.STONE) == 124 && player.getInventory().getItem(10).isEmpty(), "added to a stack: " + count(pack, Items.STONE));
		menu.clicked(0, 3, ClickType.SWAP, player);
		menu.clicked(mine + 27 + 3, 0, ClickType.PICKUP, player);
		menu.clicked(mine + 27 + 3, 0, ClickType.QUICK_MOVE, player);
		menu.clicked(mine + 27 + 3, 0, ClickType.THROW, player);
		check(player.getInventory().getItem(3) == pack && menu.getCarried().isEmpty() && count(pack, Items.STONE) == 124, "the open backpack was moved");
		ItemHandlerHelper.insertItemStacked(BackpackItem.handler(pack), new ItemStack(Items.DIAMOND, 5), false); // by a magnet, say
		menu.broadcastChanges();
		menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
		check(count(pack, Items.DIAMOND) == 5 && count(pack, Items.STONE) + player.getInventory().countItem(Items.STONE) == 124, "what came from outside is gone");
		CompoundTag saved = (CompoundTag) pack.save(h.getLevel().registryAccess());
		check(count(ItemStack.parseOptional(h.getLevel().registryAccess(), saved), Items.DIAMOND) == 5, "saved without its contents");
		player.getInventory().setItem(3, pack.copy());
		check(!menu.stillValid(player), "still open though the backpack is another one");
		h.succeed();
	}

	// ---- mail

	private static MailboxBlockEntity mailbox(GameTestHelper h, int x, int z, Owner owner) {
		MailboxBlockEntity box = put(h, x, 1, z, Mailboxes.MAILBOX.get());
		box.setOwner(owner);
		return box;
	}

	/** Ten blocks are a hundred ticks, and so is another dimension. A name that nobody has gets nothing, a full box does not hold up others, a broken one lets the mail wait. */
	@GameTest(template = EMPTY, timeoutTicks = 400)
	public static void mailArrivesOnceAndInTime(GameTestHelper h) {
		String a = "a" + UUID.randomUUID().toString().substring(0, 8);
		String b = "b" + a;
		Owner owner = HiredGameTests.absent();
		MailboxBlockEntity from = mailbox(h, 1, 2, owner);
		MailboxBlockEntity to = mailbox(h, 11, 2, owner);
		PostOffice office = PostOffice.of(h.getLevel().getServer());
		from.call(a);
		from.sendTo(b);
		from.outgoing.setStackInSlot(0, new ItemStack(Items.DIAMOND, 40));
		from.outgoing.setStackInSlot(9, new ItemStack(Items.EMERALD, 7));
		h.runAtTickTime(20, () -> {
			check(from.outgoing.getStackInSlot(0).getCount() == 40 && !office.names(null).contains(b), "sent to nobody");
			for (int i = 0; i < 18; i++) {
				to.arrived.setStackInSlot(i, new ItemStack(i == 17 ? Items.EMERALD : Items.DIRT, i == 17 ? 60 : 64));
			}
			to.call(b);
			check(office.names(null).containsAll(List.of(a, b)), "names: " + office.names(null));
		});
		h.runAtTickTime(60, () -> check(from.outgoing.getStackInSlot(0).isEmpty() && from.outgoing.getStackInSlot(9).isEmpty() && office.underWay(null, b) == 2 && to.arrived.getStackInSlot(17).getCount() == 60, "after 40 ticks: " + office.underWay(null, b) + " under way"));
		h.runAtTickTime(140, () -> {
			check(to.arrived.getStackInSlot(17).getCount() == 64 && office.underWay(null, b) == 2, "four emeralds fit behind the diamonds that do not: " + to.arrived.getStackInSlot(17));
			PostOffice copy = PostOffice.load(office.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
			check(copy.underWay(null, b) == 2 && copy.names(null).equals(office.names(null)), "saved without mail");
			h.setBlock(new BlockPos(11, 1, 2), Blocks.AIR);
			check(HiredGameTests.lying(h, Items.EMERALD) + HiredGameTests.lying(h, Items.DIRT) >= 0 && office.names(null).contains(b), "mail without a box is forgotten");
			mailbox(h, 11, 4, owner).call(b);
		});
		h.runAtTickTime(160, () -> {
			MailboxBlockEntity next = (MailboxBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(11, 1, 4)));
			check(count(next.arrived, Items.DIAMOND) == 40 && count(next.arrived, Items.EMERALD) == 3 && office.underWay(null, b) == 0, "the next box of that name got " + count(next.arrived, Items.DIAMOND) + " and " + count(next.arrived, Items.EMERALD));
			office.post(null, b, new ItemStack(Items.GOLD_INGOT, 9), GlobalPos.of(net.minecraft.world.level.Level.NETHER, next.getBlockPos()));
		});
		h.runAtTickTime(240, () -> check(office.underWay(null, b) == 1, "mail from the Nether is faster than a hundred ticks"));
		h.runAtTickTime(290, () -> {
			MailboxBlockEntity next = (MailboxBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(11, 1, 4)));
			check(count(next.arrived, Items.GOLD_INGOT) == 9 && office.underWay(null, b) == 0, "nothing came from the Nether");
			next.call("");
			check(!office.names(null).contains(b), "a name nobody has is still there");
			from.call("");
			h.succeed();
		});
	}

	/** The same word is another name for everybody, for one owner and for another. */
	@GameTest(template = EMPTY, timeoutTicks = 200)
	public static void privateMailStaysPrivate(GameTestHelper h) {
		String name = "p" + UUID.randomUUID().toString().substring(0, 8);
		Owner mine = HiredGameTests.absent();
		MailboxBlockEntity from = mailbox(h, 2, 2, mine);
		from.setSecret(true);
		from.sendTo(name);
		MailboxBlockEntity own = mailbox(h, 4, 2, mine);
		own.setSecret(true);
		own.call(name);
		MailboxBlockEntity everybodys = mailbox(h, 2, 3, HiredGameTests.absent());
		everybodys.call(name);
		MailboxBlockEntity strangers = mailbox(h, 3, 3, HiredGameTests.absent());
		strangers.setSecret(true);
		strangers.call(name);
		from.outgoing.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT, 64));
		BlockPos pos = own.getBlockPos();
		check(h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN).insertItem(0, new ItemStack(Items.DIRT), true).getCount() == 1
				&& h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.NORTH) == null && h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP).insertItem(0, new ItemStack(Items.DIRT), true).isEmpty(), "sides");
		h.runAtTickTime(60, () -> {
			check(count(own.arrived, Items.GOLD_INGOT) == 64 && count(everybodys.arrived, Items.GOLD_INGOT) == 0 && count(strangers.arrived, Items.GOLD_INGOT) == 0, "private mail went elsewhere");
			own.setSecret(false);
			check(own.name().isEmpty() && !PostOffice.of(h.getLevel().getServer()).names(mine).contains(name), "a private name became public");
			everybodys.call("");
			strangers.call("");
			h.succeed();
		});
	}

	// ---- couriers

	private static String all(IItemHandler in) {
		return count(in, Items.STONE) + "/" + count(in, Items.WHEAT) + "/" + count(in, Items.IRON_SWORD);
	}

	/** Every way of a routing order, with twenty stone and ten wheat to give and three stone there. */
	@GameTest(template = EMPTY)
	public static void allWaysOfARoute(GameTestHelper h) {
		record Case(Route.Way way, int stone, String given, String there) {}
		List<Case> cases = List.of(new Case(Route.Way.FILL_TARGET_TO, 8, "15/10/1", "8/0/0"), new Case(Route.Way.DEPOSIT_ALL_OF, 1, "0/10/1", "23/0/0"), new Case(Route.Way.DEPOSIT_ALL_EXCEPT, 1, "20/0/0", "3/10/1"),
				new Case(Route.Way.DEPOSIT_RATIO, 3, "14/10/1", "9/0/0"), new Case(Route.Way.DEPOSIT_EXACT, 20, "0/10/1", "23/0/0"), new Case(Route.Way.DEPOSIT_EXACT, 21, "20/10/1", "3/0/0"),
				new Case(Route.Way.FILL_MINIMUM, 23, "0/10/1", "23/0/0"), new Case(Route.Way.FILL_MINIMUM, 24, "20/10/1", "3/0/0"), new Case(Route.Way.FILL_MINIMUM, 3, "20/10/1", "3/0/0"));
		for (Case c : cases) {
			for (boolean gives : new boolean[] {true, false}) {
				ItemStackHandler from = new ItemStackHandler(9);
				ItemStackHandler to = new ItemStackHandler(9);
				from.setStackInSlot(1, new ItemStack(Items.STONE, 12));
				from.setStackInSlot(2, new ItemStack(Items.WHEAT, 10));
				from.setStackInSlot(4, new ItemStack(Items.STONE, 8));
				ItemStack sword = new ItemStack(Items.IRON_SWORD);
				sword.setDamageValue(9);
				from.setStackInSlot(8, sword);
				to.setStackInSlot(0, new ItemStack(Items.STONE, 3));
				Route.Way way = gives ? c.way : Route.Way.values()[c.way.ordinal() + 1];
				check(way.gives == gives && way.measure == c.way.measure, "pairs of ways: " + way);
				Route.Point p = new Route.Point(BlockPos.ZERO, Direction.UP, way, false, false, List.of(want(Items.STONE, c.stone)));
				List<ItemStack> spilled = new ArrayList<>();
				Handover.handOver(p, gives ? from : to, gives ? to : from, spilled::add);
				check(all(from).equals(c.given) && all(to).equals(c.there) && spilled.isEmpty(), way + " " + c.stone + ": " + all(from) + " and " + all(to));
				ItemStackHandler full = new ItemStackHandler(1);
				Handover.handOver(new Route.Point(BlockPos.ZERO, Direction.UP, Route.Way.DEPOSIT_ALL_OF, false, false, List.of(want(Items.IRON_SWORD, 1))), from, full, spilled::add);
				check(count(full, Items.IRON_SWORD) == 0, "a worn sword passes as a new one");
				Handover.handOver(new Route.Point(BlockPos.ZERO, Direction.UP, Route.Way.DEPOSIT_ALL_OF, true, false, List.of(want(Items.IRON_SWORD, 1))), c.way.measure == Route.Measure.ALL_BUT ? to : from, full, spilled::add);
				check(count(full, Items.IRON_SWORD) == 1 && full.getStackInSlot(0).getDamageValue() == 9, "a worn sword is not taken, or became new");
				CompoundTag gone = new CompoundTag();
				gone.putString("id", "gonemod:thing");
				check(Handover.handOver(new Route.Point(BlockPos.ZERO, Direction.UP, Route.Way.DEPOSIT_ALL_EXCEPT, false, false, List.of(new Wanted(ItemStack.EMPTY, 1, gone))), from, new ItemStackHandler(9), spilled::add) == 0, "all but something unknown moved");
			}
		}
		h.succeed();
	}

	private static ItemStack routing(GameTestHelper h, Route.Point... points) {
		ItemStack order = new ItemStack(AncientWarfareNpc.ROUTING_ORDER.get());
		order.set(NpcComponents.ROUTE, new Route(h.getLevel().dimension().location(), List.of(points)));
		return ItemStack.parseOptional(h.getLevel().registryAccess(), (CompoundTag) order.save(h.getLevel().registryAccess())); // also shows that it is saved
	}

	private static Route.Point point(GameTestHelper h, int x, int z, Direction side, Route.Way way, Wanted... things) {
		return new Route.Point(h.absolutePos(new BlockPos(x, 1, z)), side, way, false, false, List.of(things));
	}

	/** From a chest into another and into a mailbox, past the mailbox of a stranger, which stays as it was. */
	@GameTest(template = EMPTY, timeoutTicks = 900)
	public static void couriersCarryAndLoseNothing(GameTestHelper h) {
		Owner owner = HiredGameTests.absent();
		ChestBlockEntity source = put(h, 1, 1, 1, Blocks.CHEST);
		ChestBlockEntity target = put(h, 10, 1, 6, Blocks.CHEST);
		MailboxBlockEntity mail = mailbox(h, 5, 7, owner);
		MailboxBlockEntity strange = mailbox(h, 9, 1, HiredGameTests.absent());
		for (int i = 0; i < 6; i++) {
			source.setItem(i * 4, new ItemStack(Items.WHEAT, 50));
		}
		strange.outgoing.setStackInSlot(0, new ItemStack(Items.DIAMOND, 30));
		HiredNpc npc = HiredGameTests.hire(h, HiredKind.COURIER, owner, new BlockPos(3, 1, 3));
		npc.setFood(100000);
		npc.setPaper(HiredNpc.ORDERS, routing(h, point(h, 1, 1, Direction.UP, Route.Way.FILL_COURIER_TO, want(Items.WHEAT, 100)), point(h, 9, 1, Direction.UP, Route.Way.WITHDRAW_ALL_OF, want(Items.DIAMOND, 1)),
				point(h, 9, 1, Direction.UP, Route.Way.DEPOSIT_ALL_OF, want(Items.WHEAT, 1)), point(h, 10, 6, Direction.UP, Route.Way.DEPOSIT_RATIO, want(Items.WHEAT, 2)), point(h, 5, 7, Direction.UP, Route.Way.DEPOSIT_ALL_EXCEPT)));
		h.runAtTickTime(60, () -> {
			check(count(npc.container(source.getBlockPos(), Direction.UP), Items.WHEAT) == 300 && npc.container(strange.getBlockPos(), Direction.UP) == null, "without a backpack something was taken, or a stranger's mailbox is open");
			npc.setItemSlot(EquipmentSlot.MAINHAND, backpack(0));
		});
		h.succeedWhen(() -> {
			IItemHandler to = npc.container(target.getBlockPos(), Direction.UP);
			int there = count(to, Items.WHEAT);
			int sent = count(mail.outgoing, Items.WHEAT);
			int all = there + sent + count(npc.container(source.getBlockPos(), Direction.UP), Items.WHEAT) + (npc.getMainHandItem().isEmpty() ? 0 : count(npc.getMainHandItem(), Items.WHEAT));
			check(all == 300 && strange.outgoing.getStackInSlot(0).getCount() == 30 && count(strange.outgoing, Items.WHEAT) == 0, "there are " + all + " wheat now");
			h.assertTrue(there == 150 && sent == 150, "at " + h.getLevel().getDayTime() + " so far " + there + " and " + sent);
			check(npc.levels().progress(npc.trade()) > 0 || npc.levels().level() > 0, "learned nothing");
			ItemStack contract = npc.packUp();
			check(!contract.isEmpty(), "packing up");
		});
	}

	// ---- traders

	private static ItemStack trading(GameTestHelper h, Shop shop) {
		ItemStack order = new ItemStack(AncientWarfareNpc.TRADE_ORDER.get());
		order.set(NpcComponents.SHOP, shop);
		return ItemStack.parseOptional(h.getLevel().registryAccess(), (CompoundTag) order.save(h.getLevel().registryAccess()));
	}

	private static Shop sells(GameTestHelper h, Shop.Deal... deals) {
		return new Shop(h.getLevel().dimension().location(), List.of(), Shop.Store.NONE, Shop.Store.NONE, List.of(deals), Shop.Mark.STOP);
	}

	private static HiredNpc trader(GameTestHelper h, Owner owner, Shop shop, ItemStack backpack) {
		HiredNpc npc = HiredGameTests.hire(h, HiredKind.TRADER, owner, new BlockPos(4, 1, 4));
		npc.setFood(100000);
		npc.setItemSlot(EquipmentSlot.MAINHAND, backpack);
		npc.setPaper(HiredNpc.ORDERS, trading(h, shop));
		return npc;
	}

	@GameTest(template = EMPTY)
	public static void playersTradersSellFromTheirBackpack(GameTestHelper h) {
		ServerPlayer owner = EncounterGameTests.player(h, new BlockPos(2, 1, 4));
		ServerPlayer customer = EncounterGameTests.player(h, new BlockPos(5, 1, 4));
		ServerPlayer other = EncounterGameTests.player(h, new BlockPos(5, 1, 5));
		ItemStack worn = new ItemStack(Items.IRON_SWORD);
		worn.setDamageValue(100);
		worn.set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"));
		Wanted named = Wanted.of(worn);
		ItemStack pack = backpack(0, new ItemStack(Items.BREAD, 10), worn.copy());
		HiredNpc npc = trader(h, Owner.of(owner), sells(h, new Shop.Deal(List.of(want(Items.EMERALD, 2), want(Items.EMERALD, 1)), List.of(want(Items.BREAD, 4))), new Shop.Deal(List.of(), List.of(want(Items.BREAD, 1))),
				new Shop.Deal(List.of(want(Items.GOLD_INGOT, 1)), List.of(named)), new Shop.Deal(List.of(want(Items.DIRT, 640)), List.of(want(Items.BREAD, 1)))), pack);
		npc.interact(owner, InteractionHand.MAIN_HAND);
		check(!(owner.containerMenu instanceof TradeMenu), "the owner buys from himself");
		owner.closeContainer();
		npc.interact(customer, InteractionHand.MAIN_HAND);
		check(customer.containerMenu instanceof TradeMenu, "no window for a customer");
		TradeMenu menu = (TradeMenu) customer.containerMenu;
		npc.interact(other, InteractionHand.MAIN_HAND);
		check(!(other.containerMenu instanceof TradeMenu) && npc.stall().customer() == customer, "two customers at once");
		check(!menu.editable && npc.stall().offers().list().size() == 3 && npc.stall().offers().list().get(0).stock() == 2, "offers: a gift counts as one, or the stock is wrong");
		customer.getInventory().add(new ItemStack(Items.EMERALD, 20));
		customer.getInventory().add(new ItemStack(Items.DIRT, 64));
		menu.trade(customer, 0, true);
		check(customer.getInventory().countItem(Items.BREAD) == 8 && customer.getInventory().countItem(Items.EMERALD) == 14 && count(npc.getMainHandItem(), Items.BREAD) == 2 && count(npc.getMainHandItem(), Items.EMERALD) == 6,
				"sold: " + customer.getInventory().countItem(Items.BREAD) + " for " + (20 - customer.getInventory().countItem(Items.EMERALD)) + ", the trader has " + count(npc.getMainHandItem(), Items.EMERALD));
		menu.trade(customer, 1, false);
		check(count(npc.getMainHandItem(), Items.IRON_SWORD) == 1, "sold without gold");
		customer.getInventory().add(new ItemStack(Items.GOLD_INGOT, 1));
		menu.trade(customer, 1, true);
		ItemStack bought = customer.getInventory().items.stream().filter(s -> s.is(Items.IRON_SWORD)).findFirst().orElse(ItemStack.EMPTY);
		check(bought.getDamageValue() == 100 && bought.getHoverName().getString().equals("Old Faithful") && count(npc.getMainHandItem(), Items.IRON_SWORD) == 0 && count(npc.getMainHandItem(), Items.GOLD_INGOT) == 1, "bought " + bought);
		menu.trade(customer, 2, true);
		check(customer.getInventory().countItem(Items.DIRT) == 64 && npc.stall().offers().list().get(2).stock() == 0, "sold for what does not fit into the backpack");
		menu.trade(other, 0, false);
		npc.setPaper(HiredNpc.ORDERS, trading(h, sells(h, new Shop.Deal(List.of(want(Items.EMERALD, 14)), List.of(want(Items.BREAD, 1))))));
		check(!(customer.containerMenu instanceof TradeMenu) && npc.stall().customer() == null, "the window shows offers that are gone");
		npc.setFood(0);
		npc.interact(customer, InteractionHand.MAIN_HAND);
		check(!(customer.containerMenu instanceof TradeMenu), "trades without food");
		h.succeed();
	}

	/** One round: waits, eats, leaves the emeralds, gets bread, goes on. Then away with his backpack: nothing happens to the goods. */
	@GameTest(template = EMPTY, timeoutTicks = 900)
	public static void tradersFetchTheirGoods(GameTestHelper h) {
		Owner owner = HiredGameTests.absent();
		ChestBlockEntity larder = put(h, 1, 1, 7, Blocks.CHEST);
		ChestBlockEntity purse = put(h, 8, 1, 7, Blocks.CHEST);
		ChestBlockEntity goods = put(h, 10, 1, 1, Blocks.CHEST);
		larder.setItem(0, new ItemStack(Items.APPLE, 64));
		goods.setItem(3, new ItemStack(Items.BREAD, 64));
		goods.setItem(4, new ItemStack(Items.BREAD, 64));
		BlockPos stop = h.absolutePos(new BlockPos(4, 0, 4));
		Shop shop = new Shop(h.getLevel().dimension().location(), List.of(new Shop.Stop(stop, 40, true), new Shop.Stop(stop.east(6), 1000000, false)),
				new Shop.Store(purse.getBlockPos(), Direction.UP, List.of(new Shop.Move(want(Items.EMERALD, 5), Shop.Much.EXCESS))),
				new Shop.Store(goods.getBlockPos(), Direction.UP, List.of(new Shop.Move(want(Items.BREAD, 70), Shop.Much.NUMBER))), List.of(), Shop.Mark.STOP);
		HiredNpc npc = trader(h, owner, shop, backpack(0, new ItemStack(Items.EMERALD, 30), new ItemStack(Items.BREAD, 3)));
		npc.setFood(5);
		npc.obey(net.shadowmage.ancientwarfare.npc.item.CommandBatonItem.Mode.SET_UPKEEP, larder.getBlockPos(), null);
		h.succeedWhen(() -> {
			ItemStack pack = npc.getMainHandItem();
			IItemHandler left = npc.container(purse.getBlockPos(), Direction.UP);
			IItemHandler got = npc.container(goods.getBlockPos(), Direction.UP);
			check(count(pack, Items.EMERALD) + count(left, Items.EMERALD) == 30 && count(pack, Items.BREAD) + count(got, Items.BREAD) == 131, "something is gone, or there twice");
			h.assertTrue(!npc.hungry() && count(left, Items.EMERALD) == 25 && count(pack, Items.BREAD) == 70, "at " + h.getLevel().getDayTime() + " so far " + count(left, Items.EMERALD) + " and " + count(pack, Items.BREAD));
			h.assertTrue(npc.position().distanceTo(stop.east(6).above().getBottomCenter()) < 3.5D, "not at the next stop yet");
		});
	}

	/** What is on paper survives saving, also what no longer exists; nonsense is refused. */
	@GameTest(template = EMPTY)
	public static void ordersRememberWhatIsWritten(GameTestHelper h) {
		var ops = h.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		CompoundTag gone = new CompoundTag();
		gone.putString("id", "gonemod:thing");
		Shop shop = new Shop(h.getLevel().dimension().location(), List.of(new Shop.Stop(BlockPos.ZERO, 0, true)), Shop.Store.NONE, new Shop.Store(BlockPos.ZERO, Direction.WEST, List.of(new Shop.Move(want(Items.STONE, 5000), Shop.Much.NUMBER))),
				List.of(new Shop.Deal(List.of(new Wanted(ItemStack.EMPTY, 3, gone)), List.of(want(Items.BREAD, 1)))), Shop.Mark.FETCH);
		var tag = Shop.CODEC.encodeStart(ops, shop).getOrThrow();
		Shop back = Shop.CODEC.parse(ops, tag).getOrThrow();
		check(back.equals(shop) && back.hashCode() == shop.hashCode() && !back.deals().get(0).open(), "written " + shop + ", read " + back);
		check(shop.stops().get(0).ticks() == 0 && new Shop.Stop(BlockPos.ZERO, Integer.MAX_VALUE, false).ticks() == Shop.LONGEST_STAY && want(Items.STONE, -5).amount() == 1, "nonsense is written down");
		check(shop.plus(h.getLevel(), BlockPos.ZERO.above(), Direction.EAST).fetch().pos().equals(BlockPos.ZERO.above()) && shop.plus(h.getLevel(), BlockPos.ZERO, Direction.EAST).mark() == Shop.Mark.STOP, "the store is not written down");
		h.succeed();
	}
}
