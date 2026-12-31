package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.Set;

/** Blocks of one kind that touch each other, for flywheels and sails. */
record Connected(Set<BlockPos> blocks, BoundingBox box) {
	private static final int MOST = 4096;

	/** @return null if some of them may be in a chunk that is not loaded */
	@Nullable
	static Connected find(Level level, BlockPos start, Block kind) {
		Set<BlockPos> found = new LinkedHashSet<>();
		ArrayDeque<BlockPos> next = new ArrayDeque<>();
		found.add(start);
		next.add(start);
		while (!next.isEmpty() && found.size() < MOST) {
			BlockPos at = next.poll();
			for (Direction d : Direction.values()) {
				BlockPos p = at.relative(d);
				if (!found.contains(p)) {
					if (!level.isLoaded(p) && !level.isOutsideBuildHeight(p)) {
						return null;
					}
					if (level.getBlockState(p).is(kind)) {
						found.add(p);
						next.add(p);
					}
				}
			}
		}
		return new Connected(found, BoundingBox.encapsulatingPositions(found).orElseThrow());
	}

	/** Whether they fill the box. */
	boolean solid() {
		return blocks.size() == (long) box.getXSpan() * box.getYSpan() * box.getZSpan();
	}
}
