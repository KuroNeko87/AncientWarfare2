package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** A block of something large that counts only as a whole: flywheel or sails. One of them, the middle, stands for all. */
public abstract class WheelBlockEntity extends BlockEntity {
	/** The block that stands for all; null as long as they form nothing. */
	@Nullable
	protected BlockPos middle;
	/** Of the whole thing, known in the middle. */
	protected int width = 1;
	protected int height = 1;
	private int checkIn = 1;
	private double angle;
	private double step;

	protected WheelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	/** Where the middle of the whole is, or null if these blocks do not make one. */
	@Nullable
	protected abstract BlockPos middleOf(Connected all);

	/** All of them were found and told; for what has to be put together. */
	protected void formed(ServerLevel level, Connected all, @Nullable WheelBlockEntity middle) {}

	protected abstract void work(ServerLevel level);

	/** Client: how far it turns in a tick. */
	protected abstract double turning();

	public final boolean isMiddle() {
		return worldPosition.equals(middle);
	}

	/** The block that stands for all, or null. */
	@Nullable
	public final WheelBlockEntity whole() {
		return middle != null && level != null && level.isLoaded(middle) && level.getBlockEntity(middle) instanceof WheelBlockEntity wheel && wheel.isMiddle() ? wheel : null;
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}

	/** Something about them has changed. */
	void check() {
		checkIn = 1;
	}

	final void serverTick(ServerLevel level) {
		if (checkIn > 0 && --checkIn == 0) {
			form(level);
		}
		work(level);
	}

	final void clientTick() {
		step = turning();
		angle = (angle + step) % (2.0D * Math.PI);
	}

	public final float turned(float partial) {
		return (float) (angle - step * (1.0F - partial));
	}

	private void form(ServerLevel level) {
		Connected all = Connected.find(level, worldPosition, getBlockState().getBlock());
		if (all == null) {
			checkIn = 20;
			return;
		}
		BlockPos now = middleOf(all);
		for (BlockPos p : all.blocks()) {
			if (level.getBlockEntity(p) instanceof WheelBlockEntity wheel) {
				wheel.checkIn = 0;
				boolean stands = p.equals(now);
				wheel.belong(now, stands ? all.box().getXSpan() : 1, stands ? all.box().getYSpan() : 1, stands && all.box().getXSpan() == 1);
			}
		}
		formed(level, all, now != null && level.getBlockEntity(now) instanceof WheelBlockEntity wheel ? wheel : null);
	}

	/** @param narrow whether it is one block wide from west to east */
	protected void belong(@Nullable BlockPos now, int width, int height, boolean narrow) {
		if (!java.util.Objects.equals(now, middle) || width != this.width || height != this.height) {
			middle = now;
			this.width = width;
			this.height = height;
			show();
		}
	}

	protected final void show() {
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	protected void writeShown(CompoundTag tag) {
		if (middle != null) {
			tag.put("middle", NbtUtils.writeBlockPos(middle.subtract(worldPosition))); // from here, so that a copy elsewhere finds its own
		}
		tag.putInt("width", width);
		tag.putInt("height", height);
	}

	protected void readShown(CompoundTag tag) {
		middle = NbtUtils.readBlockPos(tag, "middle").map(p -> p.offset(worldPosition)).orElse(null);
		width = Math.max(1, tag.getInt("width"));
		height = Math.max(1, tag.getInt("height"));
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		writeShown(tag);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		readShown(tag);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = super.getUpdateTag(registries);
		writeShown(tag);
		return tag;
	}

	@Nullable
	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
