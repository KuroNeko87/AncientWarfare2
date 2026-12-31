package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Stands in front of the middle of the sails. */
public class WindmillBlockEntity extends SingleCellBlockEntity {
	public WindmillBlockEntity(BlockPos pos, BlockState state) {
		super(Machines.WINDMILL_ENTITY.get(), pos, state);
	}

	@Override
	protected TorqueCell cell() {
		return TorqueCell.of(TorqueTier.LIGHT::flow, TorqueTier.LIGHT::keep);
	}

	@Override
	protected void work(ServerLevel level) {
		super.work(level);
		BlockPos behind = worldPosition.relative(facing().getOpposite());
		if (level.isLoaded(behind) && level.getBlockEntity(behind) instanceof SailBlockEntity sails) {
			cell.set(cell.energy() + sails.takeWind());
		}
	}

	@Override
	public boolean takesTorque(Direction side) {
		return false;
	}
}
