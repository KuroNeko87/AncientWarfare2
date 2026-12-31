package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;

import javax.annotation.Nullable;

/** The sails of a windmill: a square of 5, 7, 9 or more blocks that is one thick. */
public class SailBlockEntity extends WheelBlockEntity {
	private double wind;
	/** Whether they stand from north to south, so that the axle goes from west to east. */
	private boolean narrow;

	public SailBlockEntity(BlockPos pos, BlockState state) {
		super(Machines.SAIL_ENTITY.get(), pos, state);
	}

	public Direction direction() {
		return narrow ? Direction.WEST : Direction.NORTH;
	}

	/** What the wind has brought since the last tick, once. */
	double takeWind() {
		double w = wind;
		wind = 0.0D;
		return w;
	}

	@Nullable
	@Override
	protected BlockPos middleOf(Connected all) {
		int x = all.box().getXSpan(), y = all.box().getYSpan(), z = all.box().getZSpan();
		return y >= 5 && y % 2 == 1 && (x == 1 && z == y || z == 1 && x == y) && all.solid() ? all.box().getCenter() : null;
	}

	@Override
	protected void belong(@Nullable BlockPos now, int width, int height, boolean narrow) {
		this.narrow = narrow;
		super.belong(now, width, height, narrow);
		if (getBlockState().getValue(SailBlock.FORMED) != (now != null)) {
			level.setBlock(worldPosition, getBlockState().setValue(SailBlock.FORMED, now != null), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	protected void work(ServerLevel level) {
		wind = isMiddle() ? height * AWAutomationConfig.WINDMILL.get() : 0.0D;
	}

	@Override
	protected double turning() {
		return isMiddle() && AWAutomationConfig.TORQUE_ANIMATIONS.get() ? TorqueBlockEntity.FASTEST / 5.0D : 0.0D;
	}

	@Override
	protected void writeShown(CompoundTag tag) {
		super.writeShown(tag);
		tag.putBoolean("narrow", narrow);
	}

	@Override
	protected void readShown(CompoundTag tag) {
		super.readShown(tag);
		narrow = tag.getBoolean("narrow");
	}
}
