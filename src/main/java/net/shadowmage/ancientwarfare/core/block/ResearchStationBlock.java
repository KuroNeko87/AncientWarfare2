package net.shadowmage.ancientwarfare.core.block;

import net.minecraft.world.level.block.BaseEntityBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.shadowmage.ancientwarfare.core.blockentity.ResearchStationBlockEntity;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;

import javax.annotation.Nullable;

public class ResearchStationBlock extends StationBlock {
	public static final BooleanProperty HAS_BOOK = BlockStateProperties.HAS_BOOK;

	private static final MapCodec<ResearchStationBlock> CODEC = simpleCodec(ResearchStationBlock::new);

	public ResearchStationBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(HAS_BOOK, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(HAS_BOOK);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {return CODEC;}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ResearchStationBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type, AWCoreRegistries.RESEARCH_STATION_BE.get(), (l, p, s, be) -> be.serverTick());
	}
}
