package net.shadowmage.ancientwarfare.testmod;

import net.minecraft.SharedConstants;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.gametest.framework.MultipleTestTracker;
import net.minecraft.world.level.block.Rotation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLLoader;

import net.shadowmage.ancientwarfare.gametest.BuildingGameTests;
import net.shadowmage.ancientwarfare.gametest.EncounterGameTests;
import net.shadowmage.ancientwarfare.gametest.ResearchGameTests;

import java.util.ArrayList;

/** Forge leaves GameTests out of finished servers; this brings them back for the test jar (gradlew gametestJar). */
@Mod("awtests")
public class TestServerMod {
	private MultipleTestTracker tracker;

	public TestServerMod() {
		if (!FMLLoader.isProduction()) {
			return;
		}
		for (Class<?> tests : new Class<?>[] {BuildingGameTests.class, EncounterGameTests.class, ResearchGameTests.class}) {
			GameTestRegistry.register(tests);
		}
		MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> event.getDispatcher().register(Commands.literal("awtest").requires(s -> s.hasPermission(4)).executes(c -> {
			tracker = new MultipleTestTracker(GameTestRunner.runTests(new ArrayList<>(GameTestRegistry.getAllTestFunctions()), new BlockPos(0, -59, 0), Rotation.NONE,
					c.getSource().getLevel(), GameTestTicker.SINGLETON, 8));
			return tracker.getTotalCount();
		})));
		MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.EntityLeaveLevelEvent event) -> {
			if (event.getEntity() instanceof net.minecraft.world.entity.Mob mob && !(mob instanceof net.minecraft.world.entity.ambient.Bat) && !event.getLevel().isClientSide() && mob.getPersistentData().contains("aw_encounter")) {
				System.out.println("AWLEFT " + mob + " " + mob.getRemovalReason() + " health " + mob.getHealth() + " tick " + mob.tickCount + " by " + java.util.Arrays.stream(Thread.currentThread().getStackTrace()).skip(3).limit(9)
						.map(f -> f.getClassName().replaceAll(".*\\.", "") + "." + f.getMethodName()).toList());
			}
		});
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END && !SharedConstants.IS_RUNNING_IN_IDE) {
				GameTestTicker.SINGLETON.tick();
				if (tracker != null && tracker.isDone()) {
					System.out.println("AWTEST DONE: " + tracker.getTotalCount() + " tests, " + tracker.getFailedRequiredCount() + " failed");
					tracker = null;
				}
			}
		});
	}
}
