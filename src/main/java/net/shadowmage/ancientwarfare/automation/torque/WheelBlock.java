package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** Part of a flywheel or of sails. New ones look around by themselves; those beside a broken one are asked to. */
public abstract class WheelBlock extends BaseEntityBlock {
	protected WheelBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> of) {
		return level.isClientSide ? (l, pos, s, wheel) -> ((WheelBlockEntity) wheel).clientTick() : (l, pos, s, wheel) -> ((WheelBlockEntity) wheel).serverTick((ServerLevel) l);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
		super.onRemove(state, level, pos, now, moving);
		if (!state.is(now.getBlock())) {
			for (Direction d : Direction.values()) {
				if (level.isLoaded(pos.relative(d)) && level.getBlockEntity(pos.relative(d)) instanceof WheelBlockEntity wheel) {
					wheel.check();
				}
			}
		}
	}
}
