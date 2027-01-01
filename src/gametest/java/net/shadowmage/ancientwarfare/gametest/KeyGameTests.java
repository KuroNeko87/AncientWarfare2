package net.shadowmage.ancientwarfare.gametest;

import com.mojang.serialization.JsonOps;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntries;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.item.HammerItem;
import net.shadowmage.ancientwarfare.core.item.InfoToolItem;
import net.shadowmage.ancientwarfare.core.network.AWNetwork;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.item.Orders;
import net.shadowmage.ancientwarfare.npc.item.Shop;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.item.ConstructionToolItem;
import net.shadowmage.ancientwarfare.structure.item.ConstructionToolItem.Mode;
import net.shadowmage.ancientwarfare.structure.item.StructureScannerItem;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;

/** The five keys for things in the hand, and the tools of creative mode that need them. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class KeyGameTests {
	private static final String EMPTY = "gametest/wide";

	private static ServerPlayer builder(GameTestHelper h, BlockPos at) {
		ServerPlayer player = EncounterGameTests.player(h, at);
		player.server.getPlayerList().getOps().add(new ServerOpListEntry(player.getGameProfile(), 2, false));
		player.setGameMode(GameType.CREATIVE);
		return player;
	}

	private static ItemStack hold(ServerPlayer player, Item item) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
		return player.getMainHandItem();
	}

	private static void press(GameTestHelper h, ServerPlayer player, BlockPos at, int key) {
		player.lookAt(EntityAnchorArgument.Anchor.EYES, h.absolutePos(at).getCenter());
		AWNetwork.ItemKey.press(player, key);
	}

	private static int count(GameTestHelper h, Block block) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(0, 1, 0, 9, 6, 9)) {
			n += h.getBlockState(p).is(block) ? 1 : 0;
		}
		return n;
	}

	@GameTest(template = EMPTY)
	public static void keysDoWhatTheThingInTheHandDoes(GameTestHelper h) {
		ServerPlayer player = EncounterGameTests.player(h, new BlockPos(3, 1, 3));
		BlockPos block = new BlockPos(5, 1, 3), chest = new BlockPos(3, 1, 5);
		h.setBlock(block, Blocks.STONE);
		h.setBlock(chest, Blocks.CHEST);
		ItemStack stack = hold(player, AWCoreRegistries.HAMMERS.get("iron").get());
		AWNetwork.ItemKey.press(player, 1);
		check(HammerItem.isWorkMode(stack), "the hammer");
		AWNetwork.ItemKey.press(player, 2);
		AWNetwork.ItemKey.press(player, 99);
		check(HammerItem.isWorkMode(stack), "another key");
		player.setItemInHand(InteractionHand.OFF_HAND, stack.copy());
		hold(player, Items.STICK);
		AWNetwork.ItemKey.press(player, 1);
		check(!HammerItem.isWorkMode(player.getOffhandItem()), "the other hand");
		player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		stack = hold(player, AncientWarfareNpc.COMBAT_ORDER.get());
		press(h, player, block, 1);
		check(Orders.Patrol.read(stack).points().equals(java.util.List.of(h.absolutePos(block))), "a route: " + Orders.Patrol.read(stack));
		stack = hold(player, AncientWarfareNpc.TRADE_ORDER.get());
		press(h, player, chest, 2);
		press(h, player, chest, 3);
		press(h, player, block, 1);
		Shop shop = Shop.read(stack);
		check(shop.stops().size() == 1 && shop.bring().pos().equals(h.absolutePos(chest)) && shop.fetch().pos().equals(h.absolutePos(chest)), "a trade: " + shop);
		// without the right to build, the scanner marks nothing
		stack = hold(player, AWStructureRegistries.STRUCTURE_SCANNER.get());
		press(h, player, block, 1);
		check(StructureScannerItem.step(stack) == 0, "marked by somebody who may not");
		player.server.getPlayerList().getOps().add(new ServerOpListEntry(player.getGameProfile(), 2, false));
		player.setGameMode(GameType.CREATIVE);
		press(h, player, block, 1);
		press(h, player, chest, 1);
		press(h, player, block, 1);
		check(StructureScannerItem.step(stack) == 3 && h.absolutePos(chest).equals(StructureScannerItem.get(stack, StructureScannerItem.TO)), "the scanner");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void constructionToolFills(GameTestHelper h) {
		ServerPlayer player = builder(h, new BlockPos(3, 1, 1));
		BlockPos gold = new BlockPos(1, 1, 1), a = new BlockPos(2, 1, 4), b = new BlockPos(5, 1, 3);
		h.setBlock(gold, Blocks.GOLD_BLOCK);
		h.setBlock(a, Blocks.DIRT);
		h.setBlock(b, Blocks.DIRT);
		ItemStack tool = hold(player, AWStructureRegistries.CONSTRUCTION_TOOL.get());
		tool.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
		check(count(h, Blocks.GOLD_BLOCK) == 1, "worked without being told anything");
		press(h, player, gold, 2);
		press(h, player, a, 3);
		press(h, player, b, 4);
		ConstructionToolItem.Settings s = ConstructionToolItem.settings(tool);
		check(s.mode() == Mode.SOLID_FILL && s.block().get().is(Blocks.GOLD_BLOCK) && s.first().get().equals(h.absolutePos(a)) && s.second().get().equals(h.absolutePos(b)), "set to " + s);
		tool.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
		check(count(h, Blocks.GOLD_BLOCK) == 9 && count(h, Blocks.DIRT) == 0, count(h, Blocks.GOLD_BLOCK) + " of 9");
		// a hollow box, 4 x 4 x 4
		tool.set(net.shadowmage.ancientwarfare.structure.init.AWStructureComponents.CONSTRUCTION, new ConstructionToolItem.Settings(Mode.BOX_FILL, java.util.Optional.of(Blocks.BRICKS.defaultBlockState()), java.util.Optional.of(h.absolutePos(new BlockPos(2, 2, 4))),
				java.util.Optional.of(h.absolutePos(new BlockPos(5, 5, 7)))));
		tool.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
		check(count(h, Blocks.BRICKS) == 64 - 8, count(h, Blocks.BRICKS) + " of 56");
		// one wrong corner
		tool.set(net.shadowmage.ancientwarfare.structure.init.AWStructureComponents.CONSTRUCTION, new ConstructionToolItem.Settings(Mode.SOLID_FILL, java.util.Optional.of(Blocks.BRICKS.defaultBlockState()), java.util.Optional.of(h.absolutePos(a)),
				java.util.Optional.of(h.absolutePos(a).offset(500, 0, 500))));
		tool.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
		check(count(h, Blocks.BRICKS) == 56, "filled the land");
		AWNetwork.ItemKey.press(player, 5);
		AWNetwork.ItemKey.press(player, 1);
		s = ConstructionToolItem.settings(tool);
		check(s.mode() == Mode.BOX_FILL && s.first().isEmpty() && s.second().isEmpty() && s.block().isPresent(), "cleared: " + s);
		player.setGameMode(GameType.SURVIVAL);
		AWNetwork.ItemKey.press(player, 1);
		check(ConstructionToolItem.settings(tool).mode() == Mode.BOX_FILL, "works in survival");
		h.succeed();
	}

	/** A basin two deep with a step: the lake tool fills it to the height pointed at, and the construction tool takes the lake away again. */
	@GameTest(template = EMPTY)
	public static void lakesComeAndGo(GameTestHelper h) {
		for (BlockPos p : BlockPos.betweenClosed(1, 1, 3, 7, 2, 8)) {
			h.setBlock(p, p.getX() == 1 || p.getX() == 7 || p.getZ() == 3 || p.getZ() == 8 || p.getY() == 1 && p.getX() < 4 ? Blocks.STONE : Blocks.AIR);
		}
		ServerPlayer player = builder(h, new BlockPos(3, 3, 3));
		ItemStack tool = hold(player, AWStructureRegistries.CONSTRUCTION_TOOL_LAKES.get());
		player.lookAt(EntityAnchorArgument.Anchor.EYES, h.absolutePos(new BlockPos(2, 1, 5)).getCenter().add(0, 0.5D, 0));
		tool.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
		check(count(h, Blocks.WATER) == 5 * 4 + 3 * 4, count(h, Blocks.WATER) + " of 32 water");
		tool = hold(player, AWStructureRegistries.CONSTRUCTION_TOOL.get());
		tool.set(net.shadowmage.ancientwarfare.structure.init.AWStructureComponents.CONSTRUCTION, new ConstructionToolItem.Settings(Mode.LAYER_FILL, java.util.Optional.of(Blocks.AIR.defaultBlockState()), java.util.Optional.empty(), java.util.Optional.empty()));
		tool.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
		check(count(h, Blocks.WATER) == 12, count(h, Blocks.WATER) + " of 12 left");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void infoToolWritesLoot(GameTestHelper h) {
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		sword.setDamageValue(7);
		sword.set(DataComponents.CUSTOM_NAME, Component.literal("Edge"));
		var ops = h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
		var json = InfoToolItem.lootEntry(sword, h.getLevel().registryAccess());
		check(LootPoolEntries.CODEC.parse(ops, json).result().isPresent() && json.toString().contains("Edge"), "no entry: " + json);
		ServerPlayer player = EncounterGameTests.player(h, new BlockPos(3, 1, 3));
		ItemStack tool = hold(player, AWCoreRegistries.INFO_TOOL.get());
		player.setXRot(-90.0F);
		tool.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
		check(player.containerMenu instanceof net.shadowmage.ancientwarfare.core.menu.InfoMenu, "no window");
		player.getInventory().setItem(9, sword);
		player.containerMenu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
		check(player.containerMenu.getCarried().isEmpty() && player.getInventory().getItem(9) == sword, "the thing moved");
		player.closeContainer();
		player.setShiftKeyDown(true);
		tool.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
		check(InfoToolItem.mode(tool) == InfoToolItem.Mode.JSON, "the mode");
		h.succeed();
	}

	private KeyGameTests() {}
}
