package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.automation.warehouse.AutoCraftingBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.Storages;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.blockentity.EngineeringStationBlockEntity;
import net.shadowmage.ancientwarfare.core.client.ManualPages;
import net.shadowmage.ancientwarfare.core.client.ManualScreen;
import net.shadowmage.ancientwarfare.core.client.ResearchBookScreen;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.item.ResearchBookItem;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;
import net.shadowmage.ancientwarfare.core.research.ResearchData;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** The manual and the research book, as a player reads them. */
final class BookSmoke {
	private BookSmoke() {}

	private static void hold(Minecraft mc, boolean manual) {
		ClientSmoke.server(mc, p -> {
			ItemStack book = new ItemStack(manual ? AWCoreRegistries.MANUAL.get() : AWCoreRegistries.RESEARCH_BOOK.get());
			if (!manual) {
				ResearchBookItem.bind(book, p);
				ResearchData data = ResearchData.get(p.server);
				data.complete(p.server, p.getUUID(), ResourceLocation.parse("ancientwarfare:invention"));
				data.complete(p.server, p.getUUID(), ResourceLocation.parse("ancientwarfare:engineering"));
			}
			p.setItemInHand(InteractionHand.MAIN_HAND, book);
		});
	}

	private static Item first;

	private static void choose(Minecraft mc, int result) {
		first = mc.player.containerMenu.getSlot(result).getItem().getItem();
		mc.screen.children().stream().filter(c -> c instanceof Button b && b.visible && b.getMessage().getString().equals(">")).map(Button.class::cast).findFirst().orElseThrow().onPress();
	}

	private static void chosen(Minecraft mc, int result, String picture) {
		ItemStack now = mc.player.containerMenu.getSlot(result).getItem();
		ClientSmoke.check(first != Items.AIR && !now.isEmpty() && !now.is(first), "the arrow changes " + first + " to " + now);
		ClientSmoke.shot(mc, picture);
	}

	static boolean step(Minecraft mc, int t) {
		switch (t) {
			case 5 -> hold(mc, true);
			case 20 -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
			case 25 -> {
				ClientSmoke.check(mc.screen instanceof ManualScreen, "the manual opens");
				Set<String> strange = new TreeSet<>();
				ManualPages.all().values().forEach(l -> l.forEach(e -> {
					if (e instanceof ManualPages.Items items) {
						for (CompoundTag tag : items.items()) {
							ResourceLocation id = ResourceLocation.parse(tag.getString("id"));
							if (!BuiltInRegistries.ITEM.containsKey(id) && !id.getNamespace().equals("ancientwarfarevehicle") && !id.getPath().startsWith("construction_tool")) {
								strange.add(id.toString());
							}
						}
						if (!items.items().toString().contains("siege_engineer") && items.stacks(mc.level.registryAccess()).size() < items.items().stream().filter(i -> BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(i.getString("id")))).count()) {
							strange.add("unreadable: " + items.items());
						}
					} else if (e instanceof ManualPages.Image image && mc.getResourceManager().getResource(image.texture()).isEmpty()) {
						strange.add(image.texture().toString());
					} else if (e instanceof ManualPages.Chapters chapters) {
						chapters.chapters().stream().filter(c -> ManualPages.chapter("en_us", c.getKey()).isEmpty()).forEach(c -> strange.add("chapter " + c.getKey()));
					}
				}));
				ClientSmoke.check(ManualPages.all().size() == 26, ManualPages.all().size() + " chapters in three languages");
				ClientSmoke.check(strange.isEmpty(), "everything in the manual exists: " + strange);
			}
			case 30 -> ClientSmoke.shot(mc, "60_manual");
			case 35 -> {
				((ManualScreen) mc.screen).press(18, 16); // the first line of the contents
				ClientSmoke.check(!((ManualScreen) mc.screen).chapter().equals(ManualPages.CONTENTS) && ((ManualScreen) mc.screen).pages() > 1, "a click opens " + ((ManualScreen) mc.screen).chapter());
			}
			case 40 -> ClientSmoke.shot(mc, "61_chapter");
			case 45 -> ((ManualScreen) mc.screen).open("torque");
			case 48 -> mc.screen.mouseScrolled(100.0D, 100.0D, 0.0D, -1.0D);
			case 52 -> ClientSmoke.shot(mc, "62_torque");
			case 55 -> ((ManualScreen) mc.screen).open("structures");
			case 60 -> ClientSmoke.shot(mc, "63_structures");
			case 65 -> mc.screen.onClose();
			case 70 -> hold(mc, false);
			case 85 -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
			case 90 -> ClientSmoke.check(mc.screen instanceof ResearchBookScreen, "the research book opens");
			case 95 -> ((ResearchBookScreen) mc.screen).press(20, 26 + 12 * 9 + 6);
			case 100 -> ClientSmoke.shot(mc, "64_research");
			case 105 -> ((ResearchBookScreen) mc.screen).press(150, 12);
			case 108 -> ((ResearchBookScreen) mc.screen).press(20, 26 + 12 * 3 + 6);
			case 113 -> ClientSmoke.shot(mc, "65_item");
			case 118 -> mc.screen.onClose();
			// two things of which two recipes make different things: at the bench, then with automatic crafting
			case 122 -> ClientSmoke.server(mc, p -> {
				ServerLevel level = p.serverLevel();
				BlockPos bench = p.blockPosition().offset(2, 0, 0), auto = p.blockPosition().offset(-2, 0, 0);
				level.setBlockAndUpdate(bench, AWCoreRegistries.ENGINEERING_STATION.get().defaultBlockState());
				level.setBlockAndUpdate(auto, Storages.AUTO_CRAFTING.get().defaultBlockState());
				AutoCraftingBlockEntity site = (AutoCraftingBlockEntity) level.getBlockEntity(auto);
				site.begin(Owner.of(p), Direction.SOUTH);
				for (ItemStackHandler grid : List.of(((EngineeringStationBlockEntity) level.getBlockEntity(bench)).matrix, site.matrix)) {
					grid.setStackInSlot(0, new ItemStack(Items.BEDROCK));
					grid.setStackInSlot(1, new ItemStack(Items.BARRIER));
				}
			});
			case 130 -> ClientSmoke.server(mc, p -> MachineSmoke.open(p, p.blockPosition().offset(2, 0, 0)));
			case 145 -> choose(mc, EngineeringStationMenu.RESULT);
			case 153 -> chosen(mc, EngineeringStationMenu.RESULT, "66_bench_choice");
			case 157 -> ClientSmoke.close(mc);
			case 160 -> ClientSmoke.server(mc, p -> MachineSmoke.open(p, p.blockPosition().offset(-2, 0, 0)));
			case 180 -> choose(mc, 0);
			case 205 -> chosen(mc, 0, "67_automatic_choice");
			case 210 -> ClientSmoke.close(mc);
			case 215 -> {
				return true;
			}
			default -> {}
		}
		return false;
	}
}
