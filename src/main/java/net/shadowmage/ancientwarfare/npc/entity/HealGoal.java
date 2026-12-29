package net.shadowmage.ancientwarfare.npc.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.EnumSet;

/** Priests walk to the most wounded comrade nearby and heal a little at a time. */
class HealGoal extends Goal {
	private static final double RANGE = 16.0D;
	private final FactionNpc priest;
	@Nullable
	private FactionNpc wounded;
	private int wait;

	HealGoal(FactionNpc priest) {
		this.priest = priest;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private boolean needsHelp(FactionNpc npc) {
		return npc.isAlive() && npc.faction().equals(priest.faction()) && npc.getHealth() < npc.getMaxHealth();
	}

	@Override
	public boolean canUse() {
		if (priest.getRandom().nextInt(reducedTickDelay(20)) != 0) {
			return false;
		}
		wounded = priest.level().getEntitiesOfClass(FactionNpc.class, priest.getBoundingBox().inflate(RANGE), n -> n != priest && needsHelp(n)).stream()
				.min(Comparator.comparingDouble(n -> n.getHealth() / n.getMaxHealth())).orElse(null);
		return wounded != null;
	}

	@Override
	public boolean canContinueToUse() {
		return wounded != null && needsHelp(wounded) && priest.distanceToSqr(wounded) < RANGE * RANGE * 2;
	}

	@Override
	public void stop() {
		wounded = null;
	}

	@Override
	public void tick() {
		priest.getLookControl().setLookAt(wounded);
		if (priest.distanceToSqr(wounded) > 9.0D) {
			priest.getNavigation().moveTo(wounded, 1.0D);
			return;
		}
		priest.getNavigation().stop();
		if (--wait <= 0) {
			wait = reducedTickDelay(20);
			priest.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			wounded.heal((float) Math.max(0.1D, priest.traits().healPerTry()));
			((ServerLevel) priest.level()).sendParticles(ParticleTypes.HEART, wounded.getX(), wounded.getY() + wounded.getBbHeight(), wounded.getZ(), 2, 0.3D, 0.2D, 0.3D, 0.0D);
		}
	}
}
