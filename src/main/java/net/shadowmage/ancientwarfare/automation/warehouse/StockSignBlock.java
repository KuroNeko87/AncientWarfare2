package net.shadowmage.ancientwarfare.automation.warehouse;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.Map;

/** Stock viewer or stock linker: a board on the wall behind it. */
public class StockSignBlock extends PartBlock {
	public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	private static final Map<Direction, VoxelShape> SHAPES = Map.of(Direction.WEST, Block.box(14, 6, 0, 16, 14, 16), Direction.EAST, Block.box(0, 6, 0, 2, 14, 16), Direction.SOUTH, Block.box(0, 6, 0, 16, 14, 2), Direction.NORTH, Block.box(0, 6, 14, 16, 14, 16));
	final boolean linker;

	public StockSignBlock(boolean linker, Properties properties) {
		super(properties);
		this.linker = linker;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return simpleCodec(p -> new StockSignBlock(linker, p));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StockSignBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> of) {
		return level.isClientSide ? null : (l, pos, s, sign) -> ((StockSignBlockEntity) sign).tick((ServerLevel) l);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		GlobalPos to = stack.get(Storages.LINKED_TO);
		if (linker && to != null && to.dimension() == level.dimension() && level.getBlockEntity(pos) instanceof StockSignBlockEntity sign) {
			sign.link(to.pos());
		}
	}

	@Override
	protected boolean isSignalSource(BlockState state) {
		return linker;
	}

	@Override
	protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
		return state.getValue(LIT) ? 15 : 0;
	}

	@Override
	protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
		return state.getValue(LIT) && state.getValue(FACING) == side ? 15 : 0;
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
		super.onRemove(state, level, pos, now, moving);
		if (!state.is(now.getBlock()) && state.getValue(LIT)) {
			level.updateNeighborsAt(pos.relative(state.getValue(FACING).getOpposite()), this);
		}
	}
}
