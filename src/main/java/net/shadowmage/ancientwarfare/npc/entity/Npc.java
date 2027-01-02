package net.shadowmage.ancientwarfare.npc.entity;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import java.util.function.Function;
import java.util.List;
import java.util.ArrayList;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityAttachments;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ItemAbilities;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.combat.MeleeAction;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;

/** What all people of this mod have in common, those of factions and those of players: a body, a look, a way of fighting, experience. */
public abstract class Npc extends PathfinderMob implements RangedAttackMob {
	private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(Npc.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> THINNESS = SynchedEntityData.defineId(Npc.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<CompoundTag> SKIN = SynchedEntityData.defineId(Npc.class, EntityDataSerializers.COMPOUND_TAG);
	private static final EntityDataAccessor<Integer> TASKS = SynchedEntityData.defineId(Npc.class, EntityDataSerializers.INT);
	private static final double BASE_HEIGHT = 1.8D;

	private final MeleeAction melee = new MeleeAction(this);
	/** What siege engineers do all day; the part of the mod that has siege engines says it. */
	public static final List<Function<Npc, Goal>> SIEGE_DUTIES = new ArrayList<>();
	private final NpcLevels levels = new NpcLevels();
	private int shieldless;

	protected Npc(EntityType<? extends Npc> type, Level level) {
		super(type, level);
		if (getNavigation() instanceof GroundPathNavigation ground) {
			ground.setCanOpenDoors(true);
			ground.setCanFloat(true);
		}
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.ATTACK_DAMAGE, 1.0D).add(Attributes.ATTACK_KNOCKBACK).add(Attributes.ATTACK_SPEED).add(Attributes.FOLLOW_RANGE, 35.0D).add(Attributes.MOVEMENT_SPEED, 0.3D);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(HEIGHT, (float) BASE_HEIGHT);
		data.define(THINNESS, 1.0F);
		data.define(SKIN, new CompoundTag());
		data.define(TASKS, 0);
	}

	// ---- body and look

	public float height() {
		return entityData.get(HEIGHT);
	}

	public float thinness() {
		return entityData.get(THINNESS);
	}

	protected void setSize(float height, float thinness) {
		entityData.set(HEIGHT, height);
		entityData.set(THINNESS, thinness);
		refreshDimensions();
	}

	/** The 1.12.2 skin settings; empty for the usual look. */
	public CompoundTag skin() {
		return entityData.get(SKIN);
	}

	public void setSkin(CompoundTag skin) {
		entityData.set(SKIN, skin.getString("skinTypeSelected").equals("default") ? new CompoundTag() : skin.copy());
	}

	/** Under which name npc_skins.json lists the usual looks. */
	public abstract String skinKind();

	/** Thin arms, for skins drawn that way. */
	public boolean slim() {
		return skin().getBoolean("isAlexModel");
	}

	protected void base(Holder<Attribute> attribute, double value) {
		AttributeInstance instance = getAttribute(attribute);
		if (instance != null) {
			instance.setBaseValue(value);
		}
	}

	/** How deep they sit, for the usual height: as players do. Without it they float above the saddle. */
	private static final double SEAT = 0.6D;

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		float height = height();
		return EntityDimensions.scalable((float) (height / BASE_HEIGHT * 0.6D * thinness()), height).withEyeHeight(height * 0.9F)
				.withAttachments(EntityAttachments.builder().attach(EntityAttachment.VEHICLE, 0.0F, (float) (SEAT * height / BASE_HEIGHT), 0.0F));
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (HEIGHT.equals(key) || THINNESS.equals(key)) {
			refreshDimensions();
		}
	}

	// ---- voice

	/** Which recordings it speaks with, or "". Only asked on the server. */
	protected abstract String voice();

	private SoundEvent voice(String what, SoundEvent otherwise) {
		return AncientWarfareNpc.voice(level().isClientSide ? "" : voice(), what, otherwise);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return voice("hurt", SoundEvents.GENERIC_HURT);
	}

	@Override
	protected SoundEvent getDeathSound() {
		return voice("death", SoundEvents.GENERIC_DEATH);
	}

	// ---- what it is busy with

