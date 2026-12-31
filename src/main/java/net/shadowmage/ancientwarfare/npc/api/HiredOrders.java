package net.shadowmage.ancientwarfare.npc.api;

import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;

import javax.annotation.Nullable;
import java.util.Objects;
import java.util.UUID;

/**
 * For other mods: orders to hired soldiers. Names and meaning of these methods stay as they are. Server thread only.
 * <p>
 * A soldier has at most one task from outside, and the last word counts: a new task, an order with the baton or a player he shall follow replaces it. A
 * task ends by itself when nobody has {@link #ask asked} about it for {@value #PATIENCE} ticks, and is never saved. <b>Nothing here checks who is
 * giving the order:</b> ask {@link HiredPeople#mayCommand} first, every time. The full contract is in docs/hired-people.md.
 */
public final class HiredOrders {
	/** For how many ticks a task goes on without being asked about. */
	public static final int PATIENCE = 100;

	/**
	 * Follow a player, go to a place and stay there, or attack one enemy: exactly one of the three is set.
	 *
	 * @param id     names this task in all later calls. Take a new one for each task
	 * @param atOnce leave the present fight and go. Otherwise fighting comes before walking, and the present enemy before the new one
	 */
	public record Task(UUID id, @Nullable UUID follow, @Nullable GlobalPos post, @Nullable UUID attack, boolean atOnce) {
		public Task {
			Objects.requireNonNull(id, "id");
			if ((follow == null ? 0 : 1) + (post == null ? 0 : 1) + (attack == null ? 0 : 1) != 1) {
				throw new IllegalArgumentException("exactly one of follow, post and attack");
			}
		}
	}

	public enum Answer {
		/** He has the task and does it. Following and staying at a post never end in {@link #DONE}. */
		ON_IT,
		/** He has the task, but is hungry. He goes on when he has eaten. */
		OWN_NEEDS_FIRST,
		/** From {@link #give}: he does not take it and keeps what he had. From {@link #ask}: he had it, but may not harm that enemy any more. */
		REFUSED,
		/** He does not have this task, or not any more. */
		OTHER_TASK,
		/** The enemy is dead or gone. */
		DONE
	}

	private HiredOrders() {}

	@Nullable
	private static HiredNpc soldier(Entity entity) {
		return entity instanceof HiredNpc npc && npc.outside().available() ? npc : null;
	}

	/** Whether he takes tasks: living hired soldiers of every trade, not workers, priests or people of factions. */
	public static boolean isSoldier(Entity entity) {
		return soldier(entity) != null;
	}

	/** Whether he takes tasks with {@link Task#attack}. Depends on what he holds: a medic does not. */
	public static boolean canAttack(Entity entity) {
		HiredNpc npc = soldier(entity);
		return npc != null && npc.outside().attacks();
	}

	/** {@link Answer#REFUSED} for everybody who is no soldier, for an enemy he must not harm or who is not there, and for a post in another dimension. */
	public static Answer give(Entity entity, Task task) {
		HiredNpc npc = soldier(entity);
		return npc == null ? Answer.REFUSED : npc.outside().give(task);
	}

	/** How it stands, and at the same time the sign that somebody still wants it. */
	public static Answer ask(Entity entity, UUID task) {
		HiredNpc npc = soldier(entity);
		return npc == null ? Answer.OTHER_TASK : npc.outside().ask(task);
	}

	/**
	 * A place in the ranks while he follows or stays at a post; call it again when the place moves. Does nothing for another task or an attack.
	 *
	 * @param at   where he stands instead of beside the player or on the post; null for none
	 * @param stay he does not run after enemies and only fights who comes within reach. Archers shoot from where they are
	 */
	public static void place(Entity entity, UUID task, @Nullable Vec3 at, boolean stay) {
		HiredNpc npc = soldier(entity);
		if (npc != null) {
			npc.outside().place(task, at, stay);
		}
	}

	/** He is free and does again what he did before, such as a written patrol. Does nothing if he has another task. */
	public static void end(Entity entity, UUID task) {
		HiredNpc npc = soldier(entity);
		if (npc != null) {
			npc.outside().end(task);
		}
	}
}
