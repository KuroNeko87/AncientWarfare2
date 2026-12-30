package net.shadowmage.ancientwarfare.structure.gate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import net.minecraftforge.network.NetworkHooks;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.faction.Standings;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;
import net.shadowmage.ancientwarfare.structure.gate.GateType.Motion;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A gate. The entity moves and is drawn; {@link GateProxyBlock}s stand in its opening and do the blocking, so that pathfinding, light and
 * other mods meet ordinary blocks. Its corners are kept relative to the entity, which is why buildings with gates can be turned and mirrored.
 */
public class GateEntity extends Entity {
	private static final EntityDataAccessor<CompoundTag> SHAPE = SynchedEntityData.defineId(GateEntity.class, EntityDataSerializers.COMPOUND_TAG);
	private static final EntityDataAccessor<Byte> MOVING = SynchedEntityData.defineId(GateEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Float> EDGE = SynchedEntityData.defineId(GateEntity.class, EntityDataSerializers.FLOAT);
	private static final byte HURT = 60;

	private GateType type = GateType.VERTICAL_WOODEN;
	private Vec3 a = new Vec3(0, 0.5D, 0);
	private Vec3 b = new Vec3(0, 0.5D, 0);
	private Direction facing = Direction.SOUTH;
	private String faction = "";
	@Nullable
	private UUID owner;
	private String ownerName = "";
	private float edge;
	private float edgeBefore;
	private int health = -1;
	private int hurtTicks;
	private int hurtPause;
	private int keepOpen;
	private int soundTicks;
	private boolean powered;
	private Rotation turned = Rotation.NONE;

	public GateEntity(EntityType<? extends GateEntity> entityType, Level level) {
		super(entityType, level);
		blocksBuilding = true;
		noPhysics = true;
	}

	/** A closed gate between two corners, which must share x or z. */
	public static GateEntity create(Level level, GateType type, BlockPos first, BlockPos second, Direction look) {
		GateEntity gate = new GateEntity(AWStructureRegistries.GATE.get(), level);
		BoundingBox box = BoundingBox.fromCorners(first, second);
		Vec3 at = new Vec3((box.minX() + box.maxX() + 1) / 2.0D, box.minY(), (box.minZ() + box.maxZ() + 1) / 2.0D);
		gate.type = type;
		gate.a = Vec3.atCenterOf(first).subtract(at);
		gate.b = Vec3.atCenterOf(second).subtract(at);
		boolean wideOnX = first.getX() != second.getX();
		gate.facing = wideOnX == (look.getAxis() == Direction.Axis.Z) || first.getX() == second.getX() && first.getZ() == second.getZ() ? look : look.getClockWise();
		gate.setPos(at);
		gate.share();
		return gate;
	}

	// ---- where it is

	public BlockPos first() {
		return BlockPos.containing(position().add(a));
	}

	public BlockPos second() {
		return BlockPos.containing(position().add(b));
	}

	/** The opening it closes. */
	public BoundingBox opening() {
		return BoundingBox.fromCorners(first(), second());
	}

	public boolean wideOnX() {
		return first().getX() != second().getX() || first().getZ() == second().getZ() && facing.getAxis() == Direction.Axis.Z;
	}

	/** Where a lowered drawbridge lies: the bottom row and what is in front of it. */
	private BoundingBox deck() {
		BoundingBox box = opening();
		int length = box.getYSpan() - 1;
		BoundingBox out = new BoundingBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.minY(), box.maxZ());
		return out.encapsulate(out.moved(facing.getStepX() * length, 0, facing.getStepZ() * length));
	}

	public float edgeMax() {
		BoundingBox box = opening();
		int width = Math.max(box.getXSpan(), box.getZSpan());
		return switch (type.motion) {
			case UP -> box.getYSpan();
			case SIDE -> width;
			case APART -> width / 2.0F;
			case DOWN -> 90.0F;
		};
	}

	public float edge(float partial) {
		return edgeBefore + (edge - edgeBefore) * partial;
	}

	public GateType type() {
		return type;
	}

	public Direction facing() {
		return facing;
	}

