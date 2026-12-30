package net.shadowmage.ancientwarfare.npc.town;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;

import javax.annotation.Nullable;

/** Where the people of a settlement belong. */
public class TownHallBlock extends BaseEntityBlock {
	private static final MapCodec<TownHallBlock> CODEC = simpleCodec(TownHallBlock::new);
	public TownHallBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {return CODEC;}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new TownHallBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type, AncientWarfareNpc.TOWN_HALL_ENTITY.get(), TownHallBlockEntity::tick);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		if (placer instanceof Player player && level.getBlockEntity(pos) instanceof TownHallBlockEntity hall) {
			hall.setOwner(Owner.of(player));
		}
	}

	@Override
	public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer visitor && level.getBlockEntity(pos) instanceof TownHallBlockEntity hall) {
			if (hall.mayUse(player)) {
				visitor.openMenu(hall, buf -> buf.writeBlockPos(pos));
			} else {
				player.displayClientMessage(Component.translatable("message.ancientwarfarenpc.not_yours", getName(), hall.owner() == null ? "" : hall.owner().name()), true);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
		if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof TownHallBlockEntity hall) {
			hall.spill();
		}
		super.onRemove(state, level, pos, now, moving);
	}
}
