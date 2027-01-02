package net.shadowmage.ancientwarfare.npc.entity;

import net.shadowmage.ancientwarfare.npc.api.OtherPeople;
import java.util.function.Consumer;
import net.shadowmage.ancientwarfare.core.api.Glance;
import net.minecraft.server.MinecraftServer;
import net.shadowmage.ancientwarfare.npc.item.Shop;
import net.shadowmage.ancientwarfare.npc.trade.Stall;
import net.shadowmage.ancientwarfare.core.api.Owned;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.world.item.TieredItem;
import net.shadowmage.ancientwarfare.core.api.IWorkSite;
import java.util.Optional;
import net.shadowmage.ancientwarfare.npc.person.People;
import net.shadowmage.ancientwarfare.core.item.ItemData;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.portal.DimensionTransition;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.access.Relation;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.faction.Standings;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;
import net.shadowmage.ancientwarfare.npc.item.Orders;
import net.shadowmage.ancientwarfare.npc.menu.NpcMenu;
import net.shadowmage.ancientwarfare.npc.town.TownHallBlockEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Somebody who works for a player. Whatever it does to the world, it does in the name of its {@link Owner}, who may be offline; {@link Access}
 * is asked every time. {@link HiredKind} says what it can be, the thing in its hand what it is.
 */
