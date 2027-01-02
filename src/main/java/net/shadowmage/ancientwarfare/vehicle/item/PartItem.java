package net.shadowmage.ancientwarfare.vehicle.item;

import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Parts, upgrades, armor and ammunition: things with at most a line that says what they are for. */
public class PartItem extends Item {
	public PartItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		String key = getDescriptionId(stack) + ".tooltip";
		if (Language.getInstance().has(key)) {
			lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
		}
	}
}
