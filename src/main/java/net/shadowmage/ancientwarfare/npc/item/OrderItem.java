package net.shadowmage.ancientwarfare.npc.item;

import net.minecraft.server.level.ServerPlayer;
import net.shadowmage.ancientwarfare.core.api.KeyItem;
import net.shadowmage.ancientwarfare.npc.menu.OrderMenu;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.shadowmage.ancientwarfare.core.api.IWorkSite;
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
import net.neoforged.api.distmarker.Dist;
import net.shadowmage.ancientwarfare.npc.client.NpcScreens;
import net.shadowmage.ancientwarfare.npc.entity.Food;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Written orders: a click on a block writes it down, a click into the air opens the paper, with sneaking it is wiped clean. */
public class OrderItem extends Item implements KeyItem {
	/** Which things can be written on it. */
	public enum Kind { PATROL, UPKEEP, WORK, ROUTE, TRADE }

	/** Changes from the screen, one at a time; the server knows what is on the paper. */
	public enum Change { UP, DOWN, REMOVE, SIDE, LONGER, SHORTER, TURN, SHIFT }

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
			} else if (kind == Kind.WORK) {
				said = !(level.getBlockEntity(pos) instanceof IWorkSite) ? "no_work_site" : Orders.addPlace(stack, level, pos) ? "place_added" : "too_many_points";
			} else if (kind == Kind.ROUTE) {
				Route now = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, context.getClickedFace()) == null ? null : Route.read(stack).plus(level, pos, context.getClickedFace());
				said = now != null ? "point_added" : Route.read(stack).points().size() >= Route.MOST_POINTS ? "too_many_points" : "no_container";
				if (now != null) {
					stack.set(NpcComponents.ROUTE, now);
				}
			} else if (kind == Kind.TRADE) {
				Shop old = Shop.read(stack);
				boolean stop = old.mark() == Shop.Mark.STOP;
				Shop now = !stop && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, context.getClickedFace()) == null ? null : old.plus(level, pos, context.getClickedFace());
				said = now == null ? stop ? "too_many_points" : "no_container" : stop ? "point_added" : "store_" + old.mark().getSerializedName();
				if (now != null) {
					stack.set(NpcComponents.SHOP, now);
				}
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
		} else if (kind == Kind.ROUTE || kind == Kind.TRADE) {
			OrderMenu.open(player, hand);
		} else if (level.isClientSide) {
			NpcScreens.order(hand);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	public void change(ItemStack stack, Change change, int index) {
		if (kind == Kind.ROUTE || kind == Kind.TRADE) {
			return; // they have a window
		}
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
		Orders.Work work = Orders.Work.read(stack);
		if (work != null) {
			changeWork(stack, work, change, index);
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

	private static void changeWork(ItemStack stack, Orders.Work old, Change change, int index) {
		List<Orders.Place> places = new ArrayList<>(old.places());
		if (change == Change.TURN) {
			new Orders.Work(old.dimension(), places, Orders.Turn.values()[(old.turn().ordinal() + 1) % Orders.Turn.values().length], old.night()).write(stack);
		} else if (change == Change.SHIFT) {
			new Orders.Work(old.dimension(), places, old.turn(), !old.night()).write(stack);
		} else if (index >= 0 && index < places.size()) {
			int other = change == Change.UP ? index - 1 : index + 1;
			switch (change) {
				case REMOVE -> places.remove(index);
				case UP, DOWN -> {
					if (other >= 0 && other < places.size()) {
						Collections.swap(places, index, other);
					}
				}
				case LONGER, SHORTER -> places.set(index, new Orders.Place(places.get(index).pos(), Math.max(1200, Math.min(Orders.MAX_STAY, places.get(index).ticks() + (change == Change.LONGER ? 1200 : -1200)))));
				default -> {}
			}
			old.with(places).write(stack);
		}
	}

	@Override
	public boolean listensTo(ItemStack stack, int key) {
		return key == 1 || kind == Kind.TRADE && key <= 3;
	}

	@Override
	public void onKey(ServerPlayer player, InteractionHand hand, ItemStack stack, int key) {
		if (player.isSecondaryUseActive()) {
			use(player.level(), player, hand);
			return;
		}
		if (kind == Kind.TRADE) { // stop, where to bring, where to fetch
			stack.set(NpcComponents.SHOP, Shop.read(stack).with(key == 2 ? Shop.Mark.BRING : key == 3 ? Shop.Mark.FETCH : Shop.Mark.STOP));
		}
		UseOnContext at = KeyItem.use(player, hand, stack);
		if (at != null) {
			onItemUseFirst(stack, at);
		} else if (kind != Kind.PATROL) {
			use(player.level(), player, hand);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		Orders.Work work = Orders.Work.read(stack);
		Route route = Route.read(stack);
		Shop shop = Shop.read(stack);
		int points = route != null ? route.points().size() : shop != null ? shop.stops().size() : work != null ? work.places().size() : kind == Kind.PATROL ? Orders.Patrol.read(stack).points().size() : 0;
		Orders.Upkeep upkeep = kind == Kind.UPKEEP ? Orders.Upkeep.read(stack) : null;
		if (points > 0) {
			tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.order.points", points).withStyle(ChatFormatting.GRAY));
		} else if (upkeep != null) {
			tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.order.larder", upkeep.pos().toShortString()).withStyle(ChatFormatting.GRAY));
		} else {
			tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.order.empty").withStyle(ChatFormatting.GRAY));
		}
		tooltip.add(Component.translatable("tooltip.ancientwarfarenpc.order." + kind.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.DARK_GRAY));
	}
}
