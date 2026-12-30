package net.shadowmage.ancientwarfare.structure.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.ItemInteractionResult;
import net.shadowmage.ancientwarfare.core.block.Clicks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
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
import net.neoforged.api.distmarker.Dist;
import net.shadowmage.ancientwarfare.structure.client.SoundBlockPlayer;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

import javax.annotation.Nullable;

/** Plays the sounds of a place and can look like any full block. */
public class SoundBlock extends BaseEntityBlock {
	private static final MapCodec<SoundBlock> CODEC = simpleCodec(SoundBlock::new);
	public SoundBlock(Properties properties) {
		super(properties);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {return CODEC;}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SoundBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? createTickerHelper(type, AWStructureRegistries.SOUND_BLOCK_BE.get(), (l, p, s, be) -> SoundBlockPlayer.tick(be)) : null;
	}

	@Override
	public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return Clicks.withItem(use(state, level, pos, player, hand, hit));
	}

	/** In creative, a full block in hand becomes its disguise. Otherwise the settings open. */
	private InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (player.canUseGameMasterBlocks() && player.getItemInHand(hand).getItem() instanceof BlockItem item && item.getBlock() != this && item.getBlock().defaultBlockState().isCollisionShapeFullBlock(level, pos)
				&& level.getBlockEntity(pos) instanceof SoundBlockEntity be) {
			be.setDisguise(item.getBlock().defaultBlockState());
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		if (hand == InteractionHand.MAIN_HAND && player.canUseGameMasterBlocks() && !AWStructureNetwork.holdsTool(player)) {
			if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof SoundBlockEntity be) {
				BlockSettings.open(server, be);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		return InteractionResult.PASS;
	}
}