public class HiredNpc extends Npc implements Glance {
	private static final TagKey<EntityType<?>> ENEMIES = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(AncientWarfareNpc.MOD_ID, "targets/hostile"));
	private static final EntityDataAccessor<String> OWNER_NAME = SynchedEntityData.defineId(HiredNpc.class, EntityDataSerializers.STRING);
	/** Who this is, for life. The UUID of the entity is only that of the present body. */
	private static final EntityDataAccessor<Optional<UUID>> PERSON = SynchedEntityData.defineId(HiredNpc.class, EntityDataSerializers.OPTIONAL_UUID);
	/** Slots behind the six of the body. */
	public static final int ORDERS = 0;
	public static final int UPKEEP = 1;

	private final HiredKind kind;
	@Nullable
	private Owner owner;
	private final ItemStack[] papers = {ItemStack.EMPTY, ItemStack.EMPTY};
	private int food;
	@Nullable
	private BlockPos home;
	@Nullable
	private GlobalPos townHall;
	/** Where food is fetched without a written order: what the baton said, or else the town hall. */
	@Nullable
	private GlobalPos larder;
	private boolean alarmed;
	private boolean standGround;
	@Nullable
	private NpcCommand command;
	@Nullable
	private UUID following;
	private final OutsideOrders outside = new OutsideOrders(this);
	int patrolIndex;
	/** Fallen, and a town hall knows. */
	private boolean mourned;
	/** Also the stop of a courier or trader. */
	int workIndex;
	/** For how long it has been at the present place of its work order; for a courier how long he still has to do there. */
	int workTime;
	/** Got wet, and stays inside until the rain is over. */
	private boolean rainedOn;
	/** Of a bard. */
	private Songs songs = Songs.NONE;
	/** Of a trader. */
	private final Stall stall = new Stall(this);

	public HiredNpc(EntityType<? extends HiredNpc> type, Level level, HiredKind kind) {
		super(type, level);
		this.kind = kind;
		if (!level.isClientSide) {
			goals();
		}
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			setDropChance(slot, 0.0F); // what happens to them is decided in dropAllDeathLoot()
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(OWNER_NAME, "");
		data.define(PERSON, Optional.empty());
	}

	private void goals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(0, new OpenDoorGoal(this, true));
		goalSelector.addGoal(1, new HiredGoals.Obey(this)); // before fighting: who is told to go goes, as in the Tweaked fork
		boolean fights = kind == HiredKind.COMBAT;
		if (kind == HiredKind.SIEGE_ENGINEER) {
			goalSelector.addGoal(2, new HiredGoals.Follow(this));
			SIEGE_DUTIES.forEach(duty -> goalSelector.addGoal(7, duty.apply(this)));
		} else if (!fights) {
			goalSelector.addGoal(2, new HiredGoals.Follow(this));
			goalSelector.addGoal(3, new HiredGoals.Flee(this));
			goalSelector.addGoal(4, new HiredGoals.Shelter(this));
		}
		if (kind == HiredKind.TRADER) {
			goalSelector.addGoal(5, new HiredGoals.Peddle(this));
		}
		goalSelector.addGoal(5, new HiredGoals.FetchFood(this));
		goalSelector.addGoal(6, new HiredGoals.Hungry(this));
		if (fights) {
			goalSelector.addGoal(6, new HiredGoals.Errand(this, true));
			goalSelector.addGoal(7, new ShieldGoal(this));
			goalSelector.addGoal(8, new HiredGoals.Fight(this));
			goalSelector.addGoal(8, new HiredGoals.Shoot(this));
			goalSelector.addGoal(8, new HealGoal(this, () -> is("medic") && outside.busy(), this::isFriend, () -> 0.5F)); // before the ranks, after a hurried way
			goalSelector.addGoal(9, new HiredGoals.Follow(this));
			goalSelector.addGoal(9, new HiredGoals.Errand(this, false));
			goalSelector.addGoal(10, new HiredGoals.Shelter(this));
			goalSelector.addGoal(11, new HealGoal(this, () -> is("medic"), this::isFriend, () -> 0.5F));
			goalSelector.addGoal(12, new HiredGoals.Patrol(this));
		}
		if (kind == HiredKind.PRIEST) {
			goalSelector.addGoal(12, new HiredGoals.Revive(this));
		}
		if (kind == HiredKind.COURIER) {
			goalSelector.addGoal(12, new HiredGoals.Carry(this));
		}
		if (kind == HiredKind.BARD) {
			goalSelector.addGoal(14, new SingGoal(this, () -> songs));
		}
		if (kind == HiredKind.WORKER) {
			goalSelector.addGoal(12, new HiredGoals.Work(this));
		}
		goalSelector.addGoal(13, new HiredGoals.GoHome(this));
		goalSelector.addGoal(20, new LookAtPlayerGoal(this, Player.class, 3.0F));
		goalSelector.addGoal(21, new WaterAvoidingRandomStrollGoal(this, 0.6D, 0.002F));
		goalSelector.addGoal(22, new RandomLookAroundGoal(this));
		if (fights || kind == HiredKind.SIEGE_ENGINEER) {
			targetSelector.addGoal(1, new HiredGoals.HelpOwner(this));
			targetSelector.addGoal(2, new HurtByTargetGoal(this));
			targetSelector.addGoal(3, new FindEnemy(this, e -> isEnemy(e) && notices(e)));
		}
	}

	// ---- who it is

	public HiredKind kind() {
		return kind;
	}

	/** Null only before it has entered the world for the first time. Also known on the client. Other mods: {@link net.shadowmage.ancientwarfare.npc.api.HiredPeople}. */
	@Nullable
	public UUID person() {
		return entityData.get(PERSON).orElse(null);
	}

	/** For a copy of somebody who is in the world already. Whoever is in the world stays who they are. */
	public void becomeSomebodyNew() {
		if (!isAddedToLevel()) {
			entityData.set(PERSON, Optional.of(UUID.randomUUID()));
		}
	}

	/** Such as "archer"; empty if it holds nothing useful. */
	public String subtype() {
		return kind.trade(getMainHandItem());
	}

	boolean is(String subtype) {
		return subtype().equals(subtype);
	}

	@Override
	public String skinKind() {
		String subtype = subtype();
		return subtype.isEmpty() ? kind.key() : kind.key() + "." + subtype;
	}

	@Override
	protected String voice() {
		return slim() ? "human_female" : "human";
	}

	@Override
	protected boolean fighter() {
		return kind == HiredKind.COMBAT;
	}

	@Override
	protected Component getTypeName() {
		return Component.translatable("entity.ancientwarfarenpc." + skinKind());
	}

	@Override
	protected void levelled() {
		applyLevels();
	}

	/** Damage depends on the experience in the present trade. */
	private void applyLevels() {
		base(Attributes.MAX_HEALTH, kind.health + levels().level());
		if (kind == HiredKind.SIEGE_ENGINEER) {
			base(Attributes.FOLLOW_RANGE, 120.0D);
		}
		base(Attributes.ATTACK_DAMAGE, 1.0D + levels().level(trade()) * AWNpcConfig.LEVEL_DAMAGE.get());
	}

	@Override
	public void onEquipItem(EquipmentSlot slot, ItemStack old, ItemStack now) {
		super.onEquipItem(slot, old, now);
		if (slot == EquipmentSlot.MAINHAND && !level().isClientSide && isAddedToLevel()) {
			applyLevels();
		}
	}

	// ---- whose it is

	@Nullable
	public Owner owner() {
		return owner;
	}

	/** Another owner starts afresh: nothing the last one said or showed goes on. */
	public void setOwner(@Nullable Owner owner) {
		if (this.owner != null && (owner == null || !owner.id().equals(this.owner.id()))) {
			forgetOrders();
			outside.drop();
			larder = null;
			townHall = null;
			alarmed = false;
			if (!level().isClientSide) {
				setTarget(null);
			}
		}
		this.owner = owner;
		entityData.set(OWNER_NAME, owner == null ? "" : owner.name());
	}

	/** For the label over its head; also known on the client. */
	public String ownerName() {
		return entityData.get(OWNER_NAME);
	}

	/** Only on the server. */
	public boolean mayCommand(Player player) {
		return level() instanceof ServerLevel server && Access.mayCommand(server.getServer(), owner, player);
	}

	@Override
	public boolean mayDress(Player player) {
		return mayCommand(player);
	}

	/** To whom the creature belongs, if anybody. */
	@Nullable
	private static Owner ownerOf(Entity e) {
		if (e instanceof Player player) {
			return Owner.of(player);
		}
		if (e instanceof HiredNpc npc) {
			return npc.owner;
		}
		UUID served = OtherPeople.ownerOf(e).orElse(null);
		if (served != null) {
			return new Owner(served, name(e.getServer(), served));
		}
		return e instanceof OwnableEntity pet && pet.getOwnerUUID() != null ? new Owner(pet.getOwnerUUID(), pet.getOwner() instanceof Player p ? p.getGameProfile().getName() : "") : null;
	}

	/** Teams of the scoreboard know players by name only, also those who are offline. */
	private static String name(@Nullable MinecraftServer server, UUID player) {
		if (server == null) {
			return "";
		}
		Player online = server.getPlayerList().getPlayer(player);
		return online != null ? online.getGameProfile().getName() : server.getProfileCache() == null ? "" : server.getProfileCache().get(player).map(com.mojang.authlib.GameProfile::getName).orElse("");
	}

	/** A player, or somebody who fights for one. Between them the rules for fights between players hold. */
	private static boolean ofPlayer(Entity e) {
		return e instanceof Player || e instanceof HiredNpc || OtherPeople.ownerOf(e).isPresent();
	}

	/** Between this NPC's owner and whoever the creature belongs to; null if it belongs to nobody. */
	@Nullable
	public Relation relation(Entity other) {
		Owner theirs = ownerOf(other);
		if (theirs == null || !(level() instanceof ServerLevel server)) {
			return null;
		}
		return owner == null ? Relation.UNKNOWN : Access.relation(server.getServer(), owner, theirs);
	}

	public boolean isFriend(LivingEntity other) {
		Relation relation = relation(other);
		return relation != null && relation.friendly();
	}

	/** Fights between players, also by their people, only where both the server and the land allow them. */
	private boolean mayFight(LivingEntity other) {
		return !ofPlayer(other) || level() instanceof ServerLevel server && Access.allows(server, other.blockPosition(), owner, Access.Action.FIGHT_PLAYERS);
	}

	@Override
	public boolean isEnemy(LivingEntity other) {
		if (other == this || !(level() instanceof ServerLevel server)) {
			return false;
		}
		if (ofPlayer(other)) {
			return AWNpcConfig.ATTACK_STRANGERS.get() && !(other instanceof Player p && (p.isCreative() || p.isSpectator())) && relation(other) == Relation.NONE && mayFight(other);
		}
		if (other instanceof FactionNpc npc) {
			return owner != null && Standings.of(server.getServer()).hostile(owner.id(), npc.faction());
		}
		return other.getType().is(ENEMIES) && !isFriend(other);
	}

	/** Also whom it may be ordered to attack and whom its stray blows can hit. */
	@Override
	public boolean canAttack(LivingEntity target) {
		return mayHarm(target) && outside.within(target);
	}

	/** The same, however far it is from where he should be. */
	boolean mayHarm(LivingEntity target) {
		return super.canAttack(target) && !isFriend(target) && mayFight(target);
	}

	@Override
	public boolean isAlliedTo(Entity other) {
		return super.isAlliedTo(other) || level() instanceof ServerLevel && other instanceof LivingEntity living && isFriend(living);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getEntity() instanceof LivingEntity attacker && attacker != this && level() instanceof ServerLevel server) {
			if (isFriend(attacker)) {
				return false;
			}
			Owner theirs = ofPlayer(attacker) ? ownerOf(attacker) : null;
			if (theirs != null && !Access.allows(server, blockPosition(), theirs, Access.Action.FIGHT_PLAYERS)) {
				return false;
			}
		}
		return super.hurt(source, amount);
	}

	@Override
	public boolean addEffect(MobEffectInstance effect, @Nullable Entity from) {
		return !(from instanceof LivingEntity thrower && !effect.getEffect().value().isBeneficial() && isFriend(thrower)) && super.addEffect(effect, from);
	}

	// ---- orders

	public ItemStack paper(int which) {
		return papers[which];
	}

	public void setPaper(int which, ItemStack stack) {
		papers[which] = stack;
		if (which == ORDERS) {
			patrolIndex = 0;
			workIndex = 0;
			workTime = 0;
			stall.close();
		}
	}

	@Nullable
	public NpcCommand command() {
		return command;
	}

	/** Everything the baton can say. The caller has checked who is speaking. */
	public void obey(CommandBatonItem.Mode mode, @Nullable BlockPos pos, @Nullable LivingEntity target) {
		switch (mode) {
			case CLEAR -> {
				forgetOrders();
				outside.drop();
				setTarget(null);
			}
			case ATTACK -> {
				if (target == null) {
					outside.drop();
					command = pos == null ? null : new NpcCommand(NpcCommand.Type.ATTACK_AREA, pos, null);
				} else if ((kind == HiredKind.COMBAT || kind == HiredKind.SIEGE_ENGINEER) && mayHarm(target)) {
					outside.drop();
					command = null;
					setTarget(target);
				}
			}
			case MOVE -> {
				if (target != this) {
					outside.drop();
					command = target != null ? new NpcCommand(NpcCommand.Type.GUARD, null, target.getUUID()) : pos == null ? null : new NpcCommand(NpcCommand.Type.MOVE, pos, null);
				}
			}
			case SET_HOME -> setHome(pos);
			case CLEAR_HOME -> setHome(null);
			case SET_UPKEEP -> larder = pos == null ? larder : GlobalPos.of(level().dimension(), pos);
			case CLEAR_UPKEEP -> larder = null;
			case MEMBERS -> {} // only about the baton
		}
	}

	void done() {
		command = null;
	}

	/** What the baton said, and whom to follow. */
	void forgetOrders() {
		command = null;
		following = null;
	}

	/** The task from another mod. Those use {@link net.shadowmage.ancientwarfare.npc.api.HiredOrders}. */
	public OutsideOrders outside() {
		return outside;
	}

	@Nullable
	public UUID following() {
		return following;
	}

	public void follow(@Nullable Player player) {
		following = player == null ? null : player.getUUID();
		if (player != null) {
			outside.drop();
		}
	}

	public boolean standsGround() {
		return standGround;
	}

	/** Does not run after enemies, by the button in his window or by a task. */
	boolean holds() {
		return standGround || outside.stays();
	}

	public void setStandGround(boolean stand) {
		standGround = stand;
	}

	// ---- home

	@Nullable
	public BlockPos home() {
		return home;
	}

	public void setHome(@Nullable BlockPos pos) {
		home = pos == null ? null : pos.immutable();
		if (home == null) {
			clearRestriction();
		} else {
			restrictTo(home, 50);
		}
	}

	/** Soldiers keep watch; others go to bed, by day if their work order says so. */
	/** @param byClock where the sun stands still */
	public static boolean isNight(boolean byClock, long time, boolean dark) {
		return byClock ? time % 24000L >= 13000L : dark;
	}

	boolean isBedtime() {
		Orders.Work order = kind == HiredKind.WORKER ? Orders.Work.read(papers[ORDERS]) : null;
		boolean stands = level().dimensionType().hasFixedTime();
		if (kind == HiredKind.COMBAT || stands && !AWNpcConfig.CLOCK_DIMENSIONS.get().contains(level().dimension().location().toString())) {
			return false;
		}
		return isNight(stands, level().getDayTime(), level().isNight()) != (order != null && order.night());
	}

	/** Neither works at night nor in the rain. */
	boolean shouldBeHome() {
		return isBedtime() || rainedOn;
	}

	// ---- work

	/** What it can do with the thing in its hand; null for nothing. */
	@Nullable
	public IWorkSite.WorkType workType() {
		return kind != HiredKind.WORKER ? null : switch (subtype()) {
			case "farmer" -> IWorkSite.WorkType.FARMING;
			case "lumberjack" -> IWorkSite.WorkType.FORESTRY;
			case "miner" -> IWorkSite.WorkType.MINING;
			case "craftsman" -> IWorkSite.WorkType.CRAFTING;
			case "researcher" -> IWorkSite.WorkType.RESEARCH;
			default -> null;
		};
	}

	/** How much one hands over compared to somebody new with bare hands. */
	public double effectiveness() {
		return 1.0D + levels().level() * 0.05D + (getMainHandItem().getItem() instanceof TieredItem tool ? tool.getTier().getSpeed() * 0.05D : 0.0D);
	}

	/** Whether it could and may work there; the owner of the site is asked each time. Loads nothing. */
	@Nullable
	public IWorkSite workSite(BlockPos pos) {
		return level() instanceof ServerLevel server && owner != null && server.isLoaded(pos) && server.getBlockEntity(pos) instanceof IWorkSite site && site.getWorkType() == workType() && site.owner() != null
				&& Access.relation(server.getServer(), owner, site.owner()).mayCommand() ? site : null;
	}

	/** On his way with goods, a trader eats only where his order says so. */
	boolean peddles() {
		Shop shop = kind == HiredKind.TRADER ? Shop.read(papers[ORDERS]) : null;
		return shop != null && shop.in(level());
	}

	@Nullable
	@Override
	public Songs songs() {
		return kind == HiredKind.BARD ? songs : null;
	}

	@Override
	public void setSongs(Songs songs) {
		this.songs = songs;
	}

	public Stall stall() {
		return stall;
	}

	/** The container behind that side, if the land and its owner let this one reach into it. Loads nothing. */
	@Nullable
	public IItemHandler container(BlockPos pos, @Nullable Direction side) {
		return level() instanceof ServerLevel server && owner != null && server.isLoaded(pos) && mayReach(server, pos) ? server.getCapability(Capabilities.ItemHandler.BLOCK, pos, side) : null;
	}

	private boolean mayReach(ServerLevel server, BlockPos pos) {
		return Access.allows(server, pos, owner, Access.Action.USE) && !(server.getBlockEntity(pos) instanceof Owned theirs && theirs.owner() != null && !(owner != null && Access.relation(server.getServer(), owner, theirs.owner()).mayCommand()));
	}

	/** For what a container took and then did not. */
	void spill(ItemStack stack) {
		spawnAtLocation(stack);
	}

	// ---- food

	public int food() {
		return food;
	}

	public void setFood(int ticks) {
		food = Math.max(0, ticks);
	}

	public boolean needsFood() {
		return kind != HiredKind.COMBAT || AWNpcConfig.SOLDIERS_EAT.get();
	}

	public boolean hungry() {
		return needsFood() && food == 0;
	}

	/** For how long it eats at a time. */
	public int appetite() {
		Orders.Upkeep order = Orders.Upkeep.read(papers[UPKEEP]);
		return order == null ? Orders.DEFAULT_UPKEEP : order.amount();
	}

	/** Where food is, if in this dimension. */
	@Nullable
	public BlockPos larder() {
		Orders.Upkeep order = Orders.Upkeep.read(papers[UPKEEP]);
		if (order != null) {
			return order.in(level()) ? order.pos() : null;
		}
		GlobalPos at = larder != null ? larder : townHall;
		return at != null && at.dimension() == level().dimension() ? at.pos() : null;
	}

	/** Eats out of the container there until full. */
	void eatFrom(BlockPos pos) {
		if (level() instanceof ServerLevel server && mayReach(server, pos)) {
			Orders.Upkeep order = Orders.Upkeep.read(papers[UPKEEP]);
			var from = Food.larder(server, pos, order == null ? null : order.side());
			if (from != null) {
				setFood(food + Food.take(server, pos, from, appetite() - food));
			}
		}
	}

	// ---- town hall

	/** The nearest one it hears of becomes its own. */
	public void heard(TownHallBlockEntity hall) {
		GlobalPos there = GlobalPos.of(level().dimension(), hall.getBlockPos());
		TownHallBlockEntity mine = townHall();
		if (mine == null || distanceToSqr(there.pos().getCenter()) < distanceToSqr(mine.getBlockPos().getCenter())) {
			townHall = there;
			mine = hall;
		}
		alarmed = mine.alarm();
	}

	/** Null as well if it stands in a place that is not loaded. */
	@Nullable
	public TownHallBlockEntity townHall() {
		if (townHall == null || !(level() instanceof ServerLevel server)) {
			return null;
		}
		if (townHall.dimension() != level().dimension()) {
			townHall = null;
			return null;
		}
		if (!level().isLoaded(townHall.pos())) {
			return null;
		}
		if (level().getBlockEntity(townHall.pos()) instanceof TownHallBlockEntity hall && hall.owner() != null && owner != null && Access.relation(server.getServer(), owner, hall.owner()).mayCommand()) {
			return hall;
		}
		townHall = null;
		alarmed = false;
		return null;
	}

	boolean alarmed() {
		return alarmed;
	}

	// ---- windows and hands

	/** What somebody hears who has no say here. */
	public Component refusal() {
		return Component.translatable("message.ancientwarfarenpc." + (owner == null ? "nobodys" : "not_yours"), getDisplayName(), ownerName());
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (held.getItem() instanceof CommandBatonItem) {
			return InteractionResult.PASS; // the baton does the rest
		}
		if (hand != InteractionHand.MAIN_HAND || !isAlive()) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer visitor) {
			if (owner != null && owner.id().equals(player.getUUID()) && !owner.name().equals(player.getGameProfile().getName())) {
				setOwner(Owner.of(player)); // the player has a new name
			}
			if (!mayCommand(player) && kind == HiredKind.TRADER) {
				stall.open(visitor);
			} else if (!mayCommand(player)) {
				player.displayClientMessage(refusal(), true);
			} else if (!player.isSecondaryUseActive() && food < appetite() && needsFood() && Food.value(held) > 0) {
				setFood(food + Food.value(held));
				ItemStack rest = held.getCraftingRemainingItem();
				if (!player.getAbilities().instabuild) {
					held.shrink(1);
					if (!rest.isEmpty()) {
						player.getInventory().placeItemBackInInventory(rest);
					}
				}
				playSound(net.minecraft.sounds.SoundEvents.GENERIC_EAT, 1.0F, 1.0F);
			} else if (player.isSecondaryUseActive()) {
				boolean stop = player.getUUID().equals(following);
				follow(stop ? null : player);
				player.displayClientMessage(Component.translatable("message.ancientwarfarenpc." + (stop ? "stays" : "follows"), getDisplayName()), true);
			} else {
				NpcMenu.open(visitor, this);
			}
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public ItemStack getPickResult() {
		return NpcContractItem.of(kind);
	}

	// ---- coming and going

	/** All that makes this NPC itself, without place and time. */
	public CompoundTag portrait() {
		CompoundTag tag = new CompoundTag();
		addAdditionalSaveData(tag);
		List.of("home", "townHall", "larder", "command", "following", "SleepingX", "SleepingY", "SleepingZ", "Leash", "HurtTime", "DeathTime", "HurtByTimestamp", "FallFlying", "ActiveEffects", "PersistenceRequired",
				"owner", "ownerName", "Brain").forEach(tag::remove);
		if (hasCustomName()) {
			tag.putString("name", Component.Serializer.toJson(getCustomName(), registryAccess()));
		}
		tag.putFloat("Health", Math.max(1.0F, getHealth()));
		return tag;
	}

	public void resemble(CompoundTag portrait) {
		readAdditionalSaveData(portrait);
		if (portrait.contains("name")) {
			setCustomName(NpcContractItem.name(portrait.getString("name")));
		}
	}

	/** Back into a contract with everything it carries. The caller has checked who asks. @return empty if it is not there any more */
	public ItemStack packUp() {
		if (level().isClientSide || !isAlive() || isRemoved()) {
			return ItemStack.EMPTY;
		}
		stopSleepingIfNeeded();
		stopRiding();
		ItemStack contract = NpcContractItem.of(kind);
		NpcContractItem.setPortrait(contract, portrait());
		People.note((ServerLevel) level(), person(), People.Gone.PACKED); // first: others may ask while the body leaves
		discard();
		return contract;
	}

	private void stopSleepingIfNeeded() {
		if (isSleeping()) {
			stopSleeping();
		}
	}

	private void drop(ItemStack stack) {
		if (!stack.isEmpty() && !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
			spawnAtLocation(stack);
		}
	}

	/** Every thing it has is either kept with the town hall for a priest or dropped, never both. */
	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
		TownHallBlockEntity hall = townHall();
		boolean keepGear = hall != null && AWNpcConfig.KEEP_EQUIPMENT.get();
		boolean keepPapers = hall != null && AWNpcConfig.KEEP_ORDERS.get();
		String subtype = subtype(); // both change with empty hands
		Component name = getDisplayName().copy();
		Component cause = source.getLocalizedDeathMessage(this);
		List<ItemStack> drops = new ArrayList<>();
		if (!keepGear) {
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				drops.add(getItemBySlot(slot));
				setItemSlot(slot, ItemStack.EMPTY);
			}
		}
		if (!keepPapers) {
			for (int i = 0; i < papers.length; i++) {
				drops.add(papers[i]);
				papers[i] = ItemStack.EMPTY;
			}
		}
		if (hall != null) {
			hall.mourn(this, subtype, name, cause);
			People.note(level, person(), People.Gone.FALLEN);
			mourned = true;
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				setItemSlot(slot, ItemStack.EMPTY);
			}
			papers[ORDERS] = ItemStack.EMPTY;
			papers[UPKEEP] = ItemStack.EMPTY;
		}
		drops.forEach(this::drop);
		super.dropAllDeathLoot(level, source);
	}

	@Override
	protected ResourceKey<LootTable> getDefaultLootTable() {
		return BuiltInLootTables.EMPTY;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean requiresCustomPersistence() {
		return true;
	}

	/** Places in the old world mean nothing in the new one. */
	@Nullable
	@Override
	public Entity changeDimension(DimensionTransition transition) {
		boolean stays = transition.newLevel() == level();
		Entity there = super.changeDimension(transition);
		if (there instanceof HiredNpc npc && !stays) {
			npc.command = null;
			npc.setHome(npc.blockPosition());
		}
		return there;
	}

	@Override
	public void onAddedToLevel() {
		if (person() == null && !level().isClientSide) {
			becomeSomebodyNew();
		}
		super.onAddedToLevel();
		if (level() instanceof ServerLevel server) {
			People.arrived(this, server);
			applyLevels();
			if (home != null) {
				restrictTo(home, 50);
			}
		}
	}

	@Override
	public void onRemovedFromLevel() {
		super.onRemovedFromLevel();
		if (!level().isClientSide) {
			People.left(this);
		}
	}

	/** Not called when a chunk goes to sleep. */
	@Override
	public void remove(RemovalReason reason) {
		if (reason.shouldDestroy() && level() instanceof ServerLevel server) {
			People.gaveUp(this, server);
		}
		super.remove(reason);
	}

	/** The body lies there for another second, but a priest may be quicker. */
	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (dead && level() instanceof ServerLevel server) {
			People.gaveUp(this, server);
			if (!mourned) {
				People.note(server, person(), People.Gone.DEAD);
			}
		}
	}

	@Override
	public void aiStep() {
		if (level() instanceof ServerLevel && isAlive()) {
			rainedOn = level().isRaining() && (rainedOn || level().isRainingAt(blockPosition()));
			if (food > 0 && !isSleeping()) {
				food--;
			}
			if (tickCount % 200 == 0 && getHealth() < getMaxHealth() && !hungry()) {
				heal(1.0F);
			}
			if (tickCount % 40 == 0 && is("commander")) {
				encourage();
			}
			if (tickCount % 20 == 0 && getTarget() != null && !canAttack(getTarget())) {
				setTarget(null); // peace was made, or the enemy stepped onto protected land
			}
			outside.tick();
		}
		super.aiStep();
	}

	/** A commander makes the soldiers around stronger. */
	private void encourage() {
		double range = getAttributeValue(Attributes.FOLLOW_RANGE) / 2.0D;
		for (HiredNpc npc : level().getEntitiesOfClass(HiredNpc.class, new AABB(blockPosition()).inflate(range, range / 2.0D, range), n -> n != this && n.kind == HiredKind.COMBAT && !n.is("commander"))) {
			Relation relation = relation(npc);
			if (relation != null && relation.mayCommand()) {
				npc.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 0, true, false));
			}
		}
	}

	@Override
	public void performRangedAttack(LivingEntity target, float power) {
		int highest = Math.max(1, AWNpcConfig.COMBAT_MAX_LEVEL.get());
		shoot(target, power, 3.0F * (1.0F - (float) Math.sqrt(Math.min(1.0D, (double) levels().level() / highest))));
	}

	// ---- saving

	private static CompoundTag write(GlobalPos pos) {
		CompoundTag tag = new CompoundTag();
		tag.put("pos", NbtUtils.writeBlockPos(pos.pos()));
		tag.putString("dim", pos.dimension().location().toString());
		return tag;
	}

	@Nullable
	private static GlobalPos readPos(CompoundTag tag, String key) {
		CompoundTag t = tag.getCompound(key);
		ResourceLocation dimension = ResourceLocation.tryParse(t.getString("dim"));
		return !tag.contains(key) || dimension == null ? null : NbtUtils.readBlockPos(t, "pos").map(p -> GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dimension), p)).orElse(null);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (person() != null) {
			tag.putUUID("person", person());
		}
		Owner.write(tag, owner);
		tag.putInt("food", food);
		if (!papers[ORDERS].isEmpty()) {
			tag.put("ordersStack", ItemData.write(papers[ORDERS], registryAccess()));
		}
		if (!papers[UPKEEP].isEmpty()) {
			tag.put("upkeepStack", ItemData.write(papers[UPKEEP], registryAccess()));
		}
		if (home != null) {
			tag.put("home", NbtUtils.writeBlockPos(home));
		}
		if (townHall != null) {
			tag.put("townHall", write(townHall));
		}
		if (larder != null) {
			tag.put("larder", write(larder));
		}
		if (command != null) {
			tag.put("command", command.save());
		}
		if (following != null) {
			tag.putUUID("following", following);
		}
		if (standGround) {
			tag.putBoolean("donotpursue", true);
		}
		if (kind == HiredKind.BARD) {
			tag.put("tuneData", songs.save());
		}
		tag.putInt("patrolIndex", patrolIndex);
		tag.putInt("workIndex", workIndex);
		tag.putInt("workTime", workTime);
		if (!skin().isEmpty()) {
			tag.put("skinSettings", skin().copy());
		}
	}

	/**
	 * Whoever was saved before there were persons takes the UUID of the present body as their own. Batons of that time remember exactly this UUID, so they
	 * stay right, also if somebody is packed up or dies before the baton is used again.
	 */
	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		if (person() == null && tag.hasUUID("UUID")) {
			entityData.set(PERSON, Optional.of(getUUID()));
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.hasUUID("person") && !isAddedToLevel()) {
			entityData.set(PERSON, Optional.of(tag.getUUID("person")));
		}
		setOwner(Owner.read(tag));
		setFood(tag.getInt("food"));
		papers[ORDERS] = ItemData.read(tag.getCompound("ordersStack"), registryAccess());
		papers[UPKEEP] = ItemData.read(tag.getCompound("upkeepStack"), registryAccess());
		setHome(NbtUtils.readBlockPos(tag, "home").orElse(null));
		townHall = readPos(tag, "townHall");
		larder = readPos(tag, "larder");
		command = NpcCommand.read(tag.getCompound("command"));
		following = tag.hasUUID("following") ? tag.getUUID("following") : null;
		standGround = tag.getBoolean("donotpursue");
		songs = Songs.read(tag.getCompound("tuneData"));
		patrolIndex = tag.getInt("patrolIndex");
		workIndex = tag.getInt("workIndex");
		workTime = tag.getInt("workTime");
		setSkin(tag.getCompound("skinSettings"));
		applyLevels();
	}

	@Override
	public void glance(Player who, Consumer<Component> say) {
		if (!ownerName().isEmpty()) {
			say.accept(Glance.line("owner", ownerName()));
		}
		say.accept(Component.translatable("gui.ancientwarfarenpc.npc.level", levels().level(trade())));
		if (needsFood() && mayCommand(who)) {
			say.accept(hungry() ? Glance.line("hungry") : Glance.line("food", food / 1200));
		}
	}
}
