package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.FlywheelBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.HandCrankBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.Machines;
import net.shadowmage.ancientwarfare.automation.torque.SailBlock;
import net.shadowmage.ancientwarfare.automation.torque.SailBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.ShaftBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.SidedBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.StirlingBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.TorqueBlock;
import net.shadowmage.ancientwarfare.automation.torque.TorqueBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.TorqueTier;
import net.shadowmage.ancientwarfare.automation.torque.WheelBlockEntity;
import net.shadowmage.ancientwarfare.core.api.TorqueTile;
import net.shadowmage.ancientwarfare.core.blockentity.ResearchStationBlockEntity;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;

/** Torque: nothing doubled, nothing for nothing. The research bench without a book is a barrel for 1600. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class TorqueGameTests {
	private static final String EMPTY = "gametest/wide";
	/** Stands for the machine of another mod: a lodestone with the storage noted here. */
	private static final Map<BlockPos, IEnergyStorage> FOREIGN = new ConcurrentHashMap<>();

	@EventBusSubscriber(modid = "ancientwarfare", bus = EventBusSubscriber.Bus.MOD)
	public static final class Foreign {
		private Foreign() {}

		@SubscribeEvent
		public static void energy(RegisterCapabilitiesEvent event) {
			event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> FOREIGN.get(pos), Blocks.LODESTONE);
		}
	}

	private static BlockState facing(Block block, Direction way) {
		return block.defaultBlockState().hasProperty(BlockStateProperties.FACING) ? block.defaultBlockState().setValue(BlockStateProperties.FACING, way) : block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, way);
	}

	@SuppressWarnings("unchecked")
	private static <T extends BlockEntity> T put(GameTestHelper h, int x, int y, int z, Block block, Direction way) {
		BlockPos p = new BlockPos(x, y, z);
		h.setBlock(p, way == null ? block.defaultBlockState() : facing(block, way));
		return (T) h.getLevel().getBlockEntity(h.absolutePos(p));
	}

	private static ResearchStationBlockEntity barrel(GameTestHelper h, int x, int y, int z) {
		return put(h, x, y, z, AWCoreRegistries.RESEARCH_STATION.get(), null);
	}

	private static boolean near(double a, double b, double by) {
		return Math.abs(a - b) <= by;
	}

	/** What people bring goes through crank, shafts, junction and distributor. On the way there is never more than was brought. */
	@GameTest(template = EMPTY, timeoutTicks = 260)
	public static void torqueGoesDownTheLine(GameTestHelper h) {
		HandCrankBlockEntity crank = put(h, 1, 1, 1, Machines.HAND_CRANK.get(), Direction.EAST);
		TorqueBlockEntity[] line = {crank, put(h, 2, 1, 1, Machines.SHAFTS.get(TorqueTier.LIGHT).get(), Direction.EAST), put(h, 3, 1, 1, Machines.SHAFTS.get(TorqueTier.LIGHT).get(), Direction.EAST),
				put(h, 4, 1, 1, Machines.JUNCTIONS.get(TorqueTier.MEDIUM).get(), Direction.EAST), put(h, 5, 1, 1, Machines.DISTRIBUTORS.get(TorqueTier.LIGHT).get(), Direction.EAST)};
		ResearchStationBlockEntity[] ends = {barrel(h, 6, 1, 1), barrel(h, 5, 2, 1), barrel(h, 5, 1, 2)};
		check(crank.hasWork(), "an empty crank wants no work");
		for (int i = 0; i < 4; i++) {
			crank.addEnergyFromWorker(1.0D);
		}
		check(crank.total() == 150.0D && !crank.hasWork(), "a crank holds " + crank.total());
		check(line[2] instanceof ShaftBlockEntity last && last.previous() == line[1] && ((ShaftBlockEntity) line[1]).previous() == null && last.next() == null, "shafts in a line do not know each other");
		h.onEachTick(() -> {
			double sum = 0.0D;
			for (TorqueBlockEntity t : line) {
				sum += t.total();
			}
			for (ResearchStationBlockEntity e : ends) {
				sum += e.energy();
			}
			check(h.getTick() >= 200 || sum <= 150.0D + 1.0E-9D && sum > 149.0D, "150 became " + sum);
		});
		h.runAtTickTime(200, () -> {
			for (ResearchStationBlockEntity e : ends) {
				check(near(e.energy(), 50.0D, 1.5D), "not shared evenly: " + ends[0].energy() + ", " + ends[1].energy() + ", " + ends[2].energy());
			}
			check(!line[1].takesTorque(Direction.EAST) && line[1].addTorque(Direction.EAST, 5.0D) == 0.0D && line[1].addTorque(Direction.WEST, 500.0D) <= 32.0D && line[1].addTorque(Direction.WEST, -5.0D) == 0.0D, "a shaft takes at the wrong end, or too much");
			h.succeed();
		});
	}

	/** Forge Energy: ten for one; whole units only, and a tiny room is no room. */
	@GameTest(template = EMPTY)
	public static void forgeEnergyIsNeverFree(GameTestHelper h) {
		ShaftBlockEntity shaft = put(h, 1, 1, 1, Machines.SHAFTS.get(TorqueTier.LIGHT).get(), Direction.EAST);
		BlockPos at = shaft.getBlockPos();
		IEnergyStorage back = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, at, Direction.WEST);
		IEnergyStorage front = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, at, Direction.EAST);
		check(back != null && back.canReceive() && !back.canExtract() && back.getMaxEnergyStored() == 320, "no Forge Energy at the back");
		check(front != null && !front.canReceive() && front.receiveEnergy(100, false) == 0 && front.extractEnergy(100, false) == 0, "the front takes, or can be drained");
		check(h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, at, Direction.UP) == null, "a side without an axle takes Forge Energy");
		check(back.receiveEnergy(100, true) == 100 && shaft.total() == 0.0D, "a trial changed something");
		int paid = 0;
		for (int i = 0; i < 500; i++) {
			paid += back.receiveEnergy(1, false);
		}
		check(paid == 320 && near(shaft.total(), 32.0D, 1.0E-9D), paid + " paid for " + shaft.total());
		ShaftBlockEntity other = put(h, 1, 3, 1, Machines.SHAFTS.get(TorqueTier.LIGHT).get(), Direction.EAST);
		other.addTorque(Direction.WEST, 31.95D);
		IEnergyStorage almost = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, other.getBlockPos(), Direction.WEST);
		check(almost.receiveEnergy(1000, false) == 0 && other.total() == 31.95D, "half a unit of room was filled for nothing: " + other.total());
		check(back.receiveEnergy(-5, false) == 0, "less than nothing taken");
		// out into another mod's machine, which has room for 7
		EnergyStorage foreign = new EnergyStorage(7);
		FOREIGN.put(h.absolutePos(new BlockPos(2, 1, 1)), foreign);
		h.setBlock(new BlockPos(2, 1, 1), Blocks.LODESTONE);
		h.runAtTickTime(20, () -> {
			FOREIGN.remove(h.absolutePos(new BlockPos(2, 1, 1)));
			check(foreign.getEnergyStored() == 7 && near(shaft.total(), 31.3D, 0.1D) && shaft.total() <= 31.3D, foreign.getEnergyStored() + " arrived, " + shaft.total() + " left of 32");
			h.succeed();
		});
	}

	@GameTest(template = EMPTY, batch = "torqueRate")
	public static void forgeEnergyCanBeSwitchedOff(GameTestHelper h) {
		ShaftBlockEntity shaft = put(h, 1, 1, 1, Machines.SHAFTS.get(TorqueTier.HEAVY).get(), Direction.UP);
		IEnergyStorage back = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, shaft.getBlockPos(), Direction.DOWN);
		try {
			Settings.set(AWAutomationConfig.TORQUE_RATE, 0.0D);
			check(back.receiveEnergy(100, false) == 0 && back.getMaxEnergyStored() == 0, "takes Forge Energy at a rate of 0");
			Settings.set(AWAutomationConfig.TORQUE_RATE, 2.5D);
			check(back.receiveEnergy(5, false) == 5 && near(shaft.total(), 2.0D, 1.0E-9D), "5 at a rate of 2.5 are " + shaft.total());
		}
		finally {
			Settings.set(AWAutomationConfig.TORQUE_RATE, 10.0D);
		}
		h.succeed();
	}

	/** Filled while a signal holds it back, emptied afterwards; built on at both ends and broken into two. */
	@GameTest(template = EMPTY, timeoutTicks = 400)
	public static void flywheelsKeepWhatTheyHold(GameTestHelper h) {
		for (int y = 2; y <= 3; y++) {
			h.setBlock(new BlockPos(3, y, 3), Machines.FLYWHEELS.get(TorqueTier.LIGHT).get());
		}
		TorqueBlockEntity control = put(h, 3, 4, 3, Machines.CONTROLLERS.get(TorqueTier.LIGHT).get(), Direction.EAST);
		h.setBlock(new BlockPos(3, 5, 3), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.POWERED, true));
		ResearchStationBlockEntity end = barrel(h, 4, 4, 3);
		double[] given = {0.0D};
		h.onEachTick(() -> {
			if (h.getTick() > 5 && h.getTick() <= 105) {
				given[0] += control.addTorque(Direction.WEST, 32.0D);
			}
			check(control.total() + end.energy() <= given[0] + 1.0E-6D, given[0] + " became " + (control.total() + end.energy()));
		});
		h.runAtTickTime(110, () -> {
			FlywheelBlockEntity whole = (FlywheelBlockEntity) wheel(h, 3, 3, 3).whole();
			check(whole == wheel(h, 3, 2, 3) && whole.height() == 2 && whole.most() == 19200.0D, "two blocks do not make a flywheel");
			check(end.energy() == 0.0D && given[0] > 3000.0D && near(control.total(), given[0], 5.0D), given[0] + " given, " + control.total() + " there, " + end.energy() + " let through");
			h.setBlock(new BlockPos(3, 1, 3), Machines.FLYWHEELS.get(TorqueTier.LIGHT).get()); // the lowest one counts, so all of it moves
		});
		h.runAtTickTime(115, () -> {
			FlywheelBlockEntity whole = (FlywheelBlockEntity) wheel(h, 3, 3, 3).whole();
			check(whole == wheel(h, 3, 1, 3) && near(whole.energy(), given[0] - 32.0D, 5.0D) && ((FlywheelBlockEntity) wheel(h, 3, 2, 3)).energy() == 0.0D, "built on, it holds " + whole.energy());
			h.setBlock(new BlockPos(2, 2, 3), Machines.FLYWHEELS.get(TorqueTier.LIGHT).get()); // no shape any more
		});
		h.runAtTickTime(120, () -> {
			check(wheel(h, 3, 3, 3).whole() == null && near(((FlywheelBlockEntity) wheel(h, 3, 1, 3)).energy(), given[0] - 32.0D, 5.0D), "without a shape it works or has lost its energy");
			h.setBlock(new BlockPos(2, 2, 3), Machines.FLYWHEELS.get(TorqueTier.HEAVY).get()); // another kind does not count
		});
		h.runAtTickTime(125, () -> {
			check(near(control.total(), given[0], 8.0D), control.total() + " of " + given[0] + " after repairs");
			h.setBlock(new BlockPos(3, 5, 3), Blocks.AIR);
		});
		h.runAtTickTime(200, () -> {
			check(end.energy() == 1600.0D && near(control.total() + end.energy(), given[0], 10.0D), end.energy() + " let through, " + control.total() + " there");
			h.setBlock(new BlockPos(3, 1, 3), Blocks.AIR); // with the block that holds it, the energy is gone
		});
		h.runAtTickTime(205, () -> {
			check(((FlywheelBlockEntity) wheel(h, 3, 2, 3).whole()).energy() < 33.0D && wheel(h, 3, 3, 3).whole().height() == 2, "energy came back");
			h.succeed();
		});
	}

	private static WheelBlockEntity wheel(GameTestHelper h, int x, int y, int z) {
		return (WheelBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(x, y, z)));
	}

	@GameTest(template = EMPTY)
	public static void largeFlywheels(GameTestHelper h) {
		BlockPos.betweenClosed(new BlockPos(2, 1, 2), new BlockPos(4, 3, 4)).forEach(p -> h.setBlock(p, Machines.FLYWHEELS.get(TorqueTier.HEAVY).get()));
		h.runAtTickTime(5, () -> {
			FlywheelBlockEntity whole = (FlywheelBlockEntity) wheel(h, 4, 3, 2).whole();
			check(whole == wheel(h, 3, 1, 3) && whole.width() == 3 && whole.height() == 3 && whole.most() == 27 * 24000.0D, "27 blocks do not make a large flywheel");
			CompoundTag saved = whole.saveWithoutMetadata(h.getLevel().registryAccess());
			check(!saved.contains("LEGACY") && saved.getInt("height") == 3, "not saved");
			h.setBlock(new BlockPos(2, 2, 2), Blocks.AIR);
		});
		h.runAtTickTime(10, () -> {
			check(wheel(h, 4, 3, 2).whole() == null && wheel(h, 3, 1, 3).whole() == null, "a hole does not matter");
			h.succeed();
		});
	}

	/** Five high: five in a tick. A hole stops them, mending starts them again. */
	@GameTest(template = EMPTY, timeoutTicks = 200)
	public static void windmillsNeedWholeSails(GameTestHelper h) {
		BlockPos.betweenClosed(new BlockPos(4, 1, 5), new BlockPos(8, 5, 5)).forEach(p -> h.setBlock(p, Machines.SAIL.get()));
		TorqueBlockEntity mill = put(h, 6, 3, 4, Machines.WINDMILL.get(), Direction.NORTH);
		ResearchStationBlockEntity end = barrel(h, 6, 3, 3);
		double[] seen = new double[2];
		h.runAtTickTime(10, () -> {
			SailBlockEntity middle = (SailBlockEntity) wheel(h, 4, 1, 5).whole();
			check(middle == wheel(h, 6, 3, 5) && middle.height() == 5 && middle.direction() == Direction.NORTH && h.getBlockState(new BlockPos(8, 5, 5)).getValue(SailBlock.FORMED), "25 blocks are no sails");
			seen[0] = end.energy() + mill.total();
		});
		h.runAtTickTime(50, () -> {
			check(near(end.energy() + mill.total() - seen[0], 200.0D, 6.0D), "made " + (end.energy() + mill.total() - seen[0]) + " in 40 ticks");
			h.setBlock(new BlockPos(4, 1, 5), Blocks.AIR);
		});
		h.runAtTickTime(55, () -> {
			check(!h.getBlockState(new BlockPos(8, 5, 5)).getValue(SailBlock.FORMED) && wheel(h, 6, 3, 5).whole() == null, "turns with a hole");
			seen[1] = end.energy() + mill.total();
		});
		h.runAtTickTime(75, () -> {
			check(end.energy() + mill.total() <= seen[1], "broken sails made something");
			h.setBlock(new BlockPos(4, 1, 5), Machines.SAIL.get());
		});
		h.runAtTickTime(100, () -> {
			check(end.energy() + mill.total() > seen[1] + 90.0D, "mended sails stand still");
			h.succeed();
		});
	}

	@GameTest(template = EMPTY, timeoutTicks = 200)
	public static void waterWheelsNeedWater(GameTestHelper h) {
		// a basin three wide below the wheel, which hangs south of the machine
		BlockPos.betweenClosed(new BlockPos(3, 1, 3), new BlockPos(9, 2, 7)).forEach(p -> h.setBlock(p, Blocks.STONE));
		BlockPos.betweenClosed(new BlockPos(5, 2, 5), new BlockPos(7, 2, 5)).forEach(p -> h.setBlock(p, Blocks.WATER));
		TorqueBlockEntity wheel = put(h, 6, 3, 4, Machines.WATER_WHEEL.get(), Direction.NORTH);
		ResearchStationBlockEntity end = barrel(h, 6, 3, 3);
		double[] seen = new double[1];
		h.runAtTickTime(30, () -> seen[0] = end.energy() + wheel.total());
		h.runAtTickTime(70, () -> {
			check(near(end.energy() + wheel.total() - seen[0], 40.0D, 1.5D), "made " + (end.energy() + wheel.total() - seen[0]) + " in 40 ticks");
			h.setBlock(new BlockPos(5, 4, 5), Blocks.STONE);
		});
		h.runAtTickTime(95, () -> seen[0] = end.energy() + wheel.total());
		h.runAtTickTime(130, () -> {
			check(end.energy() + wheel.total() <= seen[0], "turns through stone");
			h.succeed();
		});
	}

	/** A farm that nobody works at. */
	@GameTest(template = EMPTY, timeoutTicks = 300)
	public static void stirlingEnginesDriveSites(GameTestHelper h) {
		StirlingBlockEntity engine = put(h, 1, 1, 1, Machines.STIRLING.get(), Direction.EAST);
		WorkSiteBlockEntity site = put(h, 2, 1, 1, AncientWarfareAutomation.CROP_FARM.get(), Direction.NORTH);
		site.begin(HiredGameTests.absent(), Direction.SOUTH);
		check(!engine.fuel.isItemValid(0, new ItemStack(Items.COBBLESTONE)) && engine.fuel.insertItem(0, new ItemStack(Items.STONE), false).getCount() == 1, "burns stones");
		engine.fuel.insertItem(0, new ItemStack(Items.COAL, 2), false);
		h.runAtTickTime(60, () -> {
			check(engine.fuel.getStackInSlot(0).getCount() == 1, "took more than one coal");
			check(near(site.energy() + engine.total(), 58.0D, 3.0D), "made " + (site.energy() + engine.total()) + " in 60 ticks");
		});
		h.runAtTickTime(200, () -> {
			check(site.energy() == 150.0D && ((TorqueTile) site).torqueRoom(Direction.UP) == 0.0D && engine.total() > 20.0D, "the farm holds " + site.energy() + ", the engine " + engine.total());
			StirlingBlockEntity lava = put(h, 1, 3, 1, Machines.STIRLING.get(), Direction.NORTH);
			lava.fuel.insertItem(0, new ItemStack(Items.LAVA_BUCKET), false);
		});
		h.runAtTickTime(210, () -> {
			StirlingBlockEntity lava = (StirlingBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(1, 3, 1)));
			check(lava.fuel.getStackInSlot(0).is(Items.BUCKET), "the bucket burnt too");
			h.succeed();
		});
	}

	/** Everything a machine holds is there again after saving, and a hammer turns it any way. */
	@GameTest(template = EMPTY)
	public static void machinesAreSavedAndTurned(GameTestHelper h) {
		SidedBlockEntity junction = put(h, 1, 1, 1, Machines.JUNCTIONS.get(TorqueTier.LIGHT).get(), Direction.EAST);
		junction.addTorque(Direction.WEST, 20.0D);
		junction.addTorque(Direction.UP, 7.0D);
		check(junction.addTorque(Direction.EAST, 7.0D) == 0.0D, "takes at the front");
		HandCrankBlockEntity crank = put(h, 1, 1, 3, Machines.HAND_CRANK.get(), Direction.EAST);
		crank.addEnergyFromWorker(2.0D);
		for (BlockEntity be : new BlockEntity[] {junction, crank}) {
			CompoundTag saved = be.saveWithFullMetadata(h.getLevel().registryAccess());
			BlockEntity copy = BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), saved, h.getLevel().registryAccess());
			check(copy instanceof TorqueBlockEntity t && t.total() == ((TorqueBlockEntity) be).total() && t.total() > 20.0D, "saved " + saved);
		}
		BlockState shaft = facing(Machines.SHAFTS.get(TorqueTier.LIGHT).get(), Direction.NORTH);
		TorqueBlock block = (TorqueBlock) shaft.getBlock();
		check(block.turned(shaft, Direction.UP).getValue(BlockStateProperties.FACING) == Direction.EAST && block.turned(shaft, Direction.EAST).getValue(BlockStateProperties.FACING).getAxis() == Direction.Axis.Y && block.turned(shaft, Direction.SOUTH) == shaft, "a hammer turns a shaft wrongly");
		for (var recipe : h.getLevel().getRecipeManager().getRecipes()) {
			made.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(recipe.value().getResultItem(h.getLevel().registryAccess()).getItem()).toString());
		}
		Machines.show(item -> check(made.contains(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.asItem()).toString()), "no recipe for " + item));
		h.succeed();
	}

	private static final java.util.Set<String> made = new java.util.HashSet<>();
}
