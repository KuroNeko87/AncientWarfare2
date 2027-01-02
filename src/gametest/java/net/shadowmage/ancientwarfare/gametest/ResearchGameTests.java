package net.shadowmage.ancientwarfare.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.core.block.ResearchStationBlock;
import net.shadowmage.ancientwarfare.core.block.StationBlock;
import net.shadowmage.ancientwarfare.core.blockentity.EngineeringStationBlockEntity;
import net.shadowmage.ancientwarfare.core.blockentity.ResearchStationBlockEntity;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.crafting.HandlerCraftingContainer;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.item.ResearchBookItem;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;
import net.shadowmage.ancientwarfare.core.menu.CraftingMenu.TransferResult;
import net.shadowmage.ancientwarfare.core.menu.ResearchStationMenu;
import net.shadowmage.ancientwarfare.core.research.ResearchData;
import net.shadowmage.ancientwarfare.core.research.ResearchEntry;
import net.shadowmage.ancientwarfare.core.research.ResearchGoal;
import net.shadowmage.ancientwarfare.core.research.ResearchGoals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class ResearchGameTests {
	private static final String ARENA = "gametest/empty";
	private static final BlockPos POS = new BlockPos(2, 1, 2);
	private static final ResourceLocation INVENTION = id("invention"), ENGINEERING = id("engineering"), IRON_HAMMER = id("core/iron_hammer");

	private static ResourceLocation id(String path) {return ResourceLocation.fromNamespaceAndPath("ancientwarfare", path);}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			helper.fail(message);
		}
	}

	/** A fresh server-side player for each test, so tests cannot share research. */
	private static FakePlayer player(GameTestHelper helper) {
		FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "aw_test"));
		player.setPos(Vec3.atCenterOf(helper.absolutePos(POS)));
		return player;
	}

	private static ItemStack bookOf(FakePlayer player) {
		ItemStack book = new ItemStack(AWCoreRegistries.RESEARCH_BOOK.get());
		ResearchBookItem.bind(book, player);
		return book;
	}

	private static EngineeringStationMenu openBench(GameTestHelper helper, FakePlayer player, boolean withBook) {
		helper.setBlock(POS, AWCoreRegistries.ENGINEERING_STATION.get());
		EngineeringStationBlockEntity bench = (EngineeringStationBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(POS));
		if (withBook) {
			bench.book.setStackInSlot(0, bookOf(player));
		}
		EngineeringStationMenu menu = new EngineeringStationMenu(7, player.getInventory(), bench);
		player.containerMenu = menu;
		return menu;
	}

	/** 1.12 pattern "MSM","S","S": the lower sticks sit in the first column. */
	private static void fillHammerGrid(GameTestHelper helper, ItemStackHandler grid) {
		NonNullList<net.minecraft.world.item.crafting.Ingredient> layout = hammerRecipe(helper).grid();
		for (int i = 0; i < 9; i++) {
			ItemStack stack = layout.get(i).isEmpty() ? ItemStack.EMPTY : new ItemStack(layout.get(i).test(new ItemStack(Items.STICK)) ? Items.STICK : Items.IRON_INGOT);
			grid.setStackInSlot(i, stack);
		}
	}

	private static ResearchRecipe hammerRecipe(GameTestHelper helper) {
		return (ResearchRecipe) helper.getLevel().getRecipeManager().byKey(IRON_HAMMER).orElseThrow().value();
	}

	private static ItemStack result(EngineeringStationMenu menu) {
		menu.broadcastChanges();
		return menu.getSlot(EngineeringStationMenu.RESULT).getItem();
	}

	private static Item hammer() {return AWCoreRegistries.HAMMERS.get("iron").get();}

	private static synchronized <T> void with(ModConfigSpec.ConfigValue<T> value, T temporary, Runnable body) {
		T before = value.get();
		Settings.set(value, temporary);
		try {
			body.run();
		}
		finally {
			Settings.set(value, before);
		}
	}

	@GameTest(template = ARENA)
	public static void allLegacyDataLoads(GameTestHelper helper) {
		check(helper, ResearchGoals.all().size() == 30, "expected 30 goals, got " + ResearchGoals.all().size());
		var recipes = helper.getLevel().getRecipeManager().getAllRecipesFor(AWCoreRegistries.RESEARCH_CRAFTING.get());
		check(helper, recipes.size() == 280 + (net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation.CREATE ? 1 : 0), "expected 280, or 281 with Create, gated recipes, got " + recipes.size());
		for (net.minecraft.world.item.crafting.RecipeHolder<ResearchRecipe> holder : recipes) {
			ResearchRecipe recipe = holder.value();
			check(helper, ResearchGoals.all().containsKey(recipe.research()), holder.id() + " needs unknown research " + recipe.research());
			check(helper, recipe.getIngredients().stream().allMatch(i -> i.isEmpty() || i.getItems().length > 0), holder.id() + " has an ingredient nothing matches");
		}
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void gatedRecipeNeedsResearch(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ResearchData data = ResearchData.get(player.server);
		EngineeringStationMenu menu = openBench(helper, player, true);
		fillHammerGrid(helper, menu.station.matrix);
		check(helper, result(menu).isEmpty(), "crafted without research");
		data.complete(player.server, player.getUUID(), ENGINEERING);
		check(helper, result(menu).is(hammer()), "research did not unlock the recipe while the menu was open");
		ItemStack book = menu.station.book.extractItem(0, 1, false);
		check(helper, result(menu).isEmpty(), "crafted without a book");
		menu.station.book.setStackInSlot(0, book);
		data.forget(player.server, player.getUUID(), ENGINEERING);
		check(helper, result(menu).isEmpty(), "still craftable after research was removed");
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void vanillaTableNeverSeesGatedRecipes(GameTestHelper helper) {
		ItemStackHandler grid = new ItemStackHandler(9);
		fillHammerGrid(helper, grid);
		net.minecraft.world.item.crafting.CraftingInput container = new HandlerCraftingContainer(grid).asCraftInput();
		check(helper, helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, container, helper.getLevel()).isEmpty(), "vanilla table can craft a gated recipe");
		with(AWCoreConfig.USE_RESEARCH_SYSTEM, false, () -> {
			var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, container, helper.getLevel());
			check(helper, recipe.isPresent(), "research off should open the recipe to the vanilla table");
			check(helper, recipe.get().value().assemble(container, helper.getLevel().registryAccess()).is(hammer()), "wrong result with research off");
		});
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void researchOffNeedsNoBook(GameTestHelper helper) {
		EngineeringStationMenu menu = openBench(helper, player(helper), false);
		fillHammerGrid(helper, menu.station.matrix);
		check(helper, result(menu).isEmpty(), "crafted without a book while research is on");
		with(AWCoreConfig.USE_RESEARCH_SYSTEM, false, () -> check(helper, result(menu).is(hammer()), "still locked with research off"));
		check(helper, result(menu).isEmpty(), "stayed unlocked after research came back on");
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void craftingUsesStorageFirst(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ResearchData.get(player.server).complete(player.server, player.getUUID(), ENGINEERING);
		EngineeringStationMenu menu = openBench(helper, player, true);
		fillHammerGrid(helper, menu.station.matrix);
		menu.station.storage.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 2));
		menu.station.storage.setStackInSlot(1, new ItemStack(Items.STICK, 3));
		menu.broadcastChanges();
		menu.clicked(EngineeringStationMenu.RESULT, 0, ClickType.PICKUP, player);
		check(helper, menu.getCarried().is(hammer()), "did not pick up the hammer");
		check(helper, menu.station.storage.getStackInSlot(0).isEmpty() && menu.station.storage.getStackInSlot(1).isEmpty(), "storage was not used");
		check(helper, result(menu).is(hammer()), "grid should still hold the recipe");
		menu.setCarried(ItemStack.EMPTY);
		menu.clicked(EngineeringStationMenu.RESULT, 0, ClickType.QUICK_MOVE, player);
		check(helper, player.getInventory().countItem(hammer()) == 1, "expected exactly one hammer, got " + player.getInventory().countItem(hammer()));
		check(helper, result(menu).isEmpty(), "grid items were not used up");
		helper.succeed();
	}

	/** Recipes of siege engines take several from one place, as at the 1.12.2 bench. */
	@GameTest(template = ARENA)
	public static void placesMayPaySeveral(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ResearchData.get(player.server).complete(player.server, player.getUUID(), id("the_wheel"));
		EngineeringStationMenu menu = openBench(helper, player, true);
		Item unit = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("ancientwarfarevehicle:torsion_unit"));
		// one ingot, two sticks, four strings, in any order
		menu.station.matrix.setStackInSlot(8, new ItemStack(Items.IRON_INGOT, 2));
		menu.station.matrix.setStackInSlot(0, new ItemStack(Items.STRING, 3));
		menu.station.matrix.setStackInSlot(4, new ItemStack(Items.STICK, 4));
		menu.broadcastChanges();
		check(helper, result(menu).isEmpty(), "three strings are enough: " + result(menu));
		menu.station.matrix.setStackInSlot(0, new ItemStack(Items.STRING, 8));
		menu.station.storage.setStackInSlot(0, new ItemStack(Items.STRING, 5));
		menu.broadcastChanges();
		check(helper, result(menu).is(unit), "no result: " + result(menu));
		menu.clicked(EngineeringStationMenu.RESULT, 0, ClickType.PICKUP, player);
		check(helper, menu.getCarried().is(unit) && menu.station.storage.getStackInSlot(0).getCount() == 1 && menu.station.matrix.getStackInSlot(0).getCount() == 8 && menu.station.matrix.getStackInSlot(4).getCount() == 2
				&& menu.station.matrix.getStackInSlot(8).getCount() == 1, "paid: " + menu.station.storage.getStackInSlot(0) + " " + menu.station.matrix.getStackInSlot(0) + " " + menu.station.matrix.getStackInSlot(4));
		menu.setCarried(ItemStack.EMPTY);
		menu.clicked(EngineeringStationMenu.RESULT, 0, ClickType.PICKUP, player);
		check(helper, menu.getCarried().is(unit) && menu.station.matrix.getStackInSlot(0).getCount() + menu.station.storage.getStackInSlot(0).getCount() == 5 && menu.station.matrix.getStackInSlot(8).isEmpty() && result(menu).isEmpty(),
				"second time: " + menu.station.matrix.getStackInSlot(0) + " " + menu.station.storage.getStackInSlot(0));
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void shiftClickMakesNothingWhenFull(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ResearchData.get(player.server).complete(player.server, player.getUUID(), ENGINEERING);
		EngineeringStationMenu menu = openBench(helper, player, true);
		fillHammerGrid(helper, menu.station.matrix);
		for (int i = 0; i < 36; i++) {
			player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
		}
		menu.broadcastChanges();
		menu.clicked(EngineeringStationMenu.RESULT, 0, ClickType.QUICK_MOVE, player);
		check(helper, result(menu).is(hammer()), "ingredients were lost with a full inventory");
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void staleResultCannotBeTaken(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ResearchData.get(player.server).complete(player.server, player.getUUID(), ENGINEERING);
		EngineeringStationMenu menu = openBench(helper, player, true);
		fillHammerGrid(helper, menu.station.matrix);
		menu.broadcastChanges();
		menu.station.matrix.setStackInSlot(0, ItemStack.EMPTY); // somebody else empties a slot before this menu refreshes
		menu.clicked(EngineeringStationMenu.RESULT, 0, ClickType.PICKUP, player);
		check(helper, menu.getCarried().isEmpty(), "took a result the grid no longer supports");
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void containersComeBack(GameTestHelper helper) {
		FakePlayer player = player(helper);
		EngineeringStationMenu menu = openBench(helper, player, false);
		for (int i = 0; i < 3; i++) {
			menu.station.matrix.setStackInSlot(i, new ItemStack(Items.MILK_BUCKET));
			menu.station.matrix.setStackInSlot(6 + i, new ItemStack(Items.WHEAT));
		}
		menu.station.matrix.setStackInSlot(3, new ItemStack(Items.SUGAR));
		menu.station.matrix.setStackInSlot(4, new ItemStack(Items.EGG));
		menu.station.matrix.setStackInSlot(5, new ItemStack(Items.SUGAR));
		check(helper, result(menu).is(Items.CAKE), "vanilla recipes should work in the bench");
		menu.clicked(EngineeringStationMenu.RESULT, 0, ClickType.PICKUP, player);
		for (int i = 0; i < 3; i++) {
			check(helper, menu.station.matrix.getStackInSlot(i).is(Items.BUCKET), "bucket was lost");
		}
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void recipeTransferIsCheckedByServer(GameTestHelper helper) {
		FakePlayer player = player(helper);
		EngineeringStationMenu menu = openBench(helper, player, true);
		player.getInventory().setItem(0, new ItemStack(Items.STICK, 3));
		player.getInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 2));
		check(helper, menu.transferRecipe(player, IRON_HAMMER) == TransferResult.LOCKED, "locked recipe was transferred");
		ResearchData.get(player.server).complete(player.server, player.getUUID(), ENGINEERING);
		check(helper, menu.transferRecipe(player, id("nope")) == TransferResult.INVALID, "unknown recipe accepted");
		check(helper, menu.transferRecipe(player, ResourceLocation.parse("minecraft:stone")) == TransferResult.INVALID, "other recipe types accepted");
		player.containerMenu = player.inventoryMenu;
		check(helper, menu.transferRecipe(player, IRON_HAMMER) == TransferResult.INVALID, "closed menu accepted a transfer");
		player.containerMenu = menu;
		Vec3 near = player.position();
		player.setPos(near.add(100, 0, 0));
		check(helper, menu.transferRecipe(player, IRON_HAMMER) == TransferResult.INVALID, "transfer worked from far away");
		player.setPos(near);
		check(helper, menu.transferRecipe(player, IRON_HAMMER) == TransferResult.DONE, "valid transfer failed");
		check(helper, result(menu).is(hammer()), "transfer built the wrong grid");
		check(helper, player.getInventory().countItem(Items.STICK) == 0 && player.getInventory().countItem(Items.IRON_INGOT) == 0, "transfer duplicated items");
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void failedTransferChangesNothing(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ResearchData.get(player.server).complete(player.server, player.getUUID(), ENGINEERING);
		EngineeringStationMenu menu = openBench(helper, player, true);
		menu.station.matrix.setStackInSlot(4, new ItemStack(Items.APPLE));
		player.getInventory().setItem(0, new ItemStack(Items.STICK, 2));
		check(helper, menu.transferRecipe(player, IRON_HAMMER) == TransferResult.MISSING_ITEMS, "transfer ran without the items");
		check(helper, menu.station.matrix.getStackInSlot(4).is(Items.APPLE) && player.getInventory().countItem(Items.STICK) == 2, "a failed transfer moved items");
		for (int i = 0; i < 36; i++) {
			player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
		}
		player.getInventory().setItem(0, new ItemStack(Items.STICK, 64));
		player.getInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 64));
		for (int i = 0; i < 18; i++) {
			menu.station.storage.setStackInSlot(i, new ItemStack(Items.COBBLESTONE, 64));
		}
		check(helper, menu.transferRecipe(player, IRON_HAMMER) == TransferResult.NO_ROOM, "the old grid had nowhere to go");
		check(helper, menu.station.matrix.getStackInSlot(4).is(Items.APPLE) && player.getInventory().countItem(Items.STICK) == 64, "a blocked transfer moved items");
		helper.succeed();
	}

	private static ResearchStationBlockEntity researchBench(GameTestHelper helper, FakePlayer player) {
		helper.setBlock(POS, AWCoreRegistries.RESEARCH_STATION.get());
		ResearchStationBlockEntity bench = (ResearchStationBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(POS));
		bench.book.setStackInSlot(0, bookOf(player));
		return bench;
	}

	private static void addInventionCost(ItemStackHandler handler) {
		handler.setStackInSlot(0, new ItemStack(Items.STICK, 12));
		handler.setStackInSlot(1, new ItemStack(Items.STRING, 3));
		handler.setStackInSlot(2, new ItemStack(Items.CHARCOAL, 4));
		handler.setStackInSlot(3, new ItemStack(Items.TORCH, 5));
	}

	/** Runs in real server ticks: 200 ticks of research at 1 energy each. */
	@GameTest(template = ARENA, timeoutTicks = 320)
	public static void benchCompletesQueuedResearch(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ResearchData data = ResearchData.get(player.server);
		ResearchStationBlockEntity bench = researchBench(helper, player);
		check(helper, helper.getBlockState(POS).getValue(ResearchStationBlock.HAS_BOOK), "block does not show the book");
		addInventionCost(bench.resources);
		bench.addEnergy(1000);
		check(helper, data.queue(player.server, player.getUUID(), INVENTION), "could not queue invention");
		check(helper, data.queue(player.server, player.getUUID(), ENGINEERING), "a goal should be queueable behind its dependency");
		helper.runAfterDelay(150, () -> check(helper, !data.entry(player.getUUID()).completed().contains(INVENTION), "finished too early"));
		helper.runAfterDelay(260, () -> {
			ResearchEntry entry = data.entry(player.getUUID());
			check(helper, entry.completed().contains(INVENTION), "not finished, progress " + entry.progress());
			check(helper, entry.current() == null && entry.queue().equals(List.of(ENGINEERING)), "engineering started without its items");
			check(helper, bench.resources.getStackInSlot(3).getCount() == 1 && bench.resources.getStackInSlot(0).isEmpty(), "wrong items used");
			check(helper, Math.abs(bench.energy() - 800) < 0.001, "expected 800 energy left, got " + bench.energy());
			helper.succeed();
		});
	}

	@GameTest(template = ARENA, timeoutTicks = 100)
	public static void benchPullsFromAdjacentChestOnlyWhenAllowed(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ResearchData data = ResearchData.get(player.server);
		ResearchStationBlockEntity bench = researchBench(helper, player);
		helper.setBlock(POS.relative(Direction.NORTH), Blocks.CHEST);
		ChestBlockEntity chest = (ChestBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(POS.relative(Direction.NORTH)));
		ItemStackHandler cost = new ItemStackHandler(4);
		addInventionCost(cost);
		for (int i = 0; i < 4; i++) {
			chest.setItem(i, cost.getStackInSlot(i));
		}
		data.queue(player.server, player.getUUID(), INVENTION);
		helper.runAfterDelay(45, () -> {
			check(helper, data.entry(player.getUUID()).current() == null && chest.getItem(0).getCount() == 12, "used the chest without permission");
			bench.toggleAdjacentInventory();
		});
		helper.runAfterDelay(90, () -> {
			check(helper, INVENTION.equals(data.entry(player.getUUID()).current()), "did not use the chest");
			check(helper, chest.getItem(0).isEmpty() && chest.getItem(3).getCount() == 1, "wrong amount taken from the chest");
			helper.succeed();
		});
	}

	@GameTest(template = ARENA)
	public static void queueRulesHold(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ResearchData data = ResearchData.get(player.server);
		ResearchStationMenu menu = new ResearchStationMenu(3, player.getInventory(), researchBench(helper, player));
		check(helper, !menu.changeQueue(player, ENGINEERING, true), "queued a goal with missing dependencies");
		check(helper, menu.changeQueue(player, INVENTION, true) && !menu.changeQueue(player, INVENTION, true), "queued a goal twice");
		check(helper, menu.changeQueue(player, ENGINEERING, true), "could not queue the next goal");
		check(helper, !menu.changeQueue(player, id("nope"), true), "queued an unknown goal");
		check(helper, menu.changeQueue(player, INVENTION, false), "could not remove a goal");
		check(helper, data.entry(player.getUUID()).queue().isEmpty(), "a goal stayed queued without its dependency");
		player.setPos(player.position().add(100, 0, 0));
		check(helper, !menu.changeQueue(player, INVENTION, true), "changed the queue from far away");
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void researchSurvivesSaveAndMissingDatapacks(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ResearchData data = new ResearchData();
		data.updateName(player.getUUID(), "Tester");
		ResourceLocation removed = ResourceLocation.parse("some_pack:gone");
		data.entry(player.getUUID()).completed().add(removed);
		data.entry(player.getUUID()).completed().add(INVENTION);
		data.entry(player.getUUID()).queue().add(ENGINEERING);
		check(helper, data.isDirty(), "changes were not marked for saving");
		ResearchEntry loaded = ResearchData.load(data.save(new CompoundTag(), helper.getLevel().registryAccess()), helper.getLevel().registryAccess()).entry(player.getUUID());
		check(helper, loaded.name().equals("Tester") && loaded.completed().contains(removed) && loaded.completed().contains(INVENTION)
				&& loaded.queue().equals(List.of(ENGINEERING)), "research changed when saved and loaded");
		CompoundTag newer = data.save(new CompoundTag(), helper.getLevel().registryAccess());
		newer.putInt("version", 99);
		try {
			ResearchData.load(newer, helper.getLevel().registryAccess());
			helper.fail("loaded data from a newer version");
		}
		catch (IllegalStateException expected) {
			helper.succeed();
		}
	}

	@GameTest(template = ARENA)
	public static void benchesSaveAndLoad(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ResearchStationBlockEntity bench = researchBench(helper, player);
		addInventionCost(bench.resources);
		bench.addEnergy(123.5);
		bench.toggleAdjacentInventory();
		bench.cycleInventoryDirection();
		CompoundTag tag = bench.saveWithoutMetadata(helper.getLevel().registryAccess());
		ResearchStationBlockEntity copy = new ResearchStationBlockEntity(bench.getBlockPos(), bench.getBlockState());
		copy.loadWithComponents(tag, helper.getLevel().registryAccess());
		check(helper, copy.saveWithoutMetadata(helper.getLevel().registryAccess()).equals(tag), "research bench changed when saved and loaded");
		check(helper, player.getUUID().equals(copy.researcher()), "book owner was lost");
		check(helper, helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, bench.getBlockPos(), Direction.UP) != null, "hoppers cannot reach the bench");
		helper.setBlock(POS, Blocks.AIR);
		helper.assertItemEntityCountIs(Items.STICK, POS, 3, 12);
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void brokenGoalsAreRejected(GameTestHelper helper) {
		Map<ResourceLocation, JsonElement> files = new TreeMap<>();
		files.put(id("ok"), JsonParser.parseString("{\"time\":10}"));
		files.put(id("no_time"), JsonParser.parseString("{}"));
		files.put(id("needs_broken"), JsonParser.parseString("{\"time\":10,\"dependencies\":[\"ancientwarfare:no_time\"]}"));
		files.put(id("loop_a"), JsonParser.parseString("{\"time\":10,\"dependencies\":[\"ancientwarfare:loop_b\"]}"));
		files.put(id("loop_b"), JsonParser.parseString("{\"time\":10,\"dependencies\":[\"ancientwarfare:loop_a\"]}"));
		files.put(id("bad_count"), JsonParser.parseString("{\"time\":10,\"resources\":[{\"ingredient\":{\"item\":\"minecraft:stick\"},\"count\":0}]}"));
		files.put(id("not_object"), JsonParser.parseString("[]"));
		List<String> errors = new ArrayList<>();
		Map<ResourceLocation, ResearchGoal> goals = ResearchGoals.build(files, errors);
		check(helper, goals.keySet().equals(java.util.Set.of(id("ok"))), "accepted broken goals: " + goals.keySet());
		check(helper, errors.size() == 6, "expected 6 errors, got " + errors);
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void networkCopiesMatch(GameTestHelper helper) {
		net.minecraft.network.RegistryFriendlyByteBuf buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
		ResearchRecipe recipe = hammerRecipe(helper);
		ResearchRecipe.Serializer<?> serializer = (ResearchRecipe.Serializer<?>) recipe.getSerializer();
		serializer.streamCodec().encode(buf, recipe);
		ResearchRecipe copy = serializer.streamCodec().decode(buf);
		check(helper, copy.research().equals(recipe.research()) && copy.isShaped() && copy.getResultItem(helper.getLevel().registryAccess()).is(hammer()) && buf.readableBytes() == 0, "recipe packet mismatch");
		for (ResearchGoal goal : ResearchGoals.all().values()) {
			goal.write(buf);
			ResearchGoal read = ResearchGoal.read(buf);
			check(helper, read.id().equals(goal.id()) && read.time() == goal.time() && read.dependencies().equals(goal.dependencies())
					&& read.resources().size() == goal.resources().size() && buf.readableBytes() == 0, "goal packet mismatch: " + goal.id());
		}
		helper.succeed();
	}

	private static UseOnContext useOn(GameTestHelper helper, FakePlayer player, ItemStack stack) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockPos pos = helper.absolutePos(POS);
		return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
	}

	@GameTest(template = ARENA)
	public static void toolsWork(GameTestHelper helper) {
		FakePlayer player = player(helper);
		ResearchStationBlockEntity bench = researchBench(helper, player);
		ItemStack quill = new ItemStack(AWCoreRegistries.QUILLS.get("iron").get());
		quill.onItemUseFirst(useOn(helper, player, quill));
		check(helper, bench.energy() == 50 && quill.getDamageValue() == 1, "quill did not work the bench");
		bench.addEnergy(5000);
		quill.onItemUseFirst(useOn(helper, player, quill));
		check(helper, bench.energy() == ResearchStationBlockEntity.MAX_ENERGY && quill.getDamageValue() == 1, "quill wore out on a full bench");
		ItemStack hammer = new ItemStack(hammer());
		Direction before = helper.getBlockState(POS).getValue(StationBlock.FACING);
		hammer.onItemUseFirst(useOn(helper, player, hammer));
		check(helper, helper.getBlockState(POS).getValue(StationBlock.FACING) == before.getClockWise(), "hammer did not rotate the bench");
		check(helper, ((ResearchStationBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(POS))).researcher() != null, "rotating lost the book");
		helper.setBlock(POS, Blocks.OAK_DOOR);
		hammer.onItemUseFirst(useOn(helper, player, hammer));
		check(helper, helper.getBlockState(POS).equals(Blocks.OAK_DOOR.defaultBlockState()), "hammer turned half a door");
		helper.succeed();
	}

	@GameTest(template = ARENA)
	public static void stableIds(GameTestHelper helper) {
		List<String> missing = new ArrayList<>();
		for (String name : ("engineering_station research_station research_book steel_ingot wooden_hammer stone_hammer iron_hammer gold_hammer diamond_hammer "
				+ "wooden_quill stone_quill iron_quill gold_quill diamond_quill").split(" ")) {
			if (!BuiltInRegistries.ITEM.containsKey(id(name))) {
				missing.add(name);
			}
		}
		for (String name : "ancientwarfareautomation:crop_farm ancientwarfareautomation:tree_farm ancientwarfareautomation:fruit_farm ancientwarfareautomation:worksite_upgrade ancientwarfarenpc:work_order".split(" ")) {
			if (!BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(name))) {
				missing.add(name);
			}
		}
		check(helper, missing.isEmpty(), "1.12 item IDs missing: " + missing);
		Block bench = AWCoreRegistries.RESEARCH_STATION.get();
		check(helper, BuiltInRegistries.BLOCK.getKey(bench).equals(id("research_station")), "block ID changed");
		helper.succeed();
	}

	/** Every recipe of ours for the usual crafting table gives what it says, and no other recipe is in its way. */
	@GameTest(template = ARENA)
	public static void plainRecipesGiveTheirOwnThing(GameTestHelper helper) {
		var manager = helper.getLevel().getRecipeManager();
		int seen = 0;
		for (var holder : manager.getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING)) {
			if (!holder.id().getNamespace().equals("ancientwarfare") || !(holder.value() instanceof net.minecraft.world.item.crafting.ShapedRecipe shaped)) {
				continue;
			}
			List<ItemStack> grid = new java.util.ArrayList<>();
			for (var ingredient : shaped.getIngredients()) {
				check(helper, ingredient.isEmpty() || ingredient.getItems().length > 0, holder.id() + " needs something that does not exist");
				grid.add(ingredient.isEmpty() ? ItemStack.EMPTY : ingredient.getItems()[0].copy());
			}
			var input = net.minecraft.world.item.crafting.CraftingInput.of(shaped.getWidth(), shaped.getHeight(), grid);
			var found = manager.getRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, helper.getLevel());
			// other mods may use the same things; then one chooses at the engineering bench
			check(helper, found.stream().anyMatch(r -> r.id().equals(holder.id())) && found.stream().filter(r -> r.id().getNamespace().equals("ancientwarfare") || r.id().getNamespace().equals("minecraft")).count() == 1, holder.id() + " is one of " + found.stream().map(r -> r.id().toString()).toList());
			ItemStack made = shaped.assemble(input, helper.getLevel().registryAccess());
			check(helper, !made.isEmpty(), holder.id() + " gives nothing");
			if (holder.id().getPath().startsWith("structure/totem") || holder.id().getPath().startsWith("structure/fire_pit") || holder.id().getPath().startsWith("structure/coin")) {
				check(helper, made.has(net.minecraft.core.component.DataComponents.BLOCK_STATE), holder.id() + " has no look");
			}
			seen++;
		}
		check(helper, seen >= 26, "only " + seen + " plain recipes");
		for (String tier : List.of("wooden", "stone", "iron", "golden", "diamond")) {
			for (String kind : List.of("spear", "lance", "halberd")) {
				check(helper, manager.byKey(id("npc/" + tier + "_" + kind)).isPresent(), "no " + tier + " " + kind);
			}
		}
		helper.succeed();
	}

	/** A note teaches its goal without what comes before it; the second one helps with what is being researched, and is kept where nothing is. */
	@GameTest(template = ARENA)
	public static void notesTeach(GameTestHelper helper) {
		FakePlayer player = player(helper);
		var server = helper.getLevel().getServer();
		ResearchData data = ResearchData.get(server);
		ResourceLocation trade = id("trade");
		ItemStack notes = net.shadowmage.ancientwarfare.core.item.ResearchNoteItem.of(trade).copyWithCount(4);
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, notes);
		notes.use(helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
		check(helper, data.entry(player.getUUID()).completed().equals(java.util.Set.of(trade)) && notes.getCount() == 3, "learned " + data.entry(player.getUUID()).completed() + ", left " + notes);
		notes.use(helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
		check(helper, notes.getCount() == 3, "a note is used up for nothing");
		data.start(server, player.getUUID(), INVENTION);
		int quarter = ResearchGoals.all().get(trade).time() / 4;
		int time = ResearchGoals.all().get(INVENTION).time();
		notes.use(helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
		boolean done = quarter >= time;
		check(helper, notes.getCount() == 2 && (done ? data.entry(player.getUUID()).completed().contains(INVENTION) : data.entry(player.getUUID()).progress() == quarter), "a quarter of its time: " + data.entry(player.getUUID()).progress());
		data.setProgress(player.getUUID(), Math.max(0, time - quarter));
		if (!done) {
			notes.use(helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
			check(helper, data.entry(player.getUUID()).completed().contains(INVENTION) && data.entry(player.getUUID()).current() == null, "the last quarter does not finish it");
		}
		var at = new net.minecraft.world.level.storage.loot.LootParams.Builder(helper.getLevel()).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, player.position())
				.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
		for (int i = 0; i < 20; i++) {
			for (ItemStack found : server.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, id("chests/research_note"))).getRandomItems(at)) {
				ResourceLocation goal = found.get(net.shadowmage.ancientwarfare.core.init.AWComponents.RESEARCH);
				check(helper, found.is(AWCoreRegistries.RESEARCH_NOTE.get()) && goal != null && ResearchGoals.all().containsKey(goal), "a note about " + goal + " in a chest");
			}
		}
		helper.succeed();
	}

	/** The manual comes with the first thing of ours that somebody makes, and only once. */
	@GameTest(template = ARENA)
	public static void firstCraftBringsTheManual(GameTestHelper helper) {
		FakePlayer player = player(helper);
		java.util.function.IntSupplier manuals = () -> helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(1.0D), e -> e.getItem().is(AWCoreRegistries.MANUAL.get())).size();
		var nothing = new net.minecraft.world.SimpleContainer(9);
		net.neoforged.neoforge.event.EventHooks.firePlayerCraftingEvent(player, new ItemStack(Items.STICK), nothing);
		net.neoforged.neoforge.event.EventHooks.firePlayerCraftingEvent(player, new ItemStack(AWCoreRegistries.MANUAL.get()), nothing);
		check(helper, manuals.getAsInt() == 0, "a manual for sticks, or for a manual");
		net.neoforged.neoforge.event.EventHooks.firePlayerCraftingEvent(player, new ItemStack(hammer()), nothing);
		net.neoforged.neoforge.event.EventHooks.firePlayerCraftingEvent(player, new ItemStack(hammer()), nothing);
		check(helper, manuals.getAsInt() == 1, manuals.getAsInt() + " manuals for two hammers");
		helper.succeed();
	}

	/** Two recipes make earth of the same two things and one makes stone: two choices, kept when saved and when the grid changes. */
	@GameTest(template = ARENA)
	public static void recipeCanBeChosen(GameTestHelper helper) {
		FakePlayer player = player(helper);
		EngineeringStationMenu menu = openBench(helper, player, false);
		menu.station.matrix.setStackInSlot(0, new ItemStack(Items.BEDROCK, 3));
		check(helper, result(menu).isEmpty() && menu.choices() == 0 && !menu.clickMenuButton(player, EngineeringStationMenu.NEXT), "a choice without a recipe");
		menu.station.matrix.setStackInSlot(4, new ItemStack(Items.BARRIER, 3));
		Item first = result(menu).getItem();
		Item second = first == Items.DIRT ? Items.STONE : Items.DIRT;
		check(helper, menu.choices() == 2 && (first == Items.DIRT || first == Items.STONE), menu.choices() + " choices, first " + first);
		check(helper, menu.clickMenuButton(player, EngineeringStationMenu.NEXT) && result(menu).is(second), "next: " + result(menu));
		check(helper, !menu.clickMenuButton(player, 9) && result(menu).is(second), "an unknown button");
		CompoundTag saved = menu.station.saveWithoutMetadata(helper.getLevel().registryAccess());
		menu.clicked(EngineeringStationMenu.RESULT, 0, ClickType.PICKUP, player);
		check(helper, menu.getCarried().is(second) && result(menu).is(second) && menu.station.matrix.getStackInSlot(0).getCount() == 2, "made " + menu.getCarried());
		check(helper, menu.clickMenuButton(player, EngineeringStationMenu.NEXT) && result(menu).is(first), "round");
		check(helper, menu.clickMenuButton(player, EngineeringStationMenu.PREVIOUS) && result(menu).is(second), "back");
		check(helper, menu.clickMenuButton(player, EngineeringStationMenu.NEXT) && result(menu).is(first), "first again");
		menu.station.loadWithComponents(saved, helper.getLevel().registryAccess());
		EngineeringStationMenu again = new EngineeringStationMenu(8, player.getInventory(), menu.station);
		check(helper, result(again).is(second), "the choice is not saved");
		// with something else on the grid the choice does not matter
		menu.station.matrix.setStackInSlot(4, ItemStack.EMPTY);
		menu.station.matrix.setStackInSlot(0, new ItemStack(Items.OAK_LOG));
		check(helper, result(again).is(Items.OAK_PLANKS) && again.choices() == 1 && !again.clickMenuButton(player, EngineeringStationMenu.NEXT), "the choice stays where it does not fit: " + result(again));
		helper.succeed();
	}

	/** A packet is written later than it is sent, by another thread. What changes in between must not get into it. Once it threw the player out. */
	@GameTest(template = ARENA)
	public static void researchIsSentAsItWas(GameTestHelper helper) {
		UUID id = UUID.randomUUID();
		ResearchEntry entry = new ResearchEntry();
		entry.queue().add(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ancientwarfare", "invention"));
		var packet = net.shadowmage.ancientwarfare.core.network.AWNetwork.Entry.of(id, entry);
		entry.queue().add(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ancientwarfare", "farming"));
		entry.completed().add(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ancientwarfare", "command"));
		var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess(), net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
		net.shadowmage.ancientwarfare.core.network.AWNetwork.Entry.CODEC.encode(buf, packet);
		ResearchEntry read = ResearchEntry.load(net.shadowmage.ancientwarfare.core.network.AWNetwork.Entry.CODEC.decode(buf).entry());
		buf.release();
		check(helper, read.queue().equals(java.util.List.of(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ancientwarfare", "invention"))) && read.completed().isEmpty(), "sent " + read.queue() + ", " + read.completed());
		helper.succeed();
	}
}
