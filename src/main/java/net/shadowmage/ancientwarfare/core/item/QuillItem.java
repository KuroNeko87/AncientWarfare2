package net.shadowmage.ancientwarfare.core.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.shadowmage.ancientwarfare.core.api.IWorkSite;

import javax.annotation.Nullable;
import java.util.List;

public class QuillItem extends WorkToolItem {
	public QuillItem(Tier tier, Properties properties) {
		super(tier, 1.0F, -3.0F, properties);
	}

	/** Runs before the bench opens its screen. Sneak to open the bench with a quill in hand. */
	@Override
	public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || player.isSecondaryUseActive()
				|| !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof IWorkSite site) || site.getWorkType() != IWorkSite.WorkType.RESEARCH) {
			return InteractionResult.PASS;
		}
		if (!context.getLevel().isClientSide && site.hasWork()) {
			site.addEnergyFromPlayer(player);
			stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
		}
		return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("guistrings.core.quill.work_mode").withStyle(ChatFormatting.GRAY));
	}
}
