package net.shadowmage.ancientwarfare.automation.site;

import net.shadowmage.ancientwarfare.core.api.TorqueTile;
import java.util.function.Consumer;
import net.shadowmage.ancientwarfare.core.api.Glance;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import java.util.HashSet;
import net.shadowmage.ancientwarfare.automation.chunk.KeptChunks;
import net.minecraft.world.level.ChunkPos;
import java.util.Iterator;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.SpecialPlantable;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgradeItem;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.api.IWorkSite;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * What all work sites share: energy that workers bring, an area, storage, upgrades. It acts for its owner; every block it changes is asked about,
 * because the area may reach into somebody else's land. It loads no chunks to look at its area.
 */
public abstract class WorkSiteBlockEntity extends BlockEntity implements IWorkSite, TorqueTile, MenuProvider, Glance {
	/** Fields are counted in rows of this length, whatever size the area has. */
	public static final int ROW = 16;
	private static final int PAUSE = 20;
	/** What a site takes from a machine at once. */
	private static final double TORQUE_AT_ONCE = 32.0D;

	/** Does one thing. @see #next() */
	public interface Action {
		/** @return false if nothing came of it; then nothing is paid and the site waits a moment */
		boolean run(ServerLevel level);
	}

	/**
	 * One thing to do. A site says only how much work it is; what that costs is worked out in one place for all sites, {@link WorkEnergy}.
	 *
	 * @param share of the ordinary cost, which is what a worker without experience brings at once
	 * @param large if it may cost more than a site stores: the place it is about. It is paid for in parts, and done when all is paid
	 */
	public record Job(double share, Action action, @Nullable BlockPos large) {
		public Job(double share, Action action) {
			this(share, action, null);
		}
	}

	public final ItemStackHandler main = new Part(27) {};
	public final ItemStackHandler plants = new Part(3) {
		@Override
		public boolean isItemValid(int slot, ItemStack stack) {
			return isPlant(stack);
		}
	};
	public final ItemStackHandler tools = new Part(3) {
		@Override
		public boolean isItemValid(int slot, ItemStack stack) {
			return isTool(stack);
		}
	};
	/** Something the owner can set about a kind of site: a number, or yes and no as 1 and 0. */
	public record Setting(String key, int value, boolean counted) {}

	private final Map<Store.Side, Store> sides = new EnumMap<>(Store.Side.class);
	private final Set<SiteUpgrade> upgrades = EnumSet.noneOf(SiteUpgrade.class);
	private final Queue<BlockPos> toLookAt = new ArrayDeque<>();
	/** Fields that are not worked, counted from the corner of the area. */
	private final BitSet off = new BitSet(ROW * ROW);
	@Nullable
	private Owner owner;
	private double energy;
	@Nullable
	private BlockPos paidFor;
	private double paid;
	private double toPay;
	@Nullable
	private BlockPos min;
	@Nullable
	private BlockPos max;
	private final KeptChunks kept = new KeptChunks();
	private int wait = PAUSE;
	private int activeCheck;

	private class Part extends ItemStackHandler {
		Part(int size) {
			super(size);
		}

		@Override
		protected void onContentsChanged(int slot) {
			setChanged();
		}

		@Override
		public void deserializeNBT(HolderLookup.Provider registries, CompoundTag tag) {
			if (tag.getInt("Size") == getSlots()) {
				super.deserializeNBT(registries, tag);
			}
		}
	}

