package net.shadowmage.ancientwarfare.structure.construction;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.shadowmage.ancientwarfare.structure.block.DecorBlock;
import net.shadowmage.ancientwarfare.structure.client.StructureClient;

/** Where plans for construction sites are drawn. */
public class DraftingStationBlock extends DecorBlock {
	public DraftingStationBlock(Properties properties, Spec spec) {
		super(properties, spec);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (level.isClientSide) {
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> StructureClient.openDrafting(pos));
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
