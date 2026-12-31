package net.shadowmage.ancientwarfare.gametest;

import net.shadowmage.ancientwarfare.npc.trade.TradeMenu;
import net.shadowmage.ancientwarfare.npc.item.Wanted;
import net.shadowmage.ancientwarfare.npc.item.Shop;
import net.shadowmage.ancientwarfare.npc.item.Route;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;
import net.shadowmage.ancientwarfare.npc.item.NpcComponents;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.client.TradeScreen;
import net.shadowmage.ancientwarfare.npc.client.ShopScreen;
import net.shadowmage.ancientwarfare.npc.client.PaperScreen;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.core.menu.BackpackMenu;
import net.shadowmage.ancientwarfare.core.item.BackpackItem;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.automation.mail.MailboxMenu;
import net.shadowmage.ancientwarfare.automation.mail.MailboxBlockEntity;
import net.shadowmage.ancientwarfare.automation.mail.Mailboxes;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.torque.HandCrankBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.Machines;
import net.shadowmage.ancientwarfare.automation.torque.SidedBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.StirlingBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.StirlingMenu;
import net.shadowmage.ancientwarfare.automation.torque.TorqueBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.TorqueTier;

import net.shadowmage.ancientwarfare.automation.warehouse.AutoCraftingBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.Filter;
import net.shadowmage.ancientwarfare.automation.warehouse.FilterMenu;
import net.shadowmage.ancientwarfare.automation.warehouse.PartBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.StockMenu;
import net.shadowmage.ancientwarfare.automation.warehouse.Storages;
import net.shadowmage.ancientwarfare.automation.warehouse.WarehouseBlockEntity;

import static net.shadowmage.ancientwarfare.gametest.ClientSmoke.check;
import static net.shadowmage.ancientwarfare.gametest.ClientSmoke.shot;

/** Machines as a player sees them: turning, in the hand, and the window of the engine. */
final class MachineSmoke {
	private static BlockPos home;
	private static float before;

	private MachineSmoke() {}

	private static BlockPos at(int x, int y, int z) {
		return home.offset(x, y, z);
	}

