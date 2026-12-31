package net.shadowmage.ancientwarfare.core.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ComponentItemHandler;
import net.shadowmage.ancientwarfare.core.menu.BackpackMenu;

/** Carried things. Couriers and traders of players take it into their hand. What is in it is the same component that shulker boxes have. */
public class BackpackItem extends Item {
	public final int places;

	public BackpackItem(int places, Properties properties) {
		super(properties.stacksTo(1).component(DataComponents.CONTAINER, ItemContainerContents.EMPTY));
		this.places = places;
	}

	/** Backpacks and full shulker boxes stay outside. */
	public static boolean takes(ItemStack stack) {
		return !(stack.getItem() instanceof BackpackItem) && stack.canFitInsideContainerItems();
	}

	/** Reads and writes the backpack itself. */
	public static ComponentItemHandler handler(ItemStack backpack) {
		return new ComponentItemHandler(backpack, DataComponents.CONTAINER, ((BackpackItem) backpack.getItem()).places) {
			@Override
			public boolean isItemValid(int slot, ItemStack stack) {
				return takes(stack);
			}
		};
	}

	@Override
	public boolean canFitInsideContainerItems() {
		return false;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide) {
			int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : 40;
			player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new BackpackMenu(id, inventory, slot), stack.getHoverName()), buf -> buf.writeVarInt(slot).writeVarInt(places / 9));
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	/** Burnt or blown up, it leaves its contents behind like a shulker box. */
	@Override
	public void onDestroyed(ItemEntity entity) {
		ItemContainerContents inside = entity.getItem().set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
		if (inside != null) {
			ItemUtils.onContainerDestroyed(entity, inside.nonEmptyItemsCopy());
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		int used = (int) stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyStream().count();
		tooltip.add(Component.translatable("tooltip.ancientwarfare.backpack", used, places).withStyle(ChatFormatting.GRAY));
	}
}
