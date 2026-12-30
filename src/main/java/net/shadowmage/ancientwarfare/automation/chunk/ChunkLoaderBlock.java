package net.shadowmage.ancientwarfare.automation.chunk;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/** Simple and deluxe. */
public class ChunkLoaderBlock extends BaseEntityBlock {
	private static final MapCodec<ChunkLoaderBlock> CODEC = simpleCodec(ChunkLoaderBlock::new);

	public ChunkLoaderBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<ChunkLoaderBlock> codec() {
		return CODEC;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ChunkLoaderBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> of) {
		return level.isClientSide ? null : (l, pos, s, loader) -> ((ChunkLoaderBlockEntity) loader).tick();
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof ChunkLoaderBlockEntity loader) || !loader.isDeluxe()) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide) {
			player.openMenu(loader);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
		if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof ChunkLoaderBlockEntity loader) {
			loader.letGo();
		}
		super.onRemove(state, level, pos, now, moving);
	}
}
