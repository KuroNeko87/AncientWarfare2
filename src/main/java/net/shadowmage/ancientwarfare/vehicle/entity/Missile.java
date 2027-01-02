package net.shadowmage.ancientwarfare.vehicle.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.config.AWVehicleConfig;
import net.shadowmage.ancientwarfare.vehicle.data.Ammunition;
import net.shadowmage.ancientwarfare.vehicle.data.Ballistics;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/** Anything a siege engine throws. What it does where it hits says its {@link Ammunition}. */
public class Missile extends Projectile {
	private static final EntityDataAccessor<String> KIND = SynchedEntityData.defineId(Missile.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Integer> BURN = SynchedEntityData.defineId(Missile.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Vector3f> THRUST = SynchedEntityData.defineId(Missile.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Boolean> STUCK = SynchedEntityData.defineId(Missile.class, EntityDataSerializers.BOOLEAN);
	private static final int LONGEST = 6000;
	/** Blocks that burn, from the middle outwards. */
	private static final int[][] FIRES = {{0, 0}, {-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {-1, 1}, {1, -1}, {1, 1}, {-2, 0}, {2, 0}, {0, -2}, {0, 2}, {-1, -2}, {1, -2}, {-1, 2}, {1, 2}, {-2, -1}, {-2, 1}, {2, -1}, {2, 1}};

	private int burn;
	@Nullable
	private Entity launcher;
	private int age;
	@Nullable
	private BlockPos in;
	@Nullable
	private BlockState inBlock;

	public Missile(EntityType<? extends Missile> type, Level level) {
		super(type, level);
	}

	/** @param yaw as Minecraft counts it @param pitch upwards @param speed blocks a second, of a rocket how much powder it has */
	public static Missile shoot(Level level, ResourceLocation kind, Vec3 from, float yaw, float pitch, float speed, @Nullable Entity shooter, @Nullable Entity launcher) {
		Missile m = new Missile(AncientWarfareVehicle.MISSILE.get(), level);
		m.entityData.set(KIND, kind.toString());
		m.setPos(from);
		m.setOwner(shooter);
		m.launcher = launcher;
		float flat = Mth.cos(pitch * Mth.DEG_TO_RAD);
		Vec3 way = new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD) * flat, Mth.sin(pitch * Mth.DEG_TO_RAD), Mth.cos(yaw * Mth.DEG_TO_RAD) * flat);
		if (m.kind().rocket()) {
			m.burn = (int) (speed * Ballistics.BURNING);
			m.entityData.set(BURN, m.burn);
			m.entityData.set(THRUST, way.scale(Ballistics.THRUST).toVector3f());
			m.setDeltaMovement(way.scale(Ballistics.THRUST));
		} else {
			m.setDeltaMovement(way.scale(speed * 0.05D));
		}
		m.point();
		m.yRotO = m.getYRot();
		m.xRotO = m.getXRot();
		level.addFreshEntity(m);
		return m;
	}

	public Ammunition kind() {
		Ammunition found = Vehicles.AMMUNITION.get(ResourceLocation.tryParse(entityData.get(KIND)));
		return found == null ? Ammunition.NOTHING : found;
	}

	private Shooter shooter() {
		return Shooter.of((ServerLevel) level(), getOwner());
	}

	public boolean stuck() {
		return entityData.get(STUCK);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		data.define(KIND, "");
		data.define(BURN, 0);
		data.define(THRUST, new Vector3f());
		data.define(STUCK, false);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (BURN.equals(key) && level().isClientSide) {
			burn = entityData.get(BURN);
		}
	}

	/** Where it flies. */
	private void point() {
		Vec3 v = getDeltaMovement();
		if (v.lengthSqr() > 1.0E-7D) {
			setYRot((float) (Mth.atan2(v.x, v.z) * Mth.RAD_TO_DEG));
			setXRot((float) (Mth.atan2(v.y, v.horizontalDistance()) * Mth.RAD_TO_DEG));
			while (getYRot() - yRotO < -180) {
				yRotO -= 360;
			}
			while (getYRot() - yRotO >= 180) {
				yRotO += 360;
			}
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide && ++age > LONGEST) {
			discard();
			return;
		}
		if (stuck()) {
			if (in != null && inBlock == null) { // just loaded
				inBlock = level().getBlockState(in);
			}
			if (!level().isClientSide && (in == null || inBlock != level().getBlockState(in))) {
				entityData.set(STUCK, false);
				setDeltaMovement(Vec3.ZERO);
				hasImpulse = true;
			}
			return;
		}
		Ammunition kind = kind();
		Vec3 from = position();
		Vec3 way = getDeltaMovement();
		BlockHitResult ground = level().clip(new ClipContext(from, from.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (level() instanceof ServerLevel level) {
			EntityHitResult creature = creature(from, ground.getType() == HitResult.Type.MISS ? from.add(way) : ground.getLocation());
			if (creature != null && !EventHooks.onProjectileImpact(this, creature)) {
				hit(level, kind, creature.getEntity());
				discard();
				return;
			}
			if (ground.getType() == HitResult.Type.BLOCK && !EventHooks.onProjectileImpact(this, ground)) {
				hit(level, kind, ground);
				if (!kind.stays()) {
					discard();
					return;
				}
				in = ground.getBlockPos();
				inBlock = level.getBlockState(in);
				setDeltaMovement(Vec3.ZERO);
				setPos(ground.getLocation().subtract(way.normalize().scale(0.05D)));
				entityData.set(STUCK, true);
				hasImpulse = true;
				return;
			}
			if (age > 20 && way.y <= 0 && near(level, kind)) {
				return;
			}
		} else if (ground.getType() == HitResult.Type.BLOCK) {
			setPos(ground.getLocation().subtract(way.normalize().scale(0.05D)));
			setDeltaMovement(Vec3.ZERO); // the server says what comes of it
			return;
		}
		setPos(from.add(way));
		if (kind.rocket() && burn > 0) {
			burn--;
			setDeltaMovement(way.add(new Vec3(entityData.get(THRUST))));
			if (level().isClientSide) {
				level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
			}
		} else {
			setDeltaMovement(way.x, way.y - Ballistics.GRAVITY, way.z);
		}
		if (kind.bolt()) {
			point();
		}
	}

	@Nullable
	private EntityHitResult creature(Vec3 from, Vec3 to) {
		Entity best = null;
		double least = Double.MAX_VALUE;
		Entity shooter = getOwner();
		for (Entity e : level().getEntities(this, getBoundingBox().expandTowards(getDeltaMovement()).inflate(1))) {
			if (!e.isPickable() || e.isSpectator() || e == launcher || e == shooter || launcher != null && e.getVehicle() == launcher) {
				continue;
			}
			AABB box = e.getBoundingBox().inflate(0.3D);
			double d = box.contains(from) ? 0 : box.clip(from, to).map(from::distanceToSqr).orElse(Double.MAX_VALUE);
			if (d < least) {
				least = d;
				best = e;
			}
		}
		return best == null ? null : new EntityHitResult(best);
	}

	/** Some go off in the air, on their way down. */
	private boolean near(ServerLevel level, Ammunition kind) {
		for (int i = 1; i <= kind.nearGround() + 1 && kind.nearGround() > 0; i++) {
			if (!level.getBlockState(blockPosition().below(i)).isAir()) {
				burst(level, kind, position(), Direction.DOWN, -90);
				discard();
				return true;
			}
		}
		float far = kind.nearCreature();
		if (far > 0 && level.getEntities(this, getBoundingBox().inflate(far)).stream().anyMatch(e -> e.isPickable() && !(e instanceof Missile) && e != launcher && e != getOwner() && e.getVehicle() != launcher && e.distanceTo(this) < far)) {
			burst(level, kind, position(), Direction.DOWN, -90);
			discard();
			return true;
		}
		return false;
	}

	// ---- what it does

	private void hit(ServerLevel level, Ammunition kind, Entity target) {
		Shooter shooter = shooter();
		if (shooter.spares(target)) {
			return;
		}
		sound(level, kind.creatureSound());
		if (kind.damage() > 0) {
			target.hurt(source(level, kind), kind.damage());
		}
		if (kind.ignites() > 0) {
			target.igniteForSeconds(kind.ignites());
		}
		if (kind.explosionOnCreature() > 0) {
			explode(level, shooter, position(), kind.explosionOnCreature());
		}
		if (kind.burst() != null) {
			burst(level, kind, new Vec3(target.getX(), target.getBoundingBox().maxY, target.getZ()), Direction.DOWN, -90);
		}
		if (kind.alsoUnder()) {
			burn(shooter, kind, BlockPos.containing(getX(), kind.lava() > 0 ? target.getY() : getY(), getZ()));
		}
	}

	private void hit(ServerLevel level, Ammunition kind, BlockHitResult hit) {
		Shooter shooter = shooter();
		Vec3 out = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.2D));
		sound(level, kind.groundSound());
		if (kind.breaks() != null && AWVehicleConfig.BREAK_BLOCKS.get()) {
			float hardness = Mth.lerp(level.random.nextFloat(), kind.breaks()[0], kind.breaks()[1]);
			BlockPos middle = hit.getBlockPos();
			for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-1, -1, -1), middle.offset(1, 1, 1))) {
				double left = hardness - Math.sqrt(pos.distSqr(middle)) * 15;
				if (left > 0 && left > level.getBlockState(pos).getDestroySpeed(level, pos)) {
					shooter.breakBlock(pos.immutable(), true);
				}
			}
		}
		if (kind.explosion() > 0) {
			explode(level, shooter, out, kind.explosion());
		}
		if (kind.burst() != null) {
			burst(level, kind, out, hit.getDirection(), kind.burst().steepness());
		}
		burn(shooter, kind, hit.getBlockPos());
	}

	private void burn(Shooter shooter, Ammunition kind, BlockPos at) {
		if (!AWVehicleConfig.FIRES.get()) {
			return;
		}
		for (int i = 0; i < Math.min(kind.fires(), FIRES.length); i++) {
			shooter.ignite(at.offset(FIRES[i][0], 2, FIRES[i][1]), 5);
		}
		// one where it hit, one farther, one before, and two beside
		Vec3 v = getDeltaMovement();
		Direction on = Direction.getNearest(v.x, 0, v.z);
		BlockPos[] pools = {at, at.relative(on), at.relative(on.getOpposite()), at.relative(on.getClockWise()), at.relative(on.getCounterClockWise())};
		for (int i = 0; i < Math.min(kind.lava(), pools.length); i++) {
			shooter.lava(pools[i], 5);
		}
	}

	private void explode(ServerLevel level, Shooter shooter, Vec3 at, float power) {
		Map<BlockPos, Boolean> asked = new HashMap<>(); // the same block is asked about by many rays
		boolean breaks = AWVehicleConfig.BREAK_BLOCKS.get();
		boolean fire = AWVehicleConfig.FIRES.get();
		level.explode(this, source(level, AncientWarfareVehicle.EXPLODING), new ExplosionDamageCalculator() {
			@Override
			public boolean shouldBlockExplode(Explosion explosion, BlockGetter reader, BlockPos pos, BlockState state, float left) {
				return asked.computeIfAbsent(pos.immutable(), shooter::mayChange);
			}

			@Override
			public boolean shouldDamageEntity(Explosion explosion, Entity target) {
				return shooter.explodes(target) && super.shouldDamageEntity(explosion, target);
			}
		}, at.x, at.y, at.z, power, fire, breaks ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
	}

	/** Small ones fly everywhere, or away from the wall it hit. @param steepness the flattest angle */
	private void burst(ServerLevel level, Ammunition kind, Vec3 at, Direction side, float steepness) {
		Ammunition.Pieces pieces = kind.burst();
		if (pieces == null) {
			return;
		}
		explode(level, shooter(), at, 1.0F);
		for (int i = 0; i < pieces.count(); i++) {
			float pitch = 90 - random.nextFloat() * (90 - steepness);
			float yaw = side.getAxis().isVertical() ? random.nextFloat() * 360 : side.toYRot() - 45 + random.nextFloat() * 90;
			shoot(level, pieces.into(), at, yaw, pitch, pieces.speed() * Math.max(0.5F, random.nextFloat()), getOwner(), null);
		}
	}

	private DamageSource source(ServerLevel level, Ammunition kind) {
		return source(level, kind.explosionOnCreature() > 0 ? AncientWarfareVehicle.EXPLODING : kind.burning() ? AncientWarfareVehicle.BURNING : AncientWarfareVehicle.SHOT);
	}

	private DamageSource source(ServerLevel level, ResourceKey<DamageType> type) {
		return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), this, getOwner());
	}

	private void sound(ServerLevel level, @Nullable ResourceLocation sound) {
		if (sound != null) {
			BuiltInRegistries.SOUND_EVENT.getOptional(sound).ifPresent(s -> level.playSound(null, getX(), getY(), getZ(), s, SoundSource.NEUTRAL, 2, 1));
		}
	}

	// ----

	@Override
	public boolean isOnFire() {
		return kind().burning() || super.isOnFire();
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128 * 128;
	}

	@Override
	public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
		setPos(x, y, z); // its own way is the better one, without turning it
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putString("kind", entityData.get(KIND));
		tag.putInt("age", age);
		tag.putInt("burn", burn);
		Vector3f thrust = entityData.get(THRUST);
		tag.putFloat("tx", thrust.x);
		tag.putFloat("ty", thrust.y);
		tag.putFloat("tz", thrust.z);
		if (stuck() && in != null) {
			tag.putLong("in", in.asLong());
		}
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		entityData.set(KIND, tag.getString("kind"));
		age = tag.getInt("age");
		burn = tag.getInt("burn");
		entityData.set(BURN, burn);
		entityData.set(THRUST, new Vector3f(tag.getFloat("tx"), tag.getFloat("ty"), tag.getFloat("tz")));
		if (tag.contains("in")) {
			in = BlockPos.of(tag.getLong("in"));
			entityData.set(STUCK, true);
			inBlock = null;
		}
	}
}
