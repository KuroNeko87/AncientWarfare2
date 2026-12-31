package net.shadowmage.ancientwarfare.core.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** A block that a hammer turns around the side it hits, not only around the upright axis. */
public interface Turning {
	BlockState turned(BlockState state, Direction hit);
}