	public int tasks() {
		return entityData.get(TASKS);
	}

	void task(NpcTask task, boolean on) {
		entityData.set(TASKS, on ? tasks() | task.bit() : tasks() & ~task.bit());
	}

	// ---- experience

	public NpcLevels levels() {
		return levels;
	}

	/** Which skill grows with what it does. */
	public String trade() {
		return skinKind();
	}

	protected abstract boolean fighter();

	public void addExperience(int points) {
		if (points <= 0 || level().isClientSide) {
			return;
		}
		int level = levels.level();
		int skill = levels.level(trade());
		if (levels.add(trade(), points, (fighter() ? AWNpcConfig.COMBAT_MAX_LEVEL : AWNpcConfig.WORKER_MAX_LEVEL).get())) {
			// Added to what is there, so that strength given by a command or a template stays.
			base(Attributes.MAX_HEALTH, getAttributeBaseValue(Attributes.MAX_HEALTH) + levels.level() - level);
			double each = AWNpcConfig.LEVEL_DAMAGE.get();
			base(Attributes.ATTACK_DAMAGE, getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * (1.0D + levels.level(trade()) * each) / (1.0D + skill * each));
			levelled();
		}
	}

	protected void levelled() {}

	// ---- what others may change

	/** Whether this player may change what it carries. */
	public abstract boolean mayDress(Player player);

	/** Somebody has changed what it carries by hand. */
	public void dressed() {}

	// ---- songs

	/** The list of a bard; null for all others. */
	@Nullable
	public Songs songs() {
		return null;
	}

	/** Only for bards. */
	public void setSongs(Songs songs) {}

	/** Called when a song begins, for mods and tests. */
	protected void sang(Songs.Song song) {
		lastSong = song;
	}

	@Nullable
	private Songs.Song lastSong;

	/** What a bard played last, since the world was loaded. */
	@Nullable
	public Songs.Song lastSong() {
		return lastSong;
	}

	// ---- fighting

	public abstract boolean isEnemy(LivingEntity other);

	/** Whether somebody is near enough to be noticed, sneaking, invisible or behind something as he may be. */
	public boolean notices(LivingEntity other) {
		double range = getAttributeValue(Attributes.FOLLOW_RANGE);
		if (other.isInvisible()) {
			range *= AWNpcConfig.INVISIBLE.get();
		}
		if (other.isShiftKeyDown()) {
			range *= AWNpcConfig.SNEAKING.get();
		}
		if (!getSensing().hasLineOfSight(other)) {
			range *= AWNpcConfig.HIDDEN.get();
		}
		return distanceToSqr(other) <= range * range;
	}

	/** Nobody goes for whom he does not notice, also not when hit by him. Whom he is after already he does not forget for that. */
	@Override
	public void setTarget(@Nullable LivingEntity target) {
		if (target == null || target == getTarget() || level().isClientSide || notices(target)) {
			super.setTarget(target);
		}
	}

	/** Walks up to the enemy and stops where the weapon reaches him. {@link MeleeAction} does the hitting. */
	/** Minecraft remembers how far somebody saw when this was made, and ours learn that later: archers and siege engineers see farther than others. */
	protected static final class FindEnemy extends NearestAttackableTargetGoal<LivingEntity> {
		protected FindEnemy(Npc npc, Predicate<LivingEntity> which) {
			super(npc, LivingEntity.class, 10, true, false, which);
		}

		@Override
		protected void findTarget() {
			targetConditions.range(getFollowDistance());
			super.findTarget();
		}
	}

	protected static class Melee extends MeleeAttackGoal {
		private final Npc npc;
		private final MeleeAction action;

		protected Melee(Npc npc) {
			super(npc, 1.0D, false);
			this.npc = npc;
			action = npc.melee();
		}

		/** Standing still in reach of the enemy is not the end of the fight. */
		@Override
		public boolean canContinueToUse() {
			LivingEntity target = mob.getTarget();
			return super.canContinueToUse() || target != null && target.isAlive() && mob.canAttack(target) && action.inReach(target);
		}

		@Override
		protected void checkAndPerformAttack(LivingEntity target) {}

