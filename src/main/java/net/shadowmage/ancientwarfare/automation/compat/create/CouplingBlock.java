package net.shadowmage.ancientwarfare.automation.compat.create;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.IRotate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.core.api.TorqueTile;
import net.shadowmage.ancientwarfare.core.block.Turning;

/** A shaft of Create goes in at the back, and torque comes out at the front. */
public class CouplingBlock extends DirectionalKineticBlock implements EntityBlock, Turning {
	public CouplingBlock(Properties properties) {
		super(properties);
	}

	/** With its back to a shaft of Create or its front to a machine of ours, if one of them was clicked; else away from the player. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Level level = context.getLevel();
		Direction face = context.getClickedFace();
		BlockPos clicked = context.getClickedPos().relative(face.getOpposite());
		BlockState there = level.getBlockState(clicked);
		Direction front = context.getNearestLookingDirection();
		if (there.getBlock() instanceof IRotate shaft && shaft.hasShaftTowards(level, clicked, there, face)) {
			front = face;
		} else if (level.getBlockEntity(clicked) instanceof TorqueTile machine && machine.takesTorque(face)) {
			front = face.getOpposite();
		}
		return defaultBlockState().setValue(FACING, front);
	}

	@Override
	public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
		return face == state.getValue(FACING).getOpposite();
	}

	@Override
	public Direction.Axis getRotationAxis(BlockState state) {
		return state.getValue(FACING).getAxis();
	}

	@Override
	public BlockState turned(BlockState state, Direction hit) {
		Direction now = state.getValue(FACING);
		return state.setValue(FACING, now.getAxis() == hit.getAxis() ? now.getOpposite() : now.getClockWise(hit.getAxis()));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new CouplingBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return (l, pos, s, be) -> ((CouplingBlockEntity) be).tick();
	}
}
