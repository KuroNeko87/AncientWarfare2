package net.shadowmage.ancientwarfare.structure.marker;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.shadowmage.ancientwarfare.structure.client.StructureClient;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;

/** Creative-only note left inside a building: "loot here", "guard here". Becomes the real thing once, when the exported building is placed. */
public class BuildingMarkerBlock extends BaseEntityBlock {
	private static final MapCodec<BuildingMarkerBlock> CODEC = simpleCodec(BuildingMarkerBlock::new);
	public static final EnumProperty<MarkerKind> KIND = EnumProperty.create("kind", MarkerKind.class);
	private static final VoxelShape SHAPE = box(4, 0, 4, 12, 8, 12);

	public BuildingMarkerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(KIND, MarkerKind.LOOT));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
		builder.add(KIND);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {return CODEC;}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new BuildingMarkerBlockEntity(pos, state);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.canUseGameMasterBlocks()) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide && level.getBlockEntity(pos) instanceof BuildingMarkerBlockEntity marker) {
			StructureClient.openMarker(marker);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type, AWStructureRegistries.BUILDING_MARKER_BE.get(), BuildingMarkerBlockEntity::serverTick);
	}
}