	protected WorkSiteBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
		Arrays.stream(Store.Side.values()).forEach(s -> sides.put(s, Store.NONE));
		sides.put(Store.Side.BOTTOM, Store.MAIN);
		sides.put(Store.Side.FRONT, uses(Store.PLANTS) ? Store.PLANTS : Store.NONE);
		sides.put(Store.Side.TOP, uses(Store.TOOLS) ? Store.TOOLS : Store.NONE);
	}

	// ---- what a kind of site decides

	/** What to do now, the most important first; null if there is nothing. */
	@Nullable
	protected abstract Job next();

	/** Looks at one field of the area and notes what there is to do. */
	protected void look(ServerLevel level, BlockPos field) {}

	/** Finds out what there is to do, each tick a little: by default one field after the other. */
	protected void watch(ServerLevel level) {
		if (toLookAt.isEmpty()) {
			for (BlockPos p : BlockPos.betweenClosed(min, max)) {
				if (isField(p)) {
					toLookAt.add(p.immutable());
				}
			}
		}
		BlockPos field = toLookAt.poll();
		if (field != null && level.isLoaded(field)) {
			look(level, field);
		}
	}

	/** Whether it works on some land around it. */
	public boolean hasArea() {
		return true;
	}

	/** Whether single fields can be left out. */
	public boolean hasFields() {
		return true;
	}

	/** Lowest and highest layer of the area, seen from the site. */
	protected int lowest() {
		return 0;
	}

	protected int highest() {
		return 0;
	}

	/** Whether this kind of site has that part of the storage. The answer never changes; it is asked before the site is complete. */
	public boolean uses(Store store) {
		return true;
	}

	/** How often things that lie in the area are picked up, in ticks; 0 for never. */
	protected int gatherEvery() {
		return 20;
	}

	protected boolean gathers(ItemStack stack) {
		return true;
	}

	/** A number that the window shows in words, sent as long as it is open. */
	protected int status() {
		return 0;
	}

	/** @return null if there is nothing to say */
	@Nullable
	public Component describe(int status) {
		return null;
	}

	/** Chunks that stay loaded, by an upgrade. */
	protected Set<ChunkPos> chunksToKeep() {
		Set<ChunkPos> all = new HashSet<>();
		if (upgrades.contains(SiteUpgrade.BASIC_CHUNK_LOADER)) {
			all.add(new ChunkPos(worldPosition));
			if (min != null) {
				ChunkPos.rangeClosed(new ChunkPos(min), new ChunkPos(max)).forEach(all::add);
			}
		}
		return all;
	}

	public List<Setting> settings() {
		return List.of();
	}

	/** One more or less, or yes and no. */
	protected void set(int setting, boolean up) {}

	/** What this kind of site saves besides, known to the client too. */
	protected void writeOwn(CompoundTag tag) {}

	protected void readOwn(CompoundTag tag) {}

	/** The area or its fields have changed: forget what is no longer in it. */
	protected abstract void areaChanged();

	protected abstract boolean isPlant(ItemStack stack);

	protected abstract boolean isTool(ItemStack stack);

	protected Set<SiteUpgrade> possibleUpgrades() {
		return EnumSet.of(SiteUpgrade.SIZE_MEDIUM, SiteUpgrade.SIZE_LARGE, SiteUpgrade.ENCHANTED_TOOLS_1, SiteUpgrade.ENCHANTED_TOOLS_2, SiteUpgrade.TOOL_QUALITY_1, SiteUpgrade.TOOL_QUALITY_2, SiteUpgrade.TOOL_QUALITY_3, SiteUpgrade.BASIC_CHUNK_LOADER);
	}

	// ---- the work

	void tick() {
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		if (level.getGameTime() % 20 == 0) {
			kept.keep(server, worldPosition, chunksToKeep());
		}
		if (stopped()) {
			return;
		}
		if (wait > 0) {
			wait--;
		} else {
			if (--activeCheck < 0) {
				activeCheck = 60;
				boolean active = energy > 0.0D;
				if (getBlockState().getValue(WorkSiteBlock.ACTIVE) != active) {
					server.setBlock(worldPosition, getBlockState().setValue(WorkSiteBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
				}
			}
			Job job = owner == null ? null : next();
			double cost = job == null ? 0.0D : WorkEnergy.cost(upgrades, job.share); // once, so that what is asked for is what is paid
			if (job != null && job.large != null) {
				payInParts(server, job, cost);
			} else if (job != null && cost <= energy) {
				if (job.action.run(server)) {
					energy = Math.max(0.0D, energy - cost);
					setChanged();
				} else {
					wait = PAUSE;
				}
			}
		}
		if (min == null || owner == null) {
			return;
		}
		watch(server);
		if (gatherEvery() > 0 && level.getGameTime() % gatherEvery() == 0) {
			gather(server);
		}
	}

	private void payInParts(ServerLevel level, Job job, double cost) {
		if (!job.large.equals(paidFor)) {
			giveBack();
			paidFor = job.large;
		}
		double part = Math.min(energy, cost - paid);
		if (part > 0.0D) {
			paid += part;
			energy -= part;
			setChanged();
		}
		toPay = cost;
		if (paid >= cost - 0.001D) {
			if (job.action.run(level)) {
				paid = 0.0D;
				paidFor = null;
				toPay = 0.0D;
				setChanged();
			} else {
				wait = PAUSE; // what is paid stays paid
			}
		}
	}

	/** What was paid for something that is not done after all, as far as the site can store it. */
	private void giveBack() {
		energy = Math.min(most(), energy + paid);
		paid = 0.0D;
		paidFor = null;
		toPay = 0.0D;
	}

	/** How much of a large job is paid, in percent, or -1. */
	protected final int paidPercent() {
		return paidFor == null || !(toPay > 0.0D) ? -1 : (int) Math.min(99.0D, 100.0D * paid / toPay);
	}

	private boolean stopped() {
		return level.getDirectSignalTo(worldPosition) != 0;
	}

	/** What lies in the area goes into the storage as far as there is room. */
	private void gather(ServerLevel level) {
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(min, max), ItemEntity::isAlive)) {
			if (gathers(item.getItem()) && may(item.blockPosition())) {
				ItemStack left = put(item.getItem().copy(), plants, main);
				if (left.isEmpty()) {
					item.discard();
				} else if (left.getCount() != item.getItem().getCount()) {
					item.setItem(left);
				}
			}
		}
	}

	/** Whether the owner may change the block there, by all who protect land. */
	protected final boolean may(BlockPos pos) {
		return level instanceof ServerLevel server && Access.allows(server, pos, owner, Access.Action.CHANGE);
	}

	/** Somebody for the parts of the game that want a player. */
	protected final FakePlayer hand(ServerLevel level) {
		return FakePlayerFactory.get(level, owner == null || owner.name().isEmpty() ? new GameProfile(net.minecraft.Util.NIL_UUID, "[AncientWarfare]") : new GameProfile(owner.id(), owner.name()));
	}

	/** What the block gives, with the site's tools. */
	protected final List<ItemStack> drops(ServerLevel level, BlockPos pos, BlockState state) {
		return drops(level, pos, state, tool(level, Items.DIAMOND_HOE));
	}

	/** With as much Fortune as the upgrades give. */
	protected final ItemStack tool(ServerLevel level, Item kind) {
		ItemStack tool = new ItemStack(kind);
		int fortune = SiteUpgrade.fortune(upgrades);
		if (fortune > 0) {
			tool.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.FORTUNE), fortune);
		}
		return tool;
	}

	protected static List<ItemStack> drops(ServerLevel level, BlockPos pos, BlockState state, ItemStack tool) {
		return new ArrayList<>(Block.getDrops(state, level, pos, level.getBlockEntity(pos), null, tool));
	}

	/** Neither those who protect land nor other mods object to breaking it. */
	protected final boolean agreed(ServerLevel level, BlockPos pos, BlockState state) {
		return may(pos) && !(AWAutomationConfig.BREAK_EVENTS.get() && CommonHooks.fireBlockBreak(level, GameType.SURVIVAL, hand(level), pos, state).isCanceled());
	}

	/** Takes the block away without drops, if nobody objects. */
	protected final boolean take(ServerLevel level, BlockPos pos, BlockState state) {
		if (!agreed(level, pos, state)) {
			return false;
		}
		level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
		return level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), Block.UPDATE_ALL);
	}

	/** Whether all of it fits, plants first into their own places. */
	protected final boolean fits(List<ItemStack> stacks) {
		ItemStackHandler p = copy(plants);
		ItemStackHandler m = copy(main);
		return stacks.stream().allMatch(s -> put(s.copy(), p, m).isEmpty());
	}

	protected final void store(ServerLevel level, BlockPos at, List<ItemStack> stacks) {
		for (ItemStack s : stacks) {
			Containers.dropItemStack(level, at.getX(), at.getY(), at.getZ(), put(s, plants, main));
		}
	}

	protected static int find(net.neoforged.neoforge.items.ItemStackHandler in, java.util.function.Predicate<ItemStack> what) {
		for (int i = 0; i < in.getSlots(); i++) {
			if (!in.getStackInSlot(i).isEmpty() && what.test(in.getStackInSlot(i))) {
				return i;
			}
		}
		return -1;
	}

	protected static BlockPos first(Set<BlockPos> from) {
		Iterator<BlockPos> it = from.iterator();
		BlockPos pos = it.next();
		it.remove();
		return pos;
	}

	protected static boolean isFertilizer(ItemStack stack) {
		return stack.is(Items.BONE_MEAL) || stack.is(Tags.Items.FERTILIZERS);
	}

	protected static boolean isFree(BlockState state) {
		return state.canBeReplaced() && state.getFluidState().isEmpty();
	}

	/** A place for things of which it is not known before how many there will be. */
	protected final boolean hasRoom() {
		return java.util.stream.IntStream.range(0, main.getSlots()).anyMatch(i -> main.getStackInSlot(i).isEmpty());
	}

	/** Plants one of them, if it grows at this time of the year. */
	protected final boolean put(ServerLevel level, BlockPos pos, ItemStack stack) {
		return put(level, pos, stack, false);
	}

	/** @param inWater for what grows with its foot in a water source; everything else needs a place without */
	protected final boolean put(ServerLevel level, BlockPos pos, ItemStack stack, boolean inWater) {
		if (!(inWater ? isWater(level, pos) : isFree(level.getBlockState(pos))) || !may(pos)) {
			return false;
		}
		if (stack.getItem() instanceof SpecialPlantable special) {
			if (!special.canPlacePlantAtPosition(stack, level, pos, Direction.DOWN)) {
				return false;
			}
			special.spawnPlantAtPosition(stack, level, pos, Direction.DOWN);
			stack.shrink(1);
			return true;
		}
		if (!(stack.getItem() instanceof BlockItem item)) {
			return false; // tags also name things that only their own mod can plant
		}
		BlockState state = item.getBlock().defaultBlockState();
		if (!Seasons.mayPlant(level, pos, state)) {
			return false;
		}
		if (!state.canSurvive(level, pos) || !level.isUnobstructed(state, pos, CollisionContext.empty()) || !level.setBlock(pos, state, Block.UPDATE_ALL)) {
			return false;
		}
		state.getBlock().setPlacedBy(level, pos, state, null, stack);
		level.playSound(null, pos, state.getSoundType(level, pos, null).getPlaceSound(), SoundSource.BLOCKS, 0.7F, 0.8F);
		level.gameEvent(null, GameEvent.BLOCK_PLACE, pos);
		stack.shrink(1);
		return true;
	}

	protected static boolean isWater(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).is(Blocks.WATER) && level.getFluidState(pos).isSource() && level.getBlockState(pos.above()).isAir();
	}

	/** Uses one bone meal there. */
	protected final boolean boneMeal(ServerLevel level, BlockPos pos) {
		int slot = find(tools, WorkSiteBlockEntity::isFertilizer);
		if (slot < 0 || !may(pos) || !Seasons.mayFertilize(level, pos, level.getBlockState(pos))) {
			return false;
		}
		ItemStack stack = tools.getStackInSlot(slot).copy();
		if (!BoneMealItem.applyBonemeal(stack, level, pos, hand(level))) {
			return false;
		}
		tools.setStackInSlot(slot, stack);
		level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 15);
		return true;
	}

	private static ItemStackHandler copy(ItemStackHandler from) {
		ItemStackHandler to = new ItemStackHandler(from.getSlots());
		for (int i = 0; i < from.getSlots(); i++) {
			to.setStackInSlot(i, from.getStackInSlot(i).copy());
		}
		return to;
	}

	private ItemStack put(ItemStack stack, IItemHandler plants, IItemHandler main) {
		ItemStack left = isPlant(stack) ? net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(plants, stack, false) : stack;
		return net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(main, left, false);
	}

	// ---- energy

	/** As in 1.12.2 this asks only whether energy is wanted, not whether anything grows. */
	@Override
	public boolean hasWork() {
		return level != null && energy < most() && !stopped();
	}

	private static double most() {
		return AWCoreConfig.ENERGY_PER_WORK_UNIT.get() * 3.0D;
	}

	public double energy() {
		return energy;
	}

	@Override
	public void addEnergyFromPlayer(Player player) {
		if (mayUse(player)) {
			addEnergyFromWorker(1.0D);
		}
	}

	@Override
	public void addEnergyFromWorker(double effectiveness) {
		energy = Math.clamp(energy + AWCoreConfig.ENERGY_PER_WORK_UNIT.get() * effectiveness, 0.0D, most());
		setChanged();
	}

	/** Machines may drive a site from any side, also while a redstone signal stops it. */
	@Override
	public boolean takesTorque(Direction side) {
		return true;
	}

	@Override
	public boolean givesTorque(Direction side) {
		return false;
	}

	@Override
	public double torqueRoom(Direction side) {
		return Math.clamp(most() - energy, 0.0D, TORQUE_AT_ONCE);
	}

	@Override
	public double addTorque(Direction side, double amount) {
		double taken = amount > 0.0D ? Math.min(torqueRoom(side), amount) : 0.0D;
		if (taken > 0.0D) {
			energy += taken;
			setChanged();
		}
		return taken;
	}

	@Override
	public double torqueStored(Direction side) {
		return energy;
	}

	@Override
	public double mostTorque(Direction side) {
		return most();
	}

	public Set<ChunkPos> keptChunks() {
		return kept.held();
	}

	// ---- whose it is

	@Nullable
	@Override
	public Owner owner() {
		return owner;
	}

	/** Placed by somebody who looked that way. The first area is that of 1.12.2: seven wide, four deep. */
	public void begin(Owner owner, Direction ahead) {
		this.owner = owner;
		if (!hasArea()) {
			tell();
			return;
		}
		BlockPos a = worldPosition.relative(ahead).relative(ahead.getCounterClockWise(), 2);
		BlockPos b = worldPosition.relative(ahead, 4).relative(ahead.getClockWise(), 4);
		setArea(a, b);
	}

	public boolean mayUse(Player player) {
		return level instanceof ServerLevel server && Access.mayCommand(server.getServer(), owner, player);
	}

	public Component refusal() {
		return Component.translatable("message.ancientwarfareautomation.not_yours", getBlockState().getBlock().getName(), owner == null ? "" : owner.name());
	}

	// ---- the area

	@Nullable
	public BlockPos min() {
		return min;
	}

	@Nullable
	public BlockPos max() {
		return max;
	}

	public int widest() {
		return upgrades.contains(SiteUpgrade.SIZE_LARGE) ? 16 : upgrades.contains(SiteUpgrade.SIZE_MEDIUM) ? 9 : 5;
	}

	private void setArea(BlockPos a, BlockPos b) {
		min = BlockPos.min(a, b).atY(worldPosition.getY() + lowest());
		max = BlockPos.max(a, b).atY(worldPosition.getY() + highest());
		toLookAt.clear();
		areaChanged();
		tell();
	}

	/** It has to touch the site and must not cover it. */
	private boolean fitsHere(BlockPos a, BlockPos b) {
		int x = worldPosition.getX();
		int z = worldPosition.getZ();
		boolean touches = a.getX() <= x + 1 && b.getX() >= x - 1 && a.getZ() <= z + 1 && b.getZ() >= z - 1;
		boolean covers = a.getX() <= x && b.getX() >= x && a.getZ() <= z && b.getZ() >= z;
		return touches && !covers && a.getX() <= b.getX() && a.getZ() <= b.getZ();
	}

	/** One block that way, if it still touches the site. */
	public void move(Direction to) {
		if (min != null && to.getAxis().isHorizontal() && fitsHere(min.relative(to), max.relative(to))) {
			setArea(min.relative(to), max.relative(to));
		}
	}

	/** Larger or smaller along one axis, on the side away from the site. */
	public void resize(Direction.Axis axis, boolean larger) {
		if (min == null || !axis.isHorizontal()) {
			return;
		}
		int size = max.get(axis) - min.get(axis) + 1;
		if (larger ? size >= widest() : size <= 1) {
			return;
		}
		Direction down = Direction.get(Direction.AxisDirection.NEGATIVE, axis);
		boolean atMin = min.get(axis) < worldPosition.get(axis);
		BlockPos a = atMin ? min.relative(down, larger ? 1 : -1) : min;
		BlockPos b = atMin ? max : max.relative(down, larger ? -1 : 1);
		if (fitsHere(a, b)) {
			setArea(a, b);
		}
	}

	/** Counted from the corner of the area, in rows of {@link #ROW}. */
	public boolean isOn(int field) {
		return !off.get(field);
	}

	public void turnField(int field) {
		if (hasFields() && field >= 0 && field < ROW * ROW) {
			off.flip(field);
			toLookAt.clear();
			areaChanged();
			tell();
		}
	}

	/** In the area and switched on. */
	protected final boolean isField(BlockPos p) {
		return min != null && p.getX() >= min.getX() && p.getX() <= max.getX() && p.getZ() >= min.getZ() && p.getZ() <= max.getZ() && isOn((p.getZ() - min.getZ()) * ROW + p.getX() - min.getX());
	}

	// ---- upgrades

	public Set<SiteUpgrade> upgrades() {
		return upgrades;
	}

	/** Lesser ones that it replaces come out. @return false if it is of no use here */
	public boolean improve(SiteUpgrade upgrade) {
		if (!possibleUpgrades().contains(upgrade) || upgrades.contains(upgrade) || upgrades.stream().anyMatch(u -> u.beats(upgrade))) {
			return false;
		}
		for (SiteUpgrade old : List.copyOf(upgrades)) {
			if (upgrade.beats(old)) {
				upgrades.remove(old);
				spill(SiteUpgradeItem.of(old));
			}
		}
		upgrades.add(upgrade);
		areaChanged();
		tell();
		return true;
	}

	// ---- sides

	public Store store(Store.Side side) {
		return sides.get(side);
	}

	public void nextStore(Store.Side side) {
		Store next = sides.get(side);
		do {
			next = Store.values()[(next.ordinal() + 1) % Store.values().length];
		} while (next != Store.NONE && !uses(next));
		sides.put(side, next);
		if (level != null) {
			level.invalidateCapabilities(worldPosition);
		}
		tell();
	}

	/** For hoppers and pipes. */
	@Nullable
	public IItemHandler through(@Nullable Direction side) {
		return side == null ? null : switch (sides.get(Store.Side.of(getBlockState().getValue(WorkSiteBlock.FACING), side))) {
			case NONE -> null;
			case MAIN -> main;
			case PLANTS -> plants;
			case TOOLS -> tools;
		};
	}

	@Override
	public void setBlockState(BlockState state) {
		boolean turned = getBlockState().getValue(WorkSiteBlock.FACING) != state.getValue(WorkSiteBlock.FACING);
		super.setBlockState(state);
		if (turned && level != null) {
			level.invalidateCapabilities(worldPosition);
		}
	}

	public final void adjust(int setting, boolean up) {
		if (setting >= 0 && setting < settings().size()) {
			set(setting, up);
			tell();
		}
	}

	protected final void spill(ItemStack stack) {
		if (level != null && !stack.isEmpty()) {
			Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
		}
	}

	/** Everything comes out once. */
	protected void spill() {
		if (level instanceof ServerLevel server) {
			kept.letGo(server, worldPosition);
		}
		for (ItemStackHandler part : List.of(main, plants, tools)) {
			for (int i = 0; i < part.getSlots(); i++) {
				ItemStack stack = part.getStackInSlot(i);
				part.setStackInSlot(i, ItemStack.EMPTY);
				spill(stack);
			}
		}
		upgrades.forEach(u -> spill(SiteUpgradeItem.of(u)));
		upgrades.clear();
	}

	// ---- window, saving, sending

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new WorkSiteMenu(id, inventory, this);
	}

	private void tell() {
		setChanged();
		if (level != null && !level.isClientSide) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/** What the client knows too. The area is stored as distances from the block, so that it is right wherever a building is placed. */
	private void writeShown(CompoundTag tag) {
		Owner.write(tag, owner);
		tag.putIntArray("upgrades", upgrades.stream().mapToInt(Enum::ordinal).toArray());
		if (min != null) {
			BlockPos a = min.subtract(worldPosition);
			BlockPos b = max.subtract(worldPosition);
			tag.putIntArray("area", new int[] {a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ()});
		}
		tag.putLongArray("fieldsOff", off.toLongArray());
		tag.putIntArray("sides", sides.values().stream().mapToInt(Enum::ordinal).toArray());
		writeOwn(tag);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		writeShown(tag);
		kept.save(tag);
		tag.putDouble("storedEnergy", energy);
		if (paidFor != null) {
			BlockPos p = paidFor.subtract(worldPosition);
			tag.putIntArray("paidFor", new int[] {p.getX(), p.getY(), p.getZ()});
			tag.putDouble("paid", paid);
			tag.putDouble("toPay", toPay);
		}
		tag.put("mainInventory", main.serializeNBT(registries));
		tag.put("plantableInventory", plants.serializeNBT(registries));
		tag.put("miscInventory", tools.serializeNBT(registries));
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		owner = Owner.read(tag);
		upgrades.clear();
		for (int i : tag.getIntArray("upgrades")) {
			if (i >= 0 && i < SiteUpgrade.values().length) {
				upgrades.add(SiteUpgrade.values()[i]);
			}
		}
		int[] a = tag.getIntArray("area");
		boolean there = a.length == 6 && Arrays.stream(a).allMatch(i -> Math.abs(i) <= 4096);
		min = there ? worldPosition.offset(a[0], a[1], a[2]) : null;
		max = there ? worldPosition.offset(a[3], a[4], a[5]) : null;
		off.clear();
		off.or(BitSet.valueOf(tag.getLongArray("fieldsOff")));
		int[] s = tag.getIntArray("sides");
		if (s.length == Store.Side.values().length && Arrays.stream(s).allMatch(i -> i >= 0 && i < Store.values().length)) {
			for (Store.Side side : Store.Side.values()) {
				sides.put(side, Store.values()[s[side.ordinal()]]);
			}
		}
		readOwn(tag);
		kept.load(tag);
		energy = Math.max(0.0D, tag.getDouble("storedEnergy"));
		int[] p = tag.getIntArray("paidFor");
		paidFor = p.length == 3 ? worldPosition.offset(p[0], p[1], p[2]) : null;
		paid = paidFor == null ? 0.0D : Math.max(0.0D, tag.getDouble("paid"));
		toPay = paidFor == null ? 0.0D : Math.max(0.0D, tag.getDouble("toPay"));
		main.deserializeNBT(registries, tag.getCompound("mainInventory"));
		plants.deserializeNBT(registries, tag.getCompound("plantableInventory"));
		tools.deserializeNBT(registries, tag.getCompound("miscInventory"));
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = super.getUpdateTag(registries);
		writeShown(tag);
		return tag;
	}

	@Nullable
	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public void glance(Player who, Consumer<Component> say) {
		Glance.owner(this, say);
		if (mayUse(who)) {
			say.accept(Glance.line("energy", Math.round(energy), Math.round(most())));
			Component doing = describe(status());
			if (stopped()) {
				say.accept(Glance.line("stopped"));
			} else if (doing != null) {
				say.accept(doing);
			}
		}
	}
}
