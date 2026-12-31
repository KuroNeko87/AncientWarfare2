package net.shadowmage.ancientwarfare.npc.entity;

import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.npc.api.HiredOrders;
import net.shadowmage.ancientwarfare.npc.api.HiredOrders.Answer;
import net.shadowmage.ancientwarfare.npc.api.HiredOrders.Task;

import javax.annotation.Nullable;
import java.util.UUID;

/** The one task another mod has given a soldier. Belongs to the body, not to the person, and is never saved. The rules are in {@link HiredOrders}. */
public final class OutsideOrders {
	private final HiredNpc npc;
	@Nullable
	private Task task;
	private long askedAt;
	/** Still on the way of a task that goes before fighting. */
	private boolean hurried;
	@Nullable
	private Vec3 place;
	private boolean stay;
	/** The place he has reached, or got as near to as he can, and how far from it he stood. */
	@Nullable
	private Vec3 reached;
	private double shortBy;
	/** As long as he has not been there at all: how far he has got on the way. */
	@Nullable
	private Vec3 way;
	private boolean been;
	/** Where he should be, also when the player is elsewhere. */
	@Nullable
	private Vec3 lastPlace;
	/** How it ended, until nobody asks any more. */
	@Nullable
	private Answer over;

	OutsideOrders(HiredNpc npc) {
		this.npc = npc;
	}

	public boolean available() {
		return npc.kind() == HiredKind.COMBAT && npc.isAlive() && !npc.isRemoved() && npc.level() instanceof ServerLevel;
	}

	public boolean attacks() {
		return !npc.is("medic");
	}

	@Nullable
	private LivingEntity find(UUID enemy) {
		return ((ServerLevel) npc.level()).getEntity(enemy) instanceof LivingEntity e && e.isAlive() ? e : null;
	}

	public Answer give(Task next) {
		if (next.attack() != null) {
			LivingEntity enemy = find(next.attack());
			if (enemy == null || !attacks() || !npc.mayHarm(enemy)) {
				return Answer.REFUSED;
			}
		}
		if (next.post() != null && next.post().dimension() != npc.level().dimension()) {
			return Answer.REFUSED;
		}
		drop();
		npc.forgetOrders();
		task = next;
		askedAt = npc.level().getGameTime();
		hurried = next.atOnce() && next.attack() == null;
		if (hurried) {
			npc.setTarget(null);
		}
		if (next.attack() == null) {
			way = npc.position();
			if (npc.getTarget() != null && !within(npc.getTarget())) {
				npc.setTarget(null);
			}
		}
		keepAttacking();
		return answer();
	}

	private boolean has(UUID id) {
		if (task != null && npc.level().getGameTime() - askedAt > HiredOrders.PATIENCE) {
			drop();
		}
		return task != null && task.id().equals(id);
	}

	public Answer ask(UUID id) {
		if (!has(id)) {
			return Answer.OTHER_TASK;
		}
		askedAt = npc.level().getGameTime();
		keepAttacking();
		return answer();
	}

	private Answer answer() {
		return over != null ? over : npc.hungry() ? Answer.OWN_NEEDS_FIRST : Answer.ON_IT;
	}

	public void place(UUID id, @Nullable Vec3 at, boolean stay) {
		if (has(id) && task.attack() == null) {
			place = at;
			this.stay = stay;
		}
	}

	public void end(UUID id) {
		if (has(id)) {
			drop();
		}
	}

	void drop() {
		if (task != null && task.attack() != null && npc.getTarget() != null && npc.getTarget().getUUID().equals(task.attack())) {
			npc.setTarget(null);
		}
		task = null;
		place = null;
		stay = false;
		hurried = false;
		reached = null;
		way = null;
		been = false;
		lastPlace = null;
		over = null;
	}

	void tick() {
		if (task != null && npc.tickCount % 5 == 0 && has(task.id())) {
			keepAttacking();
		}
	}

	/** Other enemies draw him away; this one is the task. */
	private void keepAttacking() {
		if (task == null || task.attack() == null || over != null) {
			return;
		}
		LivingEntity enemy = find(task.attack());
		if (enemy == null) {
			over = Answer.DONE;
		} else if (!attacks() || !npc.mayHarm(enemy)) {
			over = Answer.REFUSED;
			if (npc.getTarget() == enemy) {
				npc.setTarget(null);
			}
		} else if (!npc.hungry() && (npc.getTarget() == null || task.atOnce())) {
			npc.setTarget(enemy);
		}
	}

	// ---- for the goals

	boolean busy() {
		return task != null && over == null;
	}

	boolean stays() {
		return stay;
	}

	boolean walks(boolean inHurry) {
		return busy() && task.attack() == null && hurried == inHurry && !npc.hungry();
	}

	/** Where he should go, or null. Close to it the height is his own: on a slope whoever gives places can be wrong by a block. */
	@Nullable
	Vec3 destination() {
		Vec3 to = given();
		if (to != null && Math.abs(to.y - npc.getY()) <= 1.5D && to.subtract(npc.position()).horizontalDistanceSqr() <= 4.0D) {
			return new Vec3(to.x, npc.getY(), to.z);
		}
		return to;
	}

	/** Null while the player is elsewhere. Then he waits. */
	@Nullable
	private Vec3 given() {
		if (place != null) {
			return place;
		}
		if (task.post() != null) {
			return Vec3.atBottomCenterOf(task.post().pos());
		}
		Player leader = npc.level().getPlayerByUUID(task.follow());
		return leader == null ? null : leader.position();
	}

	double near() {
		return place != null ? 1.0D : task.follow() != null ? 4.0D : 2.0D;
	}

	boolean follows() {
		return task.follow() != null;
	}

	/** @param there he has arrived, or cannot get nearer */
	public void walked(Vec3 to, boolean there) {
		if (there) {
			hurried = false;
			been = true;
			reached = given();
			shortBy = npc.position().distanceTo(to);
		} else if (way == null || npc.position().distanceToSqr(to) < way.distanceToSqr(to)) {
			way = npc.position();
		}
	}

	/** Told to keep his place and not there. Then he goes before he shoots. */
	boolean strays() {
		if (!stay || !busy() || task.attack() != null || npc.hungry()) {
			return false;
		}
		Vec3 to = destination();
		if (to == null) {
			return false;
		}
		double far = npc.position().distanceTo(to);
		return far > near() && !(reached != null && reached.distanceToSqr(given()) < 1.0D && far <= shortBy + 1.0D);
	}

	/** Not too far from where he should be. Until he has been there, also not too far from the way he has come. */
	boolean within(LivingEntity enemy) {
		int range = AWNpcConfig.TASK_RANGE.get();
		if (range == 0 || !busy() || task.attack() != null) {
			return true;
		}
		Vec3 now = destination();
		lastPlace = now == null ? lastPlace : now;
		double most = (double) range * range;
		return lastPlace == null || enemy.distanceToSqr(lastPlace) <= most || !been && way != null && enemy.distanceToSqr(way) <= most;
	}
}
