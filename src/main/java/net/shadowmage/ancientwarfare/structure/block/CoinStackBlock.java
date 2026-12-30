package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.shadowmage.ancientwarfare.npc.item.CoinItem;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

/** Take eight coins with a click, or add eight of the same metal. */
public class CoinStackBlock extends DecorBlock {
	private final CoinItem.Metal metal;

	public CoinStackBlock(Properties properties, CoinItem.Metal metal) {
		super(properties, Spec.of(DecorProperties.SIZE).shape(DecorShapes::coins));
		this.metal = metal;
	}

	@Override
	protected InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		ItemStack stack = player.getItemInHand(hand);
		int size = state.getValue(DecorProperties.SIZE);
		if (!player.mayBuild()) {
			return InteractionResult.PASS;
		}
		if (CoinItem.is(stack, metal)) {
			if (size >= 64 || stack.getCount() < 8) {
				return InteractionResult.CONSUME;
			}
			if (!level.isClientSide) {
				level.setBlock(pos, state.setValue(DecorProperties.SIZE, size + 8), Block.UPDATE_ALL);
				if (!player.getAbilities().instabuild) {
					stack.shrink(8);
				}
			}
		} else if (hand == InteractionHand.MAIN_HAND && !level.isClientSide) {
			if (size > 8) {
				level.setBlock(pos, state.setValue(DecorProperties.SIZE, size - 8), Block.UPDATE_ALL);
			} else {
				level.removeBlock(pos, false);
			}
			ItemHandlerHelper.giveItemToPlayer(player, CoinItem.of(metal, 8));
		}
		level.playSound(player, pos, AWStructureRegistries.COIN_STACK_INTERACT.get(), SoundSource.PLAYERS, 0.5F, 1.0F);
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
