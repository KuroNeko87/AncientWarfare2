package net.shadowmage.ancientwarfare.automation.warehouse;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.shadowmage.ancientwarfare.core.access.Owner;

import javax.annotation.Nullable;

/** Remembers who placed it and opens for him and his team. */
public abstract class PartBlock extends BaseEntityBlock {
	protected PartBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		if (!level.isClientSide && placer instanceof Player player && level.getBlockEntity(pos) instanceof PartBlockEntity part) {
			part.setOwner(Owner.of(player));
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer visitor && level.getBlockEntity(pos) instanceof PartBlockEntity part) {
			if (part.mayUse(player)) {
				visitor.openMenu((MenuProvider) part, pos);
			} else {
				player.displayClientMessage(Component.translatable("message.ancientwarfareautomation.not_yours", getName(), part.owner().name()), true);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
		if (!state.is(now.getBlock())) {
			BlockEntity be = level.getBlockEntity(pos);
			if (be instanceof StorageBlockEntity storage) {
				storage.spill();
			} else if (be instanceof InterfaceBlockEntity door) {
				door.spill();
			}
		}
		super.onRemove(state, level, pos, now, moving);
	}

	public static class Interface extends PartBlock {
		private static final MapCodec<Interface> CODEC = simpleCodec(Interface::new);

		public Interface(Properties properties) {
			super(properties);
		}

		@Override
		protected MapCodec<? extends BaseEntityBlock> codec() {
			return CODEC;
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new InterfaceBlockEntity(pos, state);
		}
	}
}
