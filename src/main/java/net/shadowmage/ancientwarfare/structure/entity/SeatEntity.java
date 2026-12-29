package net.shadowmage.ancientwarfare.structure.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;

/** Holds someone sitting on a chair. It is never saved and disappears as soon as the seat is empty. */
public class SeatEntity extends Entity {
	/** -1: free to look anywhere. */
	private static final EntityDataAccessor<Integer> FACING = SynchedEntityData.defineId(SeatEntity.class, EntityDataSerializers.INT);

	public SeatEntity(EntityType<?> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static boolean free(Level level, BlockPos pos) {
		return level.getEntitiesOfClass(SeatEntity.class, new AABB(pos)).isEmpty();
	}

	public static void sit(ServerLevel level, BlockPos pos, double height, @Nullable Direction facing, Player player) {
		SeatEntity seat = new SeatEntity(AWStructureRegistries.SEAT.get(), level);
		seat.setPos(pos.getX() + 0.5D, pos.getY() + height, pos.getZ() + 0.5D);
		seat.entityData.set(FACING, facing == null ? -1 : (int) facing.toYRot());
		level.addFreshEntity(seat);
		player.startRiding(seat);
	}

	@Override
	protected void defineSynchedData() {
		entityData.define(FACING, -1);
	}

	@Override
	public void tick() {
		if (!level().isClientSide && (getPassengers().isEmpty() || level().getBlockState(blockPosition()).isAir())) {
			discard();
		}
	}

	@Override
	public double getPassengersRidingOffset() {
		return 0.0D;
	}

	@Override
	public void onPassengerTurned(Entity passenger) {
		int facing = entityData.get(FACING);
		if (facing >= 0) {
			passenger.setYBodyRot(facing);
			float off = Mth.wrapDegrees(passenger.getYRot() - facing);
			float held = Mth.clamp(off, -135.0F, 135.0F);
			passenger.yRotO += held - off;
			passenger.setYRot(passenger.getYRot() + held - off);
			passenger.setYHeadRot(passenger.getYRot());
		}
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		return new Vec3(getX(), blockPosition().getY() + 1.0D, getZ());
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket() {
		return NetworkHooks.getEntitySpawningPacket(this);
	}
}
