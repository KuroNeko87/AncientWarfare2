package net.shadowmage.ancientwarfare.core.block;

import net.minecraft.world.level.block.BaseEntityBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.core.blockentity.EngineeringStationBlockEntity;

public class EngineeringStationBlock extends StationBlock {
	private static final MapCodec<EngineeringStationBlock> CODEC = simpleCodec(EngineeringStationBlock::new);

	public EngineeringStationBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {return CODEC;}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new EngineeringStationBlockEntity(pos, state);
	}
}
