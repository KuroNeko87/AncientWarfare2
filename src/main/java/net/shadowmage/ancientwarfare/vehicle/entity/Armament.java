package net.shadowmage.ancientwarfare.vehicle.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.structure.gate.GateEntity;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.config.AWVehicleConfig;
import net.shadowmage.ancientwarfare.vehicle.data.Ammunition;
import net.shadowmage.ancientwarfare.vehicle.data.Ballistics;
import net.shadowmage.ancientwarfare.vehicle.data.Stats;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Aims;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Bay;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Mechanism;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Weapon;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The weapon of a vehicle: aiming, loading, and the four steps of a shot. Both sides play the same steps, each by itself; the client starts when the server says that
 * there was a shot. Only the server throws something.
 */
public final class Armament {
	private enum Step { READY, FIRING, LAUNCHING, RELOADING }

	private static final int ROCKETS = 36;
	private final Vehicle vehicle;
	private Step step = Step.READY;
	private int ticks;
	private int thrown;
	/** See {@link Vehicle.Moving}. */
	private float arm;
	private float string;
	private float crank;
	private float trigger;
	private float armBefore;
	private float stringBefore;
	private float crankBefore;
	private boolean rested;

	// ---- of the server: where it turns to
	private float turretTo;
	private float pitchTo;
	/** Keys held down. */
	int raise;
	int turn;

	Armament(Vehicle vehicle) {
		this.vehicle = vehicle;
	}

	@Nullable
	private Weapon weapon() {
		return vehicle.kind().weapon();
	}

	private boolean onServer() {
		return !vehicle.level().isClientSide;
	}

	// ---- ammunition

