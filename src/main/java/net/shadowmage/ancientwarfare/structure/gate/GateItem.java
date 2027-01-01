package net.shadowmage.ancientwarfare.structure.gate;

import net.shadowmage.ancientwarfare.core.api.KeyItem;
import net.minecraft.core.GlobalPos;
import net.shadowmage.ancientwarfare.structure.init.AWStructureComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

import javax.annotation.Nullable;
import java.util.List;

/** Click one corner of the opening, then the opposite one. */
public class GateItem extends Item implements KeyItem {
	private final GateType type;

	public GateItem(GateType type, Properties properties) {
		super(properties);
		this.type = type;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getPlayer() instanceof ServerPlayer player)) {
			return InteractionResult.SUCCESS;
		}
		Level level = context.getLevel();
		ItemStack stack = context.getItemInHand();
		if (player.isSecondaryUseActive()) {
			return forget(player, stack);
		}
		BlockPos at = level.getBlockState(context.getClickedPos()).canBeReplaced() ? context.getClickedPos() : context.getClickedPos().relative(context.getClickedFace());
		GlobalPos corner = stack.get(AWStructureComponents.CORNER);
		BlockPos first = corner != null && corner.dimension() == level.dimension() ? corner.pos() : null;
		if (first == null) {
			stack.set(AWStructureComponents.CORNER, GlobalPos.of(level.dimension(), at.immutable()));
			say(player, "first");
			return InteractionResult.CONSUME;
		}
		String problem = GateEntity.problem(level, first, at);
		if (problem != null) {
			say(player, problem);
			return InteractionResult.FAIL;
		}
		// Asked for every block, as if the player had placed them, so that claims hold.
		BoundingBox box = BoundingBox.fromCorners(first, at);
		for (BlockPos p : BlockPos.betweenClosed(first, at)) {
			if (!player.mayUseItemAt(p, context.getClickedFace(), stack) || !level.mayInteract(player, p) || EventHooks.onBlockPlace(player, BlockSnapshot.create(level.dimension(), level, p.immutable()), context.getClickedFace())) {
				say(player, "protected");
				return InteractionResult.FAIL;
			}
		}
		if (!level.getEntitiesOfClass(GateEntity.class, net.minecraft.world.phys.AABB.of(box), g -> g.opening().intersects(box)).isEmpty()) {
			say(player, "exists");
			return InteractionResult.FAIL;
		}
		GateEntity gate = GateEntity.create(level, type, first, at, player.getDirection());
		gate.setOwner(player);
		level.addFreshEntity(gate);
		stack.remove(AWStructureComponents.CORNER);
		if (!player.isCreative()) {
			stack.shrink(1);
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isSecondaryUseActive() && player instanceof ServerPlayer server) {
			forget(server, stack);
		}
		return InteractionResultHolder.pass(stack);
	}

	private static InteractionResult forget(ServerPlayer player, ItemStack stack) {
		stack.remove(AWStructureComponents.CORNER);
		say(player, "cleared");
		return InteractionResult.CONSUME;
	}

	private static void say(ServerPlayer player, String key) {
		player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.gate." + key), true);
	}

	@Override
	public boolean listensTo(ItemStack stack, int key) {
		return key == 1;
	}

	@Override
	public void onKey(ServerPlayer player, InteractionHand hand, ItemStack stack, int key) {
		UseOnContext at = KeyItem.use(player, hand, stack);
		if (at != null) {
			useOn(at);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.ancientwarfarestructure.gate").withStyle(ChatFormatting.GRAY));
	}
}
