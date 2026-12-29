package net.shadowmage.ancientwarfare.structure.loot;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

/** Looks like a chest. It always stays single, because each one has its own loot. */
public class AdvancedLootChestBlock extends ChestBlock {
	public AdvancedLootChestBlock(Properties properties) {
		super(properties, AWStructureRegistries.LOOT_CHEST_BE::get);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new AdvancedLootChestBlockEntity(pos, state);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return super.getStateForPlacement(context).setValue(TYPE, ChestType.SINGLE);
	}

	@Override
	public BlockState updateShape(BlockState state, net.minecraft.core.Direction direction, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
		return super.updateShape(state, direction, other, level, pos, otherPos).setValue(TYPE, ChestType.SINGLE);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof AdvancedLootChestBlockEntity chest && !chest.inspect(player) && player instanceof ServerPlayer server
				&& !isChestBlockedAt(level, pos)) {
			chest.open(server);
			net.minecraft.world.entity.monster.piglin.PiglinAi.angerNearbyPiglins(player, true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
		if (!now.is(this) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof AdvancedLootChestBlockEntity chest) {
			chest.spill(LootContainer.nearest(server, pos));
		}
		super.onRemove(state, level, pos, now, moved);
	}
}