	/** What is loaded, and how many; none that this vehicle does not throw. */
	public Map<ResourceLocation, Integer> loaded() {
		Map<ResourceLocation, Integer> out = new LinkedHashMap<>();
		ItemStackHandler bay = vehicle.bay(Bay.AMMUNITION);
		Set<ResourceLocation> names = new TreeSet<>();
		for (int i = 0; i < bay.getSlots(); i++) {
			ResourceLocation id = BuiltInRegistries.ITEM.getKey(bay.getStackInSlot(i).getItem());
			if (!bay.getStackInSlot(i).isEmpty() && Vehicles.AMMUNITION.get(id) != null && vehicle.takes(id)) {
				names.add(id);
			}
		}
		for (ResourceLocation id : names) {
			int count = 0;
			for (int i = 0; i < bay.getSlots(); i++) {
				ItemStack stack = bay.getStackInSlot(i);
				count += BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id) ? stack.getCount() : 0;
			}
			out.put(id, count);
		}
		return out;
	}

	@Nullable
	public ResourceLocation selected() {
		String id = vehicle.ammunition();
		return id.isEmpty() ? null : ResourceLocation.tryParse(id);
	}

	/** Whoever sits there shoots without end, and with this. */
	@Nullable
	private ResourceLocation ofCrew() {
		List<ResourceLocation> ranks = vehicle.kind().engineers().ammunition();
		if (ranks.isEmpty()) {
			return null;
		}
		Entity driver = vehicle.driver();
		if (driver instanceof FactionNpc npc) {
			return ranks.get(Math.clamp(npc.levels().level(), 0, ranks.size() - 1));
		}
		return driver instanceof HiredNpc npc && !AWVehicleConfig.SOLDIERS_NEED_AMMUNITION.get() ? ranks.get(Math.clamp(npc.levels().level(), 0, ranks.size() - 1)) : null;
	}

	/** What would fly now. */
	@Nullable
	public ResourceLocation next() {
		ResourceLocation crew = onServer() ? ofCrew() : null;
		return crew != null ? crew : vehicle.ammunitionCount() > 0 ? selected() : null;
	}

	@Nullable
	private Ammunition nextKind() {
		return Vehicles.AMMUNITION.get(next());
	}

	/** Something in the bay has changed, or somebody chose. */
	void recount(@Nullable ResourceLocation wanted) {
		if (!onServer()) {
			return;
		}
		Map<ResourceLocation, Integer> loaded = loaded();
		ResourceLocation now = wanted != null && loaded.containsKey(wanted) ? wanted : selected();
		if ((now == null || !vehicle.takes(now)) && !loaded.isEmpty()) {
			now = loaded.keySet().iterator().next();
		}
		vehicle.ammunition(now == null ? "" : now.toString(), now == null ? 0 : loaded.getOrDefault(now, 0));
		vehicle.power(Math.min(vehicle.power(), mostPower()));
	}

	public void choose(ResourceLocation id) {
		recount(id);
	}

	/** The next kind that is loaded, or the one before. */
	public void choose(int by) {
		List<ResourceLocation> kinds = new ArrayList<>(loaded().keySet());
		if (!kinds.isEmpty()) {
			int at = kinds.indexOf(selected());
			recount(kinds.get(Math.floorMod(at < 0 ? 0 : at + by, kinds.size())));
		}
	}

	private boolean spend() {
		if (ofCrew() != null) {
			return true;
		}
		ItemStackHandler bay = vehicle.bay(Bay.AMMUNITION);
		for (int i = 0; i < bay.getSlots(); i++) {
			if (!bay.getStackInSlot(i).isEmpty() && BuiltInRegistries.ITEM.getKey(bay.getStackInSlot(i).getItem()).equals(selected())) {
				bay.extractItem(i, 1, false);
				return true;
			}
		}
		return false;
	}

	// ---- aiming

	/** A shot heavier than the weapon was built for is slower. */
	public float mostPower() {
		Weapon w = weapon();
		if (w == null) {
			return 0;
		}
		float speed = vehicle.stats().launchSpeed();
		ResourceLocation next = next() == null ? selected() : next();
		Ammunition a = next == null ? null : Vehicles.AMMUNITION.get(next);
		return a != null && a.weight() > w.mostWeight() ? speed * 2 * w.mostWeight() / (a.weight() + w.mostWeight()) : speed;
	}

	/** What it throws with now. */
	public float launchSpeed() {
		Weapon w = weapon();
		return w != null && w.aims() == Aims.POWER ? Math.min(vehicle.power(), mostPower()) : mostPower();
	}

	private boolean full(Weapon w) {
		return w.turret() >= 180;
	}

	/** Where the shot leaves it. */
	public Vec3 muzzle() {
		Weapon w = weapon();
		if (w == null) {
			return vehicle.position();
		}
		Vec3 at = vehicle.position().add(Vehicle.turned(w.pivot(), vehicle.getYRot()));
		Vehicles.Spot m = w.muzzle();
		double length = Math.sqrt(m.forward() * m.forward() + m.side() * m.side() + m.up() * m.up());
		if (length > 0) {
			float pitch = vehicle.pitch() * Mth.DEG_TO_RAD;
			double flat = Math.sqrt(m.forward() * m.forward() + m.side() * m.side());
			Vec3 way = flat == 0 ? Vec3.ZERO : Vehicle.turned(new Vehicles.Spot(m.forward(), m.side(), 0), vehicle.getYRot() + vehicle.turret()).scale(1 / flat);
			at = at.add(way.scale(Mth.sin(pitch) * length)).add(0, Mth.cos(pitch) * length, 0);
		}
		return at;
	}

	/** Turns towards a place and takes the right angle or power. @return whether it can reach it at all */
	public boolean aimAt(Vec3 target) {
		Weapon w = weapon();
		if (w == null) {
			return false;
		}
		Vec3 way = target.subtract(muzzle());
		double far = way.horizontalDistance();
		boolean reaches = true;
		if (w.aims() == Aims.PITCH) {
			Stats s = vehicle.stats();
			float[] angles = Ballistics.angles(far, way.y, launchSpeed());
			reaches = false;
			for (int i = 0; angles != null && i < 2 && !reaches; i++) {
				if (angles[i] >= s.pitchMin() && angles[i] <= s.pitchMax()) {
					pitchTo = angles[i];
					reaches = true;
				}
			}
		} else if (w.aims() == Aims.POWER) {
			Ammunition a = nextKind();
			boolean rocket = a != null && a.rocket();
			float speed = AWVehicleConfig.EXACT_AIM.get() || rocket ? Ballistics.speed(far, way.y, vehicle.pitch(), rocket, mostPower()) : Ballistics.legacySpeed(far, way.y, vehicle.pitch(), mostPower());
			reaches = speed >= 0;
			if (reaches) {
				vehicle.power(speed);
			}
		}
		float off = yawTo(target);
		if (w.turret() > 0 && Math.abs(off) <= w.turret()) {
			turretTo = off;
		} else {
			reaches &= Math.abs(off) < 2;
		}
		return reaches;
	}

	/** How far a place is to the right of ahead. */
	public float yawTo(Vec3 target) {
		Weapon w = weapon();
		Vec3 from = w != null && w.turret() > 0 ? vehicle.position().add(Vehicle.turned(w.pivot(), vehicle.getYRot())) : vehicle.position();
		return Mth.wrapDegrees((float) (Mth.atan2(-(target.x - from.x), target.z - from.z) * Mth.RAD_TO_DEG) - vehicle.getYRot());
	}

	/** Whether it has turned to where it should. */
	public boolean settled() {
		return Math.abs(Mth.wrapDegrees(turretTo - vehicle.turret())) < 0.35F && Math.abs(pitchTo - vehicle.pitch()) < 0.35F;
	}

	private void turn(Weapon w) {
		Stats s = vehicle.stats();
		if (w.aims() == Aims.PITCH) {
			pitchTo = Math.clamp(pitchTo + raise, s.pitchMin(), s.pitchMax());
		} else {
			pitchTo = s.pitchMin();
			if (w.aims() == Aims.POWER && raise != 0) {
				vehicle.power(Math.clamp(vehicle.power() + raise, 0, mostPower()));
			}
		}
		vehicle.pitch(vehicle.pitch() + Math.clamp(pitchTo - vehicle.pitch(), -1, 1));
		turretTo = w.turret() <= 0 ? 0 : full(w) ? Mth.wrapDegrees(turretTo + turn) : Math.clamp(turretTo + turn, -w.turret(), w.turret());
		float off = full(w) ? Mth.wrapDegrees(turretTo - vehicle.turret()) : turretTo - vehicle.turret();
		vehicle.turret(Mth.wrapDegrees(vehicle.turret() + Math.clamp(off, -1, 1)));
	}

	// ---- shooting

	public boolean ready() {
		Weapon w = weapon();
		return w != null && step == Step.READY && !vehicle.isSettingUp() && (w.mechanism() == Mechanism.RAM || nextKind() != null);
	}

	/** On the server. @return whether it shoots now */
	public boolean fire() {
		if (!onServer() || !ready()) {
			return false;
		}
		begin();
		vehicle.shot();
		sound(weapon().fire());
		return true;
	}

	/** On a client, when the server says so. */
	void begin() {
		rest();
		step = Step.FIRING;
		ticks = 0;
		thrown = 0;
	}

	private void rest() {
		rested = true;
		Weapon w = weapon();
		arm = w == null ? 0 : switch (w.mechanism()) {
			case BALLISTA -> 67.5F;
			case TREBUCHET -> -27;
			default -> 0;
		};
		string = w == null ? 0 : switch (w.mechanism()) {
			case BALLISTA -> bowString(arm);
			case TREBUCHET -> -64;
			default -> 0;
		};
	}

	private static float bowString(float bow) {
		return -30 - (bow - 30) / 37.5F * 1.305F * bow;
	}

	private void reload() {
		step = Step.RELOADING;
		ticks = reloading();
		if (onServer()) {
			vehicle.reloading(ticks);
			sound(weapon().reloading());
		}
	}

	private int reloading() {
		return onServer() ? vehicle.stats().reload() : vehicle.reloading();
	}

	void tick() {
		Weapon w = weapon();
		if (w == null) {
			return;
		}
		if (!rested) {
			rest();
		}
		armBefore = arm;
		stringBefore = string;
		crankBefore = crank;
		if (onServer()) {
			turn(w);
		}
		switch (step) {
			case FIRING -> firing(w);
			case LAUNCHING -> launching(w);
			case RELOADING -> {
				reloading(w);
				if (--ticks <= 0) {
					step = Step.READY;
					rest();
					trigger = w.mechanism() == Mechanism.BALLISTA ? -70 : 0;
				}
			}
			default -> {}
		}
	}

	private void firing(Weapon w) {
		switch (w.mechanism()) {
			case BALLISTA -> {
				step = Step.LAUNCHING;
				trigger = 0;
				throwOne(Vec3.ZERO);
			}
			case CATAPULT -> {
				arm = Math.min(70, arm + 4);
				step = arm >= 70 ? Step.LAUNCHING : step;
			}
			case TREBUCHET -> {
				float by = (90.0F + 27) / 20;
				arm += by;
				string += 1.3162316F * by;
				if (arm >= 90) {
					arm = 90;
					string = 90;
					step = Step.LAUNCHING;
				}
			}
			case CANNON -> {
				if (ticks == 0) {
					sound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.5F, 0.25F);
					sound(SoundEvents.TNT_PRIMED, 1, 0.5F);
				}
				if (!onServer()) {
					vehicle.level().addParticle(ParticleTypes.SMOKE, vehicle.getX(), vehicle.getY() + 1.2D, vehicle.getZ(), 0, 0.05D, 0);
				}
				if (++ticks > 10) {
					sound(SoundEvents.GENERIC_EXPLODE.value(), 1, 1);
					step = Step.LAUNCHING;
				}
			}
			case ROCKETS -> step = Step.LAUNCHING;
			case RAM -> {
				arm++;
				step = arm >= 30 ? Step.LAUNCHING : step;
			}
		}
	}

	private void launching(Weapon w) {
		switch (w.mechanism()) {
			case BALLISTA -> {
				arm = Math.max(30, arm - 7.5F);
				string = bowString(arm);
				if (arm <= 30) {
					reload();
				}
			}
			case CATAPULT, TREBUCHET -> {
				Ammunition a = onServer() ? nextKind() : null;
				for (int i = a == null ? 0 : Math.max(1, (int) (w.mostWeight() / a.weight())); i > 0; i--) {
					throwOne(Vec3.ZERO);
				}
				reload();
			}
			case CANNON -> {
				throwOne(Vec3.ZERO);
				reload();
			}
			case ROCKETS -> {
				if (++ticks % 5 == 0) {
					if (onServer() && nextKind() != null) {
						sound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1, 0.5F);
						// 4 rows of 9 holes
						float side = (thrown % 9) * 0.125F - 0.5F;
						float up = thrown / 9 * 0.125F;
						float pitch = vehicle.pitch() * Mth.DEG_TO_RAD;
						throwOne(Vehicle.turned(new Vehicles.Spot(-Mth.sin(pitch) * up, side, Mth.cos(pitch) * up), vehicle.getYRot()));
					}
					if (++thrown >= ROCKETS) {
						reload();
					}
				}
			}
			case RAM -> {
				arm -= 2;
				if (arm <= -30) {
					if (vehicle.level() instanceof ServerLevel level) {
						ram(level, w);
					}
					reload();
				}
			}
		}
	}

	private void reloading(Weapon w) {
		float all = Math.max(3, reloading());
		switch (w.mechanism()) {
			case BALLISTA -> {
				arm = Math.min(67.5F, arm + 37.5F / all);
				string = bowString(arm);
				crank -= 4;
			}
			case CATAPULT -> {
				if (arm > 0) {
					arm = Math.max(0, arm - 80 / (all - 2));
					crank += 4;
				}
			}
			case TREBUCHET -> {
				float by = (90 + 27) / all;
				arm = Math.max(-27, arm - by);
				string = Math.max(-64, string - 1.3162316F * by);
			}
			case RAM -> arm = Math.min(0, arm + 1);
			default -> {}
		}
	}

	/** One piece of ammunition, which may be many that fly. */
	private void throwOne(Vec3 beside) {
		ResourceLocation id = onServer() ? next() : null;
		Ammunition kind = id == null ? null : Vehicles.AMMUNITION.get(id);
		if (kind == null || !(vehicle.level() instanceof ServerLevel level) || !spend()) {
			return;
		}
		Weapon w = weapon();
		float stray = AWVehicleConfig.ACCURACY.get() ? 1 - vehicle.stats().accuracy() : 0;
		RandomSource random = vehicle.getRandom();
		Vec3 from = muzzle().add(beside);
		float speed = launchSpeed();
		for (int i = kind.scatters() == null ? 1 : kind.scatters().count(); i > 0; i--) {
			float yaw = vehicle.getYRot() + vehicle.turret() + (float) random.nextGaussian() * stray * 10;
			float pitch = vehicle.pitch();
			float power = speed;
			if (kind.rocket()) {
				pitch += (random.nextFloat() * 2 - 1) * stray * 50;
			} else if (w.aims() == Aims.POWER) {
				power = Math.max(1, power + (float) random.nextGaussian() * stray * 2.5F);
			} else if (w.aims() == Aims.PITCH) {
				pitch += (float) random.nextGaussian() * stray * 10;
			}
			Missile.shoot(level, kind.scatters() == null ? id : kind.scatters().into(), from, yaw, pitch, power, vehicle.driver(), vehicle);
		}
		recount(null);
	}

	/** The block in front of its head and the six around it. */
	public List<BlockPos> rammed() {
		BlockPos middle = BlockPos.containing(muzzle());
		return List.of(middle, middle.west(), middle.below(), middle.north(), middle.east(), middle.above(), middle.south());
	}

	private void ram(ServerLevel level, Weapon w) {
		Shooter shooter = Shooter.of(level, vehicle.driver());
		DamageSource source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(AncientWarfareVehicle.BATTERING), vehicle, vehicle.driver());
		boolean heard = false;
		for (BlockPos pos : rammed()) {
			for (Entity e : level.getEntities(vehicle, new AABB(pos), e -> !e.isSpectator() && e != vehicle.driver() && !shooter.spares(e))) {
				if (e.hurt(source, w.damage() + vehicle.materialLevel()) && e instanceof GateEntity gate && !heard) {
					heard = true;
					sound(AncientWarfareVehicle.sound(gate.type().wood ? "battering_ram_hit_wood" : "battering_ram_hit_iron"), 3, 1);
				}
			}
			if (AWVehicleConfig.RAM_BREAKS.get() && vehicle.getRandom().nextInt(100) < AWVehicleConfig.RAM_CHANCE.get()) {
				shooter.breakBlock(pos, true);
			}
		}
	}

	private void sound(@Nullable Vehicles.Sound sound) {
		if (sound != null) {
			BuiltInRegistries.SOUND_EVENT.getOptional(sound.sound()).ifPresent(s -> sound(s, sound.volume(), 1));
		}
	}

	private void sound(SoundEvent sound, float volume, float pitch) {
		if (onServer()) {
			vehicle.level().playSound(null, vehicle.getX(), vehicle.getY(), vehicle.getZ(), sound, SoundSource.NEUTRAL, volume, pitch);
		}
	}

	Vehicle.Moving moving(float partial) {
		if (!rested) {
			rest();
			armBefore = arm;
			stringBefore = string;
		}
		return new Vehicle.Moving(Mth.rotLerp(partial, vehicle.turretBefore(), vehicle.turretNow()), Mth.lerp(partial, vehicle.pitchBefore(), vehicle.pitchNow()), Mth.lerp(partial, armBefore, arm), Mth.lerp(partial, stringBefore, string),
				Mth.lerp(partial, crankBefore, crank), trigger);
	}

	// ----

	void save(CompoundTag tag) {
		if (step != Step.READY) {
			tag.putInt("reload", step == Step.RELOADING ? ticks : reloading());
		}
		tag.putFloat("turret", vehicle.turret());
		tag.putFloat("pitch", vehicle.pitch());
		tag.putFloat("power", vehicle.power());
		tag.putString("selected", vehicle.ammunition());
	}

	void load(CompoundTag tag) {
		Weapon w = weapon();
		ticks = tag.getInt("reload");
		if (w != null && ticks > 0) {
			step = Step.RELOADING;
		}
		turretTo = tag.getFloat("turret");
		vehicle.turret(turretTo);
		pitchTo = tag.contains("pitch") ? tag.getFloat("pitch") : vehicle.stats().pitchMin();
		vehicle.pitch(pitchTo);
		vehicle.ammunition(tag.getString("selected"), 0);
		recount(null);
		vehicle.power(tag.contains("power") ? Math.min(tag.getFloat("power"), mostPower()) : mostPower());
	}

	/** A new one stands low, with full power. */
	void fresh() {
		pitchTo = vehicle.stats().pitchMin();
		vehicle.pitch(pitchTo);
		vehicle.power(mostPower());
	}
}
