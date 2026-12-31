package net.shadowmage.ancientwarfare.automation.compat.create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.core.api.TorqueTile;

/** Uses stress and gives torque for it. What nobody takes in the same tick is gone: it stores nothing. */
public class CouplingBlockEntity extends KineticBlockEntity implements TorqueTile {
	public CouplingBlockEntity(BlockPos pos, BlockState state) {
		super(CreateCompat.COUPLING_ENTITY.get(), pos, state);
	}

	private Direction front() {
		return getBlockState().getValue(CouplingBlock.FACING);
	}

	/** In a tick. Overstressed, Create itself says the speed is 0. */
	public double power() {
		return Math.abs(getSpeed()) * CreateCompat.IMPACT / AWAutomationConfig.CREATE_STRESS.get();
	}

	@Override
	public void tick() {
		super.tick();
		if (level == null || level.isClientSide || getSpeed() == 0.0F) {
			return;
		}
		BlockPos there = worldPosition.relative(front());
		if (level.isLoaded(there) && level.getBlockEntity(there) instanceof TorqueTile machine && machine.takesTorque(front().getOpposite())) {
			machine.addTorque(front().getOpposite(), power());
		}
	}

	/** A hammer or a structure turns the block without telling the shafts around it. */
	@SuppressWarnings("deprecation")
	@Override
	public void setBlockState(BlockState state) {
		boolean turned = level != null && !level.isClientSide && state.getValue(CouplingBlock.FACING) != front();
		if (turned) {
			detachKinetics();
			removeSource();
		}
		super.setBlockState(state);
		if (turned) {
			updateSpeed = true;
		}
	}

	// ---- for our machines

	@Override
	public boolean takesTorque(Direction side) {
		return false;
	}

	@Override
	public boolean givesTorque(Direction side) {
		return side == front();
	}

	@Override
	public double torqueRoom(Direction side) {
		return 0.0D;
	}

	@Override
	public double addTorque(Direction side, double amount) {
		return 0.0D;
	}

	@Override
	public double torqueStored(Direction side) {
		return 0.0D;
	}

	@Override
	public double mostTorque(Direction side) {
		return 0.0D;
	}

	@Override
	public boolean turns(Direction side) {
		return side == front() && getSpeed() != 0.0F;
	}

	/** Create turns its shafts by three tenths of a degree a tick for each turn a minute, around the axis and not around the side. */
	@Override
	public float turned(Direction side, float partial) {
		return level == null ? 0.0F : (float) Math.toRadians((level.getGameTime() % 24000L + partial) * getSpeed() * 0.3F % 360.0F) * -front().getAxisDirection().getStep();
	}
}
