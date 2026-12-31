package net.shadowmage.ancientwarfare.gametest;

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
				});
				return true;
			}
			default -> {}
		}
		return false;
	}
}
