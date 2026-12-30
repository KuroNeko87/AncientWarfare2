package net.shadowmage.ancientwarfare.npc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.shadowmage.ancientwarfare.npc.client.NpcScreens;
import net.shadowmage.ancientwarfare.npc.entity.Food;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Written orders: a click on a block writes it down, a click into the air opens the paper, with sneaking it is wiped clean. */
public class OrderItem extends Item {
	/** Which things can be written on it. */
	public enum Kind { PATROL, UPKEEP }

	/** Changes from the screen, one at a time; the server knows what is on the paper. */
	public enum Change { UP, DOWN, REMOVE, SIDE, LONGER, SHORTER }

	public final Kind kind;

	public OrderItem(Kind kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	/** Before the block hears of the click, so that a chest can be written down without opening. */
	@Override
	public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		if (context.getLevel() instanceof ServerLevel level) {
			BlockPos pos = context.getClickedPos();
			String said;
			if (kind == Kind.PATROL) {
				said = Orders.addPoint(stack, level, pos) ? "point_added" : "too_many_points";
			} else if (Food.isLarder(level, pos)) {
				Orders.Upkeep old = Orders.Upkeep.read(stack);
				new Orders.Upkeep(pos.immutable(), level.dimension().location(), null, old == null ? Orders.DEFAULT_UPKEEP : old.amount()).write(stack);
				said = "upkeep_set";
			} else {
				said = "no_larder";
			}
			player.displayClientMessage(Component.translatable("message.ancientwarfarenpc." + said, pos.toShortString()), true);
			level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, player.getSoundSource(), 0.4F, 1.2F);
		}
		return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isSecondaryUseActive()) {
			if (!level.isClientSide) {
				Orders.clear(stack);
				player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.order_cleared"), true);
			}
		} else if (level.isClientSide) {
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> NpcScreens.order(hand));
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	public void change(ItemStack stack, Change change, int index) {
		if (kind == Kind.PATROL) {
			Orders.Patrol old = Orders.Patrol.read(stack);
			List<BlockPos> points = new ArrayList<>(old.points());
			int other = change == Change.UP ? index - 1 : index + 1;
			if (index < 0 || index >= points.size()) {
				return;
			}
			if (change == Change.REMOVE) {
				points.remove(index);
			} else if ((change == Change.UP || change == Change.DOWN) && other >= 0 && other < points.size()) {
				Collections.swap(points, index, other);
			}
			new Orders.Patrol(old.dimension(), points).write(stack);
			return;
		}
		Orders.Upkeep old = Orders.Upkeep.read(stack);
		if (old == null) {
			return;
		}
		switch (change) {
			case REMOVE -> Orders.clear(stack);
			case SIDE -> {
				int next = old.side() == null ? 0 : old.side().ordinal() + 1;
				new Orders.Upkeep(old.pos(), old.dimension(), next == 6 ? null : Direction.values()[next], old.amount()).write(stack);
			}
			case LONGER, SHORTER -> {
				int amount = Math.max(Orders.MIN_UPKEEP, Math.min(Orders.MAX_UPKEEP, old.amount() + (change == Change.LONGER ? 1200 : -1200)));
				new Orders.Upkeep(old.pos(), old.dimension(), old.side(), amount).write(stack);
			}
			default -> {}
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		int points = kind == Kind.PATROL ? Orders.Patrol.read(stack).points().size() : 0;
		Orders.Upkeep upkeep = kind == Kind.UPKEEP ? Orders.Upkeep.read(stack) : null;
		if (points > 0) {
			tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.order.points", points).withStyle(ChatFormatting.GRAY));
		} else if (upkeep != null) {
			tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.order.larder", upkeep.pos().toShortString()).withStyle(ChatFormatting.GRAY));
		} else {
			tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.order.empty").withStyle(ChatFormatting.GRAY));
		}
		tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.order." + (kind == Kind.PATROL ? "patrol" : "upkeep")).withStyle(ChatFormatting.DARK_GRAY));
	}
}
