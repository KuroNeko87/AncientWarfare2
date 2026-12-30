package net.shadowmage.ancientwarfare.npc.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.town.TownHallBlockEntity;

import javax.annotation.Nullable;

/** How long food lasts, and getting it out of containers. */
public final class Food {
	private Food() {}

	/** In ticks; 0 for what is not eaten. */
	public static int value(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}
		String id = BuiltInRegistries.ITEM.getKey(stack.getItem()) + "=";
		for (String line : AWNpcConfig.FOOD_VALUES.get()) {
			if (line.startsWith(id)) {
				return Integer.parseInt(line.substring(id.length()));
			}
		}
		FoodProperties food = stack.getFoodProperties(null);
		if (food == null) {
			return 0;
		}
		// Minecraft saves the product now; 1.12.2 counted whole steps of the factor.
		int steps = food.nutrition() <= 0 ? 0 : (int) (food.saturation() / food.nutrition() + 1.0E-4F);
		long value = (food.nutrition() + (long) food.nutrition() * steps) * AWNpcConfig.FOOD_FACTOR.get();
		return (int) Math.max(0L, Math.min(Integer.MAX_VALUE / 4, value));
	}

	@Nullable
	static IItemHandler larder(ServerLevel level, BlockPos pos, @Nullable Direction side) {
		if (!level.isLoaded(pos) || !AWNpcConfig.UPKEEP_ANYWHERE.get() && !(level.getBlockEntity(pos) instanceof TownHallBlockEntity)) {
			return null;
		}
		return level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
	}

	public static boolean isLarder(ServerLevel level, BlockPos pos) {
		if (larder(level, pos, null) != null) {
			return true;
		}
		for (Direction side : Direction.values()) {
			if (larder(level, pos, side) != null) {
				return true;
			}
		}
		return false;
	}

	/** Takes out food for up to that many ticks, whole items only, and puts bowls and bottles back. @return for how many ticks it lasts */
	static int take(ServerLevel level, BlockPos pos, IItemHandler from, int wanted) {
		int eaten = 0;
		for (int slot = 0; slot < from.getSlots() && eaten < wanted; slot++) {
			int value = value(from.getStackInSlot(slot));
			while (value > 0 && eaten < wanted) {
				ItemStack taken = from.extractItem(slot, 1, false);
				if (taken.isEmpty()) {
					break; // a container may keep what it shows
				}
				eaten += value(taken);
				ItemStack rest = ItemHandlerHelper.insertItemStacked(from, taken.getCraftingRemainingItem(), false);
				Containers.dropItemStack(level, pos.getX(), pos.getY() + 1.0D, pos.getZ(), rest);
				value = value(from.getStackInSlot(slot));
			}
		}
		return eaten;
	}
}
