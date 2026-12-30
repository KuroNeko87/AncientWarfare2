package net.shadowmage.ancientwarfare.structure.gate;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.LevelReader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;

/** The solid part of a gate, drawn by the {@link GateEntity}. It hands clicks and blows on and vanishes with its gate. */
public class GateProxyBlock extends BaseEntityBlock {
	private static final MapCodec<GateProxyBlock> CODEC = simpleCodec(GateProxyBlock::new);
	/** The direction the gate is wide in; Y for a lowered drawbridge. */
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	/** The part of an open gate that can still be clicked. */
	public static final BooleanProperty FRAME = BooleanProperty.create("frame");
	private static final VoxelShape WIDE_X = Block.box(0, 0, 6, 16, 16, 10);
	private static final VoxelShape WIDE_Z = Block.box(6, 0, 0, 10, 16, 16);

	public GateProxyBlock(Properties properties) {
		super(properties);
		registerDefaultState(state(Direction.Axis.X, false, false, stateDefinition.any()));
	}

	private static BlockState state(Direction.Axis axis, boolean open, boolean frame, BlockState from) {
		return from.setValue(AXIS, axis).setValue(OPEN, open).setValue(FRAME, frame);
	}

	static BlockState state(Direction.Axis axis, boolean open, boolean frame) {
		return state(axis, open, frame, AWStructureRegistries.GATE_PROXY.get().defaultBlockState());
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, OPEN, FRAME);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (state.getValue(OPEN) && !state.getValue(FRAME)) {
			return Shapes.empty();
		}
		return switch (state.getValue(AXIS)) {
			case X -> WIDE_X;
			case Z -> WIDE_Z;
			case Y -> Shapes.block();
		};
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(OPEN) ? Shapes.empty() : getShape(state, level, pos, context);
	}

	@Override
	public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return true;
	}

	@Override
	public boolean isPathfindable(BlockState state, PathComputationType type) {
		return state.getValue(OPEN);
	}

	@Override
	public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof GateProxyBlockEntity proxy && proxy.gate() != null) {
			proxy.gate().used(player);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void attack(BlockState state, Level level, BlockPos pos, Player player) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof GateProxyBlockEntity proxy && proxy.gate() != null) {
			proxy.gate().hurt(level.damageSources().playerAttack(player), (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE));
		}
	}

	@Override
	public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
		return level.getBlockEntity(pos) instanceof GateProxyBlockEntity proxy && proxy.gate() != null ? proxy.gate().getPickResult() : ItemStack.EMPTY;
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {return CODEC;}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new GateProxyBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type, AWStructureRegistries.GATE_PROXY_BE.get(), (l, p, s, proxy) -> proxy.tick());
	}
}
