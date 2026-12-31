package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;

/** The wheel hangs behind it, two blocks high and three wide, over water or beside a waterfall. */
public class WaterWheelBlockEntity extends SingleCellBlockEntity {
	private enum Place {AIR, WATER, OTHER}

	private boolean runs;
	/** Which way it turns: -1, 1, or 0 over water that stands. */
	private int way = 1;
	private int untilLook;
	private final Axle wheel = new Axle();

	public WaterWheelBlockEntity(BlockPos pos, BlockState state) {
		super(Machines.WATER_WHEEL_ENTITY.get(), pos, state);
	}

	@Override
	protected TorqueCell cell() {
		return new TorqueCell(() -> 0.0D, () -> 4.0D, TorqueTier.LIGHT::flow, TorqueTier.LIGHT::keep);
	}

	public boolean runs() {
		return runs;
	}

	@Override
	protected void work(ServerLevel level) {
		super.work(level);
		if (--untilLook <= 0) {
			untilLook = 20;
			boolean had = runs;
			int turned = way;
			look(level);
			if (runs != had || way != turned) {
				show();
			}
		}
		if (runs) {
			cell.set(cell.energy() + AWAutomationConfig.WATER_WHEEL.get());
		}
	}

	private Place place(BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.isAir() ? Place.AIR : state.getFluidState().is(FluidTags.WATER) && !state.blocksMotion() ? Place.WATER : Place.OTHER;
	}

	private void look(ServerLevel level) {
		Direction back = facing().getOpposite();
		BlockPos middle = worldPosition.relative(back);
		BlockPos right = middle.relative(back.getClockWise());
		BlockPos left = middle.relative(back.getCounterClockWise());
		runs = false;
		if (!level.isLoaded(right) || !level.isLoaded(left) || place(middle.above()) != Place.AIR || place(middle) != Place.AIR) {
			return;
		}
		Place upLeft = place(left.above()), upRight = place(right.above()), atLeft = place(left), atRight = place(right), lowLeft = place(left.below()), lowRight = place(right.below());
		if (upLeft == Place.OTHER || upRight == Place.OTHER || atLeft == Place.OTHER || atRight == Place.OTHER || lowLeft == Place.OTHER || lowRight == Place.OTHER) {
			return;
		}
		if (atLeft == Place.WATER && lowLeft == Place.WATER) {
			runs = upRight == Place.AIR && atRight == Place.AIR;
			way = runs ? -1 : way;
		} else if (atRight == Place.WATER && lowRight == Place.WATER) {
			runs = upLeft == Place.AIR && atLeft == Place.AIR;
			way = runs ? 1 : way;
		} else if (lowLeft == Place.WATER && lowRight == Place.WATER && place(middle.below()) == Place.WATER) {
			runs = true;
			way = Integer.compare(depth(level, left.below()), depth(level, right.below()));
		}
	}

	/** 0 for a source, more the farther it has flowed. */
	private static int depth(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.hasProperty(LiquidBlock.LEVEL) ? state.getValue(LiquidBlock.LEVEL) : 0;
	}

	@Override
	protected void turn() {
		super.turn();
		if (runs) {
			wheel.step(FASTEST / 5.0D * way);
		}
	}

	public float wheel(float partial) {
		return wheel.at(partial);
	}

	@Override
	public boolean takesTorque(Direction side) {
		return false;
	}

	@Override
	protected void writeShown(CompoundTag tag) {
		super.writeShown(tag);
		tag.putBoolean("runs", runs);
		tag.putByte("way", (byte) way);
	}

	@Override
	protected void readShown(CompoundTag tag) {
		super.readShown(tag);
		runs = tag.getBoolean("runs");
		way = Integer.signum(tag.getByte("way"));
	}
}
