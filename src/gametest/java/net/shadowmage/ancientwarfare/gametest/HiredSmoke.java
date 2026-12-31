package net.shadowmage.ancientwarfare.gametest;

import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.config.AWNpcClientConfig;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.Npc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;
import net.shadowmage.ancientwarfare.npc.item.Orders;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;
import net.shadowmage.ancientwarfare.npc.network.Views;
import net.shadowmage.ancientwarfare.npc.town.TownHallBlockEntity;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Hires people with real clicks and requests, dresses and commands them, and looks at every window. */
final class HiredSmoke {
	private static BlockPos home;
	private static final List<HiredNpc> PEOPLE = new ArrayList<>();

	private HiredSmoke() {}

	private static BlockPos at(int x, int z) {
		return home.offset(x, 0, z);
	}

	private static net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity site(Minecraft mc) {
		return ((net.shadowmage.ancientwarfare.automation.site.WorkSiteMenu) mc.player.containerMenu).site;
	}

	private static void press(Minecraft mc, String text) {
		((Button) mc.screen.children().stream().filter(c -> c instanceof Button b && b.getMessage().getString().equals(text)).findFirst()
				.orElseThrow(() -> new IllegalStateException("no button " + text + " in " + mc.screen))).onPress();
	}

	private static void opened(Minecraft mc, String type) {
		ClientSmoke.check(mc.screen != null && mc.screen.getClass().getSimpleName().equals(type), type + " open" + (mc.screen == null ? ", but nothing is" : ": " + mc.screen.getClass().getSimpleName()));
	}

	private static Item item(String id) {
		return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
	}

	private static void hold(ServerPlayer p, ItemStack stack) {
		p.setItemInHand(InteractionHand.MAIN_HAND, stack);
	}

	private static BlockHitResult hit(BlockPos pos) {
		return new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
	}

