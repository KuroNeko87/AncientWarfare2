package net.shadowmage.ancientwarfare.npc.entity;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;

/**
 * Raises the shield against a swing nearby or an aimed bow, after a moment to react. In 1.12.2 it stayed up as long as the enemy kept striking,
 * so that swords never got through; here it comes down after a second and stays down for two.
 */
class ShieldGoal extends Goal {
	private static final int UP = 20;
	private static final int REST = 40;
	private final Npc npc;
	private int reaction;
	private int left;
	private int nextAt;

	ShieldGoal(Npc npc) {
		this.npc = npc;
	}

	private static boolean aims(LivingEntity e) {
		return e.isUsingItem() && e.getUseItem().getItem() instanceof ProjectileWeaponItem;
	}

	private boolean threatened(LivingEntity e) {
		return e != null && e.isAlive() && (e instanceof Player || e instanceof Mob mob && mob.getTarget() == npc) && (e.swinging && npc.distanceToSqr(e) < 16.0D || aims(e));
	}

	@Override
	public boolean canUse() {
		return AWNpcConfig.USE_SHIELDS.get() && npc.tickCount >= nextAt && npc.hasShield() && threatened(npc.getTarget());
	}

	@Override
	public boolean canContinueToUse() {
		return left > 0 && npc.hasShield() && npc.getTarget() != null && npc.getTarget().isAlive();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		left = UP;
		reaction = npc.getRandom().nextInt(aims(npc.getTarget()) ? 20 : 5);
	}

	@Override
	public void tick() {
		if (reaction > 0) {
			reaction--;
			return;
		}
		if (!npc.shielding()) {
			npc.startUsingItem(InteractionHand.OFF_HAND);
		}
		if (npc.getTarget() != null) { // it can be gone since this was last asked
			npc.getLookControl().setLookAt(npc.getTarget(), 30.0F, 30.0F);
		}
		left--;
	}

	@Override
	public void stop() {
		nextAt = npc.tickCount + REST;
		if (npc.shielding()) {
			npc.stopUsingItem();
		}
	}
}
