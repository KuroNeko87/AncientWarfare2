package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** Passes torque on and stores what is left over in the flywheel below. A redstone signal holds it back. */
public class FlywheelControllerBlockEntity extends SingleCellBlockEntity {
	private final TorqueCell input = cell();
	private boolean stopped;

	public FlywheelControllerBlockEntity(BlockPos pos, BlockState state) {
		super(Machines.CONTROLLER_ENTITY.get(), pos, state);
	}

	@Override
	protected TorqueCell cell() {
		return TorqueCell.of(() -> tier().flow(), () -> tier().keep());
	}

	@Nullable
	public FlywheelBlockEntity flywheel() {
		BlockPos below = worldPosition.below();
		return level != null && level.getBlockEntity(below) instanceof FlywheelBlockEntity block && block.whole() instanceof FlywheelBlockEntity whole ? whole : null;
	}

	@Override
	protected void work(ServerLevel level) {
		boolean signal = level.getDirectSignalTo(worldPosition) > 0;
		if (signal != stopped) {
			stopped = signal;
			show();
		}
		FlywheelBlockEntity wheel = flywheel();
		lost = cell.lose() + input.lose() + (wheel == null ? 0.0D : wheel.lost);
		out = stopped ? 0.0D : push(level, facing(), cell);
		move(input.energy(), cell, wheel);
	}

	/** From the input to the output, then from the flywheel to the output, and what is left of the input into the flywheel. */
	private void move(double left, TorqueCell to, @Nullable FlywheelBlockEntity wheel) {
		double some = Math.min(left, to.free());
		left -= some;
		to.load(to.energy() + some);
		if (wheel != null) {
			some = Math.min(wheel.energy(), to.free());
			wheel.change(-some);
			to.load(to.energy() + some);
			some = Math.min(left, Math.max(0.0D, wheel.most() - wheel.energy()));
			wheel.change(some);
			left -= some;
			if (some > 0.0D) {
				wheel.setChanged();
			}
		}
		input.load(left);
	}

	@Override
	protected TorqueCell at(Direction side) {
		return side == facing() ? cell : input;
	}

	@Override
	public double total() {
		FlywheelBlockEntity wheel = flywheel();
		return cell.energy() + input.energy() + (wheel == null ? 0.0D : wheel.energy());
	}

	@Override
	protected void turn() {
		if (stopped) {
			axle.step(0.0D);
		} else {
			super.turn();
		}
	}

	@Override
	protected void writeShown(CompoundTag tag) {
		super.writeShown(tag);
		tag.putBoolean("powered", stopped);
	}

	@Override
	protected void readShown(CompoundTag tag) {
		super.readShown(tag);
		stopped = tag.getBoolean("powered");
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putDouble("torqueEnergyIn", input.energy());
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		input.load(tag.getDouble("torqueEnergyIn"));
	}
}