	public String faction() {
		return faction;
	}

	public int health() {
		return health < 0 ? AWStructureConfig.GATE_HEALTH.get(type).get() : health;
	}

	public float hurtTime() {
		return hurtTicks / 20.0F;
	}

	public boolean isOpen() {
		return edge > 0;
	}

	@Override
	protected AABB makeBoundingBox() {
		if (a == null) { // called by the super constructor
			return super.makeBoundingBox();
		}
		return AABB.of(opening());
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		AABB box = getBoundingBox();
		return type.motion == Motion.DOWN ? box.minmax(AABB.of(deck())) : box;
	}

	@Override
	public Vec3 getLightProbePosition(float partial) {
		BoundingBox box = opening();
		return new Vec3(getX() + facing.getStepX(), box.maxY(), getZ() + facing.getStepZ());
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return EntityDimensions.fixed(1, 1);
	}

	// ---- who may use it

	public void setOwner(Player player) {
		setOwner(player.getUUID(), player.getGameProfile().getName());
	}

	public void setOwner(@Nullable UUID id, String name) {
		owner = id;
		ownerName = name;
	}

	public String ownerName() {
		return ownerName;
	}

	public void setFaction(String name) {
		faction = name;
	}

	/** At least 1; at most what this kind of gate has when it is new. */
	public void setHealth(int value) {
		int most = AWStructureConfig.GATE_HEALTH.get(type).get();
		health = value >= most ? -1 : Math.max(1, value);
	}

	public void takeDown(Player player) {
		ItemStack stack = new ItemStack(AWStructureRegistries.GATE_ITEMS.get(type).get());
		removeBlocks();
		discard();
		if (!player.isCreative()) {
			spawnAtLocation(stack);
		}
	}

	/** Its owner and their team; for a faction's gate its friends, and whoever has taken the building. Anybody, if it belongs to nobody. */
	public boolean mayUse(Player player) {
		if (player.isCreative()) {
			return true;
		}
		if (owner != null) {
			return owned(owner, ownerName, player);
		}
		if (level() instanceof ServerLevel server) {
			StructureRecords.Entry building = StructureRecords.of(server).at(blockPosition());
			if (building != null && building.claimed()) {
				return owned(building.owner(), building.ownerName(), player);
			}
			return faction.isEmpty() || Standings.of(server.getServer()).get(player.getUUID(), faction) > 0;
		}
		return false;
	}

	private static boolean owned(@Nullable UUID owner, String name, Player player) {
		Team team = player.getTeam();
		return player.getUUID().equals(owner) || team != null && team.getPlayers().contains(name);
	}

	/** Sneaking with an empty hand takes a gate of one's own down. Operators in creative mode get its settings instead. */
	void used(Player player) {
		if (!mayUse(player)) {
			player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.gate.not_yours"), true);
			return;
		}
		if (player.isSecondaryUseActive() && player.getMainHandItem().isEmpty() && (player.isCreative() || owner != null)) {
			if (player instanceof ServerPlayer operator && player.canUseGameMasterBlocks()) {
				BlockSettings.open(operator, this);
			} else {
				takeDown(player);
			}
			return;
		}
		keepOpen = 0;
		toggle();
	}

	@Override
	public ItemStack getPickResult() {
		return new ItemStack(AWStructureRegistries.GATE_ITEMS.get(type).get());
	}

	// ---- moving

	public void toggle() {
		byte now = entityData.get(MOVING);
		if (now == 1 || now == 0 && edge > 0) {
			close();
		} else {
			open();
		}
	}

	public void open() {
		if (entityData.get(MOVING) == 1 || entityData.get(MOVING) == 0 && edge > 0 || type.motion == Motion.DOWN && !deckIsFree()) {
			return;
		}
		start((byte) 1);
	}

	public void close() {
		if (entityData.get(MOVING) == -1 || edge == 0) {
			return;
		}
		start((byte) -1);
	}

	private void start(byte direction) {
		entityData.set(EDGE, edge, true);
		entityData.set(MOVING, direction);
		soundTicks = 0;
		if (direction == -1 && type.motion == Motion.DOWN) {
			clear(deck(), opening());
		}
		blocks();
	}

