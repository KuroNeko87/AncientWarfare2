package net.shadowmage.ancientwarfare.structure.item;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.shadowmage.ancientwarfare.core.api.KeyItem;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

/** Fills a hollow with water, from the height pointed at downwards. */
public class LakeToolItem extends Item {
	public LakeToolItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		BlockHitResult hit = KeyItem.target(player, true);
		if (player instanceof ServerPlayer server && hit != null && AWStructureNetwork.allowed(server)) {
			BlockPos at = hit.getBlockPos().relative(hit.getDirection());
			if (level.getBlockState(at).isAir()) {
				for (BlockPos p : ConstructionToolItem.connected(server.serverLevel(), at, true)) {
					level.setBlock(p, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}
}
