package net.shadowmage.ancientwarfare.structure.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.shadowmage.ancientwarfare.automation.farm.TreeFinder;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;

/** What counts as the ground of the world, and digging in it. */
public final class Ground {
	/** What stands on the ground, such as trees and pumpkins. Whatever nobody bumps into does so anyway. */
	public static final TagKey<Block> COVER = TagKey.create(Registries.BLOCK, AncientWarfareStructure.id("worldgen_cover"));
	/** What a building may stand on. Water too, but not lava. */
	public static final TagKey<Block> SOIL = TagKey.create(Registries.BLOCK, AncientWarfareStructure.id("worldgen_soil"));

	private Ground() {}

	/** As the world was made, without loading it. */
	public static Holder<Biome> biome(ServerLevel level, int x, int z) {
		var chunks = level.getChunkSource();
		return chunks.getGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(level.getSeaLevel()), QuartPos.fromBlock(z), chunks.randomState().sampler());
	}

	static boolean water(BlockState state) {
		return state.getFluidState().is(FluidTags.WATER) && !state.blocksMotion();
	}

	static boolean lava(BlockState state) {
		return state.getFluidState().is(FluidTags.LAVA);
	}

	public static boolean cover(BlockState state) {
		return state.is(COVER) || state.getFluidState().isEmpty() && !state.blocksMotion();
	}

	public static boolean soil(BlockState state) {
		return state.is(SOIL) || water(state);
	}

	/** The highest block of the ground there; below the world if there is none. Under a ceiling, as in the nether, it is the level of the sea. */
	public static int top(ServerLevel level, int x, int z, boolean belowWater) {
		return top(level, x, z, belowWater, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
	}

	static int top(ServerLevel level, int x, int z, boolean belowWater, int from) {
		if (level.dimensionType().hasCeiling()) {
			return level.getSeaLevel() - 1;
		}
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, from, z);
		for (int y = from; y >= level.getMinBuildHeight(); y--) {
			BlockState state = level.getBlockState(pos.setY(y));
			if (!cover(state) && !(belowWater && water(state))) {
				return y;
			}
		}
		return level.getMinBuildHeight() - 1;
	}

	public static void set(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	/** Away with it, and with a tree as a whole. */
	public static void clear(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.isAir()) {
			return;
		}
		if (state.is(BlockTags.LOGS)) {
			TreeFinder.Tree tree = TreeFinder.find(level, pos);
			tree.leaves().forEach(p -> set(level, p, Blocks.AIR.defaultBlockState()));
			tree.trunk().forEach(p -> set(level, p, Blocks.AIR.defaultBlockState()));
		}
		set(level, pos.immutable(), Blocks.AIR.defaultBlockState());
	}

	/** What lies under this block when something comes on top. */
	public static BlockState under(BlockState top) {
		return top.is(Blocks.GRASS_BLOCK) || top.is(Blocks.PODZOL) || top.is(Blocks.MYCELIUM) || top.is(Blocks.DIRT_PATH) || top.is(Blocks.FARMLAND) ? Blocks.DIRT.defaultBlockState() : top;
	}

	/** To fill holes with: the ground of the place, or dirt where that would run away or fall. */
	static BlockState filling(ServerLevel level, int x, int y, int z) {
		BlockState there = y < level.getMinBuildHeight() ? Blocks.DIRT.defaultBlockState() : under(level.getBlockState(new BlockPos(x, y, z)));
		return there.is(SOIL) && there.getFluidState().isEmpty() && !there.hasBlockEntity() ? there : Blocks.DIRT.defaultBlockState();
	}
}
