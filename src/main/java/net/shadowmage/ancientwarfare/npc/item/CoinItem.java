package net.shadowmage.ancientwarfare.npc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.core.compat.numismatic.Numismatic;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.trade.Money;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/** One item for all metals, told apart by the component "metal". Eight coins can be laid down as a stack. */
public class CoinItem extends Item {
	public enum Metal implements StringRepresentable {
		ANCIENT(0x445948), GOLD(0xFFD700), SILVER(0xC0C0C0), COPPER(0xB87333);

		public final int color;

		Metal(int color) {
			this.color = color;
		}

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public CoinItem(Properties properties) {
		super(properties);
	}

	public static Metal metal(ItemStack stack) {
		return stack.getOrDefault(NpcComponents.METAL, Metal.COPPER);
	}

	public static ItemStack of(Metal metal, int count) {
		ItemStack stack = new ItemStack(AncientWarfareNpc.COIN.get(), count);
		stack.set(NpcComponents.METAL, metal);
		return stack;
	}

	public static boolean is(ItemStack stack, Metal metal) {
		return stack.is(AncientWarfareNpc.COIN.get()) && metal(stack) == metal;
	}

	@Override
	public String getDescriptionId(ItemStack stack) {
		return super.getDescriptionId(stack) + "." + metal(stack).getSerializedName();
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		if (metal(stack) == Metal.ANCIENT) {
			lines.add(Component.translatable("item.ancientwarfarenpc.coin.ancient.tooltip").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
		}
	}

	/** Where the money is that of another mod, these are changed into it, and go into the purse. */
	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!Money.is(stack)) {
			return InteractionResultHolder.pass(stack);
		}
		if (!level.isClientSide) {
			long value = Money.value(stack);
			player.setItemInHand(hand, ItemStack.EMPTY); // in creative mode as well: it is no gift
			Numismatic.change(player, value);
			level.playSound(null, player, AWStructureRegistries.COIN_STACK_INTERACT.get(), SoundSource.PLAYERS, 0.5F, 1.0F);
		}
		return InteractionResultHolder.sidedSuccess(ItemStack.EMPTY, level.isClientSide);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		BlockPlaceContext place = new BlockPlaceContext(context);
		ItemStack stack = context.getItemInHand();
		Level level = context.getLevel();
		BlockPos pos = place.getClickedPos();
		if (stack.getCount() < 8 || !place.canPlace() || context.getPlayer() != null && !context.getPlayer().mayUseItemAt(pos, context.getClickedFace(), stack)) {
			return InteractionResult.FAIL;
		}
		BlockState state = AWStructureRegistries.COIN_STACKS.get(metal(stack)).get().defaultBlockState();
		if (!level.isUnobstructed(state, pos, net.minecraft.world.phys.shapes.CollisionContext.empty()) || !level.setBlock(pos, state, Block.UPDATE_ALL_IMMEDIATE)) {
			return InteractionResult.FAIL;
		}
		if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
			stack.shrink(8);
		}
		level.playSound(context.getPlayer(), pos, AWStructureRegistries.COIN_STACK_INTERACT.get(), SoundSource.PLAYERS, 0.5F, 1.0F);
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
