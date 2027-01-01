package net.shadowmage.ancientwarfare.core.item;

import net.shadowmage.ancientwarfare.core.client.BookScreen;
import net.shadowmage.ancientwarfare.core.init.AWComponents;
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
	public ResearchBookItem(Properties properties) {
		super(properties);
	}

	@Nullable
	public static UUID researcher(ItemStack stack) {
		AWComponents.Researcher researcher = stack.getItem() instanceof ResearchBookItem ? stack.get(AWComponents.RESEARCHER) : null;
		return researcher == null ? null : researcher.id();
	}

	public static void bind(ItemStack stack, Player player) {
		stack.set(AWComponents.RESEARCHER, new AWComponents.Researcher(player.getUUID(), player.getGameProfile().getName()));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (researcher(stack) != null) {
			if (level.isClientSide) {
				BookScreen.openResearch();
			}
			return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
		}
		if (!level.isClientSide) {
			bind(stack, player);
			player.displayClientMessage(Component.translatable("guistrings.research.book_bound"), true);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		boolean bound = researcher(stack) != null;
		Component who = bound ? Component.literal(stack.get(AWComponents.RESEARCHER).name()) : Component.translatable("guistrings.research.no_researcher");
		tooltip.add(Component.translatable("guistrings.research.researcher_name").append(": ").append(who).withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("guistrings.research.right_click_to_" + (bound ? "view" : "bind")).withStyle(ChatFormatting.GRAY));
	}
}
