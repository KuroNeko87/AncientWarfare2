package net.shadowmage.ancientwarfare.structure.construction;

import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.structure.block.ColoredBlock;
import net.shadowmage.ancientwarfare.structure.block.FlagBlock;
import net.shadowmage.ancientwarfare.structure.building.BuildPlan;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.building.Materials;
import net.shadowmage.ancientwarfare.structure.building.Survey;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Works through a {@link BuildPlan} block by block. Everything it takes comes out of the containers beside it, and everything it does is done
 * in the name of the player who set it up, so claims and other protection apply. Nothing is taken for a block that already stands, which is why
 * going back a few steps after a crash costs nothing.
 */
public class ConstructionSiteBlockEntity extends BlockEntity {
	public enum Status {
		WORKING, PAUSED, MATERIALS, BLOCKED, PROTECTED, FAR, BROKEN
	}

	private static final int FREE_STEPS = 256;
	private static final int WAIT = 40;

	private GameProfile owner = new GameProfile(new UUID(0L, 0L), "[Construction]");
	private CompoundTag planTag = new CompoundTag();
	@Nullable
	private BuildPlan plan;
	private boolean paused;
	private boolean finished;
	private Status status = Status.WORKING;
	private Component detail = Component.empty();
	private int wait;

	public ConstructionSiteBlockEntity(BlockPos pos, BlockState state) {
		super(AWStructureRegistries.CONSTRUCTION_SITE_BE.get(), pos, state);
	}

	public void begin(Player player, BuildPlan plan) {
		owner = player.getGameProfile();
		this.plan = plan;
		planTag = plan.save();
		setChanged();
	}

	public boolean mayManage(Player player) {
		return player.hasPermissions(2) || level instanceof ServerLevel server && Access.mayCommand(server.getServer(), new Owner(owner.getId(), owner.getName()), player);
	}

	public boolean finished() {
		return finished;
	}

	public Status status() {
		return paused ? Status.PAUSED : status;
	}

	public void setPaused(boolean value) {
		paused = value;
		wait = 0;
		setChanged();
	}

	public boolean paused() {
		return paused;
	}

	public int percent() {
		return plan == null ? 0 : plan.percent();
	}

	public ItemStack plan() {
		ItemStack stack = new ItemStack(AWStructureRegistries.CONSTRUCTION_PLAN.get());
		String id = plan == null ? planTag.getString("building") : plan.building.id().toString();
		if (!id.isEmpty()) {
			stack.getOrCreateTag().putString("building", id);
		}
		return stack;
	}

	void tick() {
		if (paused || finished || --wait > 0) {
			return;
		}
		ServerLevel level = (ServerLevel) this.level;
		try {
			if (plan == null) {
				plan = planTag.contains("building") ? BuildPlan.load(level, planTag) : null;
				if (plan == null) {
					stop(Status.BROKEN, Component.literal(planTag.getString("building")), 1200);
					return;
				}
			}
			work(level);
		}
		catch (IOException | RuntimeException e) {
			AncientWarfareCore.LOG.error("Construction site at {} cannot go on", worldPosition.toShortString(), e);
			stop(Status.BROKEN, Component.literal(String.valueOf(e.getMessage())), 1200);
		}
	}

	private void stop(Status why, Component what, int ticks) {
		status = why;
		detail = what;
		wait = ticks;
	}

