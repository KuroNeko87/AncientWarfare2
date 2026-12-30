package net.shadowmage.ancientwarfare.structure.building;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.structure.encounter.AdvancedSpawnerBlock;

import javax.annotation.Nullable;
import java.util.Set;

/** One place of the world as it was, for taking buildings back. */
record Snapshot(BlockState state, @Nullable CompoundTag nbt) {
	/** Counters that change by themselves and say nothing about a player's work. */
	private static final Set<String> TICKING = Set.of("Delay", "BurnTime", "CookTime", "CookTimeTotal", "TransferCooldown", "BrewTime", "last_vibration_frequency");

	/** One half of a coffin takes the other with it, which would then open and let out whoever is in it. */
	private static boolean restoring;

	/** What turns to dirt when it lies in the dark or dries out. */
	private static final Set<Block> SOIL = Set.of(Blocks.GRASS_BLOCK, Blocks.FARMLAND, Blocks.DIRT_PATH, Blocks.MYCELIUM);

	static boolean restoring() {
		return restoring;
	}

	static Snapshot take(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		BlockEntity be = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
		CompoundTag nbt = be == null ? null : be.saveWithFullMetadata(level.registryAccess());
		if (nbt != null) {
			TICKING.forEach(nbt::remove);
		}
		return new Snapshot(state, nbt);
	}

	/**
	 * Whether somebody has built or stored something here since. Falling sand, flowing water, dying grass and opened doors do not count, and
	 * neither do blocks that were taken away.
	 */
	boolean addedSince(Snapshot placed) {
		if (equals(placed) || state.isAir() || state.liquid()) {
			return false;
		}
		if (state.is(placed.state.getBlock()) && (state.getBlock() instanceof SpawnerBlock || state.getBlock() instanceof AdvancedSpawnerBlock)) {
			return false; // it has done some of its work, nothing else
		}
		return nbt != null || !state.is(placed.state.getBlock()) && !(state.is(Blocks.DIRT) && SOIL.contains(placed.state.getBlock()));
	}

	/** Without waking the neighbours; that comes when all is back. */
	void putBack(ServerLevel level, BlockPos pos) {
		Clearable.tryClear(level.getBlockEntity(pos)); // or removing the block would spill the items
		restoring = true;
		try {
			level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
		finally {
			restoring = false;
		}
		BlockEntity be = nbt == null ? null : level.getBlockEntity(pos);
		if (be != null) {
			be.loadWithComponents(nbt, level.registryAccess());
			be.setChanged();
		}
	}
}
