package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.automation.farm.CropFarmBlockEntity;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.site.WorkEnergy;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.shadowmage.ancientwarfare.automation.item.SiteUpgrade.*;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;

/** X-04: what work costs. In a batch of its own, one after the other, because it changes settings that all work sites use. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class WorkEnergyGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final BlockPos SITE = new BlockPos(4, 1, 2);
	private static final Map<SiteUpgrade, Double> MEANT = Map.of(TOOL_QUALITY_1, 0.05D, TOOL_QUALITY_2, 0.15D, TOOL_QUALITY_3, 0.25D, ENCHANTED_TOOLS_1, 0.05D, ENCHANTED_TOOLS_2, 0.1D);

	@AfterBatch(batch = "energySettings")
	public static void restore(ServerLevel level) {
		defaults();
	}

	private static void defaults() {
		Settings.set(AWCoreConfig.ENERGY_PER_WORK_UNIT, 50.0D);
		Settings.set(AWAutomationConfig.LEGACY_EFFICIENCY, false);
		Settings.set(AWAutomationConfig.MOST_EFFICIENCY, 0.35D);
		Settings.set(AWAutomationConfig.ENERGY_MULTIPLIER, 1.0D);
		MEANT.forEach((u, v) -> Settings.set(AWAutomationConfig.EFFICIENCY.get(u), v));
	}

	private static void costs(Set<SiteUpgrade> upgrades, double share, double wanted) {
		double cost = WorkEnergy.cost(upgrades, share);
		check(Math.abs(cost - wanted) < 1.0E-9D, upgrades + " at " + share + " cost " + cost + " and not " + wanted);
	}

	private static Set<SiteUpgrade> with(SiteUpgrade... upgrades) {
		Set<SiteUpgrade> out = EnumSet.noneOf(SiteUpgrade.class);
		java.util.Collections.addAll(out, upgrades);
		return out;
	}

	private static CropFarmBlockEntity farm(GameTestHelper h) {
		BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(8, 0, 8)).forEach(p -> h.setBlock(p, Blocks.DIRT));
		h.setBlock(SITE, AncientWarfareAutomation.CROP_FARM.get());
		CropFarmBlockEntity farm = (CropFarmBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(SITE));
		farm.begin(new Owner(UUID.randomUUID(), "energy"), Direction.SOUTH);
		return farm;
	}

	private static int tilled(GameTestHelper h) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 0, 3), new BlockPos(6, 0, 6))) {
			n += h.getBlockState(p).is(Blocks.FARMLAND) ? 1 : 0;
		}
		return n;
	}

	/** The defaults as they are in the file, before anything is changed. */
	@GameTest(template = EMPTY, batch = "energyDefaults")
	public static void upgradesSaveWhatWasMeant(GameTestHelper h) {
		check(!AWAutomationConfig.LEGACY_EFFICIENCY.get() && AWAutomationConfig.MOST_EFFICIENCY.get() == 0.35D && AWAutomationConfig.ENERGY_MULTIPLIER.get() == 1.0D && AWAutomationConfig.EFFICIENCY.size() == 5, "defaults");
		costs(with(), 1.0D, 50.0D);
		costs(with(), 0.2D, 10.0D);
		MEANT.forEach((u, saving) -> costs(with(u), 1.0D, 50.0D * (1.0D - saving)));
		for (SiteUpgrade other : SiteUpgrade.values()) {
			if (!MEANT.containsKey(other)) {
				costs(with(other), 1.0D, 50.0D);
			}
		}
		for (SiteUpgrade tool : new SiteUpgrade[] {TOOL_QUALITY_1, TOOL_QUALITY_2, TOOL_QUALITY_3}) {
			for (SiteUpgrade book : new SiteUpgrade[] {ENCHANTED_TOOLS_1, ENCHANTED_TOOLS_2}) {
				costs(with(tool, book, SIZE_LARGE), 0.5D, 25.0D * (1.0D - MEANT.get(tool) - MEANT.get(book)));
			}
		}
		costs(with(TOOL_QUALITY_3, ENCHANTED_TOOLS_2), 1.0D, 32.5D);
		double faster = WorkEnergy.cost(with(), 1.0D) / WorkEnergy.cost(with(TOOL_QUALITY_3, ENCHANTED_TOOLS_2), 1.0D);
		check(faster > 1.538D && faster < 1.539D, "at most " + faster + " times as much work for the same energy");
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = "energySettings")
	public static void settingsCannotBreakTheCost(GameTestHelper h) {
		try {
			Set<SiteUpgrade> best = with(TOOL_QUALITY_3, ENCHANTED_TOOLS_2);
			// As 1.12.2 counted: (50 - 0.35) / 5.
			Settings.set(AWAutomationConfig.LEGACY_EFFICIENCY, true);
			costs(best, 1.0D, 49.65D);
			costs(best, 0.2D, 9.93D);
			costs(with(TOOL_QUALITY_1), 1.0D, 49.95D);
			costs(with(), 1.0D, 50.0D);
			Settings.set(AWCoreConfig.ENERGY_PER_WORK_UNIT, 0.1D);
			check(WorkEnergy.cost(best, 1.0D) > 0.0D, "the old way gave work away with a small unit");
			defaults();
			// Own values, and the limit for all together.
			Settings.set(AWAutomationConfig.EFFICIENCY.get(TOOL_QUALITY_3), 0.5D);
			costs(with(TOOL_QUALITY_3), 1.0D, 32.5D);
			Settings.set(AWAutomationConfig.MOST_EFFICIENCY, 0.9D);
			costs(best, 1.0D, 20.0D);
			Settings.set(AWAutomationConfig.EFFICIENCY.get(ENCHANTED_TOOLS_2), 0.95D);
			costs(best, 1.0D, 5.0D);
			Settings.set(AWAutomationConfig.MOST_EFFICIENCY, 0.0D);
			costs(best, 1.0D, 50.0D);
			Settings.set(AWAutomationConfig.ENERGY_MULTIPLIER, 2.5D);
			costs(with(), 0.2D, 25.0D);
			defaults();
			// The largest cost there can be is still what a site can store.
			Settings.set(AWAutomationConfig.ENERGY_MULTIPLIER, 3.0D);
			costs(with(), 1.0D, 150.0D);
			defaults();
			Settings.set(AWCoreConfig.ENERGY_PER_WORK_UNIT, 0.0D);
			check(WorkEnergy.cost(with(), 1.0D) == Double.POSITIVE_INFINITY, "without a unit of work everything is free");
			// Whatever somebody writes past the checks of the file.
			for (double bad : new double[] {-1.0D, 5.0D, Double.NaN, Double.POSITIVE_INFINITY}) {
				double cost = WorkEnergy.cost(50.0D, 1.0D, bad, false, 1.0D);
				check(cost >= 2.5D - 1.0E-9D && cost <= 50.0D, "efficiency " + bad + " costs " + cost);
				check(!(WorkEnergy.cost(50.0D, 1.0D, 0.1D, false, bad == 5.0D ? 0.0D : bad) <= 0.0D), "multiplier " + bad);
			}
			for (var spec : AWAutomationConfig.EFFICIENCY.values()) {
				check(!spec.getSpec().test(1.0D) && !spec.getSpec().test(-0.1D) && !spec.getSpec().test("much") && spec.getSpec().test(0.95D), "the file takes a wrong efficiency");
			}
			check(!AWAutomationConfig.ENERGY_MULTIPLIER.getSpec().test(0.0D) && !AWAutomationConfig.ENERGY_MULTIPLIER.getSpec().test(3.1D) && !AWAutomationConfig.MOST_EFFICIENCY.getSpec().test(1.0D), "the file takes a wrong limit");
		}
		finally {
			defaults();
		}
		h.succeed();
	}

	/** What is asked for is what is paid, also in fractions, and over a save. Best upgrades: 6.5 for a field. */
	@GameTest(template = EMPTY, batch = "energyWorld", timeoutTicks = 500)
	public static void whatIsAskedForIsPaid(GameTestHelper h) {
		CropFarmBlockEntity farm = farm(h);
		check(farm.improve(TOOL_QUALITY_3) && farm.improve(ENCHANTED_TOOLS_2), "upgrades");
		farm.addEnergyFromWorker(6.49D / 50.0D);
		h.runAtTickTime(80, () -> {
			check(tilled(h) == 0 && Math.abs(farm.energy() - 6.49D) < 1.0E-9D, "worked with too little energy: " + tilled(h) + " fields, " + farm.energy());
			farm.addEnergyFromWorker(20.0D / 50.0D);
		});
		h.runAtTickTime(160, () -> {
			check(tilled(h) == 4 && Math.abs(farm.energy() - 0.49D) < 1.0E-9D, "26.49 units: " + tilled(h) + " fields, " + farm.energy() + " left");
			CompoundTag saved = farm.saveWithoutMetadata(h.getLevel().registryAccess());
			CropFarmBlockEntity read = new CropFarmBlockEntity(farm.getBlockPos(), farm.getBlockState());
			read.loadWithComponents(saved, h.getLevel().registryAccess());
			check(read.energy() == farm.energy() && read.upgrades().equals(farm.upgrades()) && Math.abs(WorkEnergy.cost(read.upgrades(), 0.2D) - 6.5D) < 1.0E-9D, "after loading " + read.energy() + ", " + read.upgrades());
			farm.loadWithComponents(saved, h.getLevel().registryAccess());
			farm.addEnergyFromWorker(6.01D / 50.0D);
		});
		h.runAtTickTime(240, () -> {
			check(tilled(h) == 5 && farm.energy() >= 0.0D && farm.energy() < 1.0E-6D, "after loading: " + tilled(h) + " fields, " + farm.energy() + " left");
			h.succeed();
		});
	}
}
