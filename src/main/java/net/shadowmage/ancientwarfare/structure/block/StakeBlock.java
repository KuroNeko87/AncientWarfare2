package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Burns like the pits, but only at its foot. The figure that could be tied to it in 1.12.2 is not shown yet. */
public class StakeBlock extends DecorBlock {
	public StakeBlock(Properties properties, Spec spec) {
		super(properties, spec);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		BlockPos foot = layout().main(level, pos, state);
		ItemStack stack = player.getItemInHand(hand);
		if (foot == null || !player.mayBuild()) {
			return InteractionResult.PASS;
		}
		BlockState main = level.getBlockState(foot);
		boolean burning = main.getValue(DecorProperties.ON_FIRE);
		if (!burning && stack.is(Items.FLINT_AND_STEEL)) {
			stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
		} else if (burning && stack.is(Items.WATER_BUCKET)) {
			level.playSound(player, foot, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.0F);
		} else {
			return InteractionResult.PASS;
		}
		level.setBlock(foot, main.setValue(DecorProperties.ON_FIRE, !burning), Block.UPDATE_ALL);
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
		if (state.getValue(DecorProperties.ON_FIRE) && !entity.fireImmune()) {
			entity.setSecondsOnFire(3);
		}
	}
}
