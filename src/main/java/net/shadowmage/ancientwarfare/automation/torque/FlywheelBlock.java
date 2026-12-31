package net.shadowmage.ancientwarfare.automation.torque;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FlywheelBlock extends WheelBlock {
	final TorqueTier tier;

	public FlywheelBlock(TorqueTier tier, Properties properties) {
		super(properties);
		this.tier = tier;
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return simpleCodec(p -> new FlywheelBlock(tier, p));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new FlywheelBlockEntity(pos, state);
	}
}
