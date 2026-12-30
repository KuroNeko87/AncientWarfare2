package net.shadowmage.ancientwarfare.structure.construction;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.LevelReader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

import javax.annotation.Nullable;

/** Builds one building from the materials in the containers beside it. */
public class ConstructionSiteBlock extends BaseEntityBlock {
	private static final MapCodec<ConstructionSiteBlock> CODEC = simpleCodec(ConstructionSiteBlock::new);
	public ConstructionSiteBlock(Properties properties) {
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
		return new ConstructionSiteBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type, AWStructureRegistries.CONSTRUCTION_SITE_BE.get(), (l, p, s, site) -> site.tick());
	}

	@Override
	public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof ConstructionSiteBlockEntity site) {
			AWStructureNetwork.openSite(server, site, true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
		return level.getBlockEntity(pos) instanceof ConstructionSiteBlockEntity site ? site.plan() : super.getCloneItemStack(state, target, level, pos, player);
	}

	/** The plan comes back; what already stands, stays. */
	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
		if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof ConstructionSiteBlockEntity site && !site.finished()) {
			popResource(level, pos, site.plan());
		}
		super.onRemove(state, level, pos, now, moved);
	}
}
