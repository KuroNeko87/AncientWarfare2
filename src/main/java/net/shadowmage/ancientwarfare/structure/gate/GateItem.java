package net.shadowmage.ancientwarfare.structure.gate;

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
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;

import javax.annotation.Nullable;
import java.util.List;

/** Click one corner of the opening, then the opposite one. */
public class GateItem extends Item {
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
		CompoundTag tag = stack.getOrCreateTag();
		String dimension = level.dimension().location().toString();
		BlockPos first = tag.contains("corner") && tag.getString("dimension").equals(dimension) ? NbtUtils.readBlockPos(tag.getCompound("corner")) : null;
		if (first == null) {
			tag.put("corner", NbtUtils.writeBlockPos(at));
			tag.putString("dimension", dimension);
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
			if (!player.mayUseItemAt(p, context.getClickedFace(), stack) || !level.mayInteract(player, p) || ForgeEventFactory.onBlockPlace(player, BlockSnapshot.create(level.dimension(), level, p.immutable()), context.getClickedFace())) {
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
		stack.removeTagKey("corner");
		stack.removeTagKey("dimension");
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
		stack.removeTagKey("corner");
		stack.removeTagKey("dimension");
		say(player, "cleared");
		return InteractionResult.CONSUME;
	}

	private static void say(ServerPlayer player, String key) {
		player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.gate." + key), true);
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.ancientwarfarestructure.gate").withStyle(ChatFormatting.GRAY));
	}
}
