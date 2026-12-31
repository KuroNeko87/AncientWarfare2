package net.shadowmage.ancientwarfare.automation.torque;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.block.Turning;

import javax.annotation.Nullable;
import java.util.function.BiFunction;

/** A torque machine. This one stands upright; {@link SixWay} can also point up and down. */
public class TorqueBlock extends BaseEntityBlock implements Turning {
	final TorqueTier tier;
	private final BiFunction<BlockPos, BlockState, ? extends TorqueBlockEntity> entity;
	/** Whether the front looks at whoever placed it, and not away. */
	private final boolean towards;

	public TorqueBlock(TorqueTier tier, BiFunction<BlockPos, BlockState, ? extends TorqueBlockEntity> entity, boolean towards, Properties properties) {
		super(properties);
		this.tier = tier;
		this.entity = entity;
		this.towards = towards;
		registerDefaultState(stateDefinition.any().setValue(facing(), Direction.NORTH));
	}

	DirectionProperty facing() {
		return BlockStateProperties.HORIZONTAL_FACING;
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return simpleCodec(p -> new TorqueBlock(tier, entity, towards, p));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(facing());
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction away = context.getHorizontalDirection();
		return defaultBlockState().setValue(facing(), towards ? away.getOpposite() : away);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(facing(), rotation.rotate(state.getValue(facing())));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(facing())));
	}

	@Override
	public BlockState turned(BlockState state, Direction hit) {
		return hit.getAxis() == Direction.Axis.Y ? state.setValue(facing(), state.getValue(facing()).getClockWise()) : state;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return entity.apply(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> of) {
		return level.isClientSide ? (l, pos, s, machine) -> ((TorqueBlockEntity) machine).clientTick() : (l, pos, s, machine) -> ((TorqueBlockEntity) machine).serverTick((ServerLevel) l);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		if (!level.isClientSide && placer instanceof Player player && level.getBlockEntity(pos) instanceof HandCrankBlockEntity crank) {
			crank.setOwner(Owner.of(player));
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof TorqueBlockEntity machine) {
			if (machine instanceof StirlingBlockEntity engine) {
				player.openMenu(engine);
			} else if (player.getMainHandItem().isEmpty()) {
				player.displayClientMessage(machine.values(), false);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
		if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof StirlingBlockEntity engine) {
			popResource(level, pos, engine.fuel.getStackInSlot(0));
		}
		super.onRemove(state, level, pos, now, moving);
	}

	/** Points where one looks; on a floor or a ceiling, into it. */
	public static class SixWay extends TorqueBlock {
		public SixWay(TorqueTier tier, BiFunction<BlockPos, BlockState, ? extends TorqueBlockEntity> entity, Properties properties) {
			super(tier, entity, false, properties);
		}

		@Override
		DirectionProperty facing() {
			return BlockStateProperties.FACING;
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			Direction hit = context.getClickedFace();
			return hit.getAxis() == Direction.Axis.Y ? defaultBlockState().setValue(facing(), hit.getOpposite()) : super.getStateForPlacement(context);
		}

		@Override
		public BlockState turned(BlockState state, Direction hit) {
			Direction now = state.getValue(facing());
			return now.getAxis() == hit.getAxis() ? state : state.setValue(facing(), now.getClockWise(hit.getAxis()));
		}
	}
}
