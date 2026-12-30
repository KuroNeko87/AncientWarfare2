package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.client.TradeScreen;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.item.CoinItem;
import net.shadowmage.ancientwarfare.npc.trade.Offers;
import net.shadowmage.ancientwarfare.npc.trade.TradeLists;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

/** Buys, sells and changes offers with the mouse, and digs at a protected wall. */
final class TradeSmoke {
	private static FactionNpc trader;
	private static BlockPos home;
	private static float server;

	private TradeSmoke() {}

	private static void press(Minecraft mc, String key) {
		String text = Component.translatable("gui.ancientwarfarenpc.trade." + key).getString();
		for (GuiEventListener child : mc.screen.children()) {
			if (child instanceof Button b && b.getMessage().getString().equals(text)) {
				b.onPress();
				return;
			}
		}
		throw new IllegalStateException("no button " + text);
	}

	private static void openTrade(Minecraft mc) {
		ClientSmoke.server(mc, p -> {
			p.lookAt(EntityAnchorArgument.Anchor.EYES, trader.getEyePosition());
			trader.interact(p, InteractionHand.MAIN_HAND);
		});
	}

	/** @return true when finished */
	static boolean step(Minecraft mc, int t) {
		switch (t) {
			case 5 -> ClientSmoke.server(mc, p -> {
				home = p.blockPosition();
				p.setGameMode(GameType.SURVIVAL);
				p.getInventory().clearContent();
				p.getInventory().add(CoinItem.of(CoinItem.Metal.COPPER, 64));
				p.getInventory().add(CoinItem.of(CoinItem.Metal.SILVER, 40));
				p.getInventory().add(new ItemStack(Items.WHEAT, 20));
				trader = AncientWarfareNpc.PEOPLE.get(NpcRole.TRADER).get().create(p.serverLevel());
				trader.moveTo(p.getX(), p.getY(), p.getZ() + 2.0D);
				trader.join("empire");
				trader.setOffers(TradeLists.all().get(ResourceLocation.parse("ancientwarfarenpc:nautical_ned")).create(p.registryAccess()));
				trader.offers().list().addAll(0, Offers.read(EncounterGameTests.snbt("{tradeList:[{maxAvailable:3,currentAvailable:3,refillFrequency:168000,inputItems:[{id:\"minecraft:wheat\",count:3,slot:0}],outputItems:[{id:\"minecraft:bread\",count:1,slot:0}]},"
						+ "{maxAvailable:9,currentAvailable:0,refillFrequency:-1,inputItems:[{id:\"minecraft:wheat\",count:3,slot:0}],outputItems:[{id:\"minecraft:cake\",count:1,slot:0}]},{maxAvailable:9,currentAvailable:9,refillFrequency:0,inputItems:["
						+ "{id:\"minecraft:diamond\",count:3,slot:0},{id:\"minecraft:emerald\",count:3,slot:1},{id:\"minecraft:stick\",count:64,slot:4},{id:\"minecraft:gold_ingot\",count:3,slot:8}],outputItems:[{id:\"minecraft:elytra\",count:1,slot:0}]}]}"), p.registryAccess()).list());
				p.serverLevel().addFreshEntity(trader);
			});
			case 30 -> openTrade(mc);
			case 45 -> {
				ClientSmoke.check(mc.screen instanceof TradeScreen, "trade screen opened");
				ClientSmoke.shot(mc, "40_trade");
				int[] at = ((TradeScreen) mc.screen).buttonOf(0);
				mc.screen.mouseClicked(at[0], at[1], 0);
			}
			case 60 -> {
				ClientSmoke.check(mc.player.getInventory().countItem(Items.BREAD) == 1 && mc.player.getInventory().countItem(Items.WHEAT) == 17, "one click buys one bread for three wheat");
				int[] at = ((TradeScreen) mc.screen).buttonOf(0);
				mc.screen.mouseClicked(at[0], at[1], 0);
				mc.screen.mouseClicked(at[0], at[1], 0);
				mc.screen.mouseClicked(at[0], at[1], 0); // one more than there are
			}
			case 75 -> {
				ClientSmoke.check(mc.player.getInventory().countItem(Items.BREAD) == 3 && mc.player.getInventory().countItem(Items.WHEAT) == 11, "fast clicks stop at the stock");
				ClientSmoke.shot(mc, "41_sold_out");
				mc.screen.mouseScrolled(mc.screen.width / 2.0D, mc.screen.height / 2.0D, 0, -4.0D);
			}
			case 85 -> {
				ClientSmoke.shot(mc, "42_scrolled");
				ClientSmoke.check(mc.screen.children().stream().noneMatch(c -> c instanceof Button), "no editing in survival");
				mc.player.closeContainer();
				ClientSmoke.server(mc, p -> p.setGameMode(GameType.CREATIVE));
			}
			case 95 -> openTrade(mc);
			case 110 -> press(mc, "edit");
			case 115 -> ClientSmoke.shot(mc, "43_edit");
			case 120 -> {
				press(mc, "delete");
				press(mc, "new");
				for (GuiEventListener child : mc.screen.children()) {
					if (child instanceof EditBox box && box.getValue().equals("1")) {
						box.setValue("12");
					}
				}
				mc.player.containerMenu.setCarried(new ItemStack(Items.APPLE, 5));
				int left = (mc.screen.width - 258) / 2;
				int top = (mc.screen.height - 230) / 2;
				mc.screen.mouseClicked(left + 15, top + 28, 0);
				mc.screen.mouseClicked(left + 90, top + 28, 0);
				mc.screen.mouseScrolled(left + 90, top + 28, 0, 1.0D);
				mc.player.containerMenu.setCarried(ItemStack.EMPTY);
			}
			case 125 -> {
				ClientSmoke.shot(mc, "44_edited");
				press(mc, "done");
			}
			case 135 -> {
				var offer = trader.offers().list().get(1);
				ClientSmoke.check(offer.price().get(0).is(Items.APPLE) && offer.price().get(0).getCount() == 5 && offer.goods().get(0).getCount() == 6 && offer.most() == 12, "a new offer reaches the server: " + offer.save(mc.level.registryAccess()));
				press(mc, "edit");
			}
			case 140 -> {
				mc.screen.children().stream().filter(c -> c instanceof EditBox b && b.getValue().isEmpty()).forEach(c -> ((EditBox) c).setValue("carpet"));
				mc.screen.mouseMoved(0, 0);
			}
			case 145 -> {
				ClientSmoke.shot(mc, "45_lists");
				mc.screen.mouseClicked((mc.screen.width - 258) / 2.0D + 20, (mc.screen.height - 230) / 2.0D + 100, 0);
			}
			case 160 -> {
				ClientSmoke.check(trader.offers().list().stream().anyMatch(o -> o.goods().get(0).is(Items.ORANGE_CARPET)), "a list can be loaded by its name");
				ClientSmoke.shot(mc, "46_loaded");
				mc.player.closeContainer();
			}
			case 165 -> { // the server hears of the closed window a moment later
				ClientSmoke.server(mc, p -> {
					ClientSmoke.check(trader.customer() == null, "the trader is free again");
					trader.discard();
					p.setGameMode(GameType.SURVIVAL);
					TemplateBuilder b = new TemplateBuilder(new Vec3i(4, 3, 4));
					b.block(BlockPos.ZERO, NbtUtils.writeBlockState(Blocks.STONE.defaultBlockState()), null);
					b.block(new BlockPos(2, 0, 0), NbtUtils.writeBlockState(AWStructureRegistries.PROTECTION_FLAG.get().defaultBlockState()), EncounterGameTests.snbt("{name:\"empire\"}"));
					BuildingPlacer.place(p.serverLevel(), BuildingResolver.resolve(EncounterGameTests.building("empire"), b.build(), ReplacementContext.NONE), new BuildingPlacer.Spot(home.offset(1, 0, 1), Rotation.NONE, Mirror.NONE), null);
				});
			}
			case 200 -> ClientSmoke.server(mc, p -> server = Blocks.STONE.defaultBlockState().getDestroyProgress(p, p.level(), home.offset(1, 0, 1)));
			case 210 -> {
				float client = Blocks.STONE.defaultBlockState().getDestroyProgress(mc.player, mc.level, home.offset(1, 0, 1));
				float free = Blocks.STONE.defaultBlockState().getDestroyProgress(mc.player, mc.level, home.offset(-5, 0, 1));
				ClientSmoke.check(client == server && client < free / 90, "client and server agree on a protected wall: " + client + " " + server + " free " + free);
				return true;
			}
			default -> {}
		}
		return false;
	}
}
