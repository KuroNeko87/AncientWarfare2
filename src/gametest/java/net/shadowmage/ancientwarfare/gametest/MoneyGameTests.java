package net.shadowmage.ancientwarfare.gametest;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.compat.numismatic.Numismatic;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.item.CoinItem;
import net.shadowmage.ancientwarfare.npc.item.CoinItem.Metal;
import net.shadowmage.ancientwarfare.npc.trade.Money;
import net.shadowmage.ancientwarfare.npc.trade.Offers;
import net.shadowmage.ancientwarfare.npc.trade.TradeMenu;

import java.util.List;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.player;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.snbt;

/** The coins of Ancient Warfare, and those of Numismatic Overhaul where that is there and wanted. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class MoneyGameTests {
	private static final String EMPTY = "gametest/wide";

	@AfterBatch(batch = "money")
	public static void usual(ServerLevel level) {
		Settings.set(AWNpcConfig.PROVIDER, Money.Provider.ANCIENT_WARFARE);
	}

	private static String coin(String metal, int count) {
		return "{id:\"ancientwarfarenpc:coin\",count:" + count + ",components:{\"ancientwarfarenpc:metal\":\"" + metal + "\"}}";
	}

	private static String offer(String price, String goods) {
		return "{inputItems:[" + price + "],outputItems:[" + goods + "],maxAvailable:9,currentAvailable:9,refillFrequency:1000}";
	}

	/** Bread for a silver and three coppers; three coppers for two dirt; a silver for nine coppers. */
	private static FactionNpc trader(GameTestHelper h) {
		FactionNpc npc = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.TRADER).get(), new BlockPos(4, 1, 4));
		npc.join("empire");
		npc.setOffers(Offers.read(snbt("{tradeList:[" + offer(coin("silver", 1) + "," + coin("copper", 3), "{id:\"minecraft:bread\",count:1}") + ","
				+ offer("{id:\"minecraft:dirt\",count:2}", coin("copper", 3)) + "," + offer(coin("copper", 9), coin("silver", 1)) + "]}"), h.getLevel().registryAccess()));
		return npc;
	}

	private static TradeMenu open(ServerPlayer player, FactionNpc npc) {
		npc.interact(player, InteractionHand.MAIN_HAND);
		return (TradeMenu) player.containerMenu;
	}

	private static Item foreign(String name) {
		return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Numismatic.MOD_ID, name));
	}

	private static List<ItemStack> chest(GameTestHelper h, String table, LootParams.Builder params, boolean block) {
		return h.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(table)))
				.getRandomItems(params.create(block ? LootContextParamSets.BLOCK : LootContextParamSets.CHEST));
	}

	@GameTest(template = EMPTY, batch = "money")
	public static void theMoneyIsThatOfTheSetting(GameTestHelper h) {
		FactionNpc npc = trader(h);
		ServerPlayer player = player(h, new BlockPos(4, 1, 5));
		TradeMenu menu = open(player, npc);
		player.getInventory().add(CoinItem.of(Metal.SILVER, 2));
		player.getInventory().add(CoinItem.of(Metal.COPPER, 3));
		menu.trade(player, 0, false);
		check(player.getInventory().countItem(Items.BREAD) == 1 && player.getInventory().countItem(AncientWarfareNpc.COIN.get()) == 1, "the coins of Ancient Warfare are not the usual money");

		Settings.set(AWNpcConfig.PROVIDER, Money.Provider.NUMISMATIC_OVERHAUL);
		player.getInventory().clearContent();
		if (!ModList.get().isLoaded(Numismatic.MOD_ID)) {
			check(!Money.foreign(), "money of a mod that is not there");
			player.getInventory().add(CoinItem.of(Metal.SILVER, 1));
			player.getInventory().add(CoinItem.of(Metal.COPPER, 3));
			menu.trade(player, 0, false);
			check(player.getInventory().countItem(Items.BREAD) == 1, "without the mod the traders have to take the coins of Ancient Warfare");
			AncientWarfareCore.LOG.info("Not run without {}: the rest of theMoneyIsThatOfTheSetting", Numismatic.MOD_ID);
			h.succeed();
			return;
		}
		// 18 + 3 * 2 = 24 bronze for the bread
		player.getInventory().add(new ItemStack(foreign("bronze_coin"), 23));
		menu.trade(player, 0, false);
		check(player.getInventory().countItem(Items.BREAD) == 0 && player.getInventory().countItem(foreign("bronze_coin")) == 23, "bread for too little");
		player.getInventory().clearContent();
		player.getInventory().add(new ItemStack(foreign("silver_coin"), 1));
		menu.trade(player, 0, false);
		check(player.getInventory().countItem(Items.BREAD) == 1 && player.getInventory().countItem(foreign("silver_coin")) == 0 && Numismatic.purse(player) == 76L, "change of a silver coin: " + Numismatic.purse(player));
		menu.trade(player, 0, true);
		check(player.getInventory().countItem(Items.BREAD) == 4 && Numismatic.purse(player) == 4L, "out of the purse: " + player.getInventory().countItem(Items.BREAD) + " bread, " + Numismatic.purse(player) + " left");
		player.getInventory().add(CoinItem.of(Metal.SILVER, 1));
		player.getInventory().add(CoinItem.of(Metal.COPPER, 1));
		menu.trade(player, 0, false);
		check(player.getInventory().countItem(Items.BREAD) == 5 && Numismatic.purse(player) == 0L && player.getInventory().countItem(AncientWarfareNpc.COIN.get()) == 0, "old coins and the purse together");

		player.getInventory().add(new ItemStack(Items.DIRT, 2));
		menu.trade(player, 1, false);
		check(player.getInventory().countItem(foreign("bronze_coin")) == 6 && player.getInventory().countItem(Items.DIRT) == 0, "six bronze for three copper");
		player.getInventory().add(CoinItem.of(Metal.COPPER, 9));
		menu.trade(player, 2, false);
		check(player.getInventory().countItem(AncientWarfareNpc.COIN.get()) == 9, "coins are exchanged for coins");

		player.getInventory().clearContent();
		player.setItemInHand(InteractionHand.MAIN_HAND, CoinItem.of(Metal.GOLD, 3));
		player.getMainHandItem().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
		check(player.getMainHandItem().isEmpty() && Numismatic.purse(player) == 486L, "three gold coins into the purse: " + Numismatic.purse(player));
		player.setItemInHand(InteractionHand.MAIN_HAND, CoinItem.of(Metal.ANCIENT, 3));
		player.getMainHandItem().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
		check(player.getMainHandItem().getCount() == 3, "ancient coins are no money");

		ObjectArrayList<ItemStack> loot = new ObjectArrayList<>();
		LootParams.Builder at = new LootParams.Builder(h.getLevel()).withParameter(LootContextParams.ORIGIN, player.position());
		for (int i = 0; i < 40; i++) {
			loot.addAll(chest(h, "ancientwarfare:chests/castle_treasury_high_value", at, false));
		}
		check(loot.stream().anyMatch(s -> Numismatic.value(s) > 0L) && loot.stream().noneMatch(s -> s.is(AncientWarfareNpc.COIN.get()) && CoinItem.metal(s) != Metal.ANCIENT), "money in chests: " + loot);
		Settings.set(AWNpcConfig.PROVIDER, Money.Provider.ANCIENT_WARFARE);
		player.getInventory().clearContent();
		player.getInventory().add(CoinItem.of(Metal.SILVER, 1));
		player.getInventory().add(CoinItem.of(Metal.COPPER, 3));
		menu.trade(player, 0, false);
		check(player.getInventory().countItem(Items.BREAD) == 1, "the setting cannot be changed back");
		h.succeed();
	}
}
