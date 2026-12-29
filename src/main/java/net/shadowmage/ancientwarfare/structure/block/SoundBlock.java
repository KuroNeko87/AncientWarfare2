package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.shadowmage.ancientwarfare.structure.client.SoundBlockPlayer;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;

/** Plays the sounds of a place and can look like any full block. */
public class SoundBlock extends BaseEntityBlock {
	public SoundBlock(Properties properties) {
		super(properties);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SoundBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? createTickerHelper(type, AWStructureRegistries.SOUND_BLOCK_BE.get(), (l, p, s, be) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SoundBlockPlayer.tick(be))) : null;
	}

	/** In creative, a full block in hand becomes its disguise. */
	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (player.canUseGameMasterBlocks() && player.getItemInHand(hand).getItem() instanceof BlockItem item && item.getBlock() != this && item.getBlock().defaultBlockState().isCollisionShapeFullBlock(level, pos)
				&& level.getBlockEntity(pos) instanceof SoundBlockEntity be) {
			be.setDisguise(item.getBlock().defaultBlockState());
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		return InteractionResult.PASS;
	}
}
