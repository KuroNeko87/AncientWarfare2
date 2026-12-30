package net.shadowmage.ancientwarfare.structure.loot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.shadowmage.ancientwarfare.structure.block.DecorBlock;

import static net.shadowmage.ancientwarfare.structure.block.DecorProperties.DOUBLE;
import static net.shadowmage.ancientwarfare.structure.block.DecorProperties.VISIBLE;

/** Two baskets next to each other look like one long one, but keep their own contents. */
public class LootBasketBlock extends DecorBlock implements EntityBlock {
	public LootBasketBlock(Properties properties, Spec spec) {
		super(properties, spec);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new LootBasketBlockEntity(pos, state);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return join(super.getStateForPlacement(context), context.getLevel(), context.getClickedPos());
	}

	@Override
	public BlockState updateShape(BlockState state, Direction direction, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
		return join(state, level, pos);
	}

	/** The southern or eastern one of a pair shows the whole basket. */
	private BlockState join(BlockState state, BlockGetter level, BlockPos pos) {
		for (Direction side : new Direction[] {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST}) {
			if (level.getBlockState(pos.relative(side)).is(this)) {
				return side == Direction.NORTH || side == Direction.WEST ? state.setValue(DOUBLE, false).setValue(VISIBLE, false)
						: state.setValue(DOUBLE, true).setValue(VISIBLE, true).setValue(BlockStateProperties.HORIZONTAL_FACING, side.getClockWise());
			}
		}
		return state.setValue(DOUBLE, false).setValue(VISIBLE, true);
	}

	@Override
	protected InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof LootBasketBlockEntity basket && !basket.inspect(player) && player instanceof ServerPlayer server) {
			basket.open(server);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
		if (!now.is(this) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof LootBasketBlockEntity basket) {
			basket.spill(LootContainer.nearest(server, pos));
			Containers.dropContents(level, pos, basket);
		}
		super.onRemove(state, level, pos, now, moved);
	}
}
