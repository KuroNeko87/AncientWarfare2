package net.shadowmage.ancientwarfare.automation.site;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.automation.compat.SereneSeasons;
import net.shadowmage.ancientwarfare.core.access.Integration;

/** What grows when. Without a mod for seasons, everything always. */
final class Seasons {
	private Seasons() {}

	private static int outOfSeason(ServerLevel level, BlockPos pos, BlockState crop) {
		return Integration.SERENE_SEASONS.active() ? SereneSeasons.outOfSeason(level, pos, crop) : 0;
	}

	/** What only grows more slowly may be planted. */
	static boolean mayPlant(ServerLevel level, BlockPos pos, BlockState crop) {
		return outOfSeason(level, pos, crop) <= 1;
	}

	/** For a player, bone meal works one time in six on what grows slowly, and never on what does not grow. Here a try in vain costs nothing. */
	static boolean mayFertilize(ServerLevel level, BlockPos pos, BlockState crop) {
		int out = outOfSeason(level, pos, crop);
		return out == 0 || out == 1 && level.random.nextInt(6) == 0;
	}
}