		@Override
		public void tick() {
			super.tick();
			npc.task(NpcTask.ATTACK, true);
			LivingEntity target = mob.getTarget();
			if (target != null) {
				boolean inReach = action.inReach(target);
				if (inReach) {
					mob.getNavigation().stop();
				}
				action.tick(target, inReach && !npc.shielding());
			}
		}

		@Override
		public void stop() {
			super.stop();
			action.stop();
			npc.task(NpcTask.ATTACK, false);
		}
	}

	@Override
	public boolean isWithinMeleeAttackRange(LivingEntity target) {
		double reach = melee.reach(target);
		return distanceToSqr(target) <= reach * reach;
	}

	/** How this NPC hits. For tests. */
	public MeleeAction melee() {
		return melee;
	}

	/** Shoots what the bow in its hand shoots. */
	protected void shoot(LivingEntity target, float power, float spread) {
		ItemStack ammunition = getProjectile(getMainHandItem());
		AbstractArrow arrow = ProjectileUtil.getMobArrow(this, ammunition.isEmpty() ? new ItemStack(Items.ARROW) : ammunition, power, getMainHandItem());
		double x = target.getX() - getX();
		double y = target.getY(0.33D) - arrow.getY();
		double z = target.getZ() - getZ();
		double flat = Math.sqrt(x * x + z * z);
		double away = distanceTo(target);
		arrow.shoot(x, y + flat * 0.2D, z, (float) (0.00013D * away * away + 0.02D * away + 1.25D), spread); // by Funwayguy, from 1.12.2: carries just so far
		arrow.setBaseDamage(arrow.getBaseDamage() + Math.max(0.0D, getAttributeValue(Attributes.ATTACK_DAMAGE) - 1.0D) * 0.5D);
		playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.0F / (random.nextFloat() * 0.4F + 0.8F));
		level().addFreshEntity(arrow);
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		if (random.nextInt(5) == 0) {
			playSound(voice("attack", SoundEvents.PLAYER_ATTACK_STRONG), 1.0F, 0.9F + random.nextFloat() * 0.3F);
		}
		if (!super.doHurtTarget(target)) {
			return false;
		}
		if (target instanceof LivingEntity victim && !getMainHandItem().isEmpty()) {
			ItemStack weapon = getMainHandItem(); // wear and what the weapon does besides, which vanilla mobs skip
			if (weapon.getItem().hurtEnemy(weapon, victim, this)) {
				weapon.getItem().postHurtEnemy(weapon, victim, this);
			}
		}
		addExperience(AWNpcConfig.XP_PER_ATTACK.get());
		return true;
	}

	/** Called for whoever it kills, by hand or from afar. */
	public void killed(LivingEntity victim) {
		addExperience(AWNpcConfig.XP_PER_KILL.get());
	}

	// ---- shields

	/** Whether there is a shield it could raise now. */
	public boolean hasShield() {
		return shieldless == 0 && getOffhandItem().canPerformAction(ItemAbilities.SHIELD_BLOCK);
	}

	public boolean shielding() {
		return isUsingItem() && getUsedItemHand() == InteractionHand.OFF_HAND;
	}

	/** An axe knocks the shield away for four seconds, as with players. */
	@Override
	protected void blockUsingShield(LivingEntity attacker) {
		super.blockUsingShield(attacker);
		if (attacker.canDisableShield()) {
			shieldless = 80;
			stopUsingItem();
			level().broadcastEntityEvent(this, (byte) 30);
		}
	}

	@Override
	protected void hurtCurrentlyUsedShield(float amount) {
		if (amount >= 3.0F && shielding()) {
			getOffhandItem().hurtAndBreak(1 + (int) amount, this, EquipmentSlot.OFFHAND);
			if (getOffhandItem().isEmpty()) {
				stopUsingItem();
			}
		}
	}

	// ---- life

	@Override
	public void aiStep() {
		updateSwingTime();
		if (shieldless > 0) {
			shieldless--;
		}
		super.aiStep();
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (!levels.empty()) {
			tag.put("levelingStats", levels.save());
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		levels.load(tag.getCompound("levelingStats"));
	}
}
