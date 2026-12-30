package net.shadowmage.ancientwarfare.automation.item;

import java.util.Locale;
import java.util.List;
import java.util.EnumSet;
import net.shadowmage.ancientwarfare.automation.site.WorkEnergy;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;

import javax.annotation.Nullable;

/** One item for all upgrades, as in 1.12.2; which one it is stands in the component "site_upgrade". */
public class SiteUpgradeItem extends Item {
	public SiteUpgradeItem(Properties properties) {
		super(properties);
	}

	public static ItemStack of(SiteUpgrade upgrade) {
		ItemStack stack = new ItemStack(AncientWarfareAutomation.UPGRADE.get());
		stack.set(AncientWarfareAutomation.SITE_UPGRADE, upgrade);
		return stack;
	}

	@Nullable
	public static SiteUpgrade upgrade(ItemStack stack) {
		return stack.get(AncientWarfareAutomation.SITE_UPGRADE);
	}

	/** Before the block opens its window. */
	@Override
	public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
		SiteUpgrade upgrade = upgrade(stack);
		Player player = context.getPlayer();
		if (upgrade == null || player == null || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof WorkSiteBlockEntity site)) {
			return InteractionResult.PASS;
		}
		if (context.getLevel() instanceof ServerLevel) {
			if (!site.mayUse(player)) {
				player.displayClientMessage(site.refusal(), true);
			} else if (site.improve(upgrade)) {
				stack.consume(1, player);
			} else {
				player.displayClientMessage(Component.translatable("message.ancientwarfareautomation.upgrade_refused", stack.getHoverName()), true);
			}
		}
		return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		double saving = upgrade(stack) == null || !AWAutomationConfig.SERVER.isLoaded() ? 0.0D : WorkEnergy.efficiency(EnumSet.of(upgrade(stack)));
		if (saving > 0.0D && !AWAutomationConfig.LEGACY_EFFICIENCY.get()) {
			tooltip.add(Component.translatable("tooltip.ancientwarfareautomation.saves", String.format(Locale.ROOT, "%.4s", saving * 100.0D).replaceAll("\\.0*$", "")).withStyle(ChatFormatting.GRAY));
		}
	}

	@Override
	public Component getName(ItemStack stack) {
		SiteUpgrade upgrade = upgrade(stack);
		return upgrade == null ? super.getName(stack) : Component.translatable("item.ancientwarfareautomation.worksite_upgrade." + upgrade.getSerializedName());
	}
}