	private boolean deckIsFree() {
		BoundingBox opening = opening();
		return BlockPos.betweenClosedStream(deck()).filter(p -> !opening.isInside(p)).allMatch(p -> free(level().getBlockState(p)));
	}

	private static boolean free(BlockState state) {
		return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty() || state.is(AWStructureRegistries.GATE_PROXY.get());
	}

	/** Puts the blocks for the current position in place. Existing blocks of others are left alone. */
	private void blocks() {
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		boolean open = edge > 0 || entityData.get(MOVING) == 1;
		BoundingBox box = opening();
		boolean down = type.motion == Motion.DOWN;
		boolean lowered = down && edge >= 90.0F && entityData.get(MOVING) == 0;
		Direction.Axis plane = wideOnX() ? Direction.Axis.X : Direction.Axis.Z;
		BlockPos.betweenClosedStream(box).forEach(p -> {
			boolean frame = p.getY() == box.maxY() || (wideOnX() ? p.getX() == box.minX() || p.getX() == box.maxX() : p.getZ() == box.minZ() || p.getZ() == box.maxZ());
			boolean bottom = down && p.getY() == box.minY();
			put(level, p.immutable(), GateProxyBlock.state(lowered && bottom ? Direction.Axis.Y : plane, open && !bottom, frame && !down));
		});
		if (lowered) {
			BlockPos.betweenClosedStream(deck()).filter(p -> !box.isInside(p)).forEach(p -> put(level, p.immutable(), GateProxyBlock.state(Direction.Axis.Y, false, false)));
		}
	}

	private void put(ServerLevel level, BlockPos pos, BlockState state) {
		BlockState there = level.getBlockState(pos);
		if (there != state && free(there)) {
			level.setBlock(pos, state, Block.UPDATE_ALL);
		}
		if (level.getBlockEntity(pos) instanceof GateProxyBlockEntity proxy) {
			proxy.setGate(this);
		}
	}

