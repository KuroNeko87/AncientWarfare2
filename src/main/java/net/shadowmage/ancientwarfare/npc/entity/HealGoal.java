package net.shadowmage.ancientwarfare.npc.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Walks to the most wounded friend nearby and heals a little at a time. */
class HealGoal extends Goal {
	private static final double RANGE = 16.0D;
	private final Npc healer;
	private final BooleanSupplier able;
	private final Predicate<LivingEntity> friend;
	private final Supplier<Float> amount;
	@Nullable
	private LivingEntity wounded;
	private int wait;

	HealGoal(Npc healer, BooleanSupplier able, Predicate<LivingEntity> friend, Supplier<Float> amount) {
		this.healer = healer;
		this.able = able;
		this.friend = friend;
		this.amount = amount;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private boolean needsHelp(LivingEntity e) {
		return e.isAlive() && e.getHealth() < e.getMaxHealth() && friend.test(e);
	}

	@Override
	public boolean canUse() {
		if (!able.getAsBoolean() || healer.getRandom().nextInt(reducedTickDelay(20)) != 0) {
			return false;
		}
		wounded = healer.level().getEntitiesOfClass(LivingEntity.class, healer.getBoundingBox().inflate(RANGE), e -> e != healer && needsHelp(e)).stream()
				.min(Comparator.comparingDouble(e -> e.getHealth() / e.getMaxHealth())).orElse(null);
		return wounded != null;
	}

	@Override
	public boolean canContinueToUse() {
		return able.getAsBoolean() && wounded != null && needsHelp(wounded) && healer.distanceToSqr(wounded) < RANGE * RANGE * 2;
	}

	@Override
	public void start() {
		healer.task(NpcTask.GUARD, true);
	}

	@Override
	public void stop() {
		wounded = null;
		healer.task(NpcTask.GUARD, false);
	}

	@Override
	public void tick() {
		healer.getLookControl().setLookAt(wounded);
		if (healer.distanceToSqr(wounded) > 9.0D) {
			healer.getNavigation().moveTo(wounded, 1.0D);
			return;
		}
		healer.getNavigation().stop();
		if (--wait <= 0) {
			wait = reducedTickDelay(20);
			healer.swing(InteractionHand.MAIN_HAND);
			wounded.heal(Math.max(0.1F, amount.get()));
			((ServerLevel) healer.level()).sendParticles(ParticleTypes.HEART, wounded.getX(), wounded.getY() + wounded.getBbHeight(), wounded.getZ(), 2, 0.3D, 0.2D, 0.3D, 0.0D);
		}
	}
}
