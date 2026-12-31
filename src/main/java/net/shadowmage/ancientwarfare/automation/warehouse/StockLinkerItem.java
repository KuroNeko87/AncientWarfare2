package net.shadowmage.ancientwarfare.automation.warehouse;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** Sneaking, one shows it the control block of a warehouse first. */
public class StockLinkerItem extends BlockItem {
	public StockLinkerItem(Block block, Properties properties) {
		super(block, properties);
	}

	@Override
	public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
		Level level = context.getLevel();
		Player player = context.getPlayer();
		if (player == null || !player.isSecondaryUseActive() || !(level.getBlockEntity(context.getClickedPos()) instanceof WarehouseBlockEntity warehouse)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide) {
			if (warehouse.mayUse(player)) {
				stack.set(Storages.LINKED_TO, GlobalPos.of(level.dimension(), warehouse.getBlockPos()));
				player.displayClientMessage(Component.translatable("guistrings.automation.warehouse_set", at(warehouse.getBlockPos())), true);
			} else {
				player.displayClientMessage(warehouse.refusal(), true);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	private static String at(BlockPos pos) {
		return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		GlobalPos to = stack.get(Storages.LINKED_TO);
		tooltip.add((to == null ? Component.translatable("gui.ancientwarfareautomation.linker.unset") : Component.translatable("gui.ancientwarfareautomation.linker.set", at(to.pos()))).withStyle(ChatFormatting.GRAY));
	}
}
