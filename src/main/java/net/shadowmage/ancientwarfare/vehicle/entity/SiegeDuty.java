package net.shadowmage.ancientwarfare.vehicle.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.Npc;
import net.shadowmage.ancientwarfare.npc.entity.NpcCommand;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Mechanism;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Weapon;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.EnumSet;

/** A siege engineer looks for an engine nobody uses, sits down on it, turns it towards his enemy and shoots. He does not drive anywhere, and does not fight with his hands. */
public class SiegeDuty extends Goal {
	private static final double SEARCH = 30;
	private static final int PAUSE = 20;
	/** As near as a ram reaches, in front of its head. */
	private static final double BLOW = 3;
	private final Npc npc;
	@Nullable
	private Vehicle vehicle;
	private int look;
	private int pause;

	public SiegeDuty(Npc npc) {
		this.npc = npc;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private static boolean usable(Vehicle v) {
		return !v.isRemoved() && v.kind().engineers().mayUse() && v.kind().weapon() != null;
	}

	/** Who is sent somewhere, follows somebody or has nothing to eat gets off. */
	private boolean onDuty() {
		if (!(npc instanceof HiredNpc hired)) {
			return true;
		}
		NpcCommand command = hired.command();
		return !hired.hungry() && hired.following() == null && (command == null || command.type() == NpcCommand.Type.ATTACK_AREA);
	}

	private boolean mayUse(Vehicle v) {
		return !(npc instanceof HiredNpc hired) || npc.level() instanceof ServerLevel level && Access.allows(level, v.blockPosition(), hired.owner(), Access.Action.USE);
	}

	@Override
	public boolean canUse() {
		if (npc.getVehicle() instanceof Vehicle v) {
			vehicle = v;
			if (!onDuty() || !usable(v)) {
				npc.stopRiding();
				return false;
			}
			return true;
		}
		if (npc.isPassenger() || --look > 0 || !onDuty()) {
			return false;
		}
		look = PAUSE;
		vehicle = npc.level().getEntitiesOfClass(Vehicle.class, npc.getBoundingBox().inflate(SEARCH), v -> usable(v) && v.getPassengers().isEmpty() && !v.isSettingUp() && mayUse(v)).stream().min(Comparator.comparing(npc::distanceToSqr)).orElse(null);
		return vehicle != null;
	}

	@Override
	public boolean canContinueToUse() {
		return vehicle != null && usable(vehicle) && onDuty() && (npc.getVehicle() == vehicle || !npc.isPassenger() && vehicle.getPassengers().isEmpty());
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void stop() {
		npc.getNavigation().stop();
		if (npc.getVehicle() instanceof Vehicle v) {
			v.steer(npc, 0, 0, 0, 0);
			npc.stopRiding(); // somebody else wants him to walk; he comes back
		}
		vehicle = null;
	}

	@Override
	public void tick() {
		Vehicle v = vehicle;
		if (v == null) {
			return;
		}
		if (npc.getVehicle() != v) {
			if (npc.getBoundingBox().inflate(1).intersects(v.getBoundingBox())) {
				npc.getNavigation().stop();
				npc.startRiding(v);
			} else if (--pause <= 0) {
				pause = PAUSE;
				npc.getNavigation().moveTo(v, 1);
			}
			return;
		}
		pause = Math.max(0, pause - 1);
		Vec3 at = target();
		Weapon weapon = v.kind().weapon();
		if (at == null || weapon == null) {
			v.steer(npc, 0, 0, 0, 0);
			return;
		}
		float off = v.armament.yawTo(at);
		if (weapon.turret() <= 0 && Math.abs(off) < 2) {
			v.face(v.getYRot() + off); // or it would swing to and fro
		} else if ((weapon.turret() < 180 || Math.abs(off) > 120) && Math.abs(off) > weapon.turret() + 1.5F) {
			v.steer(npc, 0, off > 0 ? 1 : -1, 0, 0);
			v.armament.aimAt(at);
			return;
		}
		v.steer(npc, 0, 0, 0, 0);
		boolean reaches = v.armament.aimAt(at) && (weapon.mechanism() != Mechanism.RAM || v.armament.muzzle().distanceTo(at) < BLOW);
		if (reaches && pause == 0 && v.armament.settled() && v.armament.fire()) {
			pause = PAUSE;
		}
	}

	/** An enemy, or the place he was told to shoot at. */
	@Nullable
	private Vec3 target() {
		LivingEntity enemy = npc.getTarget();
		if (enemy != null && enemy.isAlive()) {
			return enemy.getBoundingBox().getCenter();
		}
		return npc instanceof HiredNpc hired && hired.command() != null && hired.command().type() == NpcCommand.Type.ATTACK_AREA ? Vec3.atBottomCenterOf(hired.command().pos()) : null;
	}
}
