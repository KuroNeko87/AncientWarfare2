package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;

/** Junction and distributor: energy of its own on every side. The junction gathers it at the front, the distributor spreads what comes at the back. */
public class SidedBlockEntity extends TorqueBlockEntity {
	private static final Direction[] SIDES = Direction.values();
	private final TorqueCell[] cells = new TorqueCell[SIDES.length];
	private final boolean spreads;
	/** One bit for each side that has a neighbour in the network. */
	private int connected;
	private int untilLook;

	public SidedBlockEntity(BlockPos pos, BlockState state) {
		super(Machines.SIDED_ENTITY.get(), pos, state);
		spreads = ((SidedBlock) state.getBlock()).spreads;
		Arrays.setAll(cells, i -> TorqueCell.of(() -> tier().flow(), () -> tier().keep()));
	}

	public int connected() {
		return connected;
	}

	private void look() {
		if (--untilLook <= 0) {
			untilLook = 5;
			connected = 0;
			for (Direction d : SIDES) {
				connected |= connects(d) ? 1 << d.ordinal() : 0;
			}
		}
	}

	/** Something beside it has changed. */
	void lookAgain() {
		untilLook = 0;
	}

	@Override
	protected void work(ServerLevel level) {
		look();
		if (spreads) {
			spread();
		} else {
			gather();
		}
		for (TorqueCell c : cells) {
			lost += c.lose();
		}
		for (Direction d : SIDES) {
			if (givesTorque(d)) {
				out += push(level, d, cells[d.ordinal()]);
			}
		}
	}

	private void gather() {
		TorqueCell front = cells[facing().ordinal()];
		double sum = 0.0D;
		for (TorqueCell c : cells) {
			sum += c == front ? 0.0D : c.energy();
		}
		if (sum > 0.0D) {
			double part = Math.min(sum, front.free()) / sum;
			double moved = 0.0D;
			for (TorqueCell c : cells) {
				if (c != front) {
					double some = c.energy() * part;
					c.load(c.energy() - some);
					moved += some;
				}
			}
			front.load(front.energy() + moved);
		}
	}

	private void spread() {
		TorqueCell back = cells[facing().getOpposite().ordinal()];
		double wanted = 0.0D;
		for (Direction d : SIDES) {
			wanted += wants(d);
		}
		if (wanted > 0.0D && back.energy() > 0.0D) {
			double part = Math.min(wanted, back.energy()) / wanted;
			double moved = 0.0D;
			for (Direction d : SIDES) {
				double some = wants(d) * part;
				if (some > 0.0D) {
					cells[d.ordinal()].load(cells[d.ordinal()].energy() + some);
					moved += some;
				}
			}
			back.load(back.energy() - moved);
		}
	}

	private double wants(Direction d) {
		return givesTorque(d) && (connected & 1 << d.ordinal()) != 0 ? cells[d.ordinal()].free() : 0.0D;
	}

	@Override
	public double total() {
		return Arrays.stream(cells).mapToDouble(TorqueCell::energy).sum();
	}

	@Override
	protected int speed() {
		return cells[facing().ordinal()].percent(out);
	}

	@Override
	protected void clientTick() {
		look();
		super.clientTick();
	}

	@Override
	public boolean takesTorque(Direction side) {
		return spreads ? side == facing().getOpposite() : side != facing();
	}

	@Override
	public boolean givesTorque(Direction side) {
		return !takesTorque(side);
	}

	@Override
	public double torqueRoom(Direction side) {
		return takesTorque(side) ? cells[side.ordinal()].room() : 0.0D;
	}

	@Override
	public double addTorque(Direction side, double amount) {
		return takesTorque(side) ? cells[side.ordinal()].add(amount) : 0.0D;
	}

	@Override
	public double torqueStored(Direction side) {
		return cells[side.ordinal()].energy();
	}

	@Override
	public double mostTorque(Direction side) {
		return cells[side.ordinal()].most();
	}

	@Override
	public float turned(Direction side, float partial) {
		return axle.at(partial);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		ListTag list = new ListTag();
		Arrays.stream(cells).forEach(c -> list.add(DoubleTag.valueOf(c.energy())));
		tag.put("energy", list);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		ListTag list = tag.getList("energy", Tag.TAG_DOUBLE);
		for (int i = 0; i < cells.length; i++) {
			cells[i].load(list.getDouble(i));
		}
	}
}
