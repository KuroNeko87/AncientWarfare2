package net.shadowmage.ancientwarfare.automation.torque;

import java.util.function.DoubleSupplier;

/** Energy inside a machine. The limits are asked for each time, because they are settings. */
public final class TorqueCell {
	private final DoubleSupplier mostIn;
	private final DoubleSupplier mostOut;
	private final DoubleSupplier most;
	private final DoubleSupplier keep;
	private double energy;

	public TorqueCell(DoubleSupplier mostIn, DoubleSupplier mostOut, DoubleSupplier most, DoubleSupplier keep) {
		this.mostIn = mostIn;
		this.mostOut = mostOut;
		this.most = most;
		this.keep = keep;
	}

	/** Passes on as much as it holds. */
	public static TorqueCell of(DoubleSupplier flow, DoubleSupplier keep) {
		return new TorqueCell(flow, flow, flow, keep);
	}

	public double energy() {
		return energy;
	}

	public double most() {
		return most.getAsDouble();
	}

	/** Room without looking at how much may come at once. */
	public double free() {
		return Math.max(0.0D, most() - energy);
	}

	public double room() {
		return Math.min(mostIn.getAsDouble(), free());
	}

	public double ready() {
		return Math.min(mostOut.getAsDouble(), energy);
	}

	/** @return what was taken */
	public double add(double amount) {
		double taken = amount > 0.0D ? Math.min(room(), amount) : 0.0D;
		energy += taken;
		return taken;
	}

	/** @return what was given */
	public double take(double amount) {
		double given = amount > 0.0D ? Math.min(ready(), amount) : 0.0D;
		energy -= given;
		return given;
	}

	/** From inside the machine, without limits of flow; what does not fit is lost. */
	public void set(double amount) {
		energy = amount > 0.0D ? Math.min(amount, most()) : 0.0D;
	}

	/** Saved energy. The settings are not asked, a world may be loaded with smaller ones. */
	public void load(double amount) {
		energy = amount > 0.0D && amount < Double.MAX_VALUE ? amount : 0.0D;
	}

	/** Friction of one tick. @return what is gone */
	public double lose() {
		double was = energy;
		energy = was * keep.getAsDouble();
		return was - energy;
	}

	public double full() {
		double m = most();
		return m > 0.0D ? Math.min(1.0D, energy / m) : 0.0D;
	}

	/** How busy it is, in percent: by what it holds or by what it has just given. */
	public int percent(double given) {
		double out = mostOut.getAsDouble();
		return (int) (100.0D * Math.max(full(), out > 0.0D ? Math.min(1.0D, given / out) : 0.0D));
	}
}
