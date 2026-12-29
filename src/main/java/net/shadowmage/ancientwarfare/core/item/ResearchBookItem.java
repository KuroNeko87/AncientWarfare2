package net.shadowmage.ancientwarfare.core.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

public class ResearchBookItem extends Item {
	private static final String ID = "researcher", NAME = "researcherName";

	public ResearchBookItem(Properties properties) {
		super(properties);
	}

	@Nullable
	public static UUID researcher(ItemStack stack) {
		CompoundTag tag = stack.getTag();
		return stack.getItem() instanceof ResearchBookItem && tag != null && tag.hasUUID(ID) ? tag.getUUID(ID) : null;
	}

	public static void bind(ItemStack stack, Player player) {
		stack.getOrCreateTag().putUUID(ID, player.getUUID());
		stack.getOrCreateTag().putString(NAME, player.getGameProfile().getName());
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (researcher(stack) != null) {
			return InteractionResultHolder.pass(stack);
		}
		if (!level.isClientSide) {
			bind(stack, player);
			player.displayClientMessage(Component.translatable("guistrings.research.book_bound"), true);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		boolean bound = researcher(stack) != null;
		Component who = bound ? Component.literal(stack.getTag().getString(NAME)) : Component.translatable("guistrings.research.no_researcher");
		tooltip.add(Component.translatable("guistrings.research.researcher_name").append(": ").append(who).withStyle(ChatFormatting.GRAY));
		if (!bound) {
			tooltip.add(Component.translatable("guistrings.research.right_click_to_bind").withStyle(ChatFormatting.GRAY));
		}
	}
}
