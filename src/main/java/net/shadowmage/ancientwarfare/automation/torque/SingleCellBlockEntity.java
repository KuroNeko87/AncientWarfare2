package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Holds its energy in one piece, takes at the back and gives at the front. */
public abstract class SingleCellBlockEntity extends TorqueBlockEntity {
	protected final TorqueCell cell;

	protected SingleCellBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
		cell = cell();
	}

	/** Made before anything of the machine itself is there. */
	protected abstract TorqueCell cell();

	@Override
	protected void work(ServerLevel level) {
		lost = cell.lose();
		out = push(level, facing(), cell);
	}

	@Override
	public double total() {
		return cell.energy();
	}

	@Override
	protected int speed() {
		return cell.percent(out);
	}

	@Override
	public boolean takesTorque(Direction side) {
		return side == facing().getOpposite();
	}

	@Override
	public boolean givesTorque(Direction side) {
		return side == facing();
	}

	/** The energy that side is about, or null. */
	protected TorqueCell at(Direction side) {
		return cell;
	}

	@Override
	public double torqueRoom(Direction side) {
		return takesTorque(side) ? at(side).room() : 0.0D;
	}

	@Override
	public double addTorque(Direction side, double amount) {
		return takesTorque(side) ? at(side).add(amount) : 0.0D;
	}

	@Override
	public double torqueStored(Direction side) {
		return at(side).energy();
	}

	@Override
	public double mostTorque(Direction side) {
		return at(side).most();
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putDouble("torqueEnergy", cell.energy());
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		cell.load(tag.getDouble("torqueEnergy"));
	}
}
