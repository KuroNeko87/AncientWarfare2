package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

import javax.annotation.Nullable;

/** Burns like the pits, but only at its foot. Somebody can be tied to it. */
public class StakeBlock extends DecorBlock implements EntityBlock {
	public StakeBlock(Properties properties, Spec spec) {
		super(properties, spec);
	}

	@Nullable
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return layout().isMain(state) ? new StakeBlockEntity(pos, state) : null;
	}

	@Override
	protected InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		BlockPos foot = layout().main(level, pos, state);
		ItemStack stack = player.getItemInHand(hand);
		if (foot == null || !player.mayBuild()) {
			return InteractionResult.PASS;
		}
		if (stack.isEmpty() && hand == InteractionHand.MAIN_HAND && player.canUseGameMasterBlocks()) {
			if (player instanceof ServerPlayer server && level.getBlockEntity(foot) instanceof StakeBlockEntity stake) {
				BlockSettings.open(server, stake);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		BlockState main = level.getBlockState(foot);
		boolean burning = main.getValue(DecorProperties.ON_FIRE);
		if (!burning && stack.is(Items.FLINT_AND_STEEL)) {
			stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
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
			entity.igniteForSeconds(3);
		}
	}
}