	private static void use(ServerPlayer p, BlockPos pos) {
		ItemStack stack = p.getMainHandItem();
		if (!stack.onItemUseFirst(new UseOnContext(p, InteractionHand.MAIN_HAND, hit(pos))).consumesAction()) {
			stack.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit(pos)));
		}
	}

	private static HiredNpc one(int i) {
		return PEOPLE.get(i);
	}

	/** @return true when finished */
	static boolean step(Minecraft mc, int t) {
		switch (t) {
			case 5 -> {
				mc.setScreen(null);
				ClientSmoke.server(mc, p -> {
					p.setGameMode(GameType.CREATIVE);
					p.getInventory().clearContent();
					home = p.blockPosition().offset(-40, 0, 40).atY(-60);
					ServerLevel level = p.serverLevel();
					level.setDayTime(1000);
					for (BlockPos q : BlockPos.betweenClosed(home.offset(-9, 0, -4), home.offset(9, 6, 14))) {
						level.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
					}
					p.teleportTo(level, home.getX() + 0.5D, home.getY(), home.getZ() - 1.5D, 0, 12);
					int x = -5;
					for (HiredKind kind : new HiredKind[] {HiredKind.COMBAT, HiredKind.COMBAT, HiredKind.COMBAT, HiredKind.WORKER, HiredKind.WORKER, HiredKind.PRIEST}) {
						hold(p, NpcContractItem.of(kind));
						use(p, at(x, 4).below());
						HiredNpc npc = level.getEntitiesOfClass(HiredNpc.class, new net.minecraft.world.phys.AABB(at(x, 4))).stream().findFirst().orElseThrow(() -> new IllegalStateException("nobody came"));
						npc.setNoAi(true);
						npc.moveTo(at(x, 4).getX() + 0.5D, at(x, 4).getY(), at(x, 4).getZ() + 0.5D, 180, 0);
						npc.setYHeadRot(180);
						npc.setYBodyRot(180);
						PEOPLE.add(npc);
						x += 2;
					}
					one(0).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item("ancientwarfarenpc:iron_halberd")));
					one(0).setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(item("ancientwarfarenpc:iron_shield")));
					one(0).setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
					one(0).setFood(2500);
					one(0).addExperience(60);
					one(1).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
					one(2).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item("ancientwarfarenpc:diamond_command_baton")));
					one(3).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_PICKAXE));
					one(4).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_HOE));
					hold(p, ItemStack.EMPTY);
				});
			}
			case 40 -> {
				ClientSmoke.shot(mc, "60_people");
				ClientSmoke.check(Views.of(mc.level.getEntity(one(0).getId())) == Views.View.MINE, "the client knows whose people they are");
				ClientSmoke.server(mc, p -> one(0).interact(p, InteractionHand.MAIN_HAND));
			}
			case 50 -> {
				opened(mc, "NpcScreen");
				((EditBox) mc.screen.children().stream().filter(c -> c instanceof EditBox).findFirst().orElseThrow()).setValue("Ulrich");
				press(mc, "Hold position");
			}
			case 60 -> {
				ClientSmoke.shot(mc, "61_npc_window");
				ClientSmoke.check(one(0).hasCustomName() && one(0).getName().getString().equals("Ulrich") && one(0).standsGround(), "name and order arrived: " + one(0).getName().getString());
				mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, 0, 0, ClickType.QUICK_MOVE, mc.player);
			}
			case 66 -> {
				ClientSmoke.check(one(0).getMainHandItem().isEmpty() && mc.player.getInventory().countItem(item("ancientwarfarenpc:iron_halberd")) == 1, "the halberd came out of the window once");
				int slot = mc.player.containerMenu.slots.stream().filter(s -> s.getItem().is(item("ancientwarfarenpc:iron_halberd"))).findFirst().orElseThrow().index;
				mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, slot, 0, ClickType.QUICK_MOVE, mc.player);
				press(mc, "Look");
			}
			case 72 -> {
				opened(mc, "ChoiceScreen");
				((EditBox) mc.screen.children().stream().filter(c -> c instanceof EditBox).findFirst().orElseThrow()).setValue("empire.soldier/");
			}
			case 76 -> {
				ClientSmoke.shot(mc, "62_looks");
				var list = (net.minecraft.client.gui.components.ObjectSelectionList<?>) mc.screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.ObjectSelectionList<?>).findFirst().orElseThrow();
				list.children().get(0).mouseClicked(0, 0, 0);
			}
			case 84 -> {
				opened(mc, "NpcScreen");
				ClientSmoke.check(one(0).skin().getString("npcTypeName").equals("empire.soldier") && one(0).getMainHandItem().is(item("ancientwarfarenpc:iron_halberd")), "the look was chosen: " + one(0).skin());
				ClientSmoke.shot(mc, "63_dressed");
				ClientSmoke.close(mc);
			}
			// the baton
			case 90 -> ClientSmoke.server(mc, p -> {
				ItemStack baton = new ItemStack(item("ancientwarfarenpc:iron_command_baton"));
				CommandBatonItem.setMode(baton, CommandBatonItem.Mode.CLEAR);
				hold(p, baton);
				for (int i : new int[] {0, 1, 2}) {
					CommandBatonItem.point(p, baton, new EntityHitResult(one(i)));
				}
			});
			case 94 -> PacketDistributor.sendToServer(new AWNpcNetwork.TurnBaton(true));
			case 98 -> PacketDistributor.sendToServer(new AWNpcNetwork.TurnBaton(true));
			case 104 -> {
				ItemStack baton = mc.player.getMainHandItem();
				ClientSmoke.check(CommandBatonItem.mode(baton) == CommandBatonItem.Mode.MOVE && CommandBatonItem.group(baton).size() == 3, "the wheel turned the baton: " + CommandBatonItem.mode(baton) + ", " + CommandBatonItem.group(baton).size());
				ClientSmoke.shot(mc, "64_group");
				ClientSmoke.server(mc, p -> {
					PEOPLE.forEach(n -> n.setNoAi(false));
					PEOPLE.forEach(n -> n.setFood(6000));
					// Aimed by looking, as with a real click into the distance.
					p.lookAt(EntityAnchorArgument.Anchor.EYES, at(0, 12).below().getCenter().add(0.0D, 0.5D, 0.0D));
					p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
				});
			}
			case 110 -> {
				ClientSmoke.check(one(0).command() != null && one(0).command().pos().closerThan(at(0, 12), 2.0D), "commanded from afar to " + (one(0).command() == null ? null : one(0).command().pos()));
				ClientSmoke.shot(mc, "65_moving");
			}
			// who is in the group, one of them packed up
			case 120 -> ClientSmoke.server(mc, p -> {
				one(1).packUp();
				CommandBatonItem.setMode(p.getMainHandItem(), CommandBatonItem.Mode.MEMBERS);
				p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
			});
			case 130 -> {
				opened(mc, "GroupScreen");
				ClientSmoke.check(CommandBatonItem.members(mc.player.getMainHandItem()).get(0).label().getString().equals("Ulrich"), "the list has names: " + CommandBatonItem.members(mc.player.getMainHandItem()));
				ClientSmoke.shot(mc, "65b_group_window");
				((Button) mc.screen.children().stream().filter(c -> c instanceof Button b && b.getMessage().getString().equals("x")).skip(1).findFirst().orElseThrow()).onPress();
			}
			case 140 -> {
				ClientSmoke.check(CommandBatonItem.group(mc.player.getMainHandItem()).size() == 2 && !CommandBatonItem.group(mc.player.getMainHandItem()).contains(one(1).person()), "one was removed: " + CommandBatonItem.group(mc.player.getMainHandItem()).size());
				press(mc, "Remove all");
			}
			case 150 -> {
				ClientSmoke.check(CommandBatonItem.group(mc.player.getMainHandItem()).isEmpty(), "all were removed");
				ClientSmoke.close(mc);
				// Back from the contract, for the town hall later on.
				ClientSmoke.server(mc, p -> {
					HiredNpc back = NpcContractItem.hire(p.serverLevel(), NpcContractItem.of(HiredKind.COMBAT), at(-3, 4), Owner.of(p));
					back.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
					back.setFood(6000);
					PEOPLE.set(1, back);
				});
			}
			// a patrol
			case 170 -> ClientSmoke.server(mc, p -> {
				hold(p, new ItemStack(AncientWarfareNpc.COMBAT_ORDER.get()));
				for (BlockPos pos : new BlockPos[] {at(-6, 3), at(6, 3), at(6, 10), at(-6, 10)}) {
					use(p, pos.below());
				}
				p.lookAt(EntityAnchorArgument.Anchor.EYES, at(0, 6).getCenter());
			});
			case 180 -> {
				ClientSmoke.shot(mc, "66_route");
				mc.player.getMainHandItem().use(mc.level, mc.player, InteractionHand.MAIN_HAND);
			}
			case 186 -> {
				opened(mc, "OrderScreen");
				press(mc, "\u2193");
			}
			case 194 -> {
				ClientSmoke.check(Orders.Patrol.read(mc.player.getMainHandItem()).points().size() == 4 && Orders.Patrol.read(mc.player.getMainHandItem()).points().get(0).equals(at(6, 3).below()), "the order was changed: "
						+ Orders.Patrol.read(mc.player.getMainHandItem()).points());
				ClientSmoke.shot(mc, "67_order");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					one(0).setStandGround(false);
					one(0).setPaper(HiredNpc.ORDERS, p.getMainHandItem().copy());
					hold(p, ItemStack.EMPTY);
				});
			}
			case 230 -> {
				ClientSmoke.shot(mc, "68_patrol");
				ClientSmoke.check((one(0).tasks() & net.shadowmage.ancientwarfare.npc.entity.NpcTask.PATROL.bit()) != 0, "patrols");
			}
			// the town hall
			case 235 -> ClientSmoke.server(mc, p -> {
				p.level().setBlockAndUpdate(at(0, 1), AncientWarfareNpc.TOWN_HALL.get().defaultBlockState());
				TownHallBlockEntity hall = (TownHallBlockEntity) p.level().getBlockEntity(at(0, 1));
				hall.setOwner(Owner.of(p));
				hall.stores.setStackInSlot(0, new ItemStack(Items.BREAD, 32));
				hall.setName("Westford");
				hall.call();
				PEOPLE.get(5).discard(); // or the dead would not stay so long
				for (int i : new int[] {1, 4}) {
					one(i).hurt(p.damageSources().fellOutOfWorld(), 1000.0F);
				}
				p.lookAt(EntityAnchorArgument.Anchor.EYES, at(0, 1).getCenter());
			});
			case 250 -> {
				ClientSmoke.shot(mc, "69_town_hall_block");
				ClientSmoke.server(mc, p -> EncounterGameTests.click(p.level().getBlockState(at(0, 1)), p.level(), p, InteractionHand.MAIN_HAND, hit(at(0, 1))));
			}
			case 260 -> {
				opened(mc, "TownHallScreen");
				press(mc, "-");
			}
			case 268 -> {
				ClientSmoke.shot(mc, "70_town_hall");
				var menu = (net.shadowmage.ancientwarfare.npc.town.TownHallMenu) mc.player.containerMenu;
				ClientSmoke.check(menu.range() == 92 && menu.dead().size() == 2 && menu.name().equals("Westford"), "town hall: range " + menu.range() + ", " + menu.dead().size() + " dead, " + menu.name());
				ClientSmoke.close(mc);
			}
			// names over heads, shields, people of factions
			case 275 -> {
				AWNpcClientConfig.FRIENDLY_NAMES.set(true);
				AWNpcClientConfig.HOSTILE_NAMES.set(true);
				ClientSmoke.server(mc, p -> {
					ServerLevel level = p.serverLevel();
					level.setBlockAndUpdate(at(0, 1), Blocks.AIR.defaultBlockState());
					PEOPLE.forEach(LivingEntity::discard);
					Npc[] line = {AncientWarfareNpc.HIRED.get(HiredKind.COMBAT).get().create(level), AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get().create(level)};
					((net.shadowmage.ancientwarfare.npc.entity.FactionNpc) line[1]).join("empire");
					((HiredNpc) line[0]).setOwner(Owner.of(p));
					for (int i = 0; i < 2; i++) {
						line[i].moveTo(at(i * 3 - 1, 3).getX() + 0.5D, home.getY(), at(0, 3).getZ() + 0.5D, 180, 0);
						line[i].setYHeadRot(180);
						line[i].setNoAi(true);
						line[i].setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
						line[i].setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(item("ancientwarfarenpc:iron_shield")));
						level.addFreshEntity(line[i]);
						line[i].startUsingItem(InteractionHand.OFF_HAND);
					}
					PEOPLE.clear();
					PEOPLE.add((HiredNpc) line[0]);
					p.lookAt(EntityAnchorArgument.Anchor.EYES, at(0, 3).getCenter().add(0.0D, 0.6D, 0.0D));
				});
			}
			case 305 -> {
				ClientSmoke.shot(mc, "71_names_and_shields");
				AWNpcClientConfig.FRIENDLY_NAMES.set(false);
				AWNpcClientConfig.HOSTILE_NAMES.set(false);
				ClientSmoke.server(mc, p -> p.level().getEntitiesOfClass(Npc.class, new net.minecraft.world.phys.AABB(home).inflate(20.0D)).forEach(LivingEntity::discard));
				// Every paper in the hotbar, to see the pictures on the contracts.
				ClientSmoke.server(mc, p -> {
					int i = 0;
					for (HiredKind kind : HiredKind.values()) {
						p.getInventory().setItem(i++, NpcContractItem.of(kind));
					}
					p.getInventory().setItem(i++, new ItemStack(AncientWarfareNpc.COMBAT_ORDER.get()));
					p.getInventory().setItem(i++, new ItemStack(AncientWarfareNpc.UPKEEP_ORDER.get()));
					p.getInventory().setItem(i++, new ItemStack(AncientWarfareNpc.TOWN_HALL.get()));
					p.getInventory().setItem(i++, new ItemStack(item("ancientwarfarenpc:gold_command_baton")));
				});
			}
			case 315 -> ClientSmoke.shot(mc, "72_items");
			// a farm and those who work there
			case 320 -> ClientSmoke.server(mc, p -> {
				ServerLevel level = p.serverLevel();
				for (BlockPos q : BlockPos.betweenClosed(at(-4, 5).below(), at(4, 12).below())) {
					level.setBlockAndUpdate(q, Blocks.GRASS_BLOCK.defaultBlockState());
				}
				hold(p, new ItemStack(item("ancientwarfareautomation:crop_farm")));
				p.setYRot(0);
				p.setYHeadRot(0);
				use(p, at(0, 3).below());
				var farm = (net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity) level.getBlockEntity(at(0, 3));
				farm.plants.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 64));
				farm.tools.setStackInSlot(0, new ItemStack(Items.BONE_MEAL, 16));
				farm.turnField(17);
				for (int x : new int[] {-2, 2}) {
					HiredNpc npc = NpcContractItem.hire(level, NpcContractItem.of(HiredKind.WORKER), at(x, 2), Owner.of(p));
					npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_HOE));
					npc.setFood(6000);
				}
				hold(p, new ItemStack(item("ancientwarfare:iron_hammer")));
				p.teleportTo(level, home.getX() + 5.5D, home.getY() + 3.0D, home.getZ() + 0.5D, 45, 35);
				p.getAbilities().flying = true;
				p.onUpdateAbilities();
			});
			case 520 -> {
				ClientSmoke.shot(mc, "73_farm");
				var farm = (net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity) mc.level.getBlockEntity(at(0, 3));
				ClientSmoke.check(farm != null && farm.min() != null && !farm.isOn(17) && farm.isOn(16), "the client knows the area");
				int tilled = 0;
				for (BlockPos q : BlockPos.betweenClosed(farm.min().below(), farm.max().below())) {
					tilled += mc.level.getBlockState(q).is(Blocks.FARMLAND) ? 1 : 0;
				}
				ClientSmoke.check(tilled > 3, "workers till the field: " + tilled);
				ClientSmoke.server(mc, p -> {
					p.teleportTo(p.serverLevel(), home.getX() + 0.5D, home.getY(), home.getZ() + 1.0D, 0, 20);
					hold(p, ItemStack.EMPTY);
					EncounterGameTests.click(p.level().getBlockState(at(0, 3)), p.level(), p, InteractionHand.MAIN_HAND, hit(at(0, 3)));
				});
			}
			case 530 -> {
				opened(mc, "WorkSiteScreen");
				ClientSmoke.shot(mc, "74_site_storage");
				press(mc, "Area");
			}
			case 535 -> press(mc, "X -");
			case 542 -> {
				ClientSmoke.shot(mc, "75_site_area");
				var farm = ((net.shadowmage.ancientwarfare.automation.site.WorkSiteMenu) mc.player.containerMenu).site;
				ClientSmoke.check(farm.max().getX() - farm.min().getX() == 5, "the area became smaller: " + farm.min() + farm.max());
				press(mc, "Sides");
			}
			case 545 -> ((Button) mc.screen.children().stream().filter(c -> c instanceof Button b && b.getMessage().getString().equals("Closed")).findFirst().orElseThrow()).onPress();
			case 552 -> {
				ClientSmoke.shot(mc, "76_site_sides");
				ClientSmoke.check(mc.screen.children().stream().filter(c -> c instanceof Button b && b.getMessage().getString().equals("Harvest")).count() == 2, "a side was opened");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					ItemStack paper = new ItemStack(AncientWarfareNpc.WORK_ORDER.get());
					Orders.addPlace(paper, p.level(), at(0, 3));
					Orders.addPlace(paper, p.level(), at(3, 3));
					((net.shadowmage.ancientwarfare.npc.item.OrderItem) paper.getItem()).change(paper, net.shadowmage.ancientwarfare.npc.item.OrderItem.Change.TURN, 0);
					hold(p, paper);
				});
			}
			case 558 -> ClientSmoke.shot(mc, "90_places_of_an_order");
			case 560 -> mc.player.getMainHandItem().use(mc.level, mc.player, InteractionHand.MAIN_HAND);
			case 566 -> {
				opened(mc, "OrderScreen");
				ClientSmoke.shot(mc, "77_work_order");
				press(mc, "By day");
			}
			case 574 -> {
				ClientSmoke.check(Orders.Work.read(mc.player.getMainHandItem()).night(), "the shift was changed");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					int i = 0;
					for (String id : "ancientwarfareautomation:crop_farm ancientwarfare:wooden_gear ancientwarfare:iron_bearings ancientwarfare:steel_shaft ancientwarfarenpc:work_order".split(" ")) {
						p.getInventory().setItem(i++, new ItemStack(item(id)));
					}
					p.getInventory().setItem(i++, net.shadowmage.ancientwarfare.automation.item.SiteUpgradeItem.of(net.shadowmage.ancientwarfare.automation.item.SiteUpgrade.SIZE_MEDIUM));
					p.getInventory().setItem(i, net.shadowmage.ancientwarfare.automation.item.SiteUpgradeItem.of(net.shadowmage.ancientwarfare.automation.item.SiteUpgrade.TOOL_QUALITY_3));
				});
			}
			case 582 -> {
				ClientSmoke.shot(mc, "78_work_items");
				ClientSmoke.server(mc, p -> {
					ServerLevel level = p.serverLevel();
					int x = -3;
					for (String id : "ancientwarfareautomation:crop_farm ancientwarfareautomation:tree_farm ancientwarfareautomation:fruit_farm".split(" ")) {
						hold(p, new ItemStack(item(id)));
						p.setYRot(0);
						p.setYHeadRot(0);
						level.setBlockAndUpdate(at(x, 6), Blocks.AIR.defaultBlockState());
						use(p, at(x, 6).below());
						x += 3;
					}
					hold(p, net.shadowmage.ancientwarfare.automation.item.SiteUpgradeItem.of(net.shadowmage.ancientwarfare.automation.item.SiteUpgrade.TOOL_QUALITY_3));
					level.getEntitiesOfClass(Npc.class, new net.minecraft.world.phys.AABB(home).inflate(20.0D)).forEach(LivingEntity::discard);
					level.setBlockAndUpdate(at(0, 3), Blocks.AIR.defaultBlockState());
					p.teleportTo(level, home.getX() + 0.5D, home.getY() + 0.5D, home.getZ() + 2.5D, 0, 15);
				});
			}
			case 595 -> {
				ClientSmoke.shot(mc, "79_three_farms");
				List<net.minecraft.network.chat.Component> lines = mc.player.getMainHandItem().getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, net.minecraft.world.item.TooltipFlag.NORMAL);
				ClientSmoke.check(lines.stream().anyMatch(l -> l.getString().equals("Work costs 25 % less energy")), "the upgrade says what it saves: " + lines);
				ClientSmoke.server(mc, p -> EncounterGameTests.click(p.level().getBlockState(at(0, 6)), p.level(), p, InteractionHand.MAIN_HAND, hit(at(0, 6))));
			}
			case 605 -> {
				opened(mc, "WorkSiteScreen");
				ClientSmoke.shot(mc, "80_tree_farm");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					ServerLevel level = p.serverLevel();
					int x = -3;
					for (String id : "ancientwarfareautomation:animal_farm ancientwarfareautomation:fish_farm".split(" ")) {
						hold(p, new ItemStack(item(id)));
						p.setYRot(0);
						p.setYHeadRot(0);
						level.setBlockAndUpdate(at(x, 6), Blocks.AIR.defaultBlockState());
						use(p, at(x, 6).below());
						x += 3;
					}
				});
			}
			case 612 -> ClientSmoke.shot(mc, "81_animal_and_fish_farm");
			case 614 -> ClientSmoke.server(mc, p -> EncounterGameTests.click(p.level().getBlockState(at(-3, 6)), p.level(), p, InteractionHand.MAIN_HAND, hit(at(-3, 6))));
			case 622 -> {
				opened(mc, "WorkSiteScreen");
				ClientSmoke.shot(mc, "82_animal_farm");
				press(mc, "Settings");
			}
			case 625 -> {
				press(mc, "+");
				ClientSmoke.await(() -> site(mc).settings().get(0).value() == 7);
			}
			case 632 -> {
				ClientSmoke.shot(mc, "83_animal_farm_settings");
				ClientSmoke.check(site(mc).settings().get(0).value() == 7, "one cow more");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> EncounterGameTests.click(p.level().getBlockState(at(0, 6)), p.level(), p, InteractionHand.MAIN_HAND, hit(at(0, 6))));
			}
			case 640 -> {
				opened(mc, "WorkSiteScreen");
				ClientSmoke.shot(mc, "84_fish_farm");
				ClientSmoke.check(mc.player.containerMenu.slots.size() == 27 + 36, "a fish farm has no places for plants and tools");
				press(mc, "Settings");
			}
			case 643 -> {
				press(mc, "Yes");
				ClientSmoke.await(() -> site(mc).settings().get(0).value() == 0);
			}
			case 665 -> {
				ClientSmoke.shot(mc, "85_fish_farm_settings");
				ClientSmoke.check(mc.screen.children().stream().filter(c -> c instanceof Button b && b.getMessage().getString().equals("No")).count() == 1, "no fish any more");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					ServerLevel level = p.serverLevel();
					hold(p, new ItemStack(item("ancientwarfareautomation:quarry")));
					level.setBlockAndUpdate(at(-3, 6), Blocks.AIR.defaultBlockState());
					use(p, at(-3, 6).below());
					level.setBlockAndUpdate(at(0, 6), AncientWarfareAutomation.DELUXE_LOADER.get().defaultBlockState());
					level.setBlockAndUpdate(at(3, 6), AncientWarfareAutomation.SIMPLE_LOADER.get().defaultBlockState());
					var site = (net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity) level.getBlockEntity(at(-3, 6));
					site.improve(net.shadowmage.ancientwarfare.automation.item.SiteUpgrade.QUARRY_LARGE);
					for (int i = 0; i < 40; i++) {
						site.resize(net.minecraft.core.Direction.Axis.Z, true);
					}
				});
			}
			case 680 -> {
				ClientSmoke.shot(mc, "86_quarry_and_chunk_loaders");
				ClientSmoke.server(mc, p -> EncounterGameTests.click(p.level().getBlockState(at(-3, 6)), p.level(), p, InteractionHand.MAIN_HAND, hit(at(-3, 6))));
			}
			case 695 -> {
				opened(mc, "WorkSiteScreen");
				ClientSmoke.shot(mc, "87_quarry");
				press(mc, "Area");
			}
			case 700 -> {
				ClientSmoke.shot(mc, "88_quarry_area");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> EncounterGameTests.click(p.level().getBlockState(at(0, 6)), p.level(), p, InteractionHand.MAIN_HAND, hit(at(0, 6))));
			}
			case 715 -> {
				opened(mc, "ChunkLoaderScreen");
				double left = (mc.getWindow().getGuiScaledWidth() - 140) / 2.0D + 25;
				double top = (mc.getWindow().getGuiScaledHeight() - 122) / 2.0D + 22;
				for (int i : new int[] {0, 1, 7, 12}) {
					mc.screen.mouseClicked(left + i % 5 * 18 + 9, top + i / 5 * 18 + 9, 0);
				}
				ClientSmoke.await(() -> ((net.shadowmage.ancientwarfare.automation.chunk.ChunkLoaderMenu) mc.player.containerMenu).isKept(7));
			}
			case 735 -> {
				ClientSmoke.shot(mc, "89_chunk_loader");
				var menu = (net.shadowmage.ancientwarfare.automation.chunk.ChunkLoaderMenu) mc.player.containerMenu;
				ClientSmoke.check(java.util.stream.IntStream.range(0, 25).filter(menu::isKept).boxed().toList().equals(List.of(0, 1, 7, 12)), "three chunks chosen, and its own");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> p.serverLevel().setBlockAndUpdate(at(0, 6), Blocks.AIR.defaultBlockState()));
				ClientSmoke.server(mc, p -> {
					p.level().getEntitiesOfClass(Npc.class, new net.minecraft.world.phys.AABB(home).inflate(20.0D)).forEach(LivingEntity::discard);
					HiredNpc bard = NpcContractItem.hire(p.serverLevel(), NpcContractItem.of(HiredKind.BARD), at(0, 2), Owner.of(p));
					bard.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item("ancientwarfarenpc:bard_instrument_lute")));
					bard.follow(null);
					PEOPLE.clear();
					PEOPLE.add(bard);
					bard.interact(p, InteractionHand.MAIN_HAND);
				});
			}
			// the songs of a bard
			case 755 -> {
				opened(mc, "NpcScreen");
				ClientSmoke.shot(mc, "91_bard");
				press(mc, "Songs");
			}
			case 765 -> {
				opened(mc, "SongScreen");
				press(mc, "Plays all the time");
				press(mc, "New song");
				press(mc, "New song");
				press(mc, "Choose a sound");
			}
			case 770 -> {
				opened(mc, "ChoiceScreen");
				mc.screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).forEach(c -> ((net.minecraft.client.gui.components.EditBox) c).setValue("minecraft:music_disc.cat"));
			}
			case 775 -> {
				ClientSmoke.shot(mc, "92_sounds");
				press(mc, "Use what I typed");
			}
			case 780 -> {
				opened(mc, "SongScreen");
				press(mc, "\u2193"); // the record goes second
				ClientSmoke.shot(mc, "93_songs");
				press(mc, "Done");
			}
			case 795 -> {
				opened(mc, "NpcScreen");
				var songs = one(0).songs();
				ClientSmoke.check(songs.arrival() && songs.list().size() == 2 && songs.list().get(0).sound().isEmpty() && songs.list().get(1).sound().equals("minecraft:music_disc.cat") && songs.list().get(1).length() == 185.0F, "the songs reach the server: " + songs);
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> one(0).discard());
				return true;
			}
			default -> {}
		}
		return false;
	}
}
