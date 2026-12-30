package net.shadowmage.ancientwarfare.gametest;

import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.farm.CropFarmBlockEntity;
import net.shadowmage.ancientwarfare.automation.farm.Farming;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgradeItem;
import net.shadowmage.ancientwarfare.automation.site.Store;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlock;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteMenu;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.access.Relation;
import net.shadowmage.ancientwarfare.core.access.Verdict;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.item.OrderItem;
import net.shadowmage.ancientwarfare.npc.item.Orders;
import net.shadowmage.ancientwarfare.npc.menu.NpcMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.player;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.absent;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.hire;

/** Work sites and those who work there. The numbers B1 to B13 are those of docs/plans/M3b.md. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class WorkGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final String BATCH = HiredGameTests.BATCH;
	/** Its area begins one block farther south: x 0 to 6, z 3 to 6. */
	private static final BlockPos SITE = new BlockPos(4, 1, 2);

	private static CropFarmBlockEntity farm(GameTestHelper h, Owner owner, Block ground) {
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(8, 0, 8))) {
			h.setBlock(p, ground);
		}
		h.setBlock(SITE, AncientWarfareAutomation.CROP_FARM.get());
		CropFarmBlockEntity farm = (CropFarmBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(SITE));
		farm.begin(owner, Direction.SOUTH);
		check(farm.min().equals(h.absolutePos(new BlockPos(0, 1, 3))) && farm.max().equals(h.absolutePos(new BlockPos(6, 1, 6))), "the area is at " + farm.min() + " to " + farm.max());
		return farm;
	}

	/** One field only. */
	private static void only(GameTestHelper h, CropFarmBlockEntity farm, BlockPos field) {
		BlockPos p = h.absolutePos(field).subtract(farm.min());
		for (int z = 0; z < 4; z++) {
			for (int x = 0; x < 7; x++) {
				if (x != p.getX() || z != p.getZ()) {
					farm.turnField(z * 16 + x);
				}
			}
		}
	}

	static BlockState ripe(Block crop) {
		return ((CropBlock) crop).getStateForAge(((CropBlock) crop).getMaxAge());
	}

	static int count(ItemStackHandler in, Item item) {
		int n = 0;
		for (int i = 0; i < in.getSlots(); i++) {
			n += in.getStackInSlot(i).is(item) ? in.getStackInSlot(i).getCount() : 0;
		}
		return n;
	}

	private static HiredNpc farmer(GameTestHelper h, Owner owner, BlockPos at) {
		HiredNpc npc = hire(h, HiredKind.WORKER, owner, at);
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_HOE));
		npc.setFood(12000);
		return npc;
	}

	private static ItemStack order(GameTestHelper h, Orders.Turn turn, BlockPos... places) {
		ItemStack paper = new ItemStack(AncientWarfareNpc.WORK_ORDER.get());
		for (BlockPos p : places) {
			check(Orders.addPlace(paper, h.getLevel(), h.absolutePos(p)), "not written down");
		}
		Orders.Work work = Orders.Work.read(paper);
		new Orders.Work(work.dimension(), work.places(), turn, work.night()).write(paper);
		return paper;
	}

	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 400)
	public static void farmTillsPlantsAndHarvests(GameTestHelper h) {
		CropFarmBlockEntity farm = farm(h, absent(), Blocks.GRASS_BLOCK);
		farm.plants.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 40));
		farm.tools.setStackInSlot(0, new ItemStack(Items.BONE_MEAL, 64));
		BlockPos ripe = new BlockPos(2, 1, 4);
		h.setBlock(ripe.below(), Blocks.FARMLAND);
		h.setBlock(ripe, ripe(Blocks.WHEAT));
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.succeedWhen(() -> {
			int fields = 0;
			for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 1, 3), new BlockPos(6, 1, 6))) {
				fields += h.getBlockState(p).is(Blocks.WHEAT) && h.getBlockState(p.below()).is(Blocks.FARMLAND) ? 1 : 0;
			}
			h.assertTrue(fields == 28 && count(farm.main, Items.WHEAT) >= 1 && count(farm.tools, Items.BONE_MEAL) < 64, fields + " fields, " + count(farm.main, Items.WHEAT) + " wheat");
			check(h.getBlockState(new BlockPos(7, 0, 4)).is(Blocks.GRASS_BLOCK), "tilled outside the area");
		});
	}

	/** Without energy nothing happens; each action costs a fifth of a worker's delivery, and redstone stops everything. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 300)
	public static void workCostsEnergy(GameTestHelper h) {
		CropFarmBlockEntity farm = farm(h, absent(), Blocks.DIRT);
		java.util.Set<BlockPos> tilledOnce = new java.util.HashSet<>(); // dry ground may turn back into dirt at any time
		h.onEachTick(() -> BlockPos.betweenClosed(new BlockPos(0, 0, 3), new BlockPos(6, 0, 6)).forEach(p -> {
			if (h.getBlockState(p).is(Blocks.FARMLAND)) {
				tilledOnce.add(p.immutable());
			}
		}));
		h.runAtTickTime(60, () -> {
			check(h.getBlockState(new BlockPos(0, 0, 3)).is(Blocks.DIRT), "worked without energy");
			farm.addEnergyFromWorker(1.0D);
		});
		h.runAtTickTime(110, () -> {
			int tilled = tilledOnce.size();
			check(tilled == 5 && farm.energy() == 0.0D && farm.hasWork(), tilled + " fields for 50 units, " + farm.energy() + " left");
			h.setBlock(SITE.above(), Blocks.REDSTONE_WIRE);
			h.setBlock(SITE.north(), Blocks.STONE);
			h.setBlock(SITE.west(), Blocks.REPEATER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST).setValue(BlockStateProperties.POWERED, true).setValue(BlockStateProperties.LOCKED, true));
			for (int i = 0; i < 9; i++) {
				farm.addEnergyFromWorker(1.0D);
			}
			check(farm.energy() == 150.0D && !farm.hasWork(), "stores " + farm.energy());
		});
		h.runAtTickTime(200, h::succeed);
	}

	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 300)
	public static void nothingIsLostWithFullStores(GameTestHelper h) {
		CropFarmBlockEntity farm = farm(h, absent(), Blocks.FARMLAND);
		BlockPos field = new BlockPos(3, 1, 4);
		only(h, farm, field);
		h.setBlock(field, ripe(Blocks.CARROTS));
		for (int i = 0; i < farm.main.getSlots(); i++) {
			farm.main.setStackInSlot(i, new ItemStack(Items.STONE, 64));
		}
		for (int i = 0; i < 3; i++) {
			farm.plants.setStackInSlot(i, new ItemStack(Items.WHEAT_SEEDS, 64));
		}
		farm.addEnergyFromWorker(1.0D);
		h.runAtTickTime(100, () -> {
			check(h.getBlockState(field).equals(ripe(Blocks.CARROTS)) && farm.energy() == 50.0D, "B1: harvested without room, or paid for nothing");
			farm.plants.setStackInSlot(0, ItemStack.EMPTY);
		});
		h.runAtTickTime(200, () -> {
			check(h.getBlockState(field).is(Blocks.CARROTS) && h.getBlockState(field).getValue(CropBlock.AGE) < 7, "B2: not planted again: " + h.getBlockState(field));
			int carrots = count(farm.plants, Items.CARROT);
			check(carrots >= 1 && carrots <= 4 && farm.energy() == 40.0D, "B2: " + carrots + " carrots besides the planted one, energy " + farm.energy());
			h.succeed();
		});
	}

	/** Everything that is not simply wheat. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 500)
	public static void specialCrops(GameTestHelper h) {
		CropFarmBlockEntity farm = farm(h, absent(), Blocks.SAND);
		farm.main.setStackInSlot(0, ItemStack.EMPTY);
		h.setBlock(new BlockPos(1, 0, 3), Blocks.SAND);
		for (int y = 1; y <= 3; y++) {
			h.setBlock(new BlockPos(1, y, 3), Blocks.CACTUS);
		}
		h.setBlock(new BlockPos(3, 0, 4), Blocks.SOUL_SAND);
		h.setBlock(new BlockPos(3, 1, 4), Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));
		h.setBlock(new BlockPos(5, 0, 4), Blocks.SOUL_SAND);
		h.setBlock(new BlockPos(5, 1, 4), Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 2));
		h.setBlock(new BlockPos(5, 0, 6), Blocks.FARMLAND);
		h.setBlock(new BlockPos(5, 1, 6), Blocks.PUMPKIN_STEM.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7));
		h.setBlock(new BlockPos(5, 0, 7), Blocks.DIRT);
		h.setBlock(new BlockPos(5, 1, 7), Blocks.PUMPKIN); // beside the area, as fruit often lies
		h.setBlock(new BlockPos(1, 0, 6), Blocks.MYCELIUM);
		h.setBlock(new BlockPos(1, 1, 6), Blocks.RED_MUSHROOM);
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(300, () -> {
			check(h.getBlockState(new BlockPos(1, 1, 3)).is(Blocks.CACTUS) && h.getBlockState(new BlockPos(1, 2, 3)).isAir(), "the lowest cactus should stay alone");
			check(count(farm.plants, Items.CACTUS) + count(farm.main, Items.CACTUS) + planted(h, Blocks.CACTUS) == 3, "cactus lost or doubled: " + count(farm.plants, Items.CACTUS) + ", " + planted(h, Blocks.CACTUS));
			check(h.getBlockState(new BlockPos(3, 1, 4)).is(Blocks.NETHER_WART) && h.getBlockState(new BlockPos(3, 1, 4)).getValue(NetherWartBlock.AGE) < 3, "ripe wart not harvested, or not planted again");
			check(h.getBlockState(new BlockPos(5, 1, 4)).is(Blocks.NETHER_WART), "unripe wart harvested");
			check(h.getBlockState(new BlockPos(5, 1, 7)).isAir() && h.getBlockState(new BlockPos(5, 1, 6)).is(Blocks.PUMPKIN_STEM) && count(farm.main, Items.PUMPKIN) == 1, "pumpkin");
			check(h.getBlockState(new BlockPos(1, 1, 6)).isAir() && count(farm.main, Items.RED_MUSHROOM) == 1, "mushroom");
			h.succeed();
		});
	}

	private static int planted(GameTestHelper h, Block block) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 1, 3), new BlockPos(6, 1, 6))) {
			n += h.getBlockState(p).is(block) ? 1 : 0;
		}
		return n;
	}

	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 300)
	public static void strangersLandIsLeftAlone(GameTestHelper h) {
		Map<BlockPos, Verdict> land = HiredGameTests.LAND;
		CropFarmBlockEntity farm = farm(h, absent(), Blocks.DIRT);
		farm.plants.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 64));
		List<BlockPos> theirs = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 0, 3), new BlockPos(2, 1, 6))) {
			theirs.add(h.absolutePos(p));
			land.put(h.absolutePos(p), p.getX() == 1 ? Verdict.UNKNOWN : Verdict.DENY);
		}
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(200, () -> {
			for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 0, 3), new BlockPos(6, 0, 6))) {
				check(h.getBlockState(p).is(p.getX() <= 2 ? Blocks.DIRT : Blocks.FARMLAND), "B4: " + p + " is " + h.getBlockState(p));
			}
			theirs.forEach(land::remove);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void everythingComesOutOnce(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(5, 1, 1));
		CropFarmBlockEntity farm = farm(h, Owner.of(owner), Blocks.STONE);
		check(!farm.improve(SiteUpgrade.QUARRY_LARGE) && farm.widest() == 5 && farm.improve(SiteUpgrade.SIZE_MEDIUM) && !farm.improve(SiteUpgrade.SIZE_MEDIUM) && farm.widest() == 9, "B6: upgrades");
		ItemStack large = SiteUpgradeItem.of(SiteUpgrade.SIZE_LARGE);
		large.setCount(2);
		owner.setItemInHand(InteractionHand.MAIN_HAND, large);
		large.onItemUseFirst(new UseOnContext(owner, InteractionHand.MAIN_HAND, HiredGameTests.at(h, SITE)));
		check(farm.widest() == 16 && large.getCount() == 1 && HiredGameTests.lying(h, AncientWarfareAutomation.UPGRADE.get()) == 1 && !farm.improve(SiteUpgrade.SIZE_MEDIUM), "B6: the lesser one has to come out once and stay out");
		large.onItemUseFirst(new UseOnContext(owner, InteractionHand.MAIN_HAND, HiredGameTests.at(h, SITE)));
		check(large.getCount() == 1, "B6: used up for nothing");
		farm.main.setStackInSlot(3, new ItemStack(Items.WHEAT, 7));
		farm.tools.setStackInSlot(0, new ItemStack(Items.BONE_MEAL, 5));
		owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		owner.openMenu(farm, buf -> buf.writeBlockPos(farm.getBlockPos()));
		WorkSiteMenu menu = (WorkSiteMenu) owner.containerMenu;
		h.setBlock(SITE, Blocks.AIR);
		check(!menu.stillValid(owner), "B5: the window still works");
		menu.clicked(3, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, owner);
		check(HiredGameTests.lying(h, Items.WHEAT) + owner.getInventory().countItem(Items.WHEAT) == 7 && HiredGameTests.lying(h, Items.BONE_MEAL) == 5 && HiredGameTests.lying(h, AncientWarfareAutomation.UPGRADE.get()) == 2,
				"B5: " + HiredGameTests.lying(h, Items.WHEAT) + " wheat, " + HiredGameTests.lying(h, AncientWarfareAutomation.UPGRADE.get()) + " upgrades");
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void areaSidesAndSaving(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(5, 1, 1));
		ServerPlayer stranger = player(h, new BlockPos(3, 1, 1));
		CropFarmBlockEntity farm = farm(h, Owner.of(owner), Blocks.STONE);
		BlockPos min = farm.min();
		farm.move(Direction.NORTH);
		check(farm.min().equals(min), "the area went over the site");
		for (int i = 0; i < 20; i++) {
			farm.move(Direction.EAST);
		}
		check(farm.min().equals(min.offset(5, 0, 0)), "slides away from the site: " + farm.min());
		farm.move(Direction.NORTH);
		check(farm.min().equals(min.offset(5, 0, -1)), "cannot go around the corner");
		farm.resize(Direction.Axis.X, true);
		check(farm.max().getX() - farm.min().getX() == 6, "wider than allowed");
		farm.resize(Direction.Axis.X, false);
		farm.resize(Direction.Axis.Z, true);
		check(farm.max().getX() - farm.min().getX() == 5 && farm.max().getZ() - farm.min().getZ() == 4, "size " + farm.min() + farm.max());
		farm.turnField(17);
		farm.nextStore(Store.Side.REAR);
		// The front of the block looks north here.
		ServerLevel level = h.getLevel();
		check(level.getCapability(Capabilities.ItemHandler.BLOCK, farm.getBlockPos(), Direction.DOWN) == farm.main && level.getCapability(Capabilities.ItemHandler.BLOCK, farm.getBlockPos(), Direction.NORTH) == farm.plants
				&& level.getCapability(Capabilities.ItemHandler.BLOCK, farm.getBlockPos(), Direction.SOUTH) == farm.main && level.getCapability(Capabilities.ItemHandler.BLOCK, farm.getBlockPos(), Direction.EAST) == null, "sides");
		h.setBlock(SITE, h.getBlockState(SITE).setValue(WorkSiteBlock.FACING, Direction.EAST));
		check(level.getCapability(Capabilities.ItemHandler.BLOCK, farm.getBlockPos(), Direction.EAST) == farm.plants, "sides do not turn with the block");
		check(!farm.plants.insertItem(0, new ItemStack(Items.STONE), true).isEmpty() && farm.plants.insertItem(0, new ItemStack(Items.POTATO), true).isEmpty() && !farm.tools.insertItem(0, new ItemStack(Items.POTATO), true).isEmpty(), "takes anything");
		farm.addEnergyFromWorker(1.5D);
		farm.improve(SiteUpgrade.TOOL_QUALITY_1);
		farm.main.setStackInSlot(5, new ItemStack(Items.WHEAT, 9));
		CompoundTag saved = farm.saveWithoutMetadata(level.registryAccess());
		CropFarmBlockEntity read = new CropFarmBlockEntity(farm.getBlockPos().above(), farm.getBlockState());
		read.loadWithComponents(saved, level.registryAccess());
		check(read.min().equals(farm.min().above()) && read.max().equals(farm.max().above()) && !read.isOn(17) && read.isOn(16) && read.store(Store.Side.REAR) == Store.MAIN && read.energy() == 75.0D
				&& read.upgrades().equals(farm.upgrades()) && read.owner().equals(farm.owner()) && count(read.main, Items.WHEAT) == 9, "B8: saved " + saved);
		check(farm.mayUse(owner) && !farm.mayUse(stranger), "whose it is");
		stranger.openMenu(farm, buf -> buf.writeBlockPos(farm.getBlockPos()));
		((WorkSiteMenu) stranger.containerMenu).request(stranger, WorkSiteMenu.Request.FIELD, 17);
		check(!farm.isOn(17), "a stranger changes fields");
		farm.addEnergyFromPlayer(stranger);
		check(farm.energy() == 75.0D, "a stranger brings energy");
		h.succeed();
	}

	/** Two of them, without orders, and what they bring adds up. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 600)
	public static void workersFindTheirWork(GameTestHelper h) {
		Owner owner = absent();
		CropFarmBlockEntity farm = farm(h, owner, Blocks.DIRT);
		farm.plants.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 28));
		HiredNpc one = farmer(h, owner, new BlockPos(7, 1, 1));
		HiredNpc two = farmer(h, owner, new BlockPos(1, 1, 1));
		HiredNpc miner = farmer(h, owner, new BlockPos(7, 1, 8));
		miner.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_PICKAXE));
		HiredNpc stranger = farmer(h, absent(), new BlockPos(1, 1, 8));
		check(Math.abs(one.effectiveness() - 1.3D) < 0.001D, "an iron hoe makes " + one.effectiveness());
		h.succeedWhen(() -> {
			h.assertTrue(planted(h, Blocks.WHEAT) == 28, "B3: " + planted(h, Blocks.WHEAT) + " fields");
			check(count(farm.plants, Items.WHEAT_SEEDS) == 0, "B3: a seed was used twice");
			check(one.levels().level() + two.levels().level() >= 0 && one.portrait().contains("levelingStats") && two.portrait().contains("levelingStats"), "no experience from work");
			check(!miner.portrait().getCompound("levelingStats").toString().contains("miner") && !stranger.portrait().getCompound("levelingStats").toString().contains("farmer"), "somebody worked who should not");
		});
	}

	/** By order: in turn, by need, by time; and he stops without tool, food or order. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 900)
	public static void workOrdersAreFollowed(GameTestHelper h) {
		ServerPlayer player = player(h, new BlockPos(8, 1, 1));
		Owner owner = Owner.of(player);
		CropFarmBlockEntity farm = farm(h, owner, Blocks.STONE);
		BlockPos second = new BlockPos(7, 1, 7);
		h.setBlock(second, AncientWarfareAutomation.CROP_FARM.get());
		CropFarmBlockEntity other = (CropFarmBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(second));
		other.begin(owner, Direction.SOUTH);
		HiredNpc npc = farmer(h, owner, new BlockPos(6, 1, 1));
		// Handed over in the window.
		npc.interact(player, InteractionHand.MAIN_HAND);
		NpcMenu window = (NpcMenu) player.containerMenu;
		window.setCarried(order(h, Orders.Turn.ROUTE, SITE, second));
		window.clicked(6, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
		check(Orders.Work.read(npc.paper(HiredNpc.ORDERS)) != null && Orders.Work.read(npc.paper(HiredNpc.ORDERS)).places().size() == 2, "a worker does not take a work order");
		player.closeContainer();
		h.startSequence().thenWaitUntil(() -> h.assertTrue(farm.energy() == 150.0D && other.energy() == 150.0D, "energy " + farm.energy() + ", " + other.energy())).thenExecute(() -> {
			npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
			farm.addEnergyFromWorker(-3.0D);
			other.addEnergyFromWorker(-3.0D);
		}).thenExecuteAfter(150, () -> {
			check(farm.energy() == 0.0D && other.energy() == 0.0D, "B7: works with a stick");
			npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_HOE));
			npc.setFood(0);
		}).thenExecuteAfter(150, () -> {
			check(farm.energy() == 0.0D && other.energy() == 0.0D, "B7: works hungry");
			npc.setFood(12000);
			// A place that is gone does not hold him up.
			npc.setPaper(HiredNpc.ORDERS, order(h, Orders.Turn.NEED, new BlockPos(1, 1, 8), second));
		}).thenWaitUntil(() -> h.assertTrue(other.energy() > 0.0D, "does not go where he is needed")).thenSucceed();
	}

	/** Packed up, revived, sold: the order goes with the person, the right to work with the owner. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 600)
	public static void ordersGoWithThePerson(GameTestHelper h) {
		Owner owner = absent();
		CropFarmBlockEntity farm = farm(h, owner, Blocks.STONE);
		HiredNpc first = farmer(h, owner, new BlockPos(6, 1, 1));
		first.setPaper(HiredNpc.ORDERS, order(h, Orders.Turn.ROUTE, SITE));
		HiredNpc back = net.shadowmage.ancientwarfare.npc.item.NpcContractItem.hire(h.getLevel(), first.packUp(), h.absolutePos(new BlockPos(6, 1, 1)), owner);
		h.startSequence().thenWaitUntil(() -> h.assertTrue(farm.energy() > 0.0D, "B13: does not come back to work")).thenExecute(() -> {
			HiredNpc sold = net.shadowmage.ancientwarfare.npc.item.NpcContractItem.hire(h.getLevel(), back.packUp(), h.absolutePos(new BlockPos(6, 1, 1)), absent());
			check(sold.workSite(farm.getBlockPos()) == null, "B13: still works for the last owner");
			farm.addEnergyFromWorker(-3.0D);
			farm.addEnergyFromWorker(-3.0D);
		}).thenExecuteAfter(1, () -> {}).thenSucceed();
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void workOrdersAreWritten(GameTestHelper h) {
		ServerPlayer player = player(h, new BlockPos(5, 1, 1));
		farm(h, Owner.of(player), Blocks.STONE);
		ItemStack paper = new ItemStack(AncientWarfareNpc.WORK_ORDER.get());
		OrderItem item = (OrderItem) paper.getItem();
		player.setItemInHand(InteractionHand.MAIN_HAND, paper);
		paper.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, HiredGameTests.at(h, new BlockPos(0, 0, 0))));
		check(Orders.Work.read(paper).places().isEmpty(), "a stone is a place to work");
		for (int i = 0; i < 10; i++) {
			paper.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, HiredGameTests.at(h, SITE)));
		}
		check(Orders.Work.read(paper).places().size() == 8, "more than eight places");
		item.change(paper, OrderItem.Change.TURN, 0);
		item.change(paper, OrderItem.Change.SHIFT, 0);
		item.change(paper, OrderItem.Change.LONGER, 7);
		item.change(paper, OrderItem.Change.UP, 7);
		item.change(paper, OrderItem.Change.REMOVE, 0);
		item.change(paper, OrderItem.Change.REMOVE, 99);
		Orders.Work work = Orders.Work.read(ItemStack.parseOptional(h.getLevel().registryAccess(), (CompoundTag) paper.save(h.getLevel().registryAccess())));
		check(work.night() && work.turn() == Orders.Turn.TIMED && work.places().size() == 7 && work.places().get(5).ticks() == 2400, "order " + work);
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void farmingFilesAreChecked(GameTestHelper h) {
		List<String> errors = new ArrayList<>();
		ICondition.IContext none = ICondition.IContext.EMPTY;
		Map<ResourceLocation, com.google.gson.JsonElement> files = new java.util.HashMap<>();
		Map.of("ok", "{\"kind\":\"tall\",\"block\":\"#minecraft:crops\",\"height\":2}", "off", "{\"neoforge:conditions\":[{\"type\":\"neoforge:false\"}],\"kind\":\"soil\",\"block\":\"minecraft:gravel\"}", "kind", "{\"kind\":\"x\",\"block\":\"minecraft:dirt\"}",
				"block", "{\"kind\":\"soil\",\"block\":\"nomod:dirt\"}", "key", "{\"kind\":\"soil\",\"block\":\"minecraft:dirt\",\"hight\":2}", "height", "{\"kind\":\"tall\",\"block\":\"minecraft:dirt\"}", "ripe", "{\"kind\":\"fruit\",\"block\":\"minecraft:cocoa\",\"ripe\":{\"age\":\"9\"},\"picked\":{\"age\":\"0\"}}",
				"leaves", "{\"kind\":\"tree\",\"block\":\"minecraft:oak_log\"}")
				.forEach((k, v) -> files.put(ResourceLocation.fromNamespaceAndPath("t", k), JsonParser.parseString(v)));
		List<Farming.Entry> read = Farming.parse(files, none, errors);
		check(read.size() == 1 && read.get(0).height() == 2 && errors.size() == 6, read + " " + errors);
		check(Farming.crop(Blocks.SUGAR_CANE.defaultBlockState()) != null && Farming.crop(Blocks.WHEAT.defaultBlockState()) == null && Farming.soil(Blocks.DIRT.defaultBlockState()).tilled() == Blocks.FARMLAND, "the mod's own files are not loaded");
		h.succeed();
	}

	/** B10: a datapack switches cane off and on again, and /reload is enough. In a batch of its own, because everybody sees it. */
	@GameTest(template = EMPTY, batch = "aReload", timeoutTicks = 1200)
	public static void reloadedFilesCountAtOnce(GameTestHelper h) throws java.io.IOException {
		var server = h.getLevel().getServer();
		java.nio.file.Path pack = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("aw_reload_test");
		java.nio.file.Path file = pack.resolve("data/ancientwarfareautomation/aw_farming/sugar_cane.json");
		java.nio.file.Files.createDirectories(file.getParent());
		java.nio.file.Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":48,\"description\":\"test\"}}");
		java.nio.file.Files.writeString(file, "{\"neoforge:conditions\":[{\"type\":\"neoforge:false\"}]}");
		CropFarmBlockEntity farm = farm(h, absent(), Blocks.SAND);
		h.setBlock(new BlockPos(2, 0, 7), Blocks.WATER);
		for (int y = 1; y < 4; y++) {
			h.setBlock(new BlockPos(2, y, 6), Blocks.SUGAR_CANE);
		}
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "reload");
		BlockState cane = Blocks.SUGAR_CANE.defaultBlockState();
		h.startSequence().thenWaitUntil(() -> h.assertTrue(Farming.crop(cane) == null, "B10: still there")).thenExecute(() -> farm.addEnergyFromWorker(3.0D)).thenIdle(100).thenExecute(() -> {
			check(h.getBlockState(new BlockPos(2, 3, 6)).is(Blocks.SUGAR_CANE) && farm.energy() == 150.0D, "B10: harvested though it is switched off");
			try {
				org.apache.commons.io.FileUtils.deleteDirectory(pack.toFile());
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "reload");
		}).thenWaitUntil(() -> h.assertTrue(Farming.crop(cane) != null && count(farm.main, Items.SUGAR_CANE) + count(farm.plants, Items.SUGAR_CANE) >= 2, "B10: not on again")).thenSucceed();
	}

	/** At a research station with the owner's book, or that of somebody of the team; not without one. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 600)
	public static void researchersHelpWithResearch(GameTestHelper h) {
		ServerPlayer player = player(h, new BlockPos(1, 1, 1));
		BlockPos at = new BlockPos(5, 1, 5);
		h.setBlock(at, net.shadowmage.ancientwarfare.core.init.AWCoreRegistries.RESEARCH_STATION.get());
		var station = (net.shadowmage.ancientwarfare.core.blockentity.ResearchStationBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
		HiredNpc npc = farmer(h, Owner.of(player), new BlockPos(3, 1, 3));
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(net.shadowmage.ancientwarfare.core.init.AWCoreRegistries.QUILLS.get("iron").get()));
		check(npc.workSite(h.absolutePos(at)) == null, "works without a book");
		ItemStack book = new ItemStack(net.shadowmage.ancientwarfare.core.init.AWCoreRegistries.RESEARCH_BOOK.get());
		net.shadowmage.ancientwarfare.core.item.ResearchBookItem.bind(book, player);
		station.book.setStackInSlot(0, book);
		h.succeedWhen(() -> h.assertTrue(station.energy() > 0.0D, "no researcher comes"));
	}
}
