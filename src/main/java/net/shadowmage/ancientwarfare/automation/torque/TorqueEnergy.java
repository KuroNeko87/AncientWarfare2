package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.core.api.TorqueTile;

import javax.annotation.Nullable;

/** One side of a torque machine as Forge Energy. Only whole units are taken, and only what they pay for, so that nothing comes from rounding. */
public record TorqueEnergy(TorqueTile tile, Direction side) implements IEnergyStorage {
	/** @param side some cables ask without one; then it is whichever takes torque */
	@Nullable
	public static IEnergyStorage of(TorqueTile tile, @Nullable Direction side) {
		if (!(rate() > 0.0D)) {
			return null;
		}
		if (side == null) {
			for (Direction d : Direction.values()) {
				if (tile.takesTorque(d)) {
					return new TorqueEnergy(tile, d);
				}
			}
			return null;
		}
		return tile.takesTorque(side) || tile.givesTorque(side) ? new TorqueEnergy(tile, side) : null;
	}

	/** Forge Energy for one torque; 0: switched off. */
	public static double rate() {
		return AWAutomationConfig.TORQUE_RATE.get();
	}

	private static int whole(double torque) {
		return (int) Math.min(Integer.MAX_VALUE, Math.floor(torque * rate() + 1.0E-9D)); // 0.3 * 10 is a little less than 3
	}

	/** Gives another mod's machine what it wants. @return the torque that cost */
	public static double push(IEnergyStorage target, double ready) {
		int most = whole(ready);
		int taken = most > 0 && target.canReceive() ? Math.clamp(target.receiveEnergy(most, false), 0, most) : 0;
		return taken == 0 ? 0.0D : Math.min(ready, taken / rate());
	}

	@Override
	public int receiveEnergy(int offered, boolean simulate) {
		if (offered <= 0 || !(rate() > 0.0D) || !tile.takesTorque(side)) {
			return 0;
		}
		int taken = Math.min(offered, whole(tile.torqueRoom(side)));
		if (!simulate && taken > 0) {
			tile.addTorque(side, taken / rate());
		}
		return taken;
	}

	@Override
	public int extractEnergy(int wanted, boolean simulate) {
		return 0;
	}

	@Override
	public int getEnergyStored() {
		return whole(tile.torqueStored(side));
	}

	@Override
	public int getMaxEnergyStored() {
		return whole(tile.mostTorque(side));
	}

	@Override
	public boolean canExtract() {
		return false;
	}

	@Override
	public boolean canReceive() {
		return tile.takesTorque(side);
	}
}