	/** Passes everything that is free or already there, then does one block that costs something or has to be dug away. */
	private void work(ServerLevel level) throws IOException {
		for (int i = 0; i < FREE_STEPS; i++) {
			BuildPlan.Cell cell = plan.peek(level);
			if (cell == null) {
				finish(level);
				return;
			}
			if (!level.isLoaded(cell.pos())) {
				stop(Status.FAR, Component.literal(cell.pos().toShortString()), WAIT);
				return;
			}
			BlockState there = level.getBlockState(cell.pos());
			List<ItemStack> cost = Materials.cost(cell.state());
			if (cost == null || there == cell.state() || there.isAir() && cell.state().isAir() || cell.pos().equals(worldPosition)) {
				next(level);
				continue;
			}
			FakePlayer worker = FakePlayerFactory.get(level, owner);
			worker.setPos(worldPosition.getX() + 0.5D, worldPosition.getY(), worldPosition.getZ() + 0.5D);
			if (!clear(level, cell.pos(), there, worker)) {
				return;
			}
			if (!cell.state().isAir()) {
				BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, cell.pos());
				List<ItemStack> missing = AWStructureConfig.SITE_FREE.get() ? List.of() : take(level, cost, true);
				if (!missing.isEmpty()) {
					stop(Status.MATERIALS, missing.get(0).getHoverName(), WAIT);
					return;
				}
				BuildPlan.set(level, new BuildPlan.Cell(cell.pos(), cell.state(), harmless(cell.state(), cell.nbt())));
				// Asked with the block in place, as for a player, because that is what protection mods expect.
				if (ForgeEventFactory.onBlockPlace(worker, before, Direction.UP)) {
					before.restore(true, false);
					stop(Status.PROTECTED, Component.literal(cell.pos().toShortString()), WAIT * 5);
					return;
				}
				if (!AWStructureConfig.SITE_FREE.get()) {
					take(level, cost, false);
				}
				level.playSound(null, cell.pos(), cell.state().getSoundType(level, cell.pos(), null).getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 1.0F);
			}
			next(level);
			stop(Status.WORKING, Component.empty(), AWStructureConfig.SITE_INTERVAL.get());
			setChanged();
			if (!cost.isEmpty()) {
				return;
			}
		}
	}

	private void next(ServerLevel level) {
		plan.advance();
		if (plan.pieceDone()) {
			plan.finishPiece(level, false);
		}
		setChanged();
	}

	/** @return true if the new block may go there now */
	private boolean clear(ServerLevel level, BlockPos pos, BlockState there, FakePlayer worker) {
		if (!level.mayInteract(worker, pos) || !Access.allows(level, pos, new Owner(owner.getId(), owner.getName()), Access.Action.CHANGE)) {
			stop(Status.PROTECTED, Component.literal(pos.toShortString()), WAIT * 5);
			return false;
		}
		if (there.isAir() || there.liquid()) {
			return true;
		}
		BlockEntity be = level.getBlockEntity(pos);
		boolean storage = be instanceof Container || be != null && be.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent();
		if (storage || there.getDestroySpeed(level, pos) < 0 || !there.canBeReplaced() && !AWStructureConfig.SITE_CLEARS.get()) {
			stop(Status.BLOCKED, Component.empty().append(there.getBlock().getName()).append(" " + pos.toShortString()), WAIT);
			return false;
		}
		BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(level, pos, there, worker);
		if (MinecraftForge.EVENT_BUS.post(event)) {
			stop(Status.PROTECTED, Component.literal(pos.toShortString()), WAIT * 5);
			return false;
		}
		ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
		if (!there.canBeReplaced() && (!there.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(there))) {
			Block.getDrops(there, level, pos, be, worker, tool).forEach(drop -> store(level, pos, drop));
		}
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
		return true;
	}

	/** What is dug up goes into the containers beside the site, and drops where there is no room. */
	private void store(ServerLevel level, BlockPos pos, ItemStack drop) {
		for (IItemHandler store : stores(level)) {
			drop = ItemHandlerHelper.insertItemStacked(store, drop, false);
		}
		if (!drop.isEmpty()) {
			Block.popResource(level, pos, drop);
		}
	}

	private List<IItemHandler> stores(ServerLevel level) {
		List<IItemHandler> out = new ArrayList<>();
		for (Direction side : Direction.values()) {
			BlockPos at = worldPosition.relative(side);
			BlockEntity be = level.isLoaded(at) ? level.getBlockEntity(at) : null;
			if (be != null) {
				be.getCapability(ForgeCapabilities.ITEM_HANDLER, side.getOpposite()).ifPresent(out::add);
			}
		}
		return out;
	}

	/** @return what is missing; nothing is taken unless everything is there */
	private List<ItemStack> take(ServerLevel level, List<ItemStack> cost, boolean simulate) {
		List<IItemHandler> stores = stores(level);
		List<ItemStack> missing = new ArrayList<>();
		for (ItemStack wanted : cost) {
			int left = wanted.getCount();
			for (IItemHandler store : stores) {
				for (int slot = 0; slot < store.getSlots() && left > 0; slot++) {
					if (store.getStackInSlot(slot).is(wanted.getItem()) && usable(store.getStackInSlot(slot))) {
						left -= store.extractItem(slot, left, simulate).getCount();
					}
				}
			}
			if (left > 0) {
				missing.add(wanted.copyWithCount(left));
			}
		}
		return missing;
	}

	/** A shulker box with things in it, or a named keepsake, is not building material. */
	private static boolean usable(ItemStack stack) {
		return !stack.hasTag() || !stack.getTag().contains("BlockEntityTag") || stack.getItem() instanceof net.minecraft.world.item.BannerItem;
	}

	/** Keeps what a block looks like, never what is in it: materials must not turn into treasure. */
	@Nullable
	private static CompoundTag harmless(BlockState state, @Nullable CompoundTag nbt) {
		Block block = state.getBlock();
		return block instanceof SignBlock || block instanceof AbstractBannerBlock || block instanceof AbstractSkullBlock || block instanceof ColoredBlock || block instanceof FlagBlock ? nbt : null;
	}

	private void finish(ServerLevel level) {
		finished = true;
		ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner.getId());
		if (player != null) {
			player.sendSystemMessage(Component.translatable("message.ancientwarfarestructure.job_done", plan.building.title()));
		}
		level.removeBlock(worldPosition, false);
	}

	public Component title() {
		return Component.literal(plan == null ? planTag.getString("building") : plan.building.title());
	}

	/** For the site's screen: what it is doing and what it still needs. */
	public List<Component> describe() {
		ServerLevel level = (ServerLevel) this.level;
		List<Component> out = new ArrayList<>();
		out.add(Component.translatable("gui.ancientwarfarestructure.site.status." + status().name().toLowerCase(java.util.Locale.ROOT), detail)
				.withStyle(status() == Status.WORKING ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
		if (plan == null) {
			return out;
		}
		try {
			Map<Item, Integer> needed = new LinkedHashMap<>(plan.remaining(level).items());
			Map<Item, Integer> stocked = new HashMap<>();
			for (IItemHandler store : stores(level)) {
				for (int i = 0; i < store.getSlots(); i++) {
					ItemStack s = store.getStackInSlot(i);
					if (!s.isEmpty() && usable(s)) {
						stocked.merge(s.getItem(), s.getCount(), Integer::sum);
					}
				}
			}
			if (AWStructureConfig.SITE_FREE.get()) {
				out.add(Component.translatable("gui.ancientwarfarestructure.site.free"));
				return out;
			}
			out.add(Component.translatable("gui.ancientwarfarestructure.site.needs"));
			needed.forEach((item, n) -> {
				int have = Math.min(n, stocked.getOrDefault(item, 0));
				out.add(Component.literal(have + "/" + n + " ").append(new ItemStack(item).getHoverName()).withStyle(have >= n ? ChatFormatting.GREEN : ChatFormatting.GRAY));
			});
		}
		catch (IOException | RuntimeException e) {
			out.add(Component.literal(String.valueOf(e.getMessage())).withStyle(ChatFormatting.RED));
		}
		return out;
	}

	/** What a player should read before starting: problems, what is left out, and the price. */
	public static List<Component> describe(Survey survey) {
		List<Component> out = new ArrayList<>();
		out.add(Component.translatable("message.ancientwarfarestructure.previewing", survey.building().title(), survey.size().getX() + "x" + survey.size().getY() + "x" + survey.size().getZ()));
		String refusal = survey.refusal();
		if (refusal != null) {
			out.add(Component.translatable("message.ancientwarfarestructure.refused." + refusal, survey.report().count(net.shadowmage.ancientwarfare.core.replace.Replacements.Status.UNRESOLVED)).withStyle(ChatFormatting.RED));
		}
		survey.materials().unknown().forEach((block, n) -> out.add(Component.translatable("gui.ancientwarfarestructure.site.left_out", n, name(block)).withStyle(ChatFormatting.YELLOW)));
		out.addAll(survey.report().missing());
		out.add(Component.translatable("gui.ancientwarfarestructure.site.needs"));
		survey.materials().items().forEach((item, n) -> out.add(Component.literal(n + " ").append(new ItemStack(item).getHoverName()).withStyle(ChatFormatting.GRAY)));
		return out;
	}

	private static Component name(String block) {
		return BuiltInRegistries.BLOCK.get(new ResourceLocation(block)).getName();
	}

	/** Moves the building away from the site until the site and the chests around it are outside. */
	public static Spot spot(ServerLevel level, BuildingDefinition building, BlockPos site, Direction look, net.minecraft.world.level.block.Mirror mirror) throws IOException {
		var size = Buildings.fullSize(level.getServer(), building);
		for (int away = 3; ; away++) {
			Spot spot = Spot.facing(building, site.relative(look, away), look, mirror);
			if (!net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.box(building, size, spot).inflatedBy(2).isInside(site)) {
				return spot;
			}
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.put("plan", plan == null ? planTag : plan.save());
		tag.put("owner", NbtUtils.writeGameProfile(new CompoundTag(), owner));
		tag.putBoolean("paused", paused);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		planTag = tag.getCompound("plan");
		plan = null;
		if (tag.contains("owner", Tag.TAG_COMPOUND)) {
			GameProfile read = NbtUtils.readGameProfile(tag.getCompound("owner"));
			owner = read == null ? owner : read;
		}
		paused = tag.getBoolean("paused");
	}
}
