package net.shadowmage.ancientwarfare.npc.entity;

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
			if (enemy == null || !attacks() || !npc.canAttack(enemy)) {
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
		} else if (!attacks() || !npc.canAttack(enemy)) {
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

	/** Null while the player is elsewhere. Then he waits. */
	@Nullable
	Vec3 destination() {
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

	void arrived() {
		hurried = false;
	}
}
