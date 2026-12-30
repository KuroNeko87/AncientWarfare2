package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.farm.FruitFarmBlockEntity;
import net.shadowmage.ancientwarfare.automation.farm.TreeFarmBlockEntity;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.access.Verdict;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.absent;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.hire;
import static net.shadowmage.ancientwarfare.gametest.WorkGameTests.count;

/** Tree farm and fruit farm. Numbers as in docs/plans/M3b.md. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class OrchardGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final String BATCH = HiredGameTests.BATCH;
	/** Its area begins one block farther south: x 0 to 6, z 3 to 6. */
	private static final BlockPos SITE = new BlockPos(4, 1, 2);
	private static final BlockPos FOOT = new BlockPos(3, 1, 4);

	@SuppressWarnings("unchecked")
	private static <T extends WorkSiteBlockEntity> T site(GameTestHelper h, Block block, Owner owner, Block ground) {
		BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(8, 0, 8)).forEach(p -> h.setBlock(p, ground));
		h.setBlock(SITE, block);
		T site = (T) h.getLevel().getBlockEntity(h.absolutePos(SITE));
		site.begin(owner, Direction.SOUTH);
		return site;
	}

	private static BlockState leaf(Block leaves) {
		return leaves.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true); // or they would wither by themselves
	}

	/** Four high, with leaves around the top. */
	private static void tree(GameTestHelper h, BlockPos foot, Block log, Block leaves) {
		for (BlockPos p : BlockPos.betweenClosed(foot.offset(-1, 3, -1), foot.offset(1, 4, 1))) {
			h.setBlock(p, leaf(leaves));
		}
		for (int y = 0; y < 4; y++) {
			h.setBlock(foot.above(y), log);
		}
	}

	private static int standing(GameTestHelper h, Block block) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(8, 10, 8))) {
			n += h.getBlockState(p).is(block) ? 1 : 0;
		}
		return n;
	}

	private static int all(WorkSiteBlockEntity site, Item item) {
		return count(site.main, item) + count(site.plants, item);
	}

	/** B11: a house of the same wood stands two blocks away, one of logs that touch belongs to the tree, as in 1.12.2. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 600)
	public static void treesFallAsAWhole(GameTestHelper h) {
		TreeFarmBlockEntity farm = site(h, AncientWarfareAutomation.TREE_FARM.get(), absent(), Blocks.GRASS_BLOCK);
		tree(h, FOOT, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
		BlockPos house = new BlockPos(8, 1, 4); // not in the area, and nothing leads there
		h.setBlock(house, Blocks.OAK_LOG);
		h.setBlock(house.above(), Blocks.OAK_PLANKS);
		h.setBlock(new BlockPos(0, 1, 6), Blocks.STRIPPED_OAK_LOG);
		farm.plants.setStackInSlot(0, new ItemStack(Items.BIRCH_SAPLING, 30));
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.succeedWhen(() -> {
			h.assertTrue(standing(h, Blocks.OAK_LOG) == 1 && standing(h, Blocks.OAK_LEAVES) == 0, standing(h, Blocks.OAK_LOG) + " logs, " + standing(h, Blocks.OAK_LEAVES) + " leaves");
			h.assertTrue(standing(h, Blocks.BIRCH_SAPLING) == 27, standing(h, Blocks.BIRCH_SAPLING) + " saplings");
			check(count(farm.main, Items.OAK_LOG) == 4 && h.getBlockState(house).is(Blocks.OAK_LOG) && h.getBlockState(new BlockPos(0, 1, 6)).is(Blocks.STRIPPED_OAK_LOG), "B11: " + count(farm.main, Items.OAK_LOG) + " logs in the storage");
			check(count(farm.plants, Items.BIRCH_SAPLING) == 3, count(farm.plants, Items.BIRCH_SAPLING) + " saplings left of 30");
		});
	}

	/** Shears take the leaves themselves, and stay whole. Cost: a leaf 5, or 50 with shears; a log 25. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 600)
	public static void shearsKeepTheLeaves(GameTestHelper h) {
		TreeFarmBlockEntity farm = site(h, AncientWarfareAutomation.TREE_FARM.get(), absent(), Blocks.STONE);
		tree(h, FOOT, Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES);
		farm.tools.setStackInSlot(0, new ItemStack(Items.SHEARS));
		farm.addEnergyFromWorker(2.0D);
		h.runAtTickTime(80, () -> {
			check(all(farm, Items.BIRCH_LEAVES) == 2 && farm.energy() == 0.0D, "100 units: " + all(farm, Items.BIRCH_LEAVES) + " leaves, " + farm.energy() + " left");
			farm.tools.setStackInSlot(0, ItemStack.EMPTY);
			farm.addEnergyFromWorker(1.0D);
		});
		h.runAtTickTime(160, () -> {
			check(standing(h, Blocks.BIRCH_LEAVES) == 17 - 2 - 10 && farm.energy() == 0.0D, "50 units without shears: " + standing(h, Blocks.BIRCH_LEAVES) + " leaves stand");
			farm.addEnergyFromWorker(1.5D);
		});
		h.runAtTickTime(240, () -> {
			check(standing(h, Blocks.BIRCH_LEAVES) == 0 && standing(h, Blocks.BIRCH_LOG) == 2 && farm.energy() == 0.0D, standing(h, Blocks.BIRCH_LOG) + " logs stand, " + farm.energy() + " left");
			h.succeed();
		});
	}

	/** B8 and B1: saved half way, and with a full storage. The foot goes last, so nothing is left hanging. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 600)
	public static void halfFelledTreesGoOn(GameTestHelper h) {
		TreeFarmBlockEntity farm = site(h, AncientWarfareAutomation.TREE_FARM.get(), absent(), Blocks.STONE);
		tree(h, FOOT, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
		h.runAtTickTime(60, () -> farm.addEnergyFromWorker((17 * 5.0D + 25.0D) / 50.0D));
		h.runAtTickTime(140, () -> {
			check(standing(h, Blocks.SPRUCE_LEAVES) == 0 && standing(h, Blocks.SPRUCE_LOG) == 3 && h.getBlockState(FOOT).is(Blocks.SPRUCE_LOG), "half way: " + standing(h, Blocks.SPRUCE_LOG));
			CompoundTag saved = farm.saveWithoutMetadata(h.getLevel().registryAccess());
			check(saved.getLongArray("treeTrunk").length == 3, "B8: the rest is not saved: " + saved);
			farm.loadWithComponents(saved, h.getLevel().registryAccess());
			for (int i = 0; i < 27; i++) {
				farm.main.setStackInSlot(i, new ItemStack(Items.STONE, 64));
			}
			farm.addEnergyFromWorker(3.0D);
		});
		h.runAtTickTime(220, () -> {
			check(standing(h, Blocks.SPRUCE_LOG) == 3 && farm.energy() == 150.0D, "B1: felled without room, or paid for nothing");
			farm.main.setStackInSlot(0, ItemStack.EMPTY);
		});
		h.runAtTickTime(320, () -> {
			check(standing(h, Blocks.SPRUCE_LOG) == 0 && count(farm.main, Items.SPRUCE_LOG) == 3 && farm.energy() == 75.0D, "B8: " + standing(h, Blocks.SPRUCE_LOG) + " logs stand, energy " + farm.energy());
			h.succeed();
		});
	}

	/** B4 for trees: the crown reaches over a border. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 600)
	public static void crownsBeyondABorderStay(GameTestHelper h) {
		TreeFarmBlockEntity farm = site(h, AncientWarfareAutomation.TREE_FARM.get(), absent(), Blocks.STONE);
		tree(h, FOOT, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(2, 8, 8))) {
			HiredGameTests.LAND.put(h.absolutePos(p), Verdict.DENY);
		}
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(500, () -> {
			check(standing(h, Blocks.OAK_LEAVES) == 6 && standing(h, Blocks.OAK_LOG) == 0, "B4: " + standing(h, Blocks.OAK_LEAVES) + " leaves and " + standing(h, Blocks.OAK_LOG) + " logs stand");
			BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(2, 8, 8)).forEach(p -> HiredGameTests.LAND.remove(h.absolutePos(p)));
			h.succeed();
		});
	}

	/** Chorus is cut only where it has finished growing, and gives its flower. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 400)
	public static void chorusAndFungi(GameTestHelper h) {
		TreeFarmBlockEntity farm = site(h, AncientWarfareAutomation.TREE_FARM.get(), absent(), Blocks.END_STONE);
		chorus(h, new BlockPos(1, 1, 4), 5);
		chorus(h, new BlockPos(5, 1, 4), 3);
		farm.plants.setStackInSlot(0, new ItemStack(Items.WARPED_FUNGUS, 3));
		check(farm.plants.isItemValid(0, new ItemStack(Items.CHORUS_FLOWER)) && farm.plants.isItemValid(0, new ItemStack(Items.MANGROVE_PROPAGULE)) && !farm.plants.isItemValid(0, new ItemStack(Items.WHEAT_SEEDS))
				&& farm.tools.isItemValid(0, new ItemStack(Items.SHEARS)), "what goes where");
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(250, () -> {
			check(h.getBlockState(new BlockPos(1, 2, 4)).isAir() && h.getBlockState(new BlockPos(5, 2, 4)).is(Blocks.CHORUS_PLANT) && h.getBlockState(new BlockPos(5, 3, 4)).is(Blocks.CHORUS_FLOWER), "the wrong chorus was cut");
			// The flower is planted again at once, or lies in the storage.
			check(all(farm, Items.CHORUS_FLOWER) + standing(h, Blocks.CHORUS_FLOWER) - 1 == 1, "flowers: " + all(farm, Items.CHORUS_FLOWER) + " and " + standing(h, Blocks.CHORUS_FLOWER));
			h.succeed();
		});
	}

	private static void chorus(GameTestHelper h, BlockPos foot, int age) {
		BlockState stalk = Blocks.CHORUS_PLANT.defaultBlockState().setValue(BlockStateProperties.UP, true).setValue(BlockStateProperties.DOWN, true);
		h.setBlock(foot, stalk);
		h.setBlock(foot.above(), stalk);
		h.setBlock(foot.above(2), Blocks.CHORUS_FLOWER.defaultBlockState().setValue(ChorusFlowerBlock.AGE, age));
	}

	/** Cocoa, berries, and vines overhead. The plants stay, beans are used up when planted. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 500)
	public static void fruitIsPickedAndPlanted(GameTestHelper h) {
		FruitFarmBlockEntity farm = site(h, AncientWarfareAutomation.FRUIT_FARM.get(), absent(), Blocks.GRASS_BLOCK);
		h.setBlock(FOOT, Blocks.JUNGLE_LOG);
		h.setBlock(FOOT.north(), Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.SOUTH).setValue(CocoaBlock.AGE, 2));
		h.setBlock(FOOT.south(), Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.NORTH).setValue(CocoaBlock.AGE, 0));
		BlockPos bush = new BlockPos(6, 1, 6);
		h.setBlock(bush, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));
		BlockPos vine = new BlockPos(0, 4, 6);
		h.setBlock(vine.above(), Blocks.STONE);
		h.setBlock(vine, Blocks.CAVE_VINES.defaultBlockState().setValue(CaveVines.BERRIES, true));
		farm.plants.setStackInSlot(0, new ItemStack(Items.COCOA_BEANS, 5));
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(200, () -> {
			check(h.getBlockState(FOOT.north()).is(Blocks.COCOA) && h.getBlockState(FOOT.north()).getValue(CocoaBlock.AGE) < 2, "ripe cocoa");
			for (Direction side : new Direction[] {Direction.EAST, Direction.WEST}) {
				check(h.getBlockState(FOOT.relative(side)).is(Blocks.COCOA) && h.getBlockState(FOOT.relative(side)).getValue(CocoaBlock.FACING) == side.getOpposite(), "no cocoa in the " + side);
			}
			// Three beans from the ripe one, less the one that grows again; two planted.
			check(all(farm, Items.COCOA_BEANS) == 5 + 2 - 2, "beans: " + all(farm, Items.COCOA_BEANS));
			check(h.getBlockState(bush).is(Blocks.SWEET_BERRY_BUSH) && h.getBlockState(bush).getValue(SweetBerryBushBlock.AGE) < 3 && count(farm.main, Items.SWEET_BERRIES) >= 2, "berries: " + count(farm.main, Items.SWEET_BERRIES));
			check(h.getBlockState(vine).is(Blocks.CAVE_VINES) && !h.getBlockState(vine).getValue(CaveVines.BERRIES) && count(farm.main, Items.GLOW_BERRIES) == 1, "glow berries: " + count(farm.main, Items.GLOW_BERRIES));
			farm.tools.setStackInSlot(0, new ItemStack(Items.BONE_MEAL, 30));
		});
		h.runAtTickTime(400, () -> {
			check(all(farm, Items.COCOA_BEANS) > 5 && count(farm.tools, Items.BONE_MEAL) < 30, "bone meal does not help");
			h.succeed();
		});
	}

	/** A lumberjack goes to the tree farm and a farmer to the fruit farm, not the other way round. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 600)
	public static void eachToHisOwnTrade(GameTestHelper h) {
		Owner owner = absent();
		TreeFarmBlockEntity trees = site(h, AncientWarfareAutomation.TREE_FARM.get(), owner, Blocks.STONE);
		h.setBlock(new BlockPos(8, 1, 7), AncientWarfareAutomation.FRUIT_FARM.get());
		FruitFarmBlockEntity fruit = (FruitFarmBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(8, 1, 7)));
		fruit.begin(owner, Direction.SOUTH);
		HiredNpc npc = hire(h, HiredKind.WORKER, owner, new BlockPos(7, 1, 1));
		npc.setFood(12000);
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
		h.startSequence().thenWaitUntil(() -> h.assertTrue(trees.energy() > 0.0D, "no lumberjack comes")).thenExecute(() -> {
			check(fruit.energy() == 0.0D, "an axe picks fruit");
			npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_HOE));
		}).thenWaitUntil(() -> h.assertTrue(fruit.energy() > 0.0D, "no farmer comes")).thenSucceed();
	}

	/** BUG-M3B-01: things in the tags for plants that are no blocks, as the seeds of Dynamic Trees, stopped the server. And trees that would be lost are left alone. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 300)
	public static void whatOnlyItsModCanPlant(GameTestHelper h) {
		TreeFarmBlockEntity farm = site(h, AncientWarfareAutomation.TREE_FARM.get(), absent(), Blocks.GRASS_BLOCK);
		boolean dynamic = net.neoforged.fml.ModList.get().isLoaded("dynamictrees");
		Item seed = !dynamic ? Items.BRICK : net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("dynamictrees:oak_seed"));
		Block branch = !dynamic ? Blocks.OAK_WOOD : net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("dynamictrees:oak_branch"));
		check(seed != Items.AIR && branch != Blocks.AIR && branch.defaultBlockState().is(net.minecraft.tags.BlockTags.LOGS), "the names have changed");
		check(!farm.plants.isItemValid(0, new ItemStack(seed)), "takes " + seed);
		farm.plants.setStackInSlot(0, new ItemStack(seed, 4)); // as if it lay there from before
		farm.plants.setStackInSlot(1, new ItemStack(Items.OAK_SAPLING, 40));
		h.setBlock(FOOT, branch);
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(200, () -> {
			check(h.getBlockState(FOOT).is(branch), "felled " + branch);
			check(count(farm.plants, seed) == 4 && standing(h, Blocks.OAK_SAPLING) == 27, standing(h, Blocks.OAK_SAPLING) + " saplings, " + count(farm.plants, seed) + " seeds");
			h.succeed();
		});
	}
}
