package net.shadowmage.ancientwarfare.structure.encounter;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.item.BlockItem;
import net.shadowmage.ancientwarfare.core.item.ItemData;
import net.minecraft.world.level.LevelReader;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

/** Invisible in most buildings. It has no drops, and gives its experience when broken. */
public class AdvancedSpawnerBlock extends BaseEntityBlock {
	private static final MapCodec<AdvancedSpawnerBlock> CODEC = simpleCodec(AdvancedSpawnerBlock::new);
	public static final BooleanProperty TRANSPARENT = BooleanProperty.create("transparent");

	public AdvancedSpawnerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(TRANSPARENT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(TRANSPARENT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		CompoundTag tag = ItemData.blockEntity(context.getItemInHand());
		return defaultBlockState().setValue(TRANSPARENT, tag.getCompound("spawnerSettings").getBoolean("transparent"));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {return CODEC;}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new AdvancedSpawnerBlockEntity(pos, state);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return state.getValue(TRANSPARENT) ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	/** Creatures about to be placed inside must not count the spawner as an obstacle; everyone in the world does. */
	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return context instanceof EntityCollisionContext e && e.getEntity() != null && !e.getEntity().isAddedToLevel() ? Shapes.empty() : Shapes.block();
	}

	@Override
	public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return true;
	}

	@Override
	public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1.0F;
	}

	@Override
	public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
		if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof AdvancedSpawnerBlockEntity spawner) {
			spawner.redstone(server);
		}
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (level instanceof ServerLevel server && !player.isCreative() && level.getBlockEntity(pos) instanceof AdvancedSpawnerBlockEntity spawner
				&& spawner.encounter() != null && spawner.encounter().reward().experience() > 0) {
			ExperienceOrb.award(server, pos.getCenter(), spawner.encounter().reward().experience());
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.canUseGameMasterBlocks() || AWStructureNetwork.holdsTool(player)) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof AdvancedSpawnerBlockEntity spawner) {
			BlockSettings.open(server, spawner);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
		ItemStack stack = new ItemStack(this);
		if (level.getBlockEntity(pos) instanceof AdvancedSpawnerBlockEntity spawner) {
			BlockItem.setBlockEntityData(stack, spawner.getType(), spawner.asGuardPost(level.registryAccess()));
		}
		return stack;
	}
}
