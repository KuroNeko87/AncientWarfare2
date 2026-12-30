package net.shadowmage.ancientwarfare.automation.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import sereneseasons.init.ModConfig;
import sereneseasons.init.ModFertility;

/** Serene Seasons 10. Nothing outside this class names it, and nobody comes here without it. */
public final class SereneSeasons {
	/** How far that mod looks up for the roof of a greenhouse. */
	private static final int ROOF = 16;

	private SereneSeasons() {}

	/** 0: grows as ever; else what the mod is set to do with it out of season, plus one: 1 grows slowly, 2 does not grow, 3 is destroyed. */
	public static int outOfSeason(ServerLevel level, BlockPos pos, BlockState crop) {
		if (!ModConfig.fertility.seasonalCrops || !ModFertility.isCrop(crop) || ModFertility.isCropFertile(BuiltInRegistries.BLOCK.getKey(crop.getBlock()).toString(), level, pos)) {
			return 0;
		}
		for (int i = 1; i <= ROOF; i++) {
			if (level.getBlockState(pos.above(i)).is(Tags.Blocks.GLASS_BLOCKS)) {
				return 0;
			}
		}
		return 1 + ModConfig.fertility.outOfSeasonCropBehavior;
	}
}
