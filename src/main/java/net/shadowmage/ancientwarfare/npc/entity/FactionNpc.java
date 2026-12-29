package net.shadowmage.ancientwarfare.npc.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.combat.MeleeAction;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.faction.Faction;
import net.shadowmage.ancientwarfare.npc.faction.Factions;
import net.shadowmage.ancientwarfare.npc.faction.NpcTraits;
import net.shadowmage.ancientwarfare.npc.faction.Standings;
import net.shadowmage.ancientwarfare.npc.trade.Offers;
import net.shadowmage.ancientwarfare.npc.trade.TradeLists;
import net.shadowmage.ancientwarfare.npc.trade.TradeMenu;
import net.shadowmage.ancientwarfare.structure.encounter.EncounterMobs;
import net.shadowmage.ancientwarfare.structure.encounter.SpellCasting;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Everyone who belongs to a faction. {@link NpcRole} decides how they fight, {@link NpcTraits} what they are like. */
public class FactionNpc extends PathfinderMob implements RangedAttackMob, EncounterMobs.Member {
	private static final EntityDataAccessor<String> FACTION = SynchedEntityData.defineId(FactionNpc.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(FactionNpc.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> THINNESS = SynchedEntityData.defineId(FactionNpc.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<CompoundTag> SKIN = SynchedEntityData.defineId(FactionNpc.class, EntityDataSerializers.COMPOUND_TAG);
	/** Of 1.12.2 NPCs, for later: nothing reads these yet, but they must not get lost. */
	private static final List<String> KEPT = List.of("tuneData", "npcAIOrders", "spells");
	private static final double BASE_HEIGHT = 1.8D;

	private final NpcRole role;
	private final MeleeAction melee = new MeleeAction(this);
	@Nullable
	private BlockPos home;
	/** Players hunted for a deed, until this game time. */
	private final Map<UUID, Long> revenge = new HashMap<>();
	private final CompoundTag kept = new CompoundTag();
	private boolean customEquipment;
	private Offers offers = new Offers();
	/** A list from a datapack this trader is still to get. */
	@Nullable
	private ResourceLocation tradeList;
	/** Saved without a single offer: such traders go away, as in 1.12.2. */
	private boolean nothingToSell;
	@Nullable
	private Player customer;
	private boolean mountGiven;
	private int mountSearch;
	private int mountTries = 5;

	public FactionNpc(EntityType<? extends FactionNpc> type, Level level, NpcRole role) {
		super(type, level);
		this.role = role;
		if (getNavigation() instanceof GroundPathNavigation ground) {
			ground.setCanOpenDoors(true);
			ground.setCanFloat(true);
		}
		if (!level.isClientSide) {
			goals();
		}
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.ATTACK_DAMAGE, 1.0D).add(Attributes.ATTACK_KNOCKBACK).add(Attributes.ATTACK_SPEED).add(Attributes.FOLLOW_RANGE, 35.0D).add(Attributes.MOVEMENT_SPEED, 0.3D);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(FACTION, "");
		entityData.define(HEIGHT, (float) BASE_HEIGHT);
		entityData.define(THINNESS, 1.0F);
		entityData.define(SKIN, new CompoundTag());
	}

	/** Called from here, because vanilla asks before the role is known. */
	private void goals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(0, new OpenDoorGoal(this, true));
		switch (role.way) {
			case NONE -> {
				goalSelector.addGoal(1, new PanicGoal(this, 1.25D));
				if (role == NpcRole.TRADER) {
					goalSelector.addGoal(2, new Serve(this));
				}
			}
			case MELEE -> goalSelector.addGoal(3, new Melee(this));
			case BOW -> goalSelector.addGoal(3, new RangedAttackGoal(this, 1.0D, 20, 60, 20.0F));
			case POTIONS -> {
				goalSelector.addGoal(2, new HealGoal(this));
				goalSelector.addGoal(4, new RangedAttackGoal(this, 0.8D, 20, 80, 16.0F));
			}
			case SPELLS -> goalSelector.addGoal(4, new RangedAttackGoal(this, 0.85D, 40, 80, 16.0F));
		}
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0D));
		goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.6D, 0.0005F));
		goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 6.0F));
		goalSelector.addGoal(10, new RandomLookAroundGoal(this));
		if (role.way != NpcRole.Way.NONE) {
			targetSelector.addGoal(1, new HurtByTargetGoal(this) {
				@Override
				protected boolean canAttack(@Nullable LivingEntity target, net.minecraft.world.entity.ai.targeting.TargetingConditions how) {
					return !(target instanceof FactionNpc other && other.faction().equals(faction())) && super.canAttack(target, how);
				}
			});
			targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, this::isEnemy));
		}
	}

	public NpcRole role() {
		return role;
	}

	public String faction() {
		return entityData.get(FACTION);
	}

	public NpcTraits traits() {
		return Factions.get(faction()).people().get(role);
	}

	public float height() {
		return entityData.get(HEIGHT);
	}

	public float thinness() {
		return entityData.get(THINNESS);
	}

	/** The 1.12.2 skin settings; empty for the usual look of the faction. */
	public CompoundTag skin() {
		return entityData.get(SKIN);
	}

	public void setCustomEquipment() {
		customEquipment = true;
	}

	/** Makes this NPC an ordinary member of the faction: strength, size and weapons. */
	@Override
	public void join(String faction) {
		entityData.set(FACTION, faction);
		NpcTraits t = traits();
		base(Attributes.MAX_HEALTH, t.health());
		base(Attributes.MOVEMENT_SPEED, t.speed());
		base(Attributes.FOLLOW_RANGE, t.followRange());
		base(Attributes.ATTACK_DAMAGE, t.damage());
		base(Attributes.ARMOR, t.armor());
		base(Attributes.ARMOR_TOUGHNESS, t.armorToughness());
		base(Attributes.KNOCKBACK_RESISTANCE, t.knockbackResistance());
		setHealth(getMaxHealth());
		xpReward = t.experience();
		entityData.set(HEIGHT, t.minHeight() + random.nextFloat() * (t.maxHeight() - t.minHeight()));
		entityData.set(THINNESS, t.thinness());
		refreshDimensions();
		if (!customEquipment) {
			t.equipment().forEach((slot, id) -> {
				Replacements.Resolution r = Replacements.resolve(ReplacementType.ITEM, id, ReplacementContext.NONE);
				setItemSlot(slot, r.empty() ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(r.id())));
			});
		}
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			setDropChance(slot, AWNpcConfig.VANILLA_DROP_CHANCE.get() ? 0.085F : 1.0F);
		}
	}

	private void base(Attribute attribute, double value) {
		AttributeInstance instance = getAttribute(attribute);
		if (instance != null) {
			instance.setBaseValue(value);
		}
	}

	@Nullable
	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData group, @Nullable CompoundTag tag) {
		if (faction().isEmpty()) {
			List<String> known = List.copyOf(Factions.all().keySet());
			if (!known.isEmpty()) { // from a spawn egg or command without a faction
				join(known.contains("empire") ? "empire" : known.get(0));
			}
		}
		return super.finalizeSpawn(level, difficulty, reason, group, tag);
	}

	// ---- friend and foe

	/** Whether this NPC is after the player for a deed. */
	public boolean hunts(Player player) {
		return revenge.getOrDefault(player.getUUID(), 0L) > level().getGameTime();
	}

	public boolean isEnemy(LivingEntity other) {
		if (other == this || role.way == NpcRole.Way.NONE) {
			return false;
		}
		if (other instanceof Player player) {
			return !player.getAbilities().invulnerable && level() instanceof ServerLevel server
					&& (hunts(player) || Standings.of(server.getServer()).hostile(player.getUUID(), faction()));
		}
		Faction faction = Factions.get(faction());
		if (other instanceof FactionNpc npc) {
			return AWNpcConfig.FIGHT_FACTIONS.get() && faction.enemies().contains(npc.faction());
		}
		return AWNpcConfig.FIGHT_MONSTERS.get() && other.getType().is(faction.targets());
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return !(target instanceof FactionNpc npc && npc.faction().equals(faction())) && super.canAttack(target);
	}

	@Override
	public boolean isAlliedTo(Entity other) {
		return other instanceof FactionNpc npc ? npc.faction().equals(faction()) : super.isAlliedTo(other);
	}

	private void alarm(Player player, long until) {
		int range = AWNpcConfig.ALARM_RANGE.get();
		for (FactionNpc npc : level().getEntitiesOfClass(FactionNpc.class, new AABB(blockPosition()).inflate(range), n -> n.faction().equals(faction()))) {
			npc.revenge.merge(player.getUUID(), until, Math::max);
		}
	}

	@Nullable
	private static Player culprit(DamageSource source) {
		return source.getEntity() instanceof Player player && !player.getAbilities().invulnerable ? player : null;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getEntity() instanceof FactionNpc npc && npc.faction().equals(faction())) {
			return false; // stray arrows and potions of comrades
		}
		boolean hurt = super.hurt(source, amount);
		Player player = culprit(source);
		if (hurt && player != null && !level().isClientSide) {
			alarm(player, level().getGameTime() + AWNpcConfig.REVENGE_SECONDS.get());
		}
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		Player player = culprit(source);
		if (player != null && level() instanceof ServerLevel server) {
			alarm(player, level().getGameTime() + AWNpcConfig.REVENGE_SECONDS.get() * 20L);
			Standings.of(server.getServer()).change(player.getUUID(), faction(), Factions.get(faction()).killChange());
		}
	}

	// ---- trading

	public Offers offers() {
		return offers;
	}

	public void setOffers(Offers offers) {
		this.offers = offers;
		tradeList = null;
	}

	@Nullable
	public Player customer() {
		return customer;
	}

	/** @return false if somebody else is being served */
	public boolean startTrade(ServerPlayer player) {
		if (role != NpcRole.TRADER || !isAlive() || customer != null && customer != player) {
			return false;
		}
		customer = player;
		NetworkHooks.openScreen(player, new SimpleMenuProvider((id, inventory, p) -> new TradeMenu(id, inventory, this), getDisplayName()), buf -> {
			buf.writeVarInt(getId());
			buf.writeBoolean(TradeMenu.mayEdit(player));
		});
		if (!(player.containerMenu instanceof TradeMenu)) {
			customer = null; // another mod said no
		} else {
			customer = player; // closing the previous window of the same player set it to null
		}
		return true;
	}

	public void endTrade(Player player) {
		if (customer == player) {
			customer = null;
		}
	}

	private void tradeTick() {
		if (tradeList != null) {
			TradeLists.TradeList list = TradeLists.all().get(tradeList);
			if (list != null) {
				setOffers(list.create());
			} else if (tickCount % 1200 == 1) {
				AncientWarfareCore.LOG.warn("A trader at {} waits for the trade list {}, which no datapack has", blockPosition().toShortString(), tradeList);
			}
		} else if (nothingToSell && offers.isEmpty()) {
			discard();
		}
		if (customer != null && (customer.isRemoved() || !(customer.containerMenu instanceof TradeMenu))) {
			customer = null;
		}
	}

	/** Stands still and looks at the customer. */
	private static final class Serve extends Goal {
		private final FactionNpc npc;

		private Serve(FactionNpc npc) {
			this.npc = npc;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return npc.customer != null;
		}

		@Override
		public void start() {
			npc.getNavigation().stop();
		}

		@Override
		public void tick() {
			if (npc.customer != null) {
				npc.getLookControl().setLookAt(npc.customer, 30.0F, 30.0F);
			}
		}
	}

	// ---- fighting

	/** Walks up to the enemy and stops where the weapon reaches him. {@link MeleeAction} does the hitting. */
	private static final class Melee extends MeleeAttackGoal {
		private final MeleeAction action;

		private Melee(FactionNpc npc) {
			super(npc, 1.0D, false);
			action = npc.melee;
		}

		@Override
		protected double getAttackReachSqr(LivingEntity target) {
			return action.reach(target) * action.reach(target);
		}

		/** Standing still in reach of the enemy is not the end of the fight. */
		@Override
		public boolean canContinueToUse() {
			LivingEntity target = mob.getTarget();
			return super.canContinueToUse() || target != null && target.isAlive() && mob.canAttack(target) && action.inReach(target);
		}

		@Override
		protected void checkAndPerformAttack(LivingEntity target, double distance) {}

		@Override
		public void tick() {
			super.tick();
			LivingEntity target = mob.getTarget();
			if (target != null) {
				boolean inReach = action.inReach(target);
				if (inReach) {
					mob.getNavigation().stop();
				}
				action.tick(target, inReach);
			}
		}

		@Override
		public void stop() {
			super.stop();
			action.stop();
		}
	}

	/** How this NPC hits. For tests. */
	public MeleeAction melee() {
		return melee;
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
			getMainHandItem().getItem().hurtEnemy(getMainHandItem(), victim, this); // wear and what the weapon does besides, which vanilla mobs skip
		}
		return true;
	}

	@Override
	public void performRangedAttack(LivingEntity target, float power) {
		if (role.way == NpcRole.Way.BOW) {
			AbstractArrow arrow = ProjectileUtil.getMobArrow(this, getProjectile(getMainHandItem()).isEmpty() ? new ItemStack(Items.ARROW) : getProjectile(getMainHandItem()), power);
			double x = target.getX() - getX();
			double y = target.getY(0.33D) - arrow.getY();
			double z = target.getZ() - getZ();
			double flat = Math.sqrt(x * x + z * z);
			arrow.shoot(x, y + flat * 0.2D, z, 1.6F, 14 - level().getDifficulty().getId() * 4);
			arrow.setBaseDamage(arrow.getBaseDamage() + Math.max(0.0D, getAttributeValue(Attributes.ATTACK_DAMAGE) - 1.0D) * 0.5D);
			playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.0F / (random.nextFloat() * 0.4F + 0.8F));
			level().addFreshEntity(arrow);
			return;
		}
		double x = target.getX() + target.getDeltaMovement().x - getX();
		double y = target.getEyeY() - 1.1D - getY();
		double z = target.getZ() + target.getDeltaMovement().z - getZ();
		double flat = Math.sqrt(x * x + z * z);
		Potion potion = Potions.HARMING;
		if (flat >= 8.0D && !target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
			potion = Potions.SLOWNESS;
		} else if (target.getHealth() >= 8.0F && !target.hasEffect(MobEffects.POISON)) {
			potion = Potions.POISON;
		} else if (flat <= 3.0D && !target.hasEffect(MobEffects.WEAKNESS) && random.nextFloat() < 0.25F) {
			potion = Potions.WEAKNESS;
		}
		if (target.isInvertedHealAndHarm() && potion == Potions.HARMING) {
			potion = Potions.HEALING;
		}
		ThrownPotion thrown = new ThrownPotion(level(), this);
		thrown.setItem(PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), potion));
		thrown.setXRot(thrown.getXRot() + 20.0F);
		thrown.shoot(x, y + flat * 0.2D, z, 0.75F, 8.0F);
		playSound(SoundEvents.WITCH_THROW, 1.0F, 0.8F + random.nextFloat() * 0.4F);
		level().addFreshEntity(thrown);
	}

	/** Bad potions thrown by a comrade splash over friends without effect. */
	@Override
	public boolean addEffect(MobEffectInstance effect, @Nullable Entity from) {
		return !(from instanceof FactionNpc npc && npc.faction().equals(faction()) && !effect.getEffect().isBeneficial()) && super.addEffect(effect, from);
	}

	// ---- life

	@Override
	public void aiStep() {
		updateSwingTime();
		if (!level().isClientSide && isAlive() && !faction().isEmpty()) {
			if (traits().burnsInSun() && isSunBurnTick()) {
				ItemStack helmet = getItemBySlot(EquipmentSlot.HEAD);
				if (helmet.isEmpty()) {
					setSecondsOnFire(8);
				} else if (helmet.isDamageableItem()) {
					helmet.hurtAndBreak(random.nextInt(2) + 1, this, m -> m.broadcastBreakEvent(EquipmentSlot.HEAD));
				}
			}
			if (role.mounted() && !mountGiven) {
				mountGiven = true;
				mount();
			} else if (mountSearch > 0) {
				findMount();
			}
			if (role == NpcRole.TRADER) {
				tradeTick();
			}
			if (tickCount % 600 == 0) {
				revenge.values().removeIf(until -> until < level().getGameTime());
			}
		}
		super.aiStep();
	}

	private void mount() {
		Replacements.Resolution r = Replacements.resolve(ReplacementType.ENTITY, traits().mount(), ReplacementContext.NONE);
		Entity steed = isPassenger() || r.empty() ? null : BuiltInRegistries.ENTITY_TYPE.get(r.id()).create(level());
		if (steed == null) {
			return;
		}
		steed.moveTo(getX(), getY(), getZ(), getYRot(), 0.0F);
		if (steed instanceof Mob mob) {
			mob.finalizeSpawn((ServerLevel) level(), level().getCurrentDifficultyAt(blockPosition()), MobSpawnType.JOCKEY, null, null);
			mob.setPersistenceRequired();
			mob.setBaby(false);
		}
		if (steed instanceof AbstractHorse horse) {
			horse.setTamed(true);
		}
		steed.getPersistentData().putBoolean("aw_mount", true);
		if (level().addFreshEntity(steed)) {
			startRiding(steed);
			return;
		}
		mountSearch = 20;
	}

	/** Livestock mods refuse the ordinary horse and put one of their own in its place, at once or a moment later. */
	private void findMount() {
		mountSearch--;
		level().getEntitiesOfClass(AbstractHorse.class, getBoundingBox().inflate(3.0D), h -> h.tickCount <= 20 && !h.isVehicle()).stream().findFirst().ifPresent(horse -> {
			mountSearch = 0;
			mountTries = 0;
			horse.setTamed(true);
			horse.setPersistenceRequired();
			horse.getPersistentData().putBoolean("aw_mount", true);
			startRiding(horse);
		});
		if (mountSearch == 0 && --mountTries > 0 && !isPassenger()) {
			mount(); // Livestock Overhaul removes three of ten new horses to keep their number down
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		Entity steed = getVehicle();
		super.remove(reason);
		if (reason == RemovalReason.DISCARDED && !isDeadOrDying() && steed != null && steed.getPersistentData().getBoolean("aw_mount")) {
			steed.discard();
		}
	}

	@Override
	public void onAddedToWorld() {
		super.onAddedToWorld();
		if (level().isClientSide) {
			return;
		}
		if (home == null) {
			home = blockPosition();
		}
		restrictTo(home, AWNpcConfig.HOME_RANGE.get());
		if (role.way == NpcRole.Way.SPELLS && !EncounterMobs.mark(this).contains("spells")) {
			ListTag spells = new ListTag();
			traits().spells().stream().distinct().forEach(s -> {
				CompoundTag t = new CompoundTag();
				t.putString("id", s.toString());
				t.putInt("level", 2);
				t.putInt("cooldown", 120);
				spells.add(t);
			});
			SpellCasting.equip(this, spells);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean requiresCustomPersistence() {
		return true;
	}

	@Override
	public boolean fireImmune() {
		return super.fireImmune() || faction().equals("demon") && AWNpcConfig.FIREPROOF_DEMONS.get();
	}

	@Override
	public MobType getMobType() {
		return !level().isClientSide && traits().undead() ? MobType.UNDEAD : MobType.UNDEFINED;
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		float height = height();
		return EntityDimensions.scalable((float) (height / BASE_HEIGHT * 0.6D * thinness()), height);
	}

	@Override
	protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
		return size.height * 0.9F;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (HEIGHT.equals(key) || THINNESS.equals(key)) {
			refreshDimensions();
		}
	}

	@Override
	protected ResourceLocation getDefaultLootTable() {
		ResourceLocation table = traits().lootTable();
		return table == null || table.getPath().equals("empty") ? BuiltInLootTables.EMPTY : table;
	}

	private SoundEvent voice(String what, SoundEvent otherwise) {
		return AncientWarfareNpc.voice(level().isClientSide ? "" : traits().voice(), what, otherwise);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return voice("hurt", SoundEvents.GENERIC_HURT);
	}

	@Override
	protected SoundEvent getDeathSound() {
		return voice("death", SoundEvents.GENERIC_DEATH);
	}

	@Override
	protected Component getTypeName() {
		return faction().isEmpty() ? super.getTypeName() : Component.translatable("entity.ancientwarfarenpc.faction_member", Component.translatable("faction.ancientwarfarenpc." + faction()), super.getTypeName());
	}

	// ---- saving, in the words of 1.12.2 where there are any

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.merge(kept);
		if (role == NpcRole.TRADER) {
			if (tradeList != null) {
				tag.putString("trades", tradeList.toString());
			} else {
				tag.put("tradeList", offers.save());
			}
		}
		tag.putString("factionName", faction());
		tag.putFloat("npcHeight", height());
		tag.putFloat("npcThinness", thinness());
		tag.putInt("npcExperience", xpReward);
		tag.putBoolean("mountGiven", mountGiven);
		if (customEquipment) {
			tag.putBoolean("hasCustomEquipment", true);
		}
		if (!skin().isEmpty()) {
			tag.put("skinSettings", skin().copy());
		}
		if (home != null) {
			tag.put("home", NbtUtils.writeBlockPos(home));
		}
		CompoundTag hunted = new CompoundTag();
		revenge.forEach((id, until) -> hunted.putLong(id.toString(), until));
		tag.put("revenge", hunted);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		if (tag.contains("factionName") && !tag.contains("npcHeight")) { // summoned or placed with nothing but a faction
			customEquipment = tag.getBoolean("hasCustomEquipment");
			join(tag.getString("factionName"));
			CompoundTag rest = tag.copy();
			if (!customEquipment) {
				List.of("HandItems", "ArmorItems").forEach(rest::remove);
			}
			List.of("HandDropChances", "ArmorDropChances").forEach(rest::remove);
			tag = rest;
		}
		CompoundTag gear = super.saveWithoutId(new CompoundTag());
		for (String key : List.of("HandItems", "ArmorItems", "HandDropChances", "ArmorDropChances")) { // vanilla empties the hands if they are not mentioned
			if (!tag.contains(key)) {
				tag = tag.copy();
				tag.put(key, gear.get(key));
			}
		}
		super.readAdditionalSaveData(tag);
		entityData.set(FACTION, tag.getString("factionName"));
		customEquipment = tag.getBoolean("hasCustomEquipment");
		mountGiven = tag.getBoolean("mountGiven");
		if (tag.contains("npcHeight")) {
			entityData.set(HEIGHT, tag.getFloat("npcHeight"));
			entityData.set(THINNESS, tag.getFloat("npcThinness"));
			xpReward = tag.getInt("npcExperience");
		}
		CompoundTag skin = tag.getCompound("skinSettings");
		entityData.set(SKIN, skin.getString("skinTypeSelected").equals("default") ? new CompoundTag() : skin.copy());
		home = tag.contains("home") ? NbtUtils.readBlockPos(tag.getCompound("home")) : null;
		for (String key : KEPT) {
			if (tag.contains(key)) {
				kept.put(key, tag.get(key).copy());
			}
		}
		if (role == NpcRole.TRADER) {
			offers = Offers.read(tag.getCompound("tradeList"));
			nothingToSell = tag.contains("tradeList");
			tradeList = tag.contains("trades") ? ResourceLocation.tryParse(tag.getString("trades")) : null;
		}
		revenge.clear();
		CompoundTag hunted = tag.getCompound("revenge");
		hunted.getAllKeys().forEach(id -> revenge.put(UUID.fromString(id), hunted.getLong(id)));
		refreshDimensions();
	}

	@Override
	protected net.minecraft.world.InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (role == NpcRole.TRADER && hand == InteractionHand.MAIN_HAND && isAlive() && !player.isSecondaryUseActive()) {
			if (player instanceof ServerPlayer visitor && !startTrade(visitor)) {
				player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.trader_busy", getDisplayName()), true);
			}
			return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
		}
		return super.mobInteract(player, hand);
	}
}
