package net.shadowmage.ancientwarfare.automation.warehouse;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.core.block.StationBlock;

public class WarehouseCraftingBlock extends StationBlock {
	private static final MapCodec<WarehouseCraftingBlock> CODEC = simpleCodec(WarehouseCraftingBlock::new);

	public WarehouseCraftingBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new WarehouseCraftingBlockEntity(pos, state);
	}
}