	private static BlockState facing(Block block, Direction way) {
		return block.defaultBlockState().hasProperty(BlockStateProperties.FACING) ? block.defaultBlockState().setValue(BlockStateProperties.FACING, way) : block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, way);
	}

	private static void look(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
		p.teleportTo(p.serverLevel(), home.getX() + x, home.getY() + y, home.getZ() + z, yaw, pitch);
	}

	private static void open(ServerPlayer p, BlockPos pos) {
		p.openMenu((net.minecraft.world.MenuProvider) p.serverLevel().getBlockEntity(pos), pos);
	}

	private static HiredNpc hired(ServerPlayer p, HiredKind kind) {
		return p.serverLevel().getEntitiesOfClass(HiredNpc.class, new net.minecraft.world.phys.AABB(home).inflate(24.0D), n -> n.kind() == kind).get(0);
	}

	private static void press(Minecraft mc, String label) {
		mc.screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(label)).map(net.minecraft.client.gui.components.Button.class::cast).findFirst()
				.orElseThrow(() -> new IllegalStateException("no button " + label)).onPress();
	}

	private static void click(PaperScreen screen, int picture, int button) {
		screen.mouseClicked(screen.pictures().get(picture)[0], screen.pictures().get(picture)[1], button);
	}

	/** @return true when finished */
	static boolean step(Minecraft mc, int t) {
		switch (t) {
			case 5 -> {
				mc.setScreen(null);
				ClientSmoke.server(mc, p -> {
					p.setGameMode(GameType.CREATIVE);
					p.getInventory().clearContent();
					p.getAbilities().flying = true;
					p.onUpdateAbilities();
					ServerLevel level = p.serverLevel();
					level.setDayTime(5000);
					home = p.blockPosition().offset(60, 0, 40).atY(-60);
					for (BlockPos q : BlockPos.betweenClosed(at(-10, 0, -2), at(12, 9, 14))) {
						level.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
					}
					// one line for each tier: crank, shafts, junction, distributor, flywheel, farm
					for (TorqueTier tier : TorqueTier.values()) {
						int z = 4 + 3 * tier.ordinal();
						level.setBlockAndUpdate(at(4, 0, z), facing(Machines.HAND_CRANK.get(), Direction.WEST));
						level.setBlockAndUpdate(at(3, 0, z), facing(Machines.SHAFTS.get(tier).get(), Direction.WEST));
						level.setBlockAndUpdate(at(2, 0, z), facing(Machines.SHAFTS.get(tier).get(), Direction.WEST));
						level.setBlockAndUpdate(at(1, 0, z), facing(Machines.JUNCTIONS.get(tier).get(), Direction.WEST));
						level.setBlockAndUpdate(at(1, 1, z), facing(Machines.SHAFTS.get(tier).get(), Direction.DOWN));
						level.setBlockAndUpdate(at(1, 2, z), facing(Machines.STIRLING.get(), Direction.NORTH));
						level.setBlockAndUpdate(at(0, 0, z), facing(Machines.DISTRIBUTORS.get(tier).get(), Direction.WEST));
						level.setBlockAndUpdate(at(0, 1, z), facing(Machines.SHAFTS.get(tier).get(), Direction.UP));
						level.setBlockAndUpdate(at(-1, 0, z), AncientWarfareAutomation.CROP_FARM.get().defaultBlockState());
						((HandCrankBlockEntity) level.getBlockEntity(at(4, 0, z))).addEnergyFromWorker(3.0D);
						for (int y = 0; y < 2; y++) {
							level.setBlockAndUpdate(at(-4, y, z), Machines.FLYWHEELS.get(tier).get().defaultBlockState());
						}
						level.setBlockAndUpdate(at(-4, 2, z), facing(Machines.CONTROLLERS.get(tier).get(), Direction.WEST));
						((TorqueBlockEntity) level.getBlockEntity(at(-4, 2, z))).addTorque(Direction.EAST, 1000.0D);
					}
					((StirlingBlockEntity) level.getBlockEntity(at(1, 2, 4))).fuel.setStackInSlot(0, new ItemStack(Items.COAL, 5));
					look(p, 0.5D, 2.0D, -1.0D, 0, 28);
				});
			}
			case 40 -> {
				shot(mc, "100_torque");
				var shaft = (TorqueBlockEntity) mc.level.getBlockEntity(at(2, 0, 10));
				before = shaft.turned(Direction.WEST, 1.0F);
				check(((SidedBlockEntity) mc.level.getBlockEntity(at(0, 0, 4))).connected() == (1 << Direction.UP.ordinal() | 1 << Direction.WEST.ordinal() | 1 << Direction.EAST.ordinal()), "a distributor knows its neighbours on the client");
			}
			case 45 -> check(((TorqueBlockEntity) mc.level.getBlockEntity(at(2, 0, 4))).turned(Direction.WEST, 1.0F) != 0.0F, "shafts turn on the client: " + before);
			case 46 -> ClientSmoke.server(mc, p -> look(p, 2.0D, 1.2D, 1.0D, 0, 25));
			case 60 -> {
				shot(mc, "101_torque_near");
				ClientSmoke.server(mc, p -> look(p, -3.5D, 1.5D, 1.0D, 0, 20));
			}
			case 75 -> {
				shot(mc, "102_flywheels");
				ClientSmoke.server(mc, p -> p.openMenu((StirlingBlockEntity) p.serverLevel().getBlockEntity(at(1, 2, 4))));
			}
			case 90 -> {
				check(mc.player.containerMenu instanceof StirlingMenu m && m.energy() > 0 && m.burning() > 900 && m.getSlot(0).getItem().getCount() == 4, "the engine burns: " + mc.player.containerMenu);
				shot(mc, "103_stirling_window");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					ServerLevel level = p.serverLevel();
					for (BlockPos q : BlockPos.betweenClosed(at(-10, 0, -2), at(12, 9, 14))) {
						level.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
					}
					for (BlockPos q : BlockPos.betweenClosed(at(3, 0, 8), at(9, 6, 8))) {
						level.setBlockAndUpdate(q, Machines.SAIL.get().defaultBlockState());
					}
					level.setBlockAndUpdate(at(6, 3, 7), facing(Machines.WINDMILL.get(), Direction.NORTH));
					level.setBlockAndUpdate(at(1, 0, 8), Machines.SAIL.get().defaultBlockState());
					for (BlockPos q : BlockPos.betweenClosed(at(-4, 0, 6), at(0, 1, 8))) {
						level.setBlockAndUpdate(q, Blocks.STONE.defaultBlockState());
					}
					for (int x = -3; x <= -1; x++) {
						level.setBlockAndUpdate(at(x, 1, 7), Blocks.WATER.defaultBlockState());
					}
					level.setBlockAndUpdate(at(-2, 2, 6), facing(Machines.WATER_WHEEL.get(), Direction.NORTH));
					for (BlockPos q : BlockPos.betweenClosed(at(-9, 0, 6), at(-7, 2, 8))) {
						level.setBlockAndUpdate(q, Machines.FLYWHEELS.get(TorqueTier.MEDIUM).get().defaultBlockState());
					}
					level.setBlockAndUpdate(at(-8, 3, 7), facing(Machines.CONTROLLERS.get(TorqueTier.MEDIUM).get(), Direction.NORTH));
					look(p, 0.5D, 2.5D, -2.0D, 0, 8);
				});
			}
			case 125 -> {
				shot(mc, "104_windmill_waterwheel_large_flywheel");
				ClientSmoke.server(mc, p -> look(p, 0.5D, 3.6D, 11.5D, 150, 20));
			}
			case 140 -> {
				shot(mc, "105_waterwheel_behind");
				ClientSmoke.server(mc, p -> {
					int i = 0;
					for (var item : new net.minecraft.world.level.ItemLike[] {Machines.SHAFTS.get(TorqueTier.LIGHT).get(), Machines.JUNCTIONS.get(TorqueTier.MEDIUM).get(), Machines.DISTRIBUTORS.get(TorqueTier.HEAVY).get(), Machines.CONTROLLERS.get(TorqueTier.LIGHT).get(),
							Machines.FLYWHEELS.get(TorqueTier.HEAVY).get(), Machines.HAND_CRANK.get(), Machines.WINDMILL.get(), Machines.SAIL.get(), Machines.WATER_WHEEL.get(), Machines.STIRLING.get()}) {
						p.getInventory().setItem(i++, new ItemStack(item));
					}
				});
			}
			case 150 -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
			case 160 -> {
				shot(mc, "106_machines_in_the_inventory");
				var broken = ClientSmoke.withoutModel(mc);
				check(broken.isEmpty(), "every machine has a model " + broken);
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					for (BlockPos q : BlockPos.betweenClosed(at(-10, 0, -2), at(12, 9, 14))) {
						p.serverLevel().setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
					}
					p.getInventory().clearContent();
					ServerLevel level = p.serverLevel();
					level.setBlockAndUpdate(at(0, 0, 5), facing(Storages.WAREHOUSE.get(), Direction.NORTH));
					var site = (WarehouseBlockEntity) level.getBlockEntity(at(0, 0, 5));
					site.begin(net.shadowmage.ancientwarfare.core.access.Owner.of(p), Direction.SOUTH);
					level.setBlockAndUpdate(at(0, 1, 5), facing(Storages.CRAFTING.get(), Direction.NORTH));
					level.setBlockAndUpdate(at(-1, 0, 6), Storages.SMALL.get().defaultBlockState());
					level.setBlockAndUpdate(at(0, 0, 6), Storages.MEDIUM.get().defaultBlockState());
					level.setBlockAndUpdate(at(1, 0, 6), Storages.LARGE.get().defaultBlockState());
					level.setBlockAndUpdate(at(1, 1, 6), Storages.INTERFACE.get().defaultBlockState());
					level.setBlockAndUpdate(at(-1, 0, 5), facing(Storages.VIEWER.get(), Direction.NORTH));
					level.setBlockAndUpdate(at(1, 0, 5), facing(Storages.LINKER.get(), Direction.NORTH));
					level.setBlockAndUpdate(at(-2, 0, 5), facing(Storages.AUTO_CRAFTING.get(), Direction.NORTH));
					((AutoCraftingBlockEntity) level.getBlockEntity(at(-2, 0, 5))).begin(net.shadowmage.ancientwarfare.core.access.Owner.of(p), Direction.SOUTH);
					int n = 0;
					for (var i : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
						if (n++ % 11 == 3 && n < 600) {
							site.insert(new ItemStack(i), 1 + n * 7 % 90, false);
						}
					}
					site.insert(new ItemStack(Items.WHEAT), 700, false);
					site.insert(new ItemStack(Items.DIAMOND), 3, false);
					for (var part : new PartBlockEntity[] {(PartBlockEntity) level.getBlockEntity(at(-1, 0, 5)), (PartBlockEntity) level.getBlockEntity(at(1, 0, 5)), (PartBlockEntity) level.getBlockEntity(at(1, 1, 6))}) {
						part.filters().add(Filter.empty(64).with(new ItemStack(Items.WHEAT)));
						part.filters().add(Filter.empty(5).with(new ItemStack(Items.DIAMOND)).with(Filter.Sign.LESS));
						part.filters().add(Filter.empty(0));
					}
					((net.shadowmage.ancientwarfare.automation.warehouse.StockSignBlockEntity) level.getBlockEntity(at(1, 0, 5))).link(at(0, 0, 5));
					site.addEnergyFromWorker(1.0D);
					look(p, 0.9D, 0.0D, 3.4D, 0, 40);
				});
			}
			case 185 -> {
				shot(mc, "107_warehouse");
				check(mc.level.getBlockState(at(1, 0, 5)).getValue(net.shadowmage.ancientwarfare.automation.warehouse.StockSignBlock.LIT), "the linker shines: 3 diamonds are less than 5");
				ClientSmoke.server(mc, p -> open(p, at(0, 0, 5)));
			}
			case 200 -> {
				check(mc.player.containerMenu instanceof StockMenu m && m.stored() > 1500 && m.most() == 576 * 6, "warehouse window: " + mc.player.containerMenu);
				shot(mc, "108_warehouse_window");
				var screen = mc.screen;
				((net.minecraft.client.gui.components.EditBox) screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst().orElseThrow()).setValue("diam");
			}
			case 205 -> {
				shot(mc, "109_warehouse_search");
				mc.screen.mouseClicked((mc.getWindow().getGuiScaledWidth() - 182) / 2.0D + 8 + 9, (mc.getWindow().getGuiScaledHeight() - 238) / 2.0D + 42 + 9, 0);
			}
			case 215 -> {
				check(!mc.player.containerMenu.getCarried().isEmpty() && mc.player.containerMenu.getCarried().getDescriptionId().contains("diamond"), "took " + mc.player.containerMenu.getCarried());
				mc.screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals("Area")).map(net.minecraft.client.gui.components.Button.class::cast).findFirst().orElseThrow().onPress();
			}
			case 230 -> {
				check(mc.player.containerMenu instanceof net.shadowmage.ancientwarfare.automation.site.WorkSiteMenu, "area of the warehouse: " + mc.player.containerMenu);
				shot(mc, "110_warehouse_area");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> open(p, at(1, 1, 6)));
			}
			case 245 -> {
				check(mc.player.containerMenu instanceof FilterMenu m && m.filters().size() == 3, "interface window");
				shot(mc, "111_interface");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> open(p, at(1, 0, 5)));
			}
			case 260 -> {
				shot(mc, "112_linker");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> open(p, at(-1, 0, 6)));
			}
			case 275 -> {
				shot(mc, "113_storage_block");
				mc.screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals("Filters")).map(net.minecraft.client.gui.components.Button.class::cast).findFirst().orElseThrow().onPress();
				mc.screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals("Add new filter")).map(net.minecraft.client.gui.components.Button.class::cast).findFirst().orElseThrow().onPress();
			}
			case 285 -> {
				check(mc.player.containerMenu instanceof StockMenu m && m.filters().size() == 1, "a filter added from the window");
				shot(mc, "114_storage_filters");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					var table = (net.shadowmage.ancientwarfare.automation.warehouse.WarehouseCraftingBlockEntity) p.serverLevel().getBlockEntity(at(0, 1, 5));
					for (int i = 0; i < 3; i++) {
						table.matrix.setStackInSlot(3 + i, new ItemStack(Items.WHEAT));
					}
					open(p, at(0, 1, 5));
				});
			}
			case 300 -> {
				check(mc.player.containerMenu.getSlot(0).getItem().is(Items.BREAD), "bread from the crafting table of the warehouse");
				shot(mc, "115_warehouse_crafting");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					var auto = (AutoCraftingBlockEntity) p.serverLevel().getBlockEntity(at(-2, 0, 5));
					for (int i = 0; i < 3; i++) {
						auto.matrix.setStackInSlot(i, new ItemStack(Items.WHEAT));
					}
					auto.resources.setStackInSlot(0, new ItemStack(Items.WHEAT, 40));
					open(p, at(-2, 0, 5));
				});
			}
			case 315 -> mc.screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals("Craft")).map(net.minecraft.client.gui.components.Button.class::cast).findFirst().orElseThrow().onPress();
			case 325 -> {
				check(mc.player.containerMenu.getSlot(net.shadowmage.ancientwarfare.automation.warehouse.AutoCraftingMenu.PRODUCTS).getItem().is(Items.BREAD), "crafted with the button");
				shot(mc, "116_auto_crafting");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					ServerLevel level = p.serverLevel();
					Owner me = Owner.of(p);
					for (int x = 6; x < 9; x += 2) {
						level.setBlockAndUpdate(at(x, 0, 1), facing(Mailboxes.MAILBOX.get(), Direction.NORTH));
						MailboxBlockEntity box = (MailboxBlockEntity) level.getBlockEntity(at(x, 0, 1));
						box.setOwner(me);
						box.call(x == 6 ? "Farm" : "Market");
					}
					MailboxBlockEntity box = (MailboxBlockEntity) level.getBlockEntity(at(6, 0, 1));
					box.sendTo("Market");
					box.arrived.setStackInSlot(3, new ItemStack(Items.EMERALD, 12));
					open(p, at(6, 0, 1));
				});
			}
			case 340 -> {
				check(mc.player.containerMenu instanceof MailboxMenu m && m.names().name().equals("Farm") && m.names().target().equals("Market") && m.names().all().contains("Market"), "names in the window of a mailbox");
				press(mc, "Front");
			}
			case 350 -> {
				check(mc.player.containerMenu instanceof MailboxMenu m && m.side(2) == MailboxBlockEntity.Side.SEND, "a side opened from the window");
				shot(mc, "117_mailbox");
				press(mc, "Farm");
			}
			case 360 -> {
				shot(mc, "118_mailbox_names");
				mc.screen.onClose();
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					ItemStack pack = new ItemStack(AWCoreRegistries.BACKPACKS.get(3).get());
					var in = BackpackItem.handler(pack);
					in.insertItem(0, new ItemStack(Items.BREAD, 32), false);
					in.insertItem(9, new ItemStack(Items.IRON_AXE), false);
					in.insertItem(35, new ItemStack(Items.EMERALD, 5), false);
					p.getInventory().setItem(0, pack);
					p.getInventory().setItem(1, new ItemStack(Items.WHEAT, 64));
					p.getInventory().selected = 0;
					p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
					pack.use(p.level(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
				});
			}
			case 375 -> {
				check(mc.player.containerMenu instanceof BackpackMenu m && m.rows == 4 && m.getSlot(35).getItem().is(Items.EMERALD), "backpack window");
				shot(mc, "119_backpack");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					ServerLevel level = p.serverLevel();
					ItemStack order = new ItemStack(AncientWarfareNpc.ROUTING_ORDER.get());
					order.set(NpcComponents.ROUTE, new Route(level.dimension().location(), java.util.List.of(new Route.Point(at(6, 0, 1), Direction.UP, Route.Way.WITHDRAW_ALL_EXCEPT, false, true, java.util.List.of()),
							new Route.Point(at(8, 0, 1), Direction.DOWN, Route.Way.FILL_MINIMUM, true, false, java.util.List.of(new Wanted(new ItemStack(Items.COBBLESTONE), 2500, null), Wanted.of(new ItemStack(Items.APPLE, 12)))),
							new Route.Point(at(9, 0, 3), Direction.WEST, Route.Way.DEPOSIT_EXACT, false, false, java.util.List.of()), new Route.Point(at(9, 0, 5), Direction.EAST, Route.Way.FILL_COURIER_TO, false, false, java.util.List.of()))));
					p.getInventory().setItem(0, order);
					order.use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
				});
			}
			case 390 -> {
				var screen = (PaperScreen) mc.screen;
				mc.player.containerMenu.setCarried(new ItemStack(Items.WHEAT, 40));
				click(screen, 0, 1);
				click(screen, 1, 0);
				mc.player.containerMenu.setCarried(ItemStack.EMPTY);
				screen.mouseScrolled(screen.pictures().get(0)[0], screen.pictures().get(0)[1], 0.0D, 1.0D);
				shot(mc, "120_routing_order");
				press(mc, "Fill at least");
				ClientSmoke.close(mc);
			}
			case 400 -> ClientSmoke.server(mc, p -> {
				Route route = Route.read(p.getInventory().getItem(0));
				check(route.points().size() == 4 && route.points().get(0).things().size() == 2 && route.points().get(0).things().get(0).amount() == 2 && route.points().get(0).things().get(1).amount() == 40
						&& route.points().get(1).way() == Route.Way.TAKE_MINIMUM, "the routing order says " + route);
				ServerLevel level = p.serverLevel();
				ItemStack order = new ItemStack(AncientWarfareNpc.TRADE_ORDER.get());
				order.set(NpcComponents.SHOP, new Shop(level.dimension().location(), java.util.List.of(new Shop.Stop(at(3, -1, 0), 2400, true), new Shop.Stop(at(8, -1, 0), 1200, false)),
						new Shop.Store(at(6, 0, 1), Direction.UP, java.util.List.of(new Shop.Move(Wanted.of(new ItemStack(Items.EMERALD, 5)), Shop.Much.EXCESS))),
						new Shop.Store(null, Direction.UP, java.util.List.of(new Shop.Move(Wanted.of(new ItemStack(Items.BREAD, 64)), Shop.Much.NUMBER))),
						java.util.List.of(new Shop.Deal(java.util.List.of(Wanted.of(new ItemStack(Items.EMERALD, 3))), java.util.List.of(Wanted.of(new ItemStack(Items.BREAD, 8)))),
								new Shop.Deal(java.util.List.of(Wanted.of(new ItemStack(Items.WHEAT, 20)), Wanted.of(new ItemStack(Items.COAL, 4))), java.util.List.of(Wanted.of(new ItemStack(Items.IRON_AXE))))), Shop.Mark.STOP));
				p.getInventory().setItem(0, order);
				order.use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
			});
			case 415 -> {
				shot(mc, "121_trade_order_offers");
				press(mc, "New offer");
				((ShopScreen) mc.screen).turn(1);
			}
			case 425 -> {
				shot(mc, "122_trade_order_route");
				press(mc, "+");
				((ShopScreen) mc.screen).turn(2);
			}
			case 435 -> {
				press(mc, "Write down");
				shot(mc, "123_trade_order_stores");
				ClientSmoke.close(mc);
			}
			case 445 -> ClientSmoke.server(mc, p -> {
				ItemStack order = p.getInventory().getItem(0);
				Shop shop = Shop.read(order);
				check(shop.deals().size() == 3 && shop.stops().get(0).ticks() == 3600 && shop.mark() == Shop.Mark.BRING, "the trade order says " + shop);
				ServerLevel level = p.serverLevel();
				if (AncientWarfareAutomation.CREATE) {
					java.util.function.Function<String, Block> of = id -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(id));
					level.setBlockAndUpdate(at(6, 2, 0), facing(of.apply("create:creative_motor"), Direction.WEST));
					level.setBlockAndUpdate(at(5, 2, 0), of.apply("create:shaft").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
					level.setBlockAndUpdate(at(4, 2, 0), facing(of.apply("ancientwarfareautomation:create_coupling"), Direction.WEST));
					level.setBlockAndUpdate(at(3, 2, 0), facing(Machines.SHAFTS.get(TorqueTier.MEDIUM).get(), Direction.WEST));
					level.setBlockAndUpdate(at(2, 2, 0), facing(Machines.CONTROLLERS.get(TorqueTier.MEDIUM).get(), Direction.WEST));
				}
				Owner stranger = new Owner(java.util.UUID.randomUUID(), "Somebody");
				for (HiredKind kind : new HiredKind[] {HiredKind.TRADER, HiredKind.COURIER}) {
					HiredNpc npc = NpcContractItem.hire(level, NpcContractItem.of(kind), at(kind == HiredKind.TRADER ? 3 : 5, 0, 0), kind == HiredKind.TRADER ? stranger : Owner.of(p));
					npc.setFood(100000);
					ItemStack pack = new ItemStack(AWCoreRegistries.BACKPACKS.get(2).get());
					BackpackItem.handler(pack).insertItem(0, new ItemStack(Items.BREAD, 20), false);
					npc.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, pack);
					if (kind == HiredKind.TRADER) {
						npc.setPaper(HiredNpc.ORDERS, order.copy());
						npc.setHome(null);
					}
				}
				p.getInventory().setItem(0, new ItemStack(Items.EMERALD, 10));
				look(p, 4.5D, 0.0D, -3.5D, 0.0F, 12.0F);
			});
			case 470 -> {
				shot(mc, "124_trader_and_courier");
				ClientSmoke.server(mc, p -> hired(p, HiredKind.TRADER).interact(p, net.minecraft.world.InteractionHand.MAIN_HAND));
			}
			case 485 -> {
				check(mc.screen instanceof TradeScreen && mc.player.containerMenu instanceof TradeMenu m && m.ofPlayer && m.shown() != null && m.shown().list().size() == 2, "window for a customer: " + mc.screen);
				shot(mc, "125_buying_from_a_player");
				int[] at = ((TradeScreen) mc.screen).buttonOf(0);
				mc.screen.mouseClicked(at[0], at[1], 0);
			}
			case 495 -> {
				check(mc.player.getInventory().countItem(Items.BREAD) == 8 && mc.player.getInventory().countItem(Items.EMERALD) == 7, "bought with the button");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> hired(p, HiredKind.COURIER).interact(p, net.minecraft.world.InteractionHand.MAIN_HAND));
			}
			case 510 -> {
				shot(mc, "126_courier_window");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					p.serverLevel().getEntitiesOfClass(HiredNpc.class, new net.minecraft.world.phys.AABB(home).inflate(24.0D)).forEach(net.minecraft.world.entity.Entity::discard);
					for (BlockPos q : BlockPos.betweenClosed(at(-10, 0, -2), at(12, 9, 14))) {
						p.serverLevel().setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
					}
					p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(home).inflate(20.0D)).forEach(net.minecraft.world.entity.Entity::discard);
					p.getInventory().clearContent();
				});
				return true;
			}
			default -> {}
		}
		return false;
	}
}
