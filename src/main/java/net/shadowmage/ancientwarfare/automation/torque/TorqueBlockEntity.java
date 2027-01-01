package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import java.util.function.Consumer;
import net.shadowmage.ancientwarfare.core.api.Glance;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.core.api.TorqueTile;

import javax.annotation.Nullable;
import java.util.Locale;

/** What all torque machines share: they lose a little, push on what they have, and tell the clients how fast they turn. */
public abstract class TorqueBlockEntity extends BlockEntity implements TorqueTile, Glance {
	/** At full speed: 100 turns in a minute. */
	public static final double FASTEST = 2.0D * Math.PI * 100.0D / 60.0D / 20.0D;

	/** What came, went and was lost in the last tick. Only to be shown. */
	protected double in;
	protected double out;
	protected double lost;
	private double before;
	private int untilSync;
	/** How fast it turns, from 0 to 100; what the clients were told, or on a client what it was told. */
	protected int percent;
	protected final Axle axle = new Axle();
	private final BlockCapabilityCache<?, ?>[] cables = new BlockCapabilityCache<?, ?>[6];

	/** Something that turns on the client, getting faster and slower little by little. */
	protected static final class Axle {
		private double speed;
		private double angle;
		private double step;

		void turn(int percent) {
			int ticks = Math.max(1, AWAutomationConfig.TORQUE_SYNC.get());
			speed = Math.abs(percent - speed) < 0.5D ? percent : speed + (percent - speed) / ticks;
			step(-FASTEST * speed * 0.01D);
		}

		void step(double by) {
			step = by;
			angle = (angle + by) % (2.0D * Math.PI);
		}

		/** Turns with another one, as if both were one piece. */
		void follow(Axle other) {
			speed = other.speed;
			angle = other.angle;
			step = other.step;
		}

		float at(float partial) {
			return (float) (angle - step * (1.0F - partial));
		}
	}

	protected TorqueBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	// ---- what a kind of machine decides

	/** One tick: lose, push on, move inside. */
	protected abstract void work(ServerLevel level);

	/** Everything that is in it. */
	public abstract double total();

	protected abstract int speed();

	public final Direction facing() {
		return getBlockState().getValue(((TorqueBlock) getBlockState().getBlock()).facing());
	}

	protected final TorqueTier tier() {
		return ((TorqueBlock) getBlockState().getBlock()).tier;
	}

	// ----

	final void serverTick(ServerLevel level) {
		if (--untilSync <= 0) {
			untilSync = Math.max(1, AWAutomationConfig.TORQUE_SYNC.get());
			if (AWAutomationConfig.TORQUE_SEND.get()) {
				sync(level);
			}
		}
		in = Math.max(0.0D, total() - before);
		out = 0.0D;
		lost = 0.0D;
		double was = before;
		work(level);
		before = total();
		if (before != was) {
			level.blockEntityChanged(worldPosition);
		}
	}

	protected void sync(ServerLevel level) {
		int now = speed();
		if (now != percent) {
			percent = now;
			tell(level, 0, now);
		}
	}

	protected final void tell(ServerLevel level, int what, int value) {
		var packet = new ClientboundBlockEventPacket(worldPosition, getBlockState().getBlock(), what, value);
		level.getChunkSource().chunkMap.getPlayers(new ChunkPos(worldPosition), false).forEach(p -> p.connection.send(packet));
	}

	@Override
	public boolean triggerEvent(int what, int value) {
		if (what == 0 && level != null && level.isClientSide) {
			percent = value;
		}
		return true;
	}

	protected void clientTick() {
		if (AWAutomationConfig.TORQUE_ANIMATIONS.get()) {
			turn();
		}
	}

	protected void turn() {
		axle.turn(percent);
	}

	/** @return what went out */
	protected final double push(ServerLevel level, Direction to, TorqueCell from) {
		double ready = from.ready();
		BlockPos there = worldPosition.relative(to);
		if (!(ready > 0.0D) || !level.isLoaded(there)) {
			return 0.0D;
		}
		if (level.getBlockEntity(there) instanceof TorqueTile tile) {
			return tile.takesTorque(to.getOpposite()) ? from.take(tile.addTorque(to.getOpposite(), ready)) : 0.0D;
		}
		IEnergyStorage cable = cable(level, to);
		return cable == null ? 0.0D : from.take(TorqueEnergy.push(cable, ready));
	}

	/** A machine of another mod on that side. */
	@SuppressWarnings("unchecked")
	@Nullable
	private IEnergyStorage cable(ServerLevel level, Direction to) {
		if (!(TorqueEnergy.rate() > 0.0D)) {
			return null;
		}
		if (cables[to.ordinal()] == null) {
			cables[to.ordinal()] = BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, level, worldPosition.relative(to), to.getOpposite());
		}
		return ((BlockCapabilityCache<IEnergyStorage, Direction>) cables[to.ordinal()]).getCapability();
	}

	/** Whether something on that side belongs to the network. */
	public final boolean connects(Direction side) {
		BlockPos there = worldPosition.relative(side);
		if (level == null || !level.isLoaded(there) || !takesTorque(side) && !givesTorque(side)) {
			return false;
		}
		if (level.getBlockEntity(there) instanceof TorqueTile tile) {
			return givesTorque(side) && tile.takesTorque(side.getOpposite()) || takesTorque(side) && tile.givesTorque(side.getOpposite());
		}
		if (level instanceof ServerLevel server) {
			return cable(server, side) != null;
		}
		return TorqueEnergy.rate() > 0.0D && level.getCapability(Capabilities.EnergyStorage.BLOCK, there, side.getOpposite()) != null;
	}

	/** The neighbour whose axle turns the one on that side, or null. */
	@Nullable
	public final TorqueTile drivenBy(Direction side) {
		return level != null && level.getBlockEntity(worldPosition.relative(side)) instanceof TorqueTile tile && tile.givesTorque(side.getOpposite()) && tile.turns(side.getOpposite()) ? tile : null;
	}

	public Component values() {
		return Component.translatable("guistrings.automation.torque.values", number(total()), number(in), number(out), number(lost));
	}

	private static String number(double n) {
		return String.format(Locale.ROOT, "%.2f", n);
	}

	@Override
	public boolean turns(Direction side) {
		return true;
	}

	@Override
	public float turned(Direction side, float partial) {
		return side == facing() ? axle.at(partial) : 0.0F;
	}

	@Override
	@SuppressWarnings("deprecation")
	public void setBlockState(BlockState state) {
		super.setBlockState(state);
		if (level != null) {
			level.invalidateCapabilities(worldPosition); // turned round, other sides take energy
		}
	}

	/** Tells the clients everything again. */
	protected final void show() {
		setChanged();
		if (level != null && !level.isClientSide) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	protected void writeShown(CompoundTag tag) {
		tag.putInt("percent", percent);
	}

	protected void readShown(CompoundTag tag) {
		percent = Mth.clamp(tag.getInt("percent"), 0, 100);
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

	/** What was loaded did not come in just now. */
	@Override
	public void onLoad() {
		super.onLoad();
		before = total();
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

	@Override
	public void glance(Player who, Consumer<Component> say) {
		say.accept(Glance.line("torque", number(total()), number(in), number(out)));
	}
}
