package net.shadowmage.ancientwarfare.core.item;

import net.minecraft.server.level.ServerPlayer;
import net.shadowmage.ancientwarfare.core.api.KeyItem;
import net.shadowmage.ancientwarfare.core.block.Turning;
import net.shadowmage.ancientwarfare.core.init.AWComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.api.IWorkSite;

import javax.annotation.Nullable;
import java.util.List;

public class HammerItem extends WorkToolItem implements KeyItem {
	private static final TagKey<Block> CANNOT_ROTATE = TagKey.create(Registries.BLOCK, AncientWarfareCore.id("hammer_cannot_rotate"));

	public HammerItem(Tier tier, Properties properties) {
		super(tier, 4.0F, -3.1F, properties);
	}

	public static boolean isWorkMode(ItemStack stack) {
		return stack.getOrDefault(AWComponents.WORK_MODE, false);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!player.isSecondaryUseActive()) {
			return InteractionResultHolder.pass(stack);
		}
		if (!level.isClientSide) {
			toggle(player, stack);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	private static void toggle(Player player, ItemStack stack) {
		stack.set(AWComponents.WORK_MODE, !isWorkMode(stack));
		player.displayClientMessage(modeText(stack), true);
	}

	@Override
	public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		Player player = context.getPlayer();
		if (player == null || player.isSecondaryUseActive() || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, context.getClickedFace(), stack)) {
			return InteractionResult.PASS;
		}
		if (isWorkMode(stack)) {
			if (!(level.getBlockEntity(pos) instanceof IWorkSite site)) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide && site.hasWork()) {
				site.addEnergyFromPlayer(player);
				level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.2F, 0.7F);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		BlockState state = level.getBlockState(pos);
		if (!canRotate(state)) {
			return InteractionResult.PASS;
		}
		BlockState rotated = state.getBlock() instanceof Turning block ? block.turned(state, context.getClickedFace()) : state.rotate(level, pos, Rotation.CLOCKWISE_90);
		if (rotated == state || !rotated.canSurvive(level, pos)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide) {
			level.setBlockAndUpdate(pos, rotated);
			level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.2F, 0.7F);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	/** Turning one half of a two-block thing would break it. */
	private static boolean canRotate(BlockState state) {
		return !state.is(CANNOT_ROTATE) && !state.is(BlockTags.BEDS)
				&& !state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
				&& !(state.hasProperty(BlockStateProperties.CHEST_TYPE) && state.getValue(BlockStateProperties.CHEST_TYPE) != ChestType.SINGLE)
				&& !(state.hasProperty(BlockStateProperties.EXTENDED) && state.getValue(BlockStateProperties.EXTENDED))
				&& !state.hasProperty(BlockStateProperties.PISTON_TYPE);
	}

	private static Component modeText(ItemStack stack) {
		return Component.translatable(isWorkMode(stack) ? "guistrings.core.hammer.work_mode" : "guistrings.core.hammer.rotate_mode");
	}

	@Override
	public boolean listensTo(ItemStack stack, int key) {
		return key == 1;
	}

	@Override
	public void onKey(ServerPlayer player, InteractionHand hand, ItemStack stack, int key) {
		toggle(player, stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(modeText(stack).copy().withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("gui.ancientwarfare.hammer.toggle").withStyle(ChatFormatting.DARK_GRAY));
	}
}
