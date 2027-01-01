package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.shadowmage.ancientwarfare.core.compat.numismatic.Numismatic;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.client.TradeScreen;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.trade.Money;
import net.shadowmage.ancientwarfare.npc.trade.Offers;
import net.shadowmage.ancientwarfare.npc.trade.TradeLists;

/** A trader who takes the coins of Numismatic Overhaul, as a player sees him. */
final class MoneySmoke {
	private static FactionNpc trader;

	private MoneySmoke() {}

	private static ItemStack coins(String name, int count) {
		return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Numismatic.MOD_ID, name)), count);
	}

	private static String coin(String metal, int count) {
		return "{id:\"ancientwarfarenpc:coin\",count:" + count + ",components:{\"ancientwarfarenpc:metal\":\"" + metal + "\"}}";
	}

	static boolean step(Minecraft mc, int t) {
		switch (t) {
			case 5 -> ClientSmoke.server(mc, p -> {
				Settings.set(AWNpcConfig.PROVIDER, Money.Provider.NUMISMATIC_OVERHAUL);
				p.setGameMode(GameType.SURVIVAL);
				p.getInventory().clearContent();
				p.getInventory().add(coins("silver_coin", 2));
				p.getInventory().add(coins("bronze_coin", 7));
				p.getInventory().add(new ItemStack(Items.DIRT, 4));
				trader = AncientWarfareNpc.PEOPLE.get(NpcRole.TRADER).get().create(p.serverLevel());
				trader.moveTo(p.getX(), p.getY(), p.getZ() + 2.0D);
				trader.join("empire");
				trader.setOffers(TradeLists.all().get(ResourceLocation.parse("ancientwarfarenpc:nautical_ned")).create(p.registryAccess()));
				String rest = "maxAvailable:9,currentAvailable:9,refillFrequency:1000}";
				trader.offers().list().addAll(0, Offers.read(EncounterGameTests.snbt("{tradeList:[{inputItems:[" + coin("copper", 9) + "],outputItems:[" + coin("silver", 1) + "]," + rest + ",{inputItems:[" + coin("silver", 5) + "," + coin("copper", 3)
						+ "],outputItems:[{id:\"minecraft:bread\",count:1}]," + rest + ",{inputItems:[" + coin("gold", 40) + "],outputItems:[{id:\"minecraft:diamond\",count:1}]," + rest + ",{inputItems:[{id:\"minecraft:dirt\",count:2}],outputItems:["
						+ coin("gold", 1) + "]," + rest + "]}"), p.registryAccess()).list());
				p.serverLevel().addFreshEntity(trader);
			});
			case 30 -> ClientSmoke.server(mc, p -> {
				p.lookAt(EntityAnchorArgument.Anchor.EYES, trader.getEyePosition());
				trader.interact(p, InteractionHand.MAIN_HAND);
			});
			case 50 -> {
				ClientSmoke.check(Money.foreign() && mc.screen instanceof TradeScreen, "a trader with the money of Numismatic Overhaul");
				ClientSmoke.shot(mc, "40_money");
				int[] at = ((TradeScreen) mc.screen).buttonOf(0);
				mc.screen.mouseClicked(at[0], at[1], 0);
			}
			case 70 -> {
				ClientSmoke.check(mc.player.getInventory().countItem(Items.BREAD) == 1 && Numismatic.purse(mc.player) == 4L, "bread for 96 bronze, change in the purse: " + Numismatic.purse(mc.player));
				int[] at = ((TradeScreen) mc.screen).buttonOf(1);
				mc.screen.mouseClicked(at[0], at[1], 0);
				at = ((TradeScreen) mc.screen).buttonOf(2);
				mc.screen.mouseClicked(at[0], at[1], 0);
			}
			case 90 -> {
				ClientSmoke.check(mc.player.getInventory().countItem(Items.DIAMOND) == 0 && mc.player.getInventory().countItem(Items.DIRT) == 2, "no diamond for too little, a gold coin for dirt");
				ClientSmoke.shot(mc, "41_paid");
			}
			case 100 -> ClientSmoke.close(mc);
			case 110 -> {
				return true;
			}
			default -> {}
		}
		return false;
	}
}