	private void clear(BoundingBox area, @Nullable BoundingBox except) {
		BlockPos.betweenClosedStream(area).filter(p -> except == null || !except.isInside(p)).filter(p -> level().getBlockState(p).is(AWStructureRegistries.GATE_PROXY.get()))
				.forEach(p -> level().setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
	}

	private void removeBlocks() {
		clear(opening(), null);
		if (type.motion == Motion.DOWN) {
			clear(deck(), null);
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		if (reason.shouldDestroy() && level() instanceof ServerLevel) {
			removeBlocks();
		}
		super.remove(reason);
	}

	@Override
	public void tick() {
		super.tick();
		edgeBefore = edge;
		hurtTicks = Math.max(0, hurtTicks - 1);
		hurtPause = Math.max(0, hurtPause - 1);
		if (level() instanceof ServerLevel level) {
			if (tickCount == 1 || tickCount % 40 == 0) {
				blocks();
			}
			power(level);
			if (AWStructureConfig.GATE_GUARDS.get() && !faction.isEmpty() && type.motion != Motion.DOWN && tickCount % 5 == 0) {
				guards(level);
			}
		}
		byte moving = entityData.get(MOVING);
		if (moving == 0) {
			return;
		}
		if (soundTicks++ % 40 == 0 && !level().isClientSide) {
			level().playSound(null, blockPosition(), type.moveSound(), SoundSource.BLOCKS, 1.5F, 1.0F);
		}
		edge += moving * type.speed();
		if (edge >= edgeMax() || edge <= 0) {
			edge = Math.max(0, Math.min(edge, edgeMax()));
			if (!level().isClientSide) {
				entityData.set(EDGE, edge, true);
				entityData.set(MOVING, (byte) 0);
				blocks();
			}
		}
	}

	/** Every new signal at the feet of the gate toggles it. */
	private void power(ServerLevel level) {
		BoundingBox box = opening();
		boolean now = level.hasNeighborSignal(new BlockPos(box.minX(), box.minY(), box.minZ())) || level.hasNeighborSignal(new BlockPos(box.maxX(), box.minY(), box.maxZ()));
		if (now && !powered) {
			toggle();
		}
		powered = now;
	}

	/** People of the faction walk through their own gate and leave it closed. */
	private void guards(ServerLevel level) {
		boolean passing = !level.getEntitiesOfClass(FactionNpc.class, getBoundingBox().inflate(2.0D), n -> n.isAlive() && n.faction().equals(faction) && (!n.getNavigation().isDone() || n.getTarget() != null)).isEmpty();
		if (passing && (edge == 0 || keepOpen > 0)) {
			open();
			keepOpen = 12;
		} else if (keepOpen > 0 && --keepOpen == 0) {
			close();
		}
	}

	// ---- damage

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide || isRemoved() || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypeTags.IS_EXPLOSION)
				|| source.getDirectEntity() instanceof AbstractArrow || source.getDirectEntity() == null && !source.is(DamageTypeTags.IS_EXPLOSION) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		boolean explosion = source.is(DamageTypeTags.IS_EXPLOSION);
		if (!explosion && hurtPause > 0) {
			return false;
		}
		hurtPause = explosion ? 0 : 10;
		amount *= explosion ? 10.0F : source.getDirectEntity() instanceof LivingEntity attacker ? toolFactor(attacker.getMainHandItem()) : 1.0F;
		playSound(type.hurtSound(), 1.0F, 1.0F);
		health = Math.max(0, (int) (health() - amount));
		level().broadcastEntityEvent(this, HURT);
		if (health == 0) {
			playSound(type.breakSound(), 1.0F, 1.0F);
			BoundingBox box = opening();
			((ServerLevel) level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, (type.wood ? Blocks.OAK_PLANKS : Blocks.IRON_BLOCK).defaultBlockState()), getX(), getY() + box.getYSpan() / 2.0D, getZ(),
					80, box.getXSpan() / 3.0D, box.getYSpan() / 3.0D, box.getZSpan() / 3.0D, 0.1D);
			kill();
		}
		return true;
	}

	/** Axes for wood and pickaxes for iron; anything else hardly helps. */
	private float toolFactor(ItemStack held) {
		if (held.isEmpty()) {
			return 1.0F;
		}
		if (type.wood) {
			return held.getItem() instanceof AxeItem ? 0.5F : 0.25F;
		}
		return held.getItem() instanceof PickaxeItem pick ? pick.getTier().getLevel() >= Tiers.DIAMOND.getLevel() ? 0.5F : 0.33F : 0.25F;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == HURT) {
			hurtTicks = 20;
		} else {
			super.handleEntityEvent(id);
		}
	}

	/** The blocks take clicks and blows, also those meant for the frame. */
	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public PushReaction getPistonPushReaction() {
		return PushReaction.IGNORE;
	}

	@Override
	public void move(MoverType mover, Vec3 by) {}

	@Override
	public boolean canChangeDimensions() {
		return false;
	}

	// ---- turning with a building

	@Override
	public float rotate(Rotation rotation) {
		turned = rotation;
		a = turn(a, rotation);
		b = turn(b, rotation);
		facing = rotation.rotate(facing);
		share();
		return super.rotate(rotation);
	}

	/** Buildings mirror first and turn second, but tell their entities the other way round. */
	@Override
	public float mirror(Mirror mirror) {
		if (mirror != Mirror.NONE) {
			Rotation back = turned == Rotation.CLOCKWISE_90 ? Rotation.COUNTERCLOCKWISE_90 : turned == Rotation.COUNTERCLOCKWISE_90 ? Rotation.CLOCKWISE_90 : turned;
			a = turn(flip(turn(a, back), mirror), turned);
			b = turn(flip(turn(b, back), mirror), turned);
			facing = turned.rotate(mirror.mirror(back.rotate(facing)));
			share();
		}
		return super.mirror(mirror);
	}

	private static Vec3 turn(Vec3 v, Rotation rotation) {
		return switch (rotation) {
			case NONE -> v;
			case CLOCKWISE_90 -> new Vec3(-v.z, v.y, v.x);
			case CLOCKWISE_180 -> new Vec3(-v.x, v.y, -v.z);
			case COUNTERCLOCKWISE_90 -> new Vec3(v.z, v.y, -v.x);
		};
	}

	private static Vec3 flip(Vec3 v, Mirror mirror) {
		return mirror == Mirror.LEFT_RIGHT ? new Vec3(v.x, v.y, -v.z) : new Vec3(-v.x, v.y, v.z);
	}

	// ---- data

	@Override
	protected void defineSynchedData() {
		entityData.define(SHAPE, new CompoundTag());
		entityData.define(MOVING, (byte) 0);
		entityData.define(EDGE, 0.0F);
	}

	private CompoundTag shape() {
		CompoundTag tag = new CompoundTag();
		tag.putString("gate", type.key());
		tag.put("a", list(a));
		tag.put("b", list(b));
		tag.putString("facing", facing.getName());
		return tag;
	}

	private void readShape(CompoundTag tag) {
		type = GateType.byName(tag.getString("gate"));
		a = vector(tag.getList("a", Tag.TAG_DOUBLE), a);
		b = vector(tag.getList("b", Tag.TAG_DOUBLE), b);
		Direction read = Direction.byName(tag.getString("facing"));
		facing = read == null || read.getAxis().isVertical() ? Direction.SOUTH : read;
		setBoundingBox(makeBoundingBox());
	}

	private void share() {
		entityData.set(SHAPE, shape());
		setBoundingBox(makeBoundingBox());
		BoundingBox box = opening();
		level().increaseMaxEntityRadius(Math.max(box.getYSpan(), Math.max(box.getXSpan(), box.getZSpan())) / 2.0D + 1.0D);
	}

	public static ListTag list(Vec3 v) {
		ListTag list = new ListTag();
		List.of(v.x, v.y, v.z).forEach(d -> list.add(DoubleTag.valueOf(d)));
		return list;
	}

	private static Vec3 vector(ListTag list, Vec3 fallback) {
		return list.size() == 3 ? new Vec3(list.getDouble(0), list.getDouble(1), list.getDouble(2)) : fallback;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (level() != null && level().isClientSide) {
			if (SHAPE.equals(key)) {
				readShape(entityData.get(SHAPE));
			} else if (EDGE.equals(key)) {
				edge = entityData.get(EDGE);
			}
		}
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		readShape(tag);
		faction = tag.getString("faction");
		owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
		ownerName = tag.getString("ownerName");
		health = tag.contains("health") ? tag.getInt("health") : -1;
		edge = tag.getFloat("edge");
		edgeBefore = edge;
		powered = tag.getBoolean("powered");
		keepOpen = tag.getInt("keepOpen");
		entityData.set(EDGE, edge);
		entityData.set(MOVING, tag.getByte("moving"));
		share();
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		tag.merge(shape());
		tag.putString("faction", faction);
		if (owner != null) {
			tag.putUUID("owner", owner);
			tag.putString("ownerName", ownerName);
		}
		if (health >= 0) {
			tag.putInt("health", health);
		}
		tag.putFloat("edge", edge);
		tag.putBoolean("powered", powered);
		tag.putInt("keepOpen", keepOpen);
		tag.putByte("moving", entityData.get(MOVING));
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket() {
		return NetworkHooks.getEntitySpawningPacket(this);
	}

	/** Why a gate cannot stand there, as a translation key, or null. */
	@Nullable
	public static String problem(Level level, BlockPos first, BlockPos second) {
		BoundingBox box = BoundingBox.fromCorners(first, second);
		if (first.getX() != second.getX() && first.getZ() != second.getZ() || Math.max(box.getYSpan(), Math.max(box.getXSpan(), box.getZSpan())) > AWStructureConfig.GATE_SIZE.get()) {
			return "bad_corners";
		}
		List<BlockPos> blocked = new ArrayList<>();
		BlockPos.betweenClosedStream(box).filter(p -> !level.getBlockState(p).canBeReplaced()).findFirst().ifPresent(blocked::add);
		return blocked.isEmpty() ? null : "not_clear";
	}
}
