package net.shadowmage.ancientwarfare.gametest;

import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.faction.Standings;
import net.shadowmage.ancientwarfare.npc.item.CoinItem;
import net.shadowmage.ancientwarfare.npc.trade.Offer;
import net.shadowmage.ancientwarfare.npc.trade.Offers;
import net.shadowmage.ancientwarfare.npc.trade.TradeLists;
import net.shadowmage.ancientwarfare.npc.trade.TradeMenu;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.player;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.snbt;

/** Buying from traders, honestly and otherwise. The numbers F1 to F12 are those of docs/plans/M2d.md. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class TradeGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final BlockPos MID = new BlockPos(4, 1, 4);

	private static String offer(String price, String goods, int stock, int refill) {
		return "{inputItems:[" + price + "],outputItems:[" + goods + "],maxAvailable:" + stock + ",currentAvailable:" + stock + ",refillFrequency:" + refill + "}";
	}

	private static String item(String id, int count, int slot) {
		return "{id:\"" + id + "\",count:" + count + ",slot:" + slot + "}";
	}

	private static FactionNpc trader(GameTestHelper h, String... offers) {
		FactionNpc npc = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.TRADER).get(), MID);
		npc.join("empire");
		npc.setOffers(Offers.read(snbt("{tradeList:[" + String.join(",", offers) + "]}"), h.getLevel().registryAccess()));
		return npc;
	}

	private static TradeMenu open(ServerPlayer player, FactionNpc npc) {
		npc.interact(player, InteractionHand.MAIN_HAND);
		return player.containerMenu instanceof TradeMenu menu ? menu : null;
	}

	private static void give(ServerPlayer player, Item item, int count) {
		player.getInventory().add(new ItemStack(item, count));
	}

	private static int has(ServerPlayer player, Item item) {
		return player.getInventory().countItem(item);
	}

	private static int stock(FactionNpc npc) {
		return npc.offers().list().get(0).stock();
	}

	@GameTest(template = EMPTY)
	public static void tradeTakesThePriceAndGivesTheGoods(GameTestHelper h) {
		FactionNpc npc = trader(h, offer(item("minecraft:wheat", 3, 0) + "," + item("minecraft:wheat", 3, 4), item("minecraft:diamond", 2, 0), 5, 6000));
		ServerPlayer player = player(h, new BlockPos(3, 1, 4));
		int before = Standings.of(player.server).get(player.getUUID(), "empire");
		TradeMenu menu = open(player, npc);
		check(menu != null && npc.customer() == player, "window did not open");
		give(player, Items.WHEAT, 5);
		menu.trade(player, 0, false);
		check(has(player, Items.WHEAT) == 5 && has(player, Items.DIAMOND) == 0 && stock(npc) == 5, "F4: three and three were paid with five");
		give(player, Items.WHEAT, 2);
		menu.trade(player, 0, false);
		check(has(player, Items.WHEAT) == 1 && has(player, Items.DIAMOND) == 2 && stock(npc) == 4, "trade went wrong: " + has(player, Items.WHEAT) + " wheat, " + has(player, Items.DIAMOND) + " diamonds, stock " + stock(npc));
		check(Standings.of(player.server).get(player.getUUID(), "empire") == before + 2, "standing did not rise by two");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void onlyRealRequestsCount(GameTestHelper h) {
		FactionNpc npc = trader(h, offer(item("minecraft:wheat", 1, 0), item("minecraft:diamond", 1, 0), 9, 6000));
		ServerPlayer player = player(h, new BlockPos(3, 1, 4));
		ServerPlayer other = player(h, new BlockPos(5, 1, 4));
		give(player, Items.WHEAT, 20);
		give(other, Items.WHEAT, 20);
		TradeMenu menu = open(player, npc);
		for (int index : new int[] {-1, 1, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
			menu.trade(player, index, true);
		}
		menu.trade(other, 0, false);
		check(open(other, npc) == null && npc.customer() == player, "F6: two customers at once");
		check(stock(npc) == 9 && has(player, Items.WHEAT) == 20 && has(other, Items.WHEAT) == 20, "F1: a trade that must not be");
		BlockPos far = h.absolutePos(new BlockPos(4, 1, 4)).offset(0, 30, 0);
		player.teleportTo(far.getX(), far.getY(), far.getZ());
		menu.trade(player, 0, false);
		check(stock(npc) == 9, "F2: traded from afar");
		player.closeContainer();
		check(npc.customer() == null, "still busy after the window closed");
		menu.trade(player, 0, false);
		check(stock(npc) == 9, "F2: traded without a window");
		menu = open(other, npc);
		check(menu != null, "next customer cannot trade");
		npc.setHealth(0.0F);
		menu.trade(other, 0, false);
		check(stock(npc) == 9, "F2: traded with a dead man");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void thePriceMustBeExactlyThat(GameTestHelper h) {
		FactionNpc npc = trader(h, offer("{id:\"minecraft:iron_sword\",count:1,slot:0}", item("minecraft:diamond", 1, 0), 9, 6000),
				offer("{id:\"ancientwarfarenpc:coin\",count:2,components:{\"ancientwarfarenpc:metal\":\"gold\"},slot:0}", item("minecraft:diamond", 1, 0), 9, 6000));
		ServerPlayer player = player(h, new BlockPos(3, 1, 4));
		TradeMenu menu = open(player, npc);
		ItemStack named = new ItemStack(Items.IRON_SWORD);
		named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Grandfather's"));
		ItemStack sharp = new ItemStack(Items.IRON_SWORD);
		sharp.enchant(h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 1);
		player.getInventory().add(named);
		player.getInventory().add(sharp);
		player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_SWORD));
		menu.trade(player, 0, true);
		check(has(player, Items.DIAMOND) == 0, "F3: a named or enchanted sword was taken, or one that is worn");
		ItemStack worn = new ItemStack(Items.IRON_SWORD);
		worn.setDamageValue(50);
		player.getInventory().add(worn);
		menu.trade(player, 0, true);
		check(has(player, Items.DIAMOND) == 1 && has(player, Items.IRON_SWORD) == 3, "a used sword is as good as in 1.12.2");
		player.getInventory().add(CoinItem.of(CoinItem.Metal.SILVER, 64));
		player.getInventory().add(CoinItem.of(CoinItem.Metal.GOLD, 1));
		menu.trade(player, 1, false);
		check(has(player, Items.DIAMOND) == 1, "F3: silver passed for gold");
		player.getInventory().add(CoinItem.of(CoinItem.Metal.GOLD, 1));
		menu.trade(player, 1, false);
		check(has(player, Items.DIAMOND) == 2, "gold was refused");
		h.succeed();
	}

	private static int dropped(GameTestHelper h, Item item) {
		return h.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(MID)).inflate(6), e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
	}

	@GameTest(template = EMPTY)
	public static void whatDoesNotFitFallsToTheGround(GameTestHelper h) {
		FactionNpc npc = trader(h, offer(item("minecraft:wheat", 1, 0), item("minecraft:ender_pearl", 40, 0) + "," + item("minecraft:iron_axe", 2, 1), 9, 6000));
		for (GameType mode : new GameType[] {GameType.SURVIVAL, GameType.CREATIVE}) {
			ServerPlayer player = player(h, new BlockPos(3, 1, 4));
			player.setGameMode(mode);
			for (int i = 0; i < 36; i++) {
				player.getInventory().items.set(i, new ItemStack(i == 0 ? Items.WHEAT : Items.DIRT, 64));
			}
			player.getInventory().items.set(9, new ItemStack(Items.ENDER_PEARL, 10));
			open(player, npc).trade(player, 0, false);
			check(has(player, Items.WHEAT) == 63, "not paid");
			check(has(player, Items.ENDER_PEARL) + dropped(h, Items.ENDER_PEARL) == 50 && has(player, Items.IRON_AXE) + dropped(h, Items.IRON_AXE) == 2,
					"F5 in " + mode + ": " + has(player, Items.ENDER_PEARL) + " pearls held, " + dropped(h, Items.ENDER_PEARL) + " on the ground, axes " + dropped(h, Items.IRON_AXE));
			player.closeContainer();
			h.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(MID)).inflate(6)).forEach(Entity::discard);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void shiftStopsAtTheStock(GameTestHelper h) {
		FactionNpc npc = trader(h, offer(item("minecraft:wheat", 1, 0), item("minecraft:wheat", 1, 0), 7, 6000), offer("", item("minecraft:dirt", 1, 0), 1, 0),
				offer(item("minecraft:stick", 2, 0), item("minecraft:apple", 1, 0), 500, 6000));
		ServerPlayer player = player(h, new BlockPos(3, 1, 4));
		give(player, Items.WHEAT, 1);
		give(player, Items.STICK, 21);
		TradeMenu menu = open(player, npc);
		menu.trade(player, 0, true);
		check(stock(npc) == 0 && has(player, Items.WHEAT) == 1, "F7: loop left stock " + stock(npc));
		menu.trade(player, 1, true);
		check(has(player, Items.DIRT) == 64, "F7: an endless gift gave " + has(player, Items.DIRT));
		menu.trade(player, 2, true);
		check(has(player, Items.APPLE) == 10 && has(player, Items.STICK) == 1, "shift bought " + has(player, Items.APPLE));
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void stockComesBackWithTime(GameTestHelper h) {
		Offer offer = Offer.read(snbt("{maxAvailable:3,currentAvailable:0,refillFrequency:100}"), h.getLevel().registryAccess());
		check(!offer.restock(1000) && !offer.restock(1099) && offer.restock(1100) && offer.stock() == 1, "one after the time");
		check(offer.restock(1250) && offer.stock() == 2, "the next one counts from the last, not from the visit");
		check(offer.restock(900_000) && offer.stock() == 3 && !offer.restock(990_000), "F10: more than the most");
		Offer old = Offer.read(snbt("{maxAvailable:3,currentAvailable:0,refillFrequency:100,refillTime:36598192L}"), h.getLevel().registryAccess());
		old.restock(50);
		check(old.restock(150) && old.stock() == 1, "a clock from another world stops the trade for good");
		Offer never = Offer.read(snbt("{maxAvailable:3,currentAvailable:0,refillFrequency:-1}"), h.getLevel().registryAccess());
		check(!never.restock(Long.MAX_VALUE / 2), "came back though it never should");
		Offer endless = Offer.read(snbt("{maxAvailable:3,currentAvailable:0,refillFrequency:0}"), h.getLevel().registryAccess());
		check(endless.restock(0) && endless.stock() == 3, "endless offer ran out");
		h.succeed();
	}

	private static FactionNpc reload(GameTestHelper h, FactionNpc npc) {
		CompoundTag saved = new CompoundTag();
		npc.saveAsPassenger(saved);
		npc.discard();
		saved.remove("UUID");
		Entity back = net.minecraft.world.entity.EntityType.create(saved, h.getLevel()).orElseThrow();
		h.getLevel().addFreshEntity(back);
		return (FactionNpc) back;
	}

	@GameTest(template = EMPTY, timeoutTicks = 60)
	public static void tradersKeepTheirStockAndLostItemsStayClosed(GameTestHelper h) {
		String gone = offer(item("nomod:wildberries", 4, 0) + "," + item("minecraft:stick", 1, 1), item("minecraft:diamond", 1, 0), 5, 6000);
		FactionNpc npc = trader(h, offer(item("minecraft:wheat", 1, 0), item("minecraft:diamond", 1, 0), 5, 6000), gone);
		ServerPlayer player = player(h, new BlockPos(3, 1, 4));
		give(player, Items.WHEAT, 2);
		give(player, Items.STICK, 9);
		TradeMenu menu = open(player, npc);
		menu.trade(player, 0, true);
		menu.trade(player, 1, true);
		check(has(player, Items.DIAMOND) == 2 && has(player, Items.STICK) == 9, "F9: half a price was taken for a whole one");
		player.closeContainer();
		FactionNpc back = reload(h, npc);
		check(stock(back) == 3 && back.offers().list().size() == 2, "F10: stock after a restart: " + stock(back));
		check(back.offers().list().get(1).save(h.getLevel().registryAccess()).toString().contains("nomod:wildberries") && !back.offers().list().get(1).usable(), "F9: the closed offer is lost");
		back.offers().list().remove(0);
		FactionNpc onlyClosed = reload(h, back);
		onlyClosed.setOffers(Offers.read(onlyClosed.offers().save(h.getLevel().registryAccess()), h.getLevel().registryAccess()));
		FactionNpc none = reload(h, onlyClosedCopy(h));
		h.runAfterDelay(20, () -> {
			check(onlyClosed.isAlive() && !onlyClosed.isRemoved(), "a trader whose items are missing went away");
			check(none.isRemoved(), "a trader without offers stayed");
			h.succeed();
		});
	}

	private static FactionNpc onlyClosedCopy(GameTestHelper h) {
		return trader(h);
	}

	@GameTest(template = EMPTY)
	public static void onlyCreativePlayersChangeOffers(GameTestHelper h) {
		FactionNpc npc = trader(h, offer(item("minecraft:wheat", 1, 0), item("minecraft:diamond", 1, 0), 5, 6000));
		ServerPlayer player = player(h, new BlockPos(3, 1, 4));
		CompoundTag gift = snbt("{tradeList:[" + offer("", item("minecraft:netherite_block", 64, 0), 64, 0) + ",{}]}");
		TradeMenu menu = open(player, npc);
		menu.setOffers(player, gift);
		menu.loadList(player, ResourceLocation.parse("awtest:list"));
		menu.saveList(player, "x", false);
		check(npc.offers().list().get(0).price().get(0).is(Items.WHEAT) && npc.offers().list().size() == 1, "F11: a survival player changed the offers");
		player.closeContainer();
		player.setGameMode(GameType.CREATIVE);
		menu = open(player, npc);
		menu.setOffers(player, gift);
		check(npc.offers().list().size() == 1 && npc.offers().list().get(0).goods().get(0).is(Items.NETHERITE_BLOCK), "creative editing failed: " + npc.offers().save(h.getLevel().registryAccess()));
		h.succeed();
	}

	@GameTest(template = EMPTY, timeoutTicks = 60)
	public static void listsFromDatapacks(GameTestHelper h) {
		List<String> errors = new ArrayList<>();
		var ok = TradeLists.parse(Map.of(ResourceLocation.parse("t:a"), JsonParser.parseString("{\"offers\":[{\"price\":[\"minecraft:wheat\",{\"item\":\"ancientwarfarenpc:coin\",\"count\":3,\"components\":{\"ancientwarfarenpc:metal\":\"gold\"}}],\"goods\":[\"minecraft:cake\"],\"stock\":4,\"restock_ticks\":100},"
				+ "{\"price\":[\"nomod:thing\"],\"goods\":[\"minecraft:cake\"]}]}")), ICondition.IContext.EMPTY, errors);
		Offers offers = ok.get(ResourceLocation.parse("t:a")).create(h.getLevel().registryAccess());
		check(errors.isEmpty() && offers.list().size() == 2 && offers.list().get(0).stock() == 4 && CoinItem.is(offers.list().get(0).price().get(1), CoinItem.Metal.GOLD) && !offers.list().get(1).usable(), "list " + errors + offers.save(h.getLevel().registryAccess()));
		for (String bad : List.of("{\"offers\":[{\"price\":[],\"goods\":[\"minecraft:cake\"],\"stock\":-1}]}", "{\"offers\":[{\"prize\":[],\"price\":[],\"goods\":[]}]}", "{\"offers\":[{\"price\":[{\"item\":\"minecraft:cake\",\"count\":65}],\"goods\":[]}]}", "{}")) {
			errors.clear();
			check(TradeLists.parse(Map.of(ResourceLocation.parse("t:b"), JsonParser.parseString(bad)), ICondition.IContext.EMPTY, errors).isEmpty() && errors.size() == 1, "accepted " + bad);
		}
		check(TradeLists.all().size() >= 132, "only " + TradeLists.all().size() + " lists of 1.12.2");
		int closed = 0;
		int all = 0;
		for (var list : TradeLists.all().entrySet()) {
			for (Offer offer : list.getValue().create(h.getLevel().registryAccess()).list()) {
				all++;
				closed += offer.usable() ? 0 : 1;
			}
		}
		System.out.println("AWTRADE " + all + " offers in " + TradeLists.all().size() + " lists, " + closed + " closed with these mods");
		FactionNpc npc = (FactionNpc) net.minecraft.world.entity.EntityType.create(snbt("{id:\"ancientwarfarenpc:faction.trader\",factionName:\"empire\",trades:\"ancientwarfarenpc:simple_wood_seller\"}"), h.getLevel()).orElseThrow();
		npc.moveTo(h.absolutePos(MID).getCenter());
		h.getLevel().addFreshEntity(npc);
		h.runAfterDelay(5, () -> {
			check(!npc.offers().isEmpty() && npc.offers().list().get(0).usable(), "trader did not get its list");
			h.succeed();
		});
	}

	/** An offer of a recorded trader is changed as a whole or not at all. */
	@GameTest(template = EMPTY)
	public static void buildingsBringTheirOffers(GameTestHelper h) {
		TemplateBuilder b = new TemplateBuilder(new net.minecraft.core.Vec3i(3, 2, 3));
		CompoundTag nbt = snbt("{id:\"ancientwarfarenpc:faction.trader\",aw_legacy:1b,factionName:\"empire\",tradeList:{tradeList:[{inputItems:[" + item("nomod:gem", 1, 0) + "," + item("minecraft:stick", 1, 1) + "],outputItems:["
				+ item("minecraft:diamond", 1, 0) + "],maxAvailable:5,currentAvailable:1,refillFrequency:6000,refillTime:36598192L},{inputItems:[" + item("minecraft:stick", 1, 0) + "],outputItems:[" + item("minecraft:enchanted_golden_apple", 1, 0)
				+ "],maxAvailable:5,currentAvailable:1,refillFrequency:6000,refillTime:36598192L}]}}");
		CompoundTag file = b.build();
		CompoundTag entity = new CompoundTag();
		entity.put("nbt", nbt);
		entity.put("pos", list(1.5, 0, 1.5));
		entity.put("blockPos", ints(1, 0, 1));
		file.getList("entities", 10);
		net.minecraft.nbt.ListTag entities = new net.minecraft.nbt.ListTag();
		entities.add(entity);
		file.put("entities", entities);
		var resolved = BuildingResolver.resolve(EncounterGameTests.building("empire"), file, ReplacementContext.NONE);
		Offers offers = Offers.read(resolved.nbt().getList("entities", 10).getCompound(0).getCompound("nbt").getCompound("tradeList"), h.getLevel().registryAccess());
		check(offers.list().size() == 2 && !offers.list().get(0).usable(), "F9: the price lost its missing half: " + offers.save(h.getLevel().registryAccess()));
		check(offers.list().get(1).stock() == 5 && offers.list().get(1).goods().get(0).is(Items.ENCHANTED_GOLDEN_APPLE), "shelves are not full: " + offers.save(h.getLevel().registryAccess()));
		check(resolved.report().notes().keySet().stream().anyMatch(n -> n.contains("offer")), "nobody is told about the closed offer");
		h.succeed();
	}

	private static net.minecraft.nbt.ListTag list(double... values) {
		net.minecraft.nbt.ListTag out = new net.minecraft.nbt.ListTag();
		for (double v : values) {
			out.add(net.minecraft.nbt.DoubleTag.valueOf(v));
		}
		return out;
	}

	private static net.minecraft.nbt.ListTag ints(int... values) {
		net.minecraft.nbt.ListTag out = new net.minecraft.nbt.ListTag();
		for (int v : values) {
			out.add(net.minecraft.nbt.IntTag.valueOf(v));
		}
		return out;
	}
}
