package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.api.IWorkSite;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;

import javax.annotation.Nullable;

/** Makes torque from the work of people with a hammer. */
public class HandCrankBlockEntity extends SingleCellBlockEntity implements IWorkSite {
	private final TorqueCell input = new TorqueCell(() -> 0.0D, () -> 2.0D, () -> 150.0D, TorqueTier.LIGHT::keep);
	private final Axle crank = new Axle();
	private int crankPercent;
	@Nullable
	private Owner owner;

	public HandCrankBlockEntity(BlockPos pos, BlockState state) {
		super(Machines.HAND_CRANK_ENTITY.get(), pos, state);
	}

	@Override
	protected TorqueCell cell() {
		return new TorqueCell(() -> 0.0D, () -> 32.0D, () -> 32.0D, TorqueTier.LIGHT::keep);
	}

	void setOwner(Owner owner) {
		this.owner = owner;
		setChanged();
	}

	@Override
	protected void work(ServerLevel level) {
		cell.load(cell.energy() + input.take(cell.free()));
		out = push(level, facing(), cell);
		lost = cell.lose() + input.lose();
	}

	@Override
	public double total() {
		return cell.energy() + input.energy();
	}

	@Override
	public boolean takesTorque(Direction side) {
		return false;
	}

	@Override
	protected void sync(ServerLevel level) {
		super.sync(level);
		int now = (int) (100.0D * input.full());
		if (now != crankPercent) {
			crankPercent = now;
			tell(level, 1, now);
		}
	}

	@Override
	public boolean triggerEvent(int what, int value) {
		if (what == 1 && level != null && level.isClientSide) {
			crankPercent = value;
		}
		return super.triggerEvent(what, value);
	}

	@Override
	protected void turn() {
		super.turn();
		crank.turn(crankPercent);
	}

	/** The part people turn. */
	public float cranked(float partial) {
		return crank.at(partial);
	}

	@Override
	public WorkType getWorkType() {
		return WorkType.CRAFTING;
	}

	@Override
	public boolean hasWork() {
		return input.energy() < input.most();
	}

	@Override
	public void addEnergyFromPlayer(Player player) {
		addEnergyFromWorker(1.0D);
	}

	@Override
	public void addEnergyFromWorker(double effectiveness) {
		input.set(input.energy() + AWCoreConfig.ENERGY_PER_WORK_UNIT.get() * effectiveness * AWAutomationConfig.HAND_CRANK.get());
		setChanged();
	}

	@Nullable
	@Override
	public Owner owner() {
		return owner;
	}

	@Override
	protected void writeShown(CompoundTag tag) {
		super.writeShown(tag);
		tag.putInt("crankPercent", crankPercent);
	}

	@Override
	protected void readShown(CompoundTag tag) {
		super.readShown(tag);
		crankPercent = Math.clamp(tag.getInt("crankPercent"), 0, 100);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putDouble("inputEnergy", input.energy());
		Owner.write(tag, owner);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		input.load(tag.getDouble("inputEnergy"));
		owner = Owner.read(tag);
	}
}
