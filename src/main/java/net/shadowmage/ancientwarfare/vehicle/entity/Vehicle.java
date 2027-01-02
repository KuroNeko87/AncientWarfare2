package net.shadowmage.ancientwarfare.vehicle.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.config.AWVehicleConfig;
import net.shadowmage.ancientwarfare.vehicle.data.Ammunition;
import net.shadowmage.ancientwarfare.vehicle.data.Stats;
import net.shadowmage.ancientwarfare.vehicle.data.VehicleData;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Bay;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Kind;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Upgrade;
import net.shadowmage.ancientwarfare.vehicle.menu.VehicleMenu;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A siege engine, a cart or a boat; which one says its {@link Kind}. The server alone moves it: a client only tells which keys its driver holds down.
 * It belongs to nobody, as in 1.12.2. Who sits on it uses it.
 */
public class Vehicle extends Entity {
	private static final EntityDataAccessor<String> KIND = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Integer> LEVEL = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> HEALTH = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> SETUP = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> MOTION = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.FLOAT);
	/** Positions are sent in whole degrees and a half, which shakes whoever sits on it. */
	private static final EntityDataAccessor<Float> HEADING = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.FLOAT);
	/** To the right of ahead. */
	private static final EntityDataAccessor<Float> TURRET = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> PITCH = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> POWER = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<String> AMMUNITION = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Integer> COUNT = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SHOTS = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> RELOAD = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.INT);
	private static final byte HURT = 60;
	private static final float GRAVITY = 9.81F * 0.05F * 0.05F;
	private static final int STEPS = 3;

	private final Map<Bay, ItemStackHandler> bays = new EnumMap<>(Bay.class);
	public final Armament armament = new Armament(this);
	@Nullable
	private Stats stats;
	private Kind statsOf;
	private int setup;
	private int hurtPause;
	/** -1, 0 or 1: ahead, and to the right. */
	private int ahead;
	private int aside;
	private float motion;
	private float turn;
	// ---- only for the eyes
	private int hurtTicks;
	private float wheels;
	private float wheelsBefore;
	private float turretBefore;
	private float pitchBefore;
	private float turretNow;
	private float pitchNow;
	private int steps;
	private Vec3 to = Vec3.ZERO;

	public Vehicle(EntityType<? extends Vehicle> type, Level level) {
		super(type, level);
		blocksBuilding = true;
		for (Bay bay : Bay.values()) {
			bays.put(bay, new BayHandler(bay));
		}
	}

	/** New, or with what is left of its health. */
	public static Vehicle create(Level level, VehicleData data) {
		Vehicle v = new Vehicle(AncientWarfareVehicle.VEHICLE.get(), level);
		v.entityData.set(KIND, data.kind().toString());
		v.entityData.set(LEVEL, data.level());
		v.fitBays();
		v.setHealth(data.health().orElse(v.stats().health()));
		v.armament.fresh();
		return v;
	}

	// ---- what it is

	public ResourceLocation id() {
		ResourceLocation id = ResourceLocation.tryParse(entityData.get(KIND));
		return id == null ? AncientWarfareVehicle.id("unknown") : id;
	}

	public Kind kind() {
		if (statsOf == null || Vehicles.KINDS.get(statsOf.id()) != statsOf) {
			Kind now = Vehicles.KINDS.get(id());
			if (now == null && statsOf != null && statsOf.id().equals(id())) {
				return statsOf;
			}
			statsOf = now == null ? Vehicles.unknown(id()) : now;
			stats = null;
			if (bays != null) { // not while it is being made
				for (Bay bay : Bay.values()) {
					((BayHandler) bays.get(bay)).grow(statsOf.bay(bay));
				}
				refreshDimensions();
			}
		}
		return statsOf;
	}

	/** Its material: 0 is the worst. */
	public int materialLevel() {
		return entityData.get(LEVEL);
	}

	public Stats stats() {
		Kind kind = kind();
		if (stats == null) {
			stats = Stats.of(kind, materialLevel(), upgrades());
		}
		return stats;
	}

	/** On a client only while its window is open. */
	private List<Upgrade> upgrades() {
		List<Upgrade> out = new ArrayList<>();
		for (Bay bay : List.of(Bay.UPGRADE, Bay.ARMOR)) {
			ItemStackHandler in = bays.get(bay);
			for (int i = 0; i < in.getSlots(); i++) {
				Upgrade u = in.getStackInSlot(i).isEmpty() ? null : Vehicles.UPGRADES.get(BuiltInRegistries.ITEM.getKey(in.getStackInSlot(i).getItem()));
				if (u != null && u.bay() == bay) {
					out.add(u);
				}
			}
		}
		return out;
	}

	public ItemStackHandler bay(Bay bay) {
		return bays.get(bay);
	}

	/** On a client, from the server. */
	public void sizeForWindow(Bay bay, int size) {
		((BayHandler) bays.get(bay)).grow(Math.min(size, 1024));
	}

	/** Never smaller than what it holds. */
	private void fitBays() {
		for (Bay bay : Bay.values()) {
			((BayHandler) bays.get(bay)).fit(kind().bay(bay));
		}
	}

	public float health() {
		return entityData.get(HEALTH);
	}

	public void setHealth(float health) {
		entityData.set(HEALTH, Math.clamp(health, 0.0F, stats().health()));
	}

	public boolean isSettingUp() {
		return entityData.get(SETUP);
	}

	public void setUp(int ticks) {
		setup = ticks;
		entityData.set(SETUP, ticks > 0);
	}

	public float motion() {
		return level().isClientSide ? entityData.get(MOTION) : motion;
	}

	public float wheels(float partial) {
		return Mth.lerp(partial, wheelsBefore, wheels);
	}

	public float turret() {
		return entityData.get(TURRET);
	}

	void turret(float yaw) {
		entityData.set(TURRET, yaw);
	}

	public float pitch() {
		return entityData.get(PITCH);
	}

	void pitch(float pitch) {
		entityData.set(PITCH, pitch);
	}

	float turretBefore() {
		return turretBefore;
	}

	float turretNow() {
		return turretNow;
	}

	float pitchNow() {
		return pitchNow;
	}

	float pitchBefore() {
		return pitchBefore;
	}

	/** Of a weapon that always throws at the same angle: how hard. */
	public float power() {
		return entityData.get(POWER);
	}

	void power(float speed) {
		entityData.set(POWER, speed);
	}

	/** Empty if nothing was ever loaded. */
	String ammunition() {
		return entityData.get(AMMUNITION);
	}

	public int ammunitionCount() {
		return entityData.get(COUNT);
	}

	void ammunition(String kind, int count) {
		entityData.set(AMMUNITION, kind);
		entityData.set(COUNT, count);
	}

	void shot() {
		entityData.set(SHOTS, entityData.get(SHOTS) + 1);
	}

	/** Of the last shot. */
	int reloading() {
		return entityData.get(RELOAD);
	}

	void reloading(int ticks) {
		entityData.set(RELOAD, ticks);
	}

	/** Whether it throws such things. */
	public boolean takes(ResourceLocation item) {
		Ammunition what = Vehicles.AMMUNITION.get(item);
		return kind().weapon() != null && what != null && (kind().ammunition().contains(item) || what.vehicles().contains(kind().id()) || AWVehicleConfig.OVERSIZED.get() && kind().oversized().contains(item));
	}

	/** How its parts stand, in degrees. @param arm of a catapult or trebuchet, half a bow, or the ropes of a ram @param turret to the right of ahead */
	public record Moving(float turret, float pitch, float arm, float string, float crank, float trigger) {}

	public Moving moving(float partial) {
		return armament.moving(partial);
	}

	public float hurtTime() {
		return hurtTicks / 20.0F;
	}

	@Override
	protected Component getTypeName() {
		return AncientWarfareVehicle.name(id());
	}

	public ItemStack asItem() {
		return AncientWarfareVehicle.stack(new VehicleData(id(), materialLevel(), health() < stats().health() ? Optional.of(health()) : Optional.empty()));
	}

	@Override
	public ItemStack getPickResult() {
		return AncientWarfareVehicle.stack(new VehicleData(id(), materialLevel(), Optional.empty()));
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return EntityDimensions.fixed(kind().width(), kind().height());
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (KIND.equals(key) || LEVEL.equals(key)) {
			statsOf = null;
			stats = null;
			if (bays != null && level().isClientSide) {
				fitBays();
			}
			refreshDimensions();
			level().increaseMaxEntityRadius(kind().width() / 2.0D + 1.0D);
		} else if (SHOTS.equals(key) && level().isClientSide && tickCount > 0) {
			armament.begin();
		}
	}

	// ---- who sits on it

	/** Not {@link #getControllingPassenger}, which would let the game take a client's word for where the vehicle is. */
	@Nullable
	public LivingEntity driver() {
		return getFirstPassenger() instanceof LivingEntity rider ? rider : null;
	}

	/** From its driver's client. */
	public void steer(Entity by, int ahead, int aside, int raise, int turn) {
		if (by == driver() && !isSettingUp()) {
			this.ahead = Integer.signum(ahead);
			this.aside = Integer.signum(aside);
			armament.raise = Integer.signum(raise);
			armament.turn = Integer.signum(turn);
		}
	}

	/** For engineers, who take the last bit at once. */
	void face(float yaw) {
		setYRot(yaw);
		turn = 0;
	}

	/** In claimed land one needs the right to use things there. */
	public boolean mayUse(Player player) {
		return level() instanceof ServerLevel server && Access.allows(server, blockPosition(), Owner.of(player), Access.Action.USE);
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer user)) {
			return InteractionResult.SUCCESS;
		}
		if (isSettingUp()) {
			user.displayClientMessage(Component.translatable("message.ancientwarfarevehicle.setting_up", (setup + 19) / 20), true);
			return InteractionResult.FAIL;
		}
		if (!mayUse(user)) {
			user.displayClientMessage(Component.translatable("message.ancientwarfarevehicle.protected"), true);
			return InteractionResult.FAIL;
		}
		if (player.isSecondaryUseActive()) {
			VehicleMenu.open(user, this);
		} else if (getPassengers().isEmpty()) {
			player.startRiding(this);
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public boolean shouldRiderSit() {
		return !kind().stands();
	}

	@Override
	protected void positionRider(Entity passenger, MoveFunction move) {
		if (!hasPassenger(passenger)) {
			return;
		}
		Vehicles.Spot seat = kind().rider();
		Vec3 at = position().add(turned(seat, getYRot() + (kind().turnsWithTurret() ? turret() : 0))).subtract(0, 0.35D, 0); // a player's feet were that much below the seat
		move.accept(passenger, at.x, at.y, at.z);
		float by = Mth.wrapDegrees(getYRot() - yRotO);
		if (!(passenger instanceof Player)) { // engineers look where they shoot
			passenger.setYRot(getYRot() + turret());
			passenger.setYHeadRot(getYRot() + turret());
			passenger.setYBodyRot(getYRot() + turret());
		} else if (by != 0) {
			passenger.setYRot(passenger.getYRot() + by);
			passenger.setYHeadRot(passenger.getYHeadRot() + by);
		}
	}

	/** A spot as an offset in the world, for something that looks that way. */
	public static Vec3 turned(Vehicles.Spot spot, float yaw) {
		float sin = Mth.sin(yaw * Mth.DEG_TO_RAD);
		float cos = Mth.cos(yaw * Mth.DEG_TO_RAD);
		return new Vec3(-sin * spot.forward() - cos * spot.side(), spot.up(), cos * spot.forward() - sin * spot.side());
	}

	@Override
	protected void removePassenger(Entity passenger) {
		super.removePassenger(passenger);
		ahead = 0;
		aside = 0;
		armament.raise = 0;
		armament.turn = 0;
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		double out = (getBbWidth() + passenger.getBbWidth()) / 2.0D + 0.1D;
		for (int i : new int[] {90, -90, 180, 135, -135, 45, -45, 0}) {
			float yaw = (getYRot() + i) * Mth.DEG_TO_RAD;
			double wide = out / Math.max(Math.abs(Mth.sin(yaw)), Math.abs(Mth.cos(yaw))); // what one runs into does not turn with it
			for (int dy : new int[] {0, 1, -1}) {
				BlockPos pos = BlockPos.containing(getX() - Mth.sin(yaw) * wide, getY() + dy + 0.01D, getZ() + Mth.cos(yaw) * wide);
				double floor = level().getBlockFloorHeight(pos);
				Vec3 at = new Vec3(getX() - Mth.sin(yaw) * wide, pos.getY() + floor, getZ() + Mth.cos(yaw) * wide);
				if (DismountHelper.isBlockFloorValid(floor)) {
					for (Pose pose : passenger.getDismountPoses()) {
						if (DismountHelper.canDismountTo(level(), passenger, passenger.getLocalBoundsForPose(pose).move(at))) {
							passenger.setPose(pose);
							return at;
						}
					}
				}
			}
		}
		return new Vec3(getX(), getBoundingBox().maxY, getZ());
	}

	// ---- moving

	@Override
	public void tick() {
		super.tick();
		hurtTicks = Math.max(0, hurtTicks - 1);
		hurtPause = Math.max(0, hurtPause - 1);
		turretBefore = turretNow;
		pitchBefore = pitchNow;
		armament.tick();
		turretNow = turret();
		pitchNow = pitch();
		if (level() instanceof ServerLevel level) {
			if (setup > 0 && --setup == 0) {
				entityData.set(SETUP, false);
			}
			drive(level);
			if (tickCount % 20 == 0 && getBbHeight() > 0.5F) { // the game throws out who stands on nothing it knows for four seconds
				AABB top = new AABB(getBoundingBox().minX, getBoundingBox().maxY - 0.1D, getBoundingBox().minZ, getBoundingBox().maxX, getBoundingBox().maxY + 0.1D, getBoundingBox().maxZ);
				level.getEntitiesOfClass(ServerPlayer.class, top, p -> p.getY() >= getBoundingBox().maxY - 0.1D).forEach(p -> p.connection.aboveGroundTickCount = 0);
			}
		} else {
			wheelsBefore = wheels;
			wheels += entityData.get(MOTION) * (kind().boat() ? 64 : 60);
			follow();
		}
	}

	/** The numbers of 1.12.2. Positive yaw turned the other way there. */
	private void drive(ServerLevel level) {
		if (driver() == null) {
			ahead = 0;
			aside = 0;
		}
		Stats s = stats();
		float drag = s.drag();
		turn = turning(turn, aside, s.turning() * drag);
		if (turn != 0) {
			setYRot(getYRot() + turn);
		}
		double down = getDeltaMovement().y;
		if (kind().boat()) {
			int under = underWater();
			if (under < 0) {
				motion *= 0.85F;
				down -= GRAVITY;
			} else {
				down = (down + under * 0.02D) * 0.8D;
			}
		} else {
			down -= GRAVITY;
		}
		motion = rolling(motion, ahead, s.speed() * drag, !kind().boat());
		float yaw = getYRot() * Mth.DEG_TO_RAD;
		setDeltaMovement(-Mth.sin(yaw) * motion, down, Mth.cos(yaw) * motion);
		move(MoverType.SELF, getDeltaMovement());
		if (horizontalCollision) {
			motion *= 0.65F;
		}
		if (motion != 0 || turn != 0) {
			tearUp(level);
		}
		if (Math.abs(entityData.get(MOTION) - motion) > 0.001F || motion == 0) {
			entityData.set(MOTION, motion);
		}
		entityData.set(HEADING, getYRot());
	}

	/** @param most speed in blocks a tick @param slowBack carts are slower backwards, boats are not */
	public static float rolling(float motion, int input, float most, boolean slowBack) {
		if (most <= 0) {
			return 0;
		}
		if (input == 0) {
			motion *= 0.96F;
			return Math.abs(motion) < 0.02F ? 0 : motion;
		}
		boolean turnsRound = input < 0 && motion > 0 || input > 0 && motion < 0;
		float back = -most * (slowBack ? 0.6F : 1.0F);
		float part = turnsRound ? 0.25F : Math.min(0.25F, 1 - (motion >= 0 ? motion / most : motion / back));
		return Math.clamp(motion + part * input * 0.0125F * (turnsRound ? 2 : 1), back, most);
	}

	public static float turning(float turn, int input, float most) {
		if (input == 0 || most <= 0) {
			turn *= 0.94F;
			return Math.abs(turn) < 0.2F || most <= 0 ? 0 : turn;
		}
		boolean turnsRound = input < 0 && turn > 0 || input > 0 && turn < 0;
		float part = turnsRound ? 1 : 1 - Math.abs(turn) / most;
		return Math.clamp(turn + part * input * 2 * 0.05F * (turnsRound ? 2 : 1), -most, most);
	}

	/** Fifths of its height in the water, less two; that is where it floats. */
	private int underWater() {
		AABB box = getBoundingBox();
		double fifth = box.getYsize() / 5;
		int count = 0;
		while (count < 5 && water(new AABB(box.minX, box.minY + count * fifth, box.minZ, box.maxX, box.minY + (count + 1) * fifth, box.maxZ))) {
			count++;
		}
		return count - 2;
	}

	private boolean water(AABB box) {
		return BlockPos.betweenClosedStream(box.deflate(0.001D)).anyMatch(p -> {
			var fluid = level().getFluidState(p);
			return fluid.is(FluidTags.WATER) && p.getY() + fluid.getHeight(level(), p) > box.minY;
		});
	}

	private void tearUp(ServerLevel level) {
		if (!onGround() || !AWVehicleConfig.TEAR_UP_GRASS.get()) {
			return;
		}
		for (int i = 0; i < 4; i++) {
			BlockPos pos = BlockPos.containing(getX() + (i % 2 - 0.5D) * 0.8D, getY(), getZ() + (i / 2 - 0.5D) * 0.8D);
			BlockState in = level.getBlockState(pos);
			if ((in.is(BlockTags.FLOWERS) || in.is(BlockTags.CROPS) || in.is(AncientWarfareVehicle.TRAMPLED)) && mayChange(level, pos)) {
				level.destroyBlock(pos, true, driver());
			}
			BlockPos below = pos.below();
			if (level.getBlockState(below).is(Blocks.GRASS_BLOCK) && mayChange(level, below)) {
				level.setBlockAndUpdate(below, Blocks.DIRT.defaultBlockState());
			}
		}
	}

	private boolean mayChange(ServerLevel level, BlockPos pos) {
		return Shooter.of(level, driver()).mayChange(pos);
	}

	@Override
	public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
		to = new Vec3(x, y, z);
		this.steps = STEPS;
	}

	@Override
	public double lerpTargetX() {
		return steps > 0 ? to.x : getX();
	}

	@Override
	public double lerpTargetY() {
		return steps > 0 ? to.y : getY();
	}

	@Override
	public double lerpTargetZ() {
		return steps > 0 ? to.z : getZ();
	}

	private void follow() {
		if (steps > 0) {
			setPos(position().add(to.subtract(position()).scale(1.0D / steps)));
			steps--;
		}
		float off = Mth.wrapDegrees(entityData.get(HEADING) - getYRot());
		setYRot(getYRot() + (Math.abs(off) < 0.01F ? off : off / 2));
	}

	@Override
	public float maxUpStep() {
		return 1.12F;
	}

	@Override
	protected MovementEmission getMovementEmission() {
		return MovementEmission.NONE;
	}

	@Override
	public boolean canBeCollidedWith() {
		return true;
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	// ---- damage

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide || isRemoved() || isInvulnerableTo(source)) {
			return false;
		}
		boolean explosion = source.is(DamageTypeTags.IS_EXPLOSION);
		if (!explosion) {
			if (hurtPause > 0) {
				return false;
			}
			hurtPause = 10;
		}
		Stats s = stats();
		float less = explosion ? s.explosion() : source.is(DamageTypeTags.IS_FIRE) ? s.fire() : s.general();
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			less = 0;
		}
		entityData.set(HEALTH, Math.max(0, health() - amount * (1 - less / 100)));
		level().broadcastEntityEvent(this, HURT);
		markHurt();
		if (health() <= 0) {
			spill();
			ejectPassengers();
			discard();
		}
		return true;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == HURT) {
			hurtTicks = 20;
		} else {
			super.handleEntityEvent(id);
		}
	}

	private void spill() {
		for (ItemStackHandler bay : bays.values()) {
			for (int i = 0; i < bay.getSlots(); i++) {
				ItemStack stack = bay.getStackInSlot(i);
				bay.setStackInSlot(i, ItemStack.EMPTY);
				while (!stack.isEmpty()) { // storage of other mods may hold more than one pile in a place
					spawnAtLocation(stack.split(stack.getMaxStackSize()));
				}
			}
		}
	}

	/** Back into an item, with what it held beside it. */
	public void pack() {
		if (!level().isClientSide && !isRemoved()) {
			spawnAtLocation(asItem());
			spill();
			ejectPassengers();
			discard();
		}
	}

	// ---- data

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		data.define(KIND, AncientWarfareVehicle.id("catapult_stand").toString());
		data.define(LEVEL, 0);
		data.define(HEALTH, 100.0F);
		data.define(SETUP, false);
		data.define(MOTION, 0.0F);
		data.define(HEADING, 0.0F);
		data.define(TURRET, 0.0F);
		data.define(PITCH, 0.0F);
		data.define(POWER, 0.0F);
		data.define(AMMUNITION, "");
		data.define(COUNT, 0);
		data.define(SHOTS, 0);
		data.define(RELOAD, 100);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		HolderLookup.Provider registries = registryAccess();
		if (tag.contains("kind")) {
			entityData.set(KIND, tag.getString("kind"));
		}
		entityData.set(LEVEL, tag.getInt("level"));
		for (Bay bay : Bay.values()) {
			((BayHandler) bays.get(bay)).read(registries, tag.getCompound(bay.key()));
		}
		fitBays();
		stats = null;
		setHealth(tag.contains("health") ? tag.getFloat("health") : stats().health());
		setUp(tag.getInt("setup"));
		motion = tag.getFloat("motion");
		entityData.set(HEADING, getYRot());
		armament.load(tag.getCompound("weapon"));
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		HolderLookup.Provider registries = registryAccess();
		tag.putString("kind", entityData.get(KIND));
		tag.putInt("level", materialLevel());
		for (Bay bay : Bay.values()) {
			tag.put(bay.key(), bays.get(bay).serializeNBT(registries));
		}
		if (health() < stats().health()) {
			tag.putFloat("health", health());
		}
		if (setup > 0) {
			tag.putInt("setup", setup);
		}
		if (motion != 0) {
			tag.putFloat("motion", motion);
		}
		CompoundTag weapon = new CompoundTag();
		armament.save(weapon);
		tag.put("weapon", weapon);
	}

	private final class BayHandler extends ItemStackHandler {
		private final Bay bay;

		BayHandler(Bay bay) {
			super(0);
			this.bay = bay;
		}

		/** Only before anybody can have its window open. */
		void fit(int size) {
			int used = 0;
			for (int i = 0; i < stacks.size(); i++) {
				used = stacks.get(i).isEmpty() ? used : i + 1;
			}
			resize(Math.max(size, used));
		}

		void grow(int size) {
			resize(Math.max(size, stacks.size()));
		}

		private void resize(int size) {
			if (stacks.size() != size) {
				var old = stacks;
				setSize(size);
				for (int i = 0; i < Math.min(size, old.size()); i++) {
					stacks.set(i, old.get(i));
				}
			}
		}

		void read(HolderLookup.Provider registries, CompoundTag tag) {
			setSize(0);
			if (!tag.isEmpty()) {
				deserializeNBT(registries, tag);
			}
		}

		@Override
		public boolean isItemValid(int slot, ItemStack stack) {
			ResourceLocation item = BuiltInRegistries.ITEM.getKey(stack.getItem());
			return switch (bay) {
				case STORAGE -> stack.getItem().canFitInsideContainerItems();
				case AMMUNITION -> takes(item);
				case UPGRADE, ARMOR -> Vehicles.UPGRADES.get(item) instanceof Upgrade u && u.bay() == bay && (kind().upgrades().contains(item) || u.vehicles().contains(kind().id()));
			};
		}

		@Override
		public int getSlotLimit(int slot) {
			return bay == Bay.UPGRADE || bay == Bay.ARMOR ? 1 : super.getSlotLimit(slot);
		}

		@Override
		protected void onContentsChanged(int slot) {
			stats = null;
			if (bay == Bay.AMMUNITION) {
				armament.recount(null);
			}
			if (!level().isClientSide && health() > stats().health()) {
				setHealth(stats().health());
			}
		}
	}
}
