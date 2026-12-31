package net.shadowmage.ancientwarfare.gametest;

import net.shadowmage.ancientwarfare.automation.torque.TorqueBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.TorqueTier;
import net.shadowmage.ancientwarfare.automation.torque.Machines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.automation.farm.CropFarmBlockEntity;
import net.shadowmage.ancientwarfare.automation.farm.TreeFarmBlockEntity;
import net.shadowmage.ancientwarfare.automation.farm.TreeMod;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Integration;
import net.shadowmage.ancientwarfare.core.access.Verdict;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.absent;
import static net.shadowmage.ancientwarfare.gametest.WorkGameTests.count;

/** Work sites and the plants, trees and seasons of other mods. Each test needs its mod; without it, it says so in the log and ends. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class OtherModsGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final String BATCH = "othermods";
	/** Its area: x 0 to 6, z 3 to 6. */
	private static final BlockPos SITE = new BlockPos(4, 1, 2);
	private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

	private static boolean without(GameTestHelper h, String mod) {
		if (ModList.get().isLoaded(mod)) {
			return false;
		}
		LOG.info("Not run without {}", mod);
		h.succeed();
		return true;
	}

	@SuppressWarnings("unchecked")
	private static <T extends WorkSiteBlockEntity> T site(GameTestHelper h, Block block, Block ground) {
		BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(15, 0, 15)).forEach(p -> h.setBlock(p, ground));
		h.setBlock(SITE, block);
		T site = (T) h.getLevel().getBlockEntity(h.absolutePos(SITE));
		site.begin(absent(), Direction.SOUTH);
		return site;
	}

	private static Block block(String id) {
		return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException("the names have changed: " + id));
	}

	private static Item item(String id) {
		return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException("the names have changed: " + id));
	}

	private static BlockState aged(String id, int age) {
		BlockState state = block(id).defaultBlockState();
		return state.setValue((IntegerProperty) state.getBlock().getStateDefinition().getProperty("age"), age);
	}

	private static int age(GameTestHelper h, BlockPos pos) {
		BlockState state = h.getBlockState(pos);
		return state.getBlock().getStateDefinition().getProperty("age") instanceof IntegerProperty p ? state.getValue(p) : -1;
	}

	/** Makes the tree of an oak seed grow by as many steps as one bone meal gives each. */
	private static void grow(GameTestHelper h, BlockPos foot, int steps) {
		for (int i = 0; i < steps; i++) {
			BlockState state = h.getBlockState(foot);
			((BonemealableBlock) state.getBlock()).performBonemeal(h.getLevel(), h.getLevel().random, h.absolutePos(foot), state);
		}
	}

	/** As if its soil were used up, which is when it stops growing. */
	private static void old(GameTestHelper h, BlockPos foot) {
		BlockState soil = h.getBlockState(foot.below());
		h.setBlock(foot.below(), soil.setValue((IntegerProperty) soil.getBlock().getStateDefinition().getProperty("fertility"), 0));
	}

	private static TreeMod.Tree tree(GameTestHelper h, BlockPos foot) {
		return TreeMod.get().tree(h.getLevel(), h.absolutePos(foot));
	}

	private static BlockPos oak(GameTestHelper h, BlockPos foot, int steps) {
		check(TreeMod.get().plant(h.getLevel(), h.absolutePos(foot), new ItemStack(item("dynamictrees:oak_seed")), 4), "not planted");
		grow(h, foot, steps);
		return foot;
	}

	/** Also if the test has failed, or all after it would pay three times as much. */
	@net.minecraft.gametest.framework.AfterBatch(batch = "othermods_trees")
	public static void ordinaryCosts(net.minecraft.server.level.ServerLevel level) {
		Settings.set(AWAutomationConfig.ENERGY_MULTIPLIER, 1.0D);
	}

	/** Decisions 95 and 96: by the amount of wood, in parts, and what is paid is saved. Then new seeds at a distance. */
	@GameTest(template = EMPTY, batch = "othermods_trees", timeoutTicks = 900)
	public static void dynamicTreesFallWhenPaid(GameTestHelper h) {
		if (without(h, "dynamictrees")) {
			return;
		}
		TreeFarmBlockEntity farm = site(h, AncientWarfareAutomation.TREE_FARM.get(), Blocks.GRASS_BLOCK);
		BlockPos foot = oak(h, new BlockPos(3, 1, 5), 300);
		for (int i = 0; i < 20 && tree(h, foot).logs() < 2.5D; i++) { // how it grows is chance
			grow(h, foot, 50);
		}
		Settings.set(AWAutomationConfig.ENERGY_MULTIPLIER, 3.0D);
		double logs = tree(h, foot).logs();
		double cost = Math.max(1.0D, logs) * 25.0D * 3.0D;
		LOG.info("OTHER: oak of {} logs costs {}", logs, cost);
		check(cost > 160.0D && farm.plants.isItemValid(0, new ItemStack(item("dynamictrees:oak_seed"))), "cost " + cost);
		h.runAtTickTime(60, () -> {
			check(tree(h, foot) != null && !tree(h, foot).grown(), "felled while it still grew");
			old(h, foot);
			farm.addEnergyFromWorker(3.0D);
		});
		h.runAtTickTime(160, () -> {
			CompoundTag saved = farm.saveWithoutMetadata(h.getLevel().registryAccess());
			check(tree(h, foot) != null && farm.energy() == 0.0D && saved.getDouble("paid") == 150.0D, "after 150 units: tree " + (tree(h, foot) != null) + ", energy " + farm.energy() + ", paid " + saved.getDouble("paid"));
			farm.loadWithComponents(saved, h.getLevel().registryAccess());
			farm.addEnergyFromWorker((cost - 150.0D) / 50.0D - 0.2D); // ten units short
		});
		h.runAtTickTime(260, () -> {
			check(tree(h, foot) != null && count(farm.main, Items.OAK_LOG) == 0, "felled for less than it costs");
			farm.addEnergyFromWorker(0.4D);
		});
		h.runAtTickTime(360, () -> {
			Settings.set(AWAutomationConfig.ENERGY_MULTIPLIER, 1.0D);
			check(tree(h, foot) == null && h.getBlockState(foot).isAir() && count(farm.main, Items.OAK_LOG) == (int) logs && Math.abs(farm.energy() - 10.0D) < 0.1D, "paid: " + count(farm.main, Items.OAK_LOG) + " of " + logs + " logs, " + farm.energy() + " left");
			check(!TreeMod.get().isGround(h.getBlockState(foot.below())), "its ground is still taken");
			for (int i = 0; i < 3; i++) {
				farm.plants.setStackInSlot(i, ItemStack.EMPTY);
			}
			farm.plants.setStackInSlot(0, new ItemStack(item("dynamictrees:oak_seed"), 10));
			farm.addEnergyFromWorker(3.0D);
		});
		h.runAtTickTime(700, () -> {
			int saplings = 0;
			for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 1, 3), new BlockPos(6, 1, 6))) {
				saplings += TreeMod.get().isSapling(h.getBlockState(p)) ? 1 : 0;
			}
			check(saplings >= 1 && saplings <= 2 && count(farm.plants, item("dynamictrees:oak_seed")) == 10 - saplings, saplings + " saplings, " + count(farm.plants, item("dynamictrees:oak_seed")) + " seeds left");
			h.succeed();
		});
	}

	/** A tree that reaches into the land of others stays, and so do all when it is switched off. */
	@GameTest(template = EMPTY, batch = "othermods_border", timeoutTicks = 500)
	public static void dynamicTreesOfOthers(GameTestHelper h) {
		if (without(h, "dynamictrees")) {
			return;
		}
		TreeFarmBlockEntity farm = site(h, AncientWarfareAutomation.TREE_FARM.get(), Blocks.GRASS_BLOCK);
		BlockPos foot = oak(h, new BlockPos(3, 1, 5), 120);
		old(h, foot);
		BlockPos far = tree(h, foot).branches().getLast();
		Access.register("tests", (Access.Claims) (l, pos, owner, action) -> pos.equals(far) ? Verdict.DENY : Verdict.ALLOW);
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(150, () -> {
			Access.register("tests", (Access.Claims) null);
			check(tree(h, foot) != null, "felled over the border");
			Settings.set(AWCoreConfig.INTEGRATIONS.get(Integration.DYNAMIC_TREES), Integration.Mode.OFF);
		});
		h.runAtTickTime(300, () -> {
			boolean stands = !h.getBlockState(foot).isAir();
			Settings.set(AWCoreConfig.INTEGRATIONS.get(Integration.DYNAMIC_TREES), Integration.Mode.AUTO);
			check(stands, "felled though it is off");
		});
		h.runAtTickTime(450, () -> {
			check(tree(h, foot) == null, "not felled at all");
			h.succeed();
		});
	}

	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 300)
	public static void dynamicFruit(GameTestHelper h) {
		if (without(h, "dynamictrees")) {
			return;
		}
		WorkSiteBlockEntity farm = site(h, AncientWarfareAutomation.FRUIT_FARM.get(), Blocks.STONE);
		for (int x : new int[] {1, 3}) {
			h.setBlock(new BlockPos(x, 4, 4), Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
			h.setBlock(new BlockPos(x, 3, 4), aged("dynamictrees:apple", x == 1 ? 3 : 1));
		}
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(200, () -> {
			check(count(farm.main, Items.APPLE) == 1 && h.getBlockState(new BlockPos(1, 3, 4)).isAir() && age(h, new BlockPos(3, 3, 4)) >= 1, count(farm.main, Items.APPLE) + " apples");
			h.succeed();
		});
	}

	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 500)
	public static void cropsOfFarmersDelight(GameTestHelper h) {
		if (without(h, "farmersdelight")) {
			return;
		}
		CropFarmBlockEntity farm = site(h, AncientWarfareAutomation.CROP_FARM.get(), Blocks.STONE);
		BlockPos tomato = new BlockPos(1, 1, 4), young = new BlockPos(2, 1, 4), rice = new BlockPos(4, 1, 5), fresh = new BlockPos(6, 1, 5), rich = new BlockPos(0, 0, 6);
		for (BlockPos p : new BlockPos[] {tomato, young}) {
			h.setBlock(p.below(), Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7));
		}
		h.setBlock(tomato, aged("farmersdelight:tomatoes", 3));
		h.setBlock(young, aged("farmersdelight:budding_tomatoes", 3));
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(3, 1, 4), new BlockPos(6, 1, 6))) {
			h.setBlock(p, Blocks.GLASS); // walls of a rice field
		}
		for (BlockPos p : new BlockPos[] {rice, fresh}) {
			h.setBlock(p.below(), Blocks.DIRT);
			h.setBlock(p, Blocks.WATER);
		}
		h.setBlock(rice, aged("farmersdelight:rice", 3));
		h.setBlock(rice.above(), aged("farmersdelight:rice_panicles", 3));
		h.setBlock(rich, block("farmersdelight:rich_soil"));
		Item seeds = item("farmersdelight:rice");
		check(farm.plants.isItemValid(0, new ItemStack(seeds)) && farm.plants.isItemValid(0, new ItemStack(item("farmersdelight:tomato_seeds"))), "what goes where");
		farm.plants.setStackInSlot(0, new ItemStack(seeds, 3));
		farm.plants.setStackInSlot(1, new ItemStack(item("farmersdelight:tomato_seeds"), 3));
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(400, () -> {
			int tomatoes = count(farm.main, item("farmersdelight:tomato"));
			check(tomatoes >= 1 && tomatoes <= 2 && h.getBlockState(tomato).is(block("farmersdelight:tomatoes")) && age(h, tomato) < 3, tomatoes + " tomatoes, age " + age(h, tomato));
			check(!h.getBlockState(young).isAir(), "young tomatoes were taken away");
			check(count(farm.main, item("farmersdelight:rice_panicle")) == 1 && h.getBlockState(rice).is(block("farmersdelight:rice")) && h.getBlockState(rice.above()).isAir(), count(farm.main, item("farmersdelight:rice_panicle")) + " panicles, below " + h.getBlockState(rice));
			check(h.getBlockState(fresh).is(block("farmersdelight:rice")) && count(farm.plants, seeds) == 2, "sown into water: " + h.getBlockState(fresh) + ", " + count(farm.plants, seeds) + " left");
			check(h.getBlockState(rich).is(block("farmersdelight:rich_soil_farmland")) && h.getBlockState(rich.above()).is(block("farmersdelight:budding_tomatoes")), "rich soil: " + h.getBlockState(rich) + " with " + h.getBlockState(rich.above()));
			h.succeed();
		});
	}

	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 400)
	public static void cropsOfFarmAndCharm(GameTestHelper h) {
		if (without(h, "farm_and_charm")) {
			return;
		}
		CropFarmBlockEntity farm = site(h, AncientWarfareAutomation.CROP_FARM.get(), Blocks.STONE);
		BlockPos foot = new BlockPos(1, 1, 4), rich = new BlockPos(4, 0, 5);
		h.setBlock(foot.below(), Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7));
		h.setBlock(foot, aged("farm_and_charm:tomato_crop_body", 4));
		h.setBlock(foot.above(), aged("farm_and_charm:tomato_crop", 4));
		h.setBlock(rich, block("farm_and_charm:fertilized_soil"));
		farm.plants.setStackInSlot(0, new ItemStack(item("farm_and_charm:tomato_seeds"), 3));
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(300, () -> {
			int tomatoes = count(farm.main, item("farm_and_charm:tomato"));
			check(tomatoes >= 2 && tomatoes <= 4 && h.getBlockState(foot).is(block("farm_and_charm:tomato_crop_body")) && age(h, foot) < 4, tomatoes + " tomatoes, below " + h.getBlockState(foot) + ", above " + h.getBlockState(foot.above()));
			check(count(farm.main, item("farm_and_charm:rope")) == 0, "ropes out of nothing");
			check(h.getBlockState(rich.above()).is(block("farm_and_charm:tomato_crop")) && count(farm.plants, item("farm_and_charm:tomato_seeds")) == 2, "fertilized soil: " + h.getBlockState(rich) + " with " + h.getBlockState(rich.above()));
			h.succeed();
		});
	}

	private static void season(GameTestHelper h, String what) {
		h.getLevel().getServer().getCommands().performPrefixedCommand(h.getLevel().getServer().createCommandSourceStack().withSuppressedOutput(), "season set " + what);
	}

	/** Out of season it is neither sown nor fertilized, except in a greenhouse; when the season comes, it is. */
	@GameTest(template = EMPTY, batch = "othermods_seasons", timeoutTicks = 700)
	public static void nothingIsSownOutOfSeason(GameTestHelper h) throws ReflectiveOperationException {
		if (without(h, "sereneseasons")) {
			return;
		}
		CropFarmBlockEntity farm = site(h, AncientWarfareAutomation.CROP_FARM.get(), Blocks.STONE);
		BlockPos open = new BlockPos(1, 1, 4), roofed = new BlockPos(4, 1, 5), growing = new BlockPos(6, 1, 3);
		for (BlockPos p : new BlockPos[] {open, roofed, growing}) {
			h.setBlock(p.below(), Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7));
		}
		h.setBlock(roofed.above(4), Blocks.GLASS);
		h.setBlock(growing, aged("minecraft:wheat", 1));
		Object fertility = Class.forName("sereneseasons.init.ModConfig").getField("fertility").get(null);
		var behaviour = fertility.getClass().getField("outOfSeasonCropBehavior");
		int before = behaviour.getInt(fertility);
		behaviour.setInt(fertility, 1);
		season(h, "mid_winter");
		farm.plants.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 9));
		farm.tools.setStackInSlot(0, new ItemStack(Items.BONE_MEAL, 30));
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(300, () -> {
			boolean sown = !h.getBlockState(open).isAir();
			int age = age(h, growing);
			season(h, "mid_autumn");
			if (sown || age != 1 || !h.getBlockState(roofed).is(Blocks.WHEAT)) {
				check(false, "in winter: sown " + sown + ", fertilized to " + age + ", under glass " + h.getBlockState(roofed));
			}
		});
		h.runAtTickTime(600, () -> {
			try {
				behaviour.setInt(fertility, before);
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
			boolean sown = h.getBlockState(open).is(Blocks.WHEAT);
			season(h, "early_spring");
			check(sown && age(h, growing) != 1, "in autumn: sown " + sown + ", age " + age(h, growing));
			h.succeed();
		});
	}

	/** Salt, quality and age are components: what differs stays apart, and nothing is lost on the way into the storage. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
	public static void whatDiffersStaysApart(GameTestHelper h) {
		CropFarmBlockEntity farm = site(h, AncientWarfareAutomation.CROP_FARM.get(), Blocks.STONE);
		BlockPos at = h.absolutePos(new BlockPos(2, 1, 4));
		for (int i = 0; i < 4; i++) {
			ItemStack beef = new ItemStack(Items.COOKED_BEEF, 5);
			if (i % 2 == 1) {
				beef.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(java.util.List.of(Component.literal("salted"))));
			}
			var e = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), at.getX() + i, at.getY(), at.getZ() + 0.5D, beef, 0, 0, 0);
			e.setNoPickUpDelay();
			h.getLevel().addFreshEntity(e);
		}
		h.runAtTickTime(100, () -> {
			ItemStack one = farm.main.getStackInSlot(0), two = farm.main.getStackInSlot(1);
			check(one.getCount() == 10 && two.getCount() == 10 && one.has(DataComponents.LORE) && two.has(DataComponents.LORE) && one.get(DataComponents.LORE).lines().size() + two.get(DataComponents.LORE).lines().size() == 1, one + " and " + two);
			h.succeed();
		});
	}

	/** Where the sun stands still, by the clock of the overworld or not at all. */
	@GameTest(template = EMPTY)
	public static void nightWhereTheSunStandsStill(GameTestHelper h) {
		check(!HiredNpc.isNight(true, 24000L * 7 + 6000L, true) && HiredNpc.isNight(true, 24000L * 7 + 18000L, false) && HiredNpc.isNight(true, 13000L, false), "by the clock");
		check(HiredNpc.isNight(false, 6000L, true) && !HiredNpc.isNight(false, 18000L, false), "by the light");
		h.succeed();
	}

	private static BlockState facing(String id, Direction way) {
		return block(id).defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, way);
	}

	/** Sixteen turns a minute are half a unit of torque a tick, no more and no less; turned away or without its motor there is none. */
	@GameTest(template = EMPTY, batch = "othermods_create", timeoutTicks = 300)
	public static void createTurnsOurMachines(GameTestHelper h) {
		if (without(h, "create")) {
			return;
		}
		String coupling = "ancientwarfareautomation:create_coupling";
		h.setBlock(new BlockPos(1, 1, 1), facing("create:creative_motor", Direction.EAST));
		h.setBlock(new BlockPos(2, 1, 1), block("create:shaft").defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.X));
		h.setBlock(new BlockPos(3, 1, 1), facing(coupling, Direction.EAST));
		h.setBlock(new BlockPos(4, 1, 1), Machines.CONTROLLERS.get(TorqueTier.MEDIUM).get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
		h.setBlock(new BlockPos(3, 1, 4), facing(coupling, Direction.EAST));
		h.setBlock(new BlockPos(4, 1, 4), Machines.SHAFTS.get(TorqueTier.MEDIUM).get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.EAST));
		TorqueBlockEntity machine = (TorqueBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(4, 1, 1)));
		TorqueBlockEntity alone = (TorqueBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(4, 1, 4)));
		double[] was = new double[2];
		h.runAtTickTime(40, () -> was[0] = machine.total());
		h.runAtTickTime(140, () -> {
			double got = machine.total() - was[0];
			check(got > 48.0D && got <= 50.0D + 1.0E-6D, "a hundred ticks at sixteen turns gave " + got);
			check(alone.total() == 0.0D, "torque without anything that turns");
			h.setBlock(new BlockPos(3, 1, 1), facing(coupling, Direction.WEST)); // turned round where it stands, as with a hammer
			was[1] = machine.total();
		});
		h.runAtTickTime(160, () -> {
			check(machine.total() <= was[1], "it still gives torque with its front to the shaft of Create");
			h.setBlock(new BlockPos(3, 1, 1), facing(coupling, Direction.EAST));
		});
		h.runAtTickTime(200, () -> {
			check(machine.total() > was[1] + 10.0D, "turned back, it does not start again");
			h.setBlock(new BlockPos(1, 1, 1), Blocks.AIR);
			was[1] = machine.total();
		});
		h.runAtTickTime(230, () -> {
			check(machine.total() <= was[1] + 1.0D, "it turns without its motor");
			h.succeed();
		});
	}

	/** A smart chute empties the side of what arrived and nothing else of a mailbox, and an interface of a warehouse. */
	@GameTest(template = EMPTY, batch = "othermods_create2", timeoutTicks = 200)
	public static void createCarriesFromOurContainers(GameTestHelper h) {
		if (without(h, "create")) {
			return;
		}
		BlockPos box = new BlockPos(2, 3, 2);
		h.setBlock(new BlockPos(2, 1, 2), Blocks.CHEST);
		h.setBlock(new BlockPos(2, 2, 2), block("create:smart_chute"));
		h.setBlock(box, net.shadowmage.ancientwarfare.automation.mail.Mailboxes.MAILBOX.get());
		h.setBlock(new BlockPos(6, 1, 2), Blocks.CHEST);
		h.setBlock(new BlockPos(6, 2, 2), block("create:smart_chute"));
		h.setBlock(new BlockPos(6, 3, 2), net.shadowmage.ancientwarfare.automation.warehouse.Storages.INTERFACE.get());
		var mail = (net.shadowmage.ancientwarfare.automation.mail.MailboxBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(box));
		mail.arrived.setStackInSlot(4, new ItemStack(Items.WHEAT, 48));
		mail.outgoing.setStackInSlot(0, new ItemStack(Items.DIAMOND, 5));
		((net.shadowmage.ancientwarfare.automation.warehouse.InterfaceBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(6, 3, 2)))).places.setStackInSlot(8, new ItemStack(Items.STONE, 48));
		h.succeedWhen(() -> {
			var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(2, 1, 2)));
			h.assertTrue(chest.countItem(Items.WHEAT) == 48 && chest.countItem(Items.DIAMOND) == 0 && mail.outgoing.getStackInSlot(0).getCount() == 5, "wheat " + chest.countItem(Items.WHEAT));
			int stone = ((net.minecraft.world.level.block.entity.ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(6, 1, 2)))).countItem(Items.STONE);
			h.assertTrue(stone == 48, "stone " + stone);
		});
	}
}
