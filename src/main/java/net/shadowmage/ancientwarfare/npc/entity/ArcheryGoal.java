package net.shadowmage.ancientwarfare.npc.entity;

import java.util.EnumSet;
import java.util.function.DoubleSupplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.RangedAttackMob;

/** Stands and shoots at whoever is in range and in sight, and goes nearer otherwise. Always with the full strength of the bow. */
class ArcheryGoal extends Goal {
	private final Npc npc;
	private final DoubleSupplier range;
	private final int interval;
	/** Counted by the world's clock, so that a target that hides and comes back is not shot at sooner. */
	private long next;

	<T extends Npc & RangedAttackMob> ArcheryGoal(T npc, DoubleSupplier range, int interval) {
		this.npc = npc;
		this.range = range;
		this.interval = interval;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	/** Whether it may go nearer. */
	protected boolean pursues() {
		return true;
	}

	@Override
	public boolean canUse() {
		LivingEntity target = npc.getTarget();
		return target != null && target.isAlive();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		npc.setAggressive(true); // shows the drawn bow
	}

	@Override
	public void stop() {
		npc.setAggressive(false);
		npc.getNavigation().stop();
	}

	@Override
	public void tick() {
		LivingEntity target = npc.getTarget();
		if (target == null) {
			return;
		}
		npc.getLookControl().setLookAt(target, 30.0F, 30.0F);
		double most = range.getAsDouble();
		boolean clear = npc.distanceToSqr(target) <= most * most && npc.getSensing().hasLineOfSight(target);
		if (clear || !pursues()) {
			npc.getNavigation().stop();
		} else {
			npc.getNavigation().moveTo(target, 1.0D);
		}
		if (clear && npc.level().getGameTime() >= next) {
			next = npc.level().getGameTime() + interval;
			((RangedAttackMob) npc).performRangedAttack(target, 1.0F);
		}
	}
}
