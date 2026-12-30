package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.LevelReader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

/** Only its figure is seen. Everybody can walk through it, as before. */
public class StatueBlock extends DecorBlock implements EntityBlock {
	public StatueBlock(Properties properties, Spec spec) {
		super(properties, spec);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StatueBlockEntity(pos, state);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.ENTITYBLOCK_ANIMATED;
	}

	/** With its pose. */
	@Override
	public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
		ItemStack stack = new ItemStack(this);
		if (level.getBlockEntity(pos) instanceof StatueBlockEntity statue) {
			CompoundTag tag = new CompoundTag();
			tag.put(StatueBlockEntity.POSE, statue.pose().copy());
			BlockItem.setBlockEntityData(stack, statue.getType(), tag);
		}
		return stack;
	}

	@Override
	protected InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || !player.canUseGameMasterBlocks() || AWStructureNetwork.holdsTool(player)) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof StatueBlockEntity statue) {
			BlockSettings.open(server, statue);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
