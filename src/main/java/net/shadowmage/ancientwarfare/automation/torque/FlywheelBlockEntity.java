package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;

import javax.annotation.Nullable;

/** 1x1 or 3x3 and any height. The lowest block in the middle holds the energy of all. */
public class FlywheelBlockEntity extends WheelBlockEntity {
	private double energy;
	double lost;
	private int percent;
	private int untilSync;

	public FlywheelBlockEntity(BlockPos pos, BlockState state) {
		super(Machines.FLYWHEEL_ENTITY.get(), pos, state);
	}

	private TorqueTier tier() {
		return ((FlywheelBlock) getBlockState().getBlock()).tier;
	}

	public double energy() {
		return energy;
	}

	public double most() {
		return isMiddle() ? tier().wheel() * width * width * height : 0.0D;
	}

	/** @param amount added or taken; what does not fit is lost, more than there is cannot be taken */
	void change(double amount) {
		energy = Math.clamp(energy + amount, 0.0D, Math.max(energy, most()));
	}

	@Nullable
	@Override
	protected BlockPos middleOf(Connected all) {
		int w = all.box().getXSpan();
		return w == all.box().getZSpan() && (w == 1 || w == 3) && all.solid() ? new BlockPos(all.box().minX() + w / 2, all.box().minY(), all.box().minZ() + w / 2) : null;
	}

	/** The energy goes to the block that stands for all from now on, wherever it was. */
	@Override
	protected void formed(ServerLevel level, Connected all, @Nullable WheelBlockEntity middle) {
		if (middle instanceof FlywheelBlockEntity whole) {
			double sum = 0.0D;
			for (BlockPos p : all.blocks()) {
				if (level.getBlockEntity(p) instanceof FlywheelBlockEntity one) {
					sum += one.energy;
					one.energy = 0.0D;
					one.setChanged();
				}
			}
			whole.energy = Math.min(sum, whole.most());
		}
	}

	@Override
	protected void work(ServerLevel level) {
		lost = energy * (1.0D - tier().keep()) * 0.1D;
		if (lost > 0.0D) {
			energy -= lost;
			level.blockEntityChanged(worldPosition);
		}
		if (isMiddle() && --untilSync <= 0) {
			untilSync = Math.max(1, AWAutomationConfig.TORQUE_SYNC.get());
			int now = most() > 0.0D ? (int) (100.0D * Math.min(1.0D, energy / most())) : 0;
			if (now != percent && AWAutomationConfig.TORQUE_SEND.get()) {
				percent = now;
				var packet = new ClientboundBlockEventPacket(worldPosition, getBlockState().getBlock(), 0, now);
				level.getChunkSource().chunkMap.getPlayers(new ChunkPos(worldPosition), false).forEach(p -> p.connection.send(packet));
			}
		}
	}

	@Override
	public boolean triggerEvent(int what, int value) {
		if (level != null && level.isClientSide) {
			percent = value;
		}
		return true;
	}

	@Override
	protected double turning() {
		return AWAutomationConfig.TORQUE_ANIMATIONS.get() ? -TorqueBlockEntity.FASTEST * percent * 0.01D : 0.0D;
	}

	@Override
	protected void writeShown(CompoundTag tag) {
		super.writeShown(tag);
		tag.putInt("percent", percent);
	}

	@Override
	protected void readShown(CompoundTag tag) {
		super.readShown(tag);
		percent = Math.clamp(tag.getInt("percent"), 0, 100);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putDouble("storedEnergy", energy);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		double saved = tag.getDouble("storedEnergy");
		energy = saved > 0.0D && saved < Double.MAX_VALUE ? saved : 0.0D;
	}
}
