package net.shadowmage.ancientwarfare.npc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.shadowmage.ancientwarfare.npc.entity.Food;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Commands from afar. A click on one of your people adds them to the group or removes them; a click on anything else gives the group the chosen
 * command there. With sneaking, a click on your own people counts as "anything else", to have somebody guarded. The server looks for itself where the
 * player points, so there is nothing a client could claim.
 */
public class CommandBatonItem extends SwordItem {
	public static final double RANGE = 120.0D;
	public static final int MAX_GROUP = 64;
	private static final String MODE = "mode";
	private static final String GROUP = "group";

	public enum Mode {
		CLEAR, ATTACK, MOVE, SET_HOME, CLEAR_HOME, SET_UPKEEP, CLEAR_UPKEEP;

		public Component text() {
			return Component.translatable("baton.ancientwarfarenpc." + name().toLowerCase(java.util.Locale.ROOT));
		}

		/** Whether it matters where the player points. */
		boolean aimed() {
			return this == ATTACK || this == MOVE || this == SET_HOME || this == SET_UPKEEP;
		}
	}

	public CommandBatonItem(Tier tier, Properties properties) {
		super(tier, 3, -2.3F, properties);
	}

	public static Mode mode(ItemStack stack) {
		int i = stack.hasTag() ? stack.getTag().getInt(MODE) : Mode.MOVE.ordinal();
		return i >= 0 && i < Mode.values().length ? Mode.values()[i] : Mode.MOVE;
	}

	public static void turn(ServerPlayer player, ItemStack stack, int by) {
		Mode mode = Mode.values()[Math.floorMod(mode(stack).ordinal() + Integer.signum(by), Mode.values().length)];
		setMode(stack, mode);
		player.displayClientMessage(mode.text(), true);
	}

	public static void setMode(ItemStack stack, Mode mode) {
		stack.getOrCreateTag().putInt(MODE, mode.ordinal());
	}

	public static List<UUID> group(ItemStack stack) {
		List<UUID> ids = new ArrayList<>();
		if (stack.hasTag()) {
			for (Tag t : stack.getTag().getList(GROUP, Tag.TAG_INT_ARRAY)) {
				ids.add(NbtUtils.loadUUID(t));
			}
		}
		return ids;
	}

	private static void setGroup(ItemStack stack, List<UUID> ids) {
		ListTag list = new ListTag();
		ids.forEach(id -> list.add(NbtUtils.createUUID(id)));
		stack.getOrCreateTag().put(GROUP, list);
	}

	/** Those of the group who are here, alive and still listen to this player. */
	private static List<HiredNpc> present(ServerPlayer player, ItemStack stack) {
		List<HiredNpc> out = new ArrayList<>();
		for (UUID id : group(stack)) {
			if (player.serverLevel().getEntity(id) instanceof HiredNpc npc && npc.isAlive() && npc.mayCommand(player)) {
				out.add(npc);
			}
		}
		return out;
	}

	private static HitResult look(Player player) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1.0F).scale(RANGE));
		BlockHitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
		EntityHitResult entity = ProjectileUtil.getEntityHitResult(player.level(), player, eye, stop, player.getBoundingBox().expandTowards(stop.subtract(eye)).inflate(1.0D),
				e -> e instanceof LivingEntity && !e.isSpectator() && e.isPickable() && e != player.getVehicle(), 0.3F);
		return entity != null ? entity : block;
	}

	/** One click, wherever it came from. */
	public static void point(ServerPlayer player, ItemStack stack, HitResult at) {
		Entity target = at instanceof EntityHitResult hit ? hit.getEntity() : null;
		if (target instanceof HiredNpc npc && !player.isSecondaryUseActive()) {
			if (!npc.mayCommand(player)) {
				player.displayClientMessage(npc.refusal(), true);
				return;
			}
			List<UUID> group = new ArrayList<>(present(player, stack).stream().map(Entity::getUUID).toList());
			boolean added = !group.remove(npc.getUUID());
			if (added && group.size() >= MAX_GROUP) {
				player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.group_full", MAX_GROUP), true);
				return;
			}
			if (added) {
				group.add(npc.getUUID());
			}
			setGroup(stack, group);
			player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.group_" + (added ? "added" : "removed"), npc.getDisplayName(), group.size()), true);
			return;
		}
		BlockPos pos = target == null && at instanceof BlockHitResult hit && at.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
		command(player, stack, mode(stack), pos, target instanceof LivingEntity living ? living : null);
	}

	private static void command(ServerPlayer player, ItemStack stack, Mode mode, @Nullable BlockPos pos, @Nullable LivingEntity target) {
		List<HiredNpc> group = present(player, stack);
		String problem = group.isEmpty() ? "group_empty" : mode.aimed() && pos == null && target == null ? "points_nowhere"
				: (mode == Mode.SET_HOME || mode == Mode.SET_UPKEEP) && pos == null ? "needs_block" : mode == Mode.SET_UPKEEP && !Food.isLarder((ServerLevel) player.level(), pos) ? "no_larder" : null;
		if (problem != null) {
			player.displayClientMessage(Component.translatable("message.ancientwarfarenpc." + problem, pos == null ? "" : pos.toShortString()), true);
			return;
		}
		BlockPos goal = pos == null || mode == Mode.SET_UPKEEP ? pos : pos.above();
		group.forEach(npc -> npc.obey(mode, goal, target));
		player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.commanded", mode.text(), group.size()), true);
	}

	@Override
	public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
		if (context.getPlayer() instanceof ServerPlayer player) {
			point(player, stack, new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside()));
		}
		return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player instanceof ServerPlayer server) {
			point(server, stack, look(player));
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	/** The mode and the group change often; the hand should not bob each time. */
	@Override
	public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack now, boolean slotChanged) {
		return slotChanged || old.getItem() != now.getItem();
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.baton.mode", mode(stack).text(), group(stack).size()).withStyle(ChatFormatting.GRAY));
		for (int i = 1; i <= 3; i++) {
			tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.baton." + i).withStyle(ChatFormatting.DARK_GRAY));
		}
	}
}
