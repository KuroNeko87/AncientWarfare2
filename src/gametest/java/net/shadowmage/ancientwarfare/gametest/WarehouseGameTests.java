package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.shadowmage.ancientwarfare.automation.warehouse.AutoCraftingBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.Filter;
import net.shadowmage.ancientwarfare.automation.warehouse.FilteredMenu;
import net.shadowmage.ancientwarfare.automation.warehouse.InterfaceBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.PartBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.StockMenu;
import net.shadowmage.ancientwarfare.automation.warehouse.StockSignBlock;
import net.shadowmage.ancientwarfare.automation.warehouse.StockSignBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.StorageBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.Storages;
import net.shadowmage.ancientwarfare.automation.warehouse.WarehouseBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.WarehouseCraftingBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.WarehouseCraftingMenu;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.item.ResearchBookItem;
import net.shadowmage.ancientwarfare.core.menu.CraftingMenu;
import net.shadowmage.ancientwarfare.core.research.ResearchData;

import java.util.UUID;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;

/** Whatever happens to a warehouse, there is as much as before. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class WarehouseGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final BlockPos CONTROL = new BlockPos(4, 1, 2);

	/** Its area: x 0 to 6, z 3 to 6, four high. */
	private static WarehouseBlockEntity warehouse(GameTestHelper h, Owner owner) {
		h.setBlock(CONTROL, Storages.WAREHOUSE.get());
		WarehouseBlockEntity site = (WarehouseBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(CONTROL));
		site.begin(owner, Direction.SOUTH);
		return site;
	}

	@SuppressWarnings("unchecked")
	private static <T extends BlockEntity> T put(GameTestHelper h, int x, int y, int z, Block block) {
		h.setBlock(new BlockPos(x, y, z), block);
		return (T) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(x, y, z)));
	}

	private static void filter(PartBlockEntity part, Filter filter) {
		part.filters().add(filter);
		CompoundTag tag = part.saveWithoutMetadata(part.getLevel().registryAccess());
		part.loadWithComponents(tag, part.getLevel().registryAccess()); // also shows that filters are saved
	}

	private static ServerPlayer player(GameTestHelper h) {
		return new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(UUID.randomUUID(), "offlineClerk"));
	}

	private static Filter keep(Item item, int amount) {
		return Filter.empty(0).with(new ItemStack(item)).with(amount);
	}

	private static int lying(GameTestHelper h, Item item) {
		return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(16.0D), e -> e.getItem().is(item) && h.getBounds().inflate(1.0D).contains(e.position())).stream().mapToInt(e -> e.getItem().getCount()).sum();
	}

	/** Small and large, one of them only for wheat; full; one of them broken, then the control block. */
	@GameTest(template = EMPTY, timeoutTicks = 200)
	public static void warehousesCountEverythingOnce(GameTestHelper h) {
		WarehouseBlockEntity site = warehouse(h, HiredGameTests.absent());
		StorageBlockEntity small = put(h, 1, 1, 4, Storages.SMALL.get());
		StorageBlockEntity large = put(h, 2, 4, 6, Storages.LARGE.get());
		StorageBlockEntity outside = put(h, 9, 1, 4, Storages.SMALL.get());
		filter(small, keep(Items.WHEAT, 0));
		check(site.most() == 576 + 1728, "room for " + site.most());
		ItemStack named = new ItemStack(Items.STONE);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Rosetta"));
		check(site.insert(new ItemStack(Items.WHEAT), 600, false) == 600 && small.count(new ItemStack(Items.WHEAT)) == 576 && large.count(new ItemStack(Items.WHEAT)) == 24, "wheat goes first where it belongs");
		check(site.insert(new ItemStack(Items.STONE), 1000, false) == 1000 && small.count(new ItemStack(Items.STONE)) == 0, "stone among the wheat");
		check(site.insert(named, 5, false) == 5 && site.count(new ItemStack(Items.STONE)) == 1000 && site.count(named) == 5, "a named stone counts as any stone");
		check(site.insert(new ItemStack(Items.DIRT), 5000, true) == 1728 - 1029 && site.insert(new ItemStack(Items.DIRT), 5000, false) == 1728 - 1029 && site.stored() == site.most() && site.insert(new ItemStack(Items.DIRT), 1, false) == 0, "more than there is room for: " + site.stored());
		check(site.extract(new ItemStack(Items.WHEAT), 590) == 590 && site.extract(new ItemStack(Items.WHEAT), 64) == 10 && site.extract(new ItemStack(Items.WHEAT), 1) == 0, "more came out than was there");
		check(outside.stored() == 0 && site.all().size() == 3, "kinds: " + site.all());
		CompoundTag saved = large.saveWithFullMetadata(h.getLevel().registryAccess());
		CompoundTag strange = new CompoundTag();
		strange.put("item", new CompoundTag());
		strange.getCompound("item").putString("id", "gonemod:thing");
		strange.putInt("amount", 7);
		saved.getList("things", Tag.TAG_COMPOUND).add(strange);
		StorageBlockEntity copy = (StorageBlockEntity) BlockEntity.loadStatic(large.getBlockPos(), large.getBlockState(), saved, h.getLevel().registryAccess());
		check(copy.stored() == 1704 + 7 && copy.count(named) == 5, "loaded with " + copy.stored());
		ListTag again = copy.saveWithoutMetadata(h.getLevel().registryAccess()).getList("things", Tag.TAG_COMPOUND);
		check(again.stream().anyMatch(t -> ((CompoundTag) t).getCompound("item").getString("id").equals("gonemod:thing")), "things of a mod that is gone are thrown away: " + again);
		h.setBlock(new BlockPos(2, 4, 6), Blocks.AIR);
		check(lying(h, Items.STONE) == 1005 && lying(h, Items.DIRT) == 1728 - 1029 && site.stored() == 0 && site.most() == 576, "after breaking: " + lying(h, Items.STONE) + " stone lie there, " + site.stored() + " are counted");
		site.insert(new ItemStack(Items.WHEAT), 100, false);
		h.setBlock(CONTROL, Blocks.AIR);
		check(small.count(new ItemStack(Items.WHEAT)) == 100 && small.warehouse() == null, "without control block the storage lost something");
		WarehouseBlockEntity other = warehouse(h, HiredGameTests.absent());
		check(other.count(new ItemStack(Items.WHEAT)) == 100, "a new control block finds nothing");
		h.succeed();
	}

	/** A stranger's warehouse over the same place gets nothing; blocks of nobody belong to whoever builds one. */
	@GameTest(template = EMPTY)
	public static void warehousesLeaveStrangersThings(GameTestHelper h) {
		StorageBlockEntity storage = put(h, 1, 1, 4, Storages.SMALL.get());
		storage.insert(new ItemStack(Items.DIAMOND), 50, false);
		Owner theirs = HiredGameTests.absent();
		CompoundTag tag = storage.saveWithoutMetadata(h.getLevel().registryAccess());
		Owner.write(tag, theirs);
		storage.loadWithComponents(tag, h.getLevel().registryAccess());
		WarehouseBlockEntity site = warehouse(h, HiredGameTests.absent());
		check(site.most() == 0 && site.count(new ItemStack(Items.DIAMOND)) == 0, "a stranger can empty it");
		h.setBlock(CONTROL, Blocks.AIR);
		check(warehouse(h, theirs).count(new ItemStack(Items.DIAMOND)) == 50, "its owner cannot use it");
		h.succeed();
	}

	/** Hoppers bring wheat, people carry it in; a filter keeps ten bread for a hopper below. Everything is counted in each tick. */
	@GameTest(template = EMPTY, timeoutTicks = 400)
	public static void interfacesAreFilledAndEmptied(GameTestHelper h) {
		WarehouseBlockEntity site = warehouse(h, HiredGameTests.absent());
		StorageBlockEntity storage = put(h, 1, 1, 4, Storages.SMALL.get());
		storage.insert(new ItemStack(Items.BREAD), 40, false);
		InterfaceBlockEntity in = put(h, 5, 2, 4, Storages.INTERFACE.get());
		InterfaceBlockEntity out = put(h, 3, 2, 5, Storages.INTERFACE.get());
		filter(out, keep(Items.BREAD, 10));
		filter(out, keep(Items.APPLE, 10));
		HopperBlockEntity above = put(h, 5, 3, 4, Blocks.HOPPER);
		above.setItem(0, new ItemStack(Items.WHEAT, 30));
		HopperBlockEntity below = put(h, 3, 1, 5, Blocks.HOPPER);
		h.setBlock(new BlockPos(3, 1, 5), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
		h.onEachTick(() -> {
			HopperBlockEntity under = (HopperBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(3, 1, 5)));
			int bread = site.count(new ItemStack(Items.BREAD)) + sum(out.places, Items.BREAD) + sum(in.places, Items.BREAD) + under.countItem(Items.BREAD);
			int wheat = site.count(new ItemStack(Items.WHEAT)) + sum(in.places, Items.WHEAT) + sum(out.places, Items.WHEAT) + above.countItem(Items.WHEAT);
			check(bread == 40 && wheat == 30, bread + " bread and " + wheat + " wheat in tick " + h.getTick());
		});
		h.runAtTickTime(20, () -> check(site.count(new ItemStack(Items.BREAD)) == 40, "works without energy"));
		h.runAtTickTime(21, () -> site.addEnergyFromWorker(3.0D));
		h.runAtTickTime(200, () -> site.addEnergyFromWorker(3.0D));
		h.runAtTickTime(390, () -> {
			HopperBlockEntity under = (HopperBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(3, 1, 5)));
			check(site.count(new ItemStack(Items.WHEAT)) > 0 && sum(out.places, Items.BREAD) <= 10 && under.countItem(Items.BREAD) > 0, "wheat inside: " + site.count(new ItemStack(Items.WHEAT)) + ", bread in the hopper: " + under.countItem(Items.BREAD));
			check(site.energy() < 300.0D - 25.0D, "for nothing: " + site.energy() + " left");
			h.succeed();
		});
	}

	private static int sum(IItemHandler in, Item item) {
		int n = 0;
		for (int i = 0; i < in.getSlots(); i++) {
			n += in.getStackInSlot(i).is(item) ? in.getStackInSlot(i).getCount() : 0;
		}
		return n;
	}

	/** Two windows, one stack. */
	@GameTest(template = EMPTY)
	public static void twoPlayersCannotTakeTheSame(GameTestHelper h) {
		ServerPlayer[] both = {player(h), player(h)};
		StorageBlockEntity storage = put(h, 1, 1, 4, Storages.SMALL.get());
		storage.insert(new ItemStack(Items.DIAMOND), 65, false);
		StockMenu[] menus = new StockMenu[2];
		for (int i = 0; i < 2; i++) {
			both[i].moveTo(h.absolutePos(new BlockPos(2, 1, 4)).getCenter());
			menus[i] = (StockMenu) storage.createMenu(1, both[i].getInventory(), both[i]);
			menus[i].broadcastChanges();
		}
		int number = menus[0].entries().iterator().next().number();
		menus[0].click(number, false, false);
		menus[1].click(number, false, false);
		check(menus[0].getCarried().getCount() == 64 && menus[1].getCarried().getCount() == 1 && storage.stored() == 0, "taken: " + menus[0].getCarried() + " and " + menus[1].getCarried());
		menus[1].click(number, false, false); // goes back in
		menus[1].click(number, true, false);
		check(menus[1].getCarried().isEmpty() && both[1].getInventory().countItem(Items.DIAMOND) == 1, "with shift it goes to the inventory");
		menus[0].click(-1, false, false);
		menus[0].broadcastChanges();
		menus[0].click(number, false, true);
		check(menus[0].getCarried().getCount() == 32 && storage.stored() == 32, "half a stack: " + menus[0].getCarried());
		menus[0].click(number, true, true);
		check(menus[0].getCarried().getCount() == 33, "one more");
		menus[0].click(12345, true, false);
		menus[0].change(FilteredMenu.Request.ADD, 0, 0);
		menus[0].change(FilteredMenu.Request.ITEM, 0, 0);
		menus[0].change(FilteredMenu.Request.ITEM, 99, 0);
		check(storage.filters().size() == 1 && storage.filters().get(0).item().is(Items.DIAMOND) && menus[0].getCarried().getCount() == 33, "a filter needs the thing only to look at");
		both[0].moveTo(h.absolutePos(new BlockPos(14, 1, 14)).getCenter());
		menus[0].click(number, true, false);
		check(storage.stored() == 31, "taken from far away");
		h.succeed();
	}

	/** The viewer beside the warehouse, the linker far away with its signal. */
	@GameTest(template = EMPTY, timeoutTicks = 150)
	public static void signsTellHowManyThereAre(GameTestHelper h) {
		WarehouseBlockEntity site = warehouse(h, HiredGameTests.absent());
		StorageBlockEntity storage = put(h, 1, 1, 4, Storages.SMALL.get());
		StockSignBlockEntity viewer = put(h, 7, 2, 4, Storages.VIEWER.get());
		filter(viewer, keep(Items.WHEAT, 0));
		StockSignBlockEntity linker = put(h, 12, 1, 12, Storages.LINKER.get());
		CompoundTag tag = linker.saveWithoutMetadata(h.getLevel().registryAccess());
		tag.put("warehouse", net.minecraft.nbt.NbtUtils.writeBlockPos(site.getBlockPos()));
		linker.loadWithComponents(tag, h.getLevel().registryAccess());
		filter(linker, keep(Items.WHEAT, 100).with(Filter.Sign.MORE));
		BlockPos lamp = new BlockPos(12, 1, 11);
		h.setBlock(lamp, Blocks.REDSTONE_LAMP);
		storage.insert(new ItemStack(Items.WHEAT), 100, false);
		site.addEnergyFromWorker(1.0D);
		h.runAtTickTime(30, () -> {
			check(viewer.filters().get(0).seen() == 100 && linker.filters().get(0).seen() == 100, "viewer " + viewer.filters() + ", linker " + linker.filters());
			check(!h.getBlockState(new BlockPos(12, 1, 12)).getValue(StockSignBlock.LIT), "100 is not more than 100");
			storage.insert(new ItemStack(Items.WHEAT), 1, false);
		});
		h.runAtTickTime(60, () -> {
			check(h.getBlockState(new BlockPos(12, 1, 12)).getValue(StockSignBlock.LIT) && h.getBlockState(lamp).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT), "no signal at 101");
			h.setBlock(CONTROL, Blocks.AIR);
		});
		h.runAtTickTime(90, () -> {
			check(viewer.filters().get(0).seen() == 0 && !h.getBlockState(new BlockPos(12, 1, 12)).getValue(StockSignBlock.LIT), "still counts a warehouse that is gone");
			h.succeed();
		});
	}

	/** Cake: three milk buckets come back. Not enough, then enough, then no room. */
	@GameTest(template = EMPTY)
	public static void craftingUsesTheWarehouse(GameTestHelper h) {
		ServerPlayer player = player(h);
		player.moveTo(h.absolutePos(new BlockPos(3, 1, 1)).getCenter());
		WarehouseBlockEntity site = warehouse(h, Owner.of(player));
		StorageBlockEntity storage = put(h, 1, 1, 4, Storages.SMALL.get());
		WarehouseCraftingBlockEntity table = put(h, 4, 2, 2, Storages.CRAFTING.get());
		Item[] cake = {Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT};
		for (Item i : cake) {
			site.insert(new ItemStack(i), i == Items.MILK_BUCKET ? 2 : 1, false); // 6 milk, 2 sugar, 1 egg, 3 wheat
		}
		var menu = (WarehouseCraftingMenu) table.createMenu(1, player.getInventory(), player);
		player.containerMenu = menu;
		var id = net.minecraft.resources.ResourceLocation.withDefaultNamespace("cake");
		check(menu.transferRecipe(player, id) == CraftingMenu.TransferResult.DONE && site.stored() == 3, "laid out, " + site.stored() + " left");
		check(menu.transferRecipe(player, id) == CraftingMenu.TransferResult.DONE && site.stored() == 3, "laid out again: " + site.stored());
		menu.broadcastChanges();
		check(menu.getSlot(CraftingMenu.RESULT).getItem().is(Items.CAKE), "no cake");
		menu.clicked(CraftingMenu.RESULT, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, player);
		int buckets = site.count(new ItemStack(Items.BUCKET)) + sum(table.matrix, Items.BUCKET) + player.getInventory().countItem(Items.BUCKET);
		int milk = site.count(new ItemStack(Items.MILK_BUCKET)) + sum(table.matrix, Items.MILK_BUCKET);
		check(player.getInventory().countItem(Items.CAKE) == 1 && buckets == 3 && milk == 3, "cakes " + player.getInventory().countItem(Items.CAKE) + ", buckets " + buckets + ", milk " + milk);
		check(menu.transferRecipe(player, id) == CraftingMenu.TransferResult.MISSING_ITEMS, "a cake without eggs");
		h.setBlock(CONTROL, Blocks.AIR);
		check(menu.stillValid(player) && menu.transferRecipe(player, id) == CraftingMenu.TransferResult.MISSING_ITEMS, "crafts from a warehouse that is gone");
		h.succeed();
	}

	/** By people, by hand, with something else that the recipe takes, with research, and never more than fits. */
	@GameTest(template = EMPTY, timeoutTicks = 300)
	public static void automaticCrafting(GameTestHelper h) {
		AutoCraftingBlockEntity site = put(h, 4, 1, 4, Storages.AUTO_CRAFTING.get());
		site.begin(HiredGameTests.absent(), Direction.SOUTH);
		IItemHandler top = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, site.getBlockPos(), Direction.UP);
		IItemHandler bottom = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, site.getBlockPos(), Direction.DOWN);
		check(bottom.insertItem(0, new ItemStack(Items.STICK), false).getCount() == 1, "products can be put in");
		site.matrix.setStackInSlot(4, new ItemStack(Items.OAK_PLANKS));
		site.matrix.setStackInSlot(7, new ItemStack(Items.OAK_PLANKS));
		ItemHandlerHelper.insertItemStacked(top, new ItemStack(Items.OAK_PLANKS, 3), false);
		ItemHandlerHelper.insertItemStacked(top, new ItemStack(Items.BIRCH_PLANKS, 2), false);
		h.runAtTickTime(30, () -> {
			check(sum(site.products, Items.STICK) == 0, "works for nothing");
			site.addEnergyFromWorker(3.0D);
		});
		h.runAtTickTime(100, () -> {
			check(sum(site.products, Items.STICK) == 8 && sum(site.resources, Items.OAK_PLANKS) == 0 && sum(site.resources, Items.BIRCH_PLANKS) == 1 && sum(site.matrix, Items.OAK_PLANKS) == 2, sum(site.products, Items.STICK) + " sticks, " + sum(site.resources, Items.BIRCH_PLANKS) + " birch left");
			check(site.energy() == 50.0D, "two times cost " + (150.0D - site.energy()));
			for (int i = 0; i < 9; i++) {
				site.products.setStackInSlot(i, new ItemStack(Items.DIRT, 64));
			}
			ItemHandlerHelper.insertItemStacked(top, new ItemStack(Items.OAK_PLANKS, 5), false);
			check(!site.craft(h.getLevel()) && sum(site.resources, Items.OAK_PLANKS) == 5, "crafted without room");
			// cake: the buckets stay
			for (int i = 0; i < 9; i++) {
				site.products.setStackInSlot(i, ItemStack.EMPTY);
				site.matrix.setStackInSlot(i, new ItemStack(i < 3 ? Items.MILK_BUCKET : i == 4 ? Items.EGG : i < 6 ? Items.SUGAR : Items.WHEAT));
			}
			for (int i = 0; i < 18; i++) {
				site.resources.setStackInSlot(i, i < 3 ? new ItemStack(Items.MILK_BUCKET) : i == 3 ? new ItemStack(Items.EGG) : i == 4 ? new ItemStack(Items.SUGAR, 2) : i == 5 ? new ItemStack(Items.WHEAT, 3) : ItemStack.EMPTY);
			}
			check(site.craft(h.getLevel()) && sum(site.products, Items.CAKE) == 1 && sum(site.products, Items.BUCKET) == 3 && sum(site.resources, Items.MILK_BUCKET) == 0 && sum(site.matrix, Items.MILK_BUCKET) == 3, "cake: " + sum(site.products, Items.BUCKET) + " buckets");
			check(!site.craft(h.getLevel()), "a second cake from nothing");
			// a gated recipe
			for (int i = 0; i < 9; i++) {
				site.matrix.setStackInSlot(i, ItemStack.EMPTY);
				site.products.setStackInSlot(i, ItemStack.EMPTY);
			}
			Item shaft = item("wooden_shaft");
			Item gear = item("wooden_gear");
			site.matrix.setStackInSlot(1, new ItemStack(shaft));
			site.matrix.setStackInSlot(4, new ItemStack(shaft));
			site.matrix.setStackInSlot(7, new ItemStack(gear));
			site.resources.setStackInSlot(0, new ItemStack(shaft, 4));
			site.resources.setStackInSlot(1, new ItemStack(gear, 2));
			check(!site.craft(h.getLevel()), "crafts without research");
			UUID who = UUID.randomUUID();
			ItemStack book = new ItemStack(AWCoreRegistries.RESEARCH_BOOK.get());
			ResearchBookItem.bind(book, new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(who, "offlineScholar")));
			site.book.setStackInSlot(0, book);
			check(!site.craft(h.getLevel()), "a book alone is no research");
			ResearchData.get(h.getLevel().getServer()).complete(h.getLevel().getServer(), who, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ancientwarfare", "the_wheel"));
			check(site.craft(h.getLevel()) && site.resources.getStackInSlot(0).getCount() == 2, "research does not help");
			h.setBlock(new BlockPos(4, 1, 4), Blocks.AIR);
			check(lying(h, shaft) == 4 && lying(h, gear) == 2 && lying(h, AWCoreRegistries.RESEARCH_BOOK.get()) == 1, "broken: " + lying(h, shaft) + " shafts, " + lying(h, gear) + " gears");
			h.succeed();
		});
	}

	private static Item item(String id) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ancientwarfare", id));
	}

	/** The choice between recipes that fit counts for the machine as well. */
	@GameTest(template = EMPTY)
	public static void automaticCraftingMakesWhatWasChosen(GameTestHelper h) {
		AutoCraftingBlockEntity site = put(h, 4, 1, 4, Storages.AUTO_CRAFTING.get());
		var player = EncounterGameTests.player(h, new BlockPos(3, 1, 3));
		site.begin(Owner.of(player), Direction.SOUTH);
		site.matrix.setStackInSlot(0, new ItemStack(Items.BEDROCK));
		site.matrix.setStackInSlot(1, new ItemStack(Items.BARRIER));
		site.resources.setStackInSlot(0, new ItemStack(Items.BEDROCK, 4));
		site.resources.setStackInSlot(1, new ItemStack(Items.BARRIER, 4));
		check(site.craft(h.getLevel()), "nothing made");
		boolean dirt = sum(site.products, Items.DIRT) == 1;
		var menu = site.createMenu(5, player.getInventory(), player);
		check(menu.clickMenuButton(player, CraftingMenu.NEXT) && site.craft(h.getLevel()) && sum(site.products, Items.DIRT) == 1 && sum(site.products, Items.STONE) == 2, "the other: " + sum(site.products, Items.DIRT) + " dirt, " + sum(site.products, Items.STONE) + " stone");
		var tag = site.saveWithoutMetadata(h.getLevel().registryAccess());
		check(menu.clickMenuButton(player, CraftingMenu.PREVIOUS), "back");
		site.loadWithComponents(tag, h.getLevel().registryAccess());
		check(site.craft(h.getLevel()) && sum(site.products, Items.DIRT) == (dirt ? 1 : 2) && sum(site.products, Items.STONE) == (dirt ? 4 : 2), "the choice is not saved");
		h.succeed();
	}
}
