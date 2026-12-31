package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** Shafts of one kind in a line turn as one piece. The first one speaks for all of them. */
public class ShaftBlockEntity extends SingleCellBlockEntity {
	public ShaftBlockEntity(BlockPos pos, BlockState state) {
		super(Machines.SHAFT_ENTITY.get(), pos, state);
	}

	@Override
	protected TorqueCell cell() {
		return TorqueCell.of(() -> tier().flow(), () -> tier().keep());
	}

	@Nullable
	private ShaftBlockEntity along(Direction way) {
		BlockPos there = worldPosition.relative(way);
		return level != null && level.isLoaded(there) && level.getBlockEntity(there) instanceof ShaftBlockEntity shaft && shaft.getBlockState() == getBlockState() ? shaft : null;
	}

	/** The state says which kind it is and where it points, so equal states make a line. */
	@Nullable
	public ShaftBlockEntity previous() {
		return along(facing().getOpposite());
	}

	@Nullable
	public ShaftBlockEntity next() {
		return along(facing());
	}

	@Override
	protected void sync(ServerLevel level) {
		if (previous() == null) {
			super.sync(level);
		}
	}

	@Override
	protected int speed() {
		double sum = 0.0D;
		int n = 0;
		ShaftBlockEntity last = this;
		for (ShaftBlockEntity s = this; s != null; s = s.next()) {
			sum += s.cell.full();
			n++;
			last = s;
		}
		double flow = tier().flow();
		return (int) (100.0D * Math.max(sum / n, flow > 0.0D ? Math.min(1.0D, last.out / flow) : 0.0D));
	}

	@Override
	protected void turn() {
		if (previous() == null) {
			super.turn();
			for (ShaftBlockEntity s = next(); s != null; s = s.next()) {
				s.axle.follow(axle);
			}
		}
	}

	@Override
	public float turned(Direction side, float partial) {
		return axle.at(partial);
	}
}
