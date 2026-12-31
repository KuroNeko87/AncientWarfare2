package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

public class ShaftBlock extends TorqueBlock.SixWay {
	private static final Map<Direction.Axis, VoxelShape> SHAPES = Map.of(Direction.Axis.X, Block.box(0, 3, 3, 16, 13, 13), Direction.Axis.Y, Block.box(3, 0, 3, 13, 16, 13), Direction.Axis.Z, Block.box(3, 3, 0, 13, 13, 16));

	public ShaftBlock(TorqueTier tier, Properties properties) {
		super(tier, ShaftBlockEntity::new, properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(facing()).getAxis());
	}
}
