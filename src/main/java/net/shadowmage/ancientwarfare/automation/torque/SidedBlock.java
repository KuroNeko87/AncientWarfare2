package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Junction or distributor, with an arm towards each neighbour it is connected to. */
public class SidedBlock extends TorqueBlock.SixWay {
	private static final VoxelShape[] SHAPES = new VoxelShape[64];
	final boolean spreads;

	static {
		VoxelShape[] arms = {Block.box(3, 0, 3, 13, 3, 13), Block.box(3, 13, 3, 13, 16, 13), Block.box(3, 3, 0, 13, 13, 3), Block.box(3, 3, 13, 13, 13, 16), Block.box(0, 3, 3, 3, 13, 13), Block.box(13, 3, 3, 16, 13, 13)};
		for (int i = 0; i < SHAPES.length; i++) {
			SHAPES[i] = Block.box(3, 3, 3, 13, 13, 13);
			for (Direction d : Direction.values()) {
				SHAPES[i] = (i & 1 << d.ordinal()) == 0 ? SHAPES[i] : Shapes.or(SHAPES[i], arms[d.ordinal()]);
			}
		}
	}

	public SidedBlock(TorqueTier tier, boolean spreads, Properties properties) {
		super(tier, SidedBlockEntity::new, properties.dynamicShape());
		this.spreads = spreads;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES[level.getBlockEntity(pos) instanceof SidedBlockEntity be ? be.connected() : 0];
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
		super.neighborChanged(state, level, pos, block, from, moving);
		if (level.getBlockEntity(pos) instanceof SidedBlockEntity be) {
			be.lookAgain();
		}
	}
}
