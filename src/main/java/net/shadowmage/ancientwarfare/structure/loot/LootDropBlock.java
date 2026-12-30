package net.shadowmage.ancientwarfare.structure.loot;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.shadowmage.ancientwarfare.structure.block.DecorBlock;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties.Coffin;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties.Stone;
import net.shadowmage.ancientwarfare.structure.block.Layout;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import java.util.ArrayList;
import java.util.List;

import static net.shadowmage.ancientwarfare.structure.block.DecorProperties.*;

/** Urns give their loot when broken, runestones and coffins also when used. Coffins take a moment to open. */
public class LootDropBlock extends DecorBlock implements EntityBlock {
	public static final int WOODEN_LID = 20;
	public static final int STONE_LID = 60;

	public LootDropBlock(Properties properties, Spec spec) {
		super(properties, spec);
	}

	private boolean coffin() {
		return layout() == Layout.WOODEN_COFFIN || layout() == Layout.STONE_COFFIN;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new LootDropBlockEntity(pos, state);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return coffin() ? layout().isMain(state) ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.INVISIBLE : super.getRenderShape(state);
	}

	/** A wooden coffin lies down if there is room behind the clicked block, and stands otherwise. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		if (layout() == Layout.STONE_COFFIN) {
			BlockState state = fromItem(defaultBlockState(), context.getItemInHand()).setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection());
			return room(context, state) ? state : null;
		}
		if (layout() != Layout.WOODEN_COFFIN) {
			return super.getStateForPlacement(context);
		}
		BlockState state = fromItem(defaultBlockState(), context.getItemInHand());
		BlockState lying = state.setValue(COFFIN_DIRECTION, Coffin.values()[Math.floorMod(context.getHorizontalDirection().get2DDataValue() + 2, 4) * 2]);
		if (room(context, lying)) {
			return lying;
		}
		BlockState standing = state.setValue(UPRIGHT, true).setValue(COFFIN_DIRECTION, Coffin.values()[Math.floorMod(Math.round((context.getRotation() + 180.0F) / 45.0F), 8)]);
		return room(context, standing) ? standing : null;
	}

	/** Loot may sit in any block of a coffin, because mirroring a building makes another one the first. */
	private List<LootDropBlockEntity> pieces(Level level, BlockPos main) {
		List<LootDropBlockEntity> out = new ArrayList<>();
		BlockState state = level.getBlockState(main);
		if (state.is(this) && level.getBlockEntity(main) instanceof LootDropBlockEntity first) {
			out.add(first);
			layout().parts(state).keySet().forEach(offset -> {
				if (level.getBlockEntity(main.offset(offset)) instanceof LootDropBlockEntity piece) {
					out.add(piece);
				}
			});
		}
		return out;
	}

	@Override
	protected InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		BlockPos main = layout().main(level, pos, state);
		if (main == null) {
			return InteractionResult.PASS;
		}
		List<LootDropBlockEntity> pieces = pieces(level, main);
		if (pieces.isEmpty()) {
			return InteractionResult.PASS;
		}
		LootDropBlockEntity shown = pieces.stream().filter(p -> !p.loot().tag().isEmpty()).findFirst().orElse(pieces.get(0));
		if (shown.inspect(player)) {
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		boolean runestone = state.hasProperty(GRAVESTONE) && state.getValue(GRAVESTONE) >= 6;
		if (runestone && player instanceof ServerPlayer server) {
			shown.spill(server);
		}
		if (coffin() && !pieces.get(0).isOpen() && !level.isClientSide) {
			pieces.get(0).open(level.getGameTime());
			level.playSound(null, main, sound(state), SoundSource.BLOCKS, 1.0F, 1.0F);
			level.scheduleTick(main, this, layout() == Layout.STONE_COFFIN ? STONE_LID : WOODEN_LID);
		}
		return coffin() || runestone ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
	}

	private static SoundEvent sound(BlockState state) {
		if (!state.hasProperty(STONE)) {
			return AWStructureRegistries.COFFIN_OPENS.get();
		}
		Stone stone = state.getValue(DecorProperties.STONE);
		return switch (stone) {
			case STONE -> AWStructureRegistries.STONE_COFFIN_OPENS.get();
			case SANDSTONE -> AWStructureRegistries.SANDSTONE_SARCOPHAGUS_OPENS.get();
			case PRISMARINE -> AWStructureRegistries.PRISMARINE_COFFIN_OPENS.get();
			case DEMONIC -> AWStructureRegistries.DEMONIC_COFFIN_OPENS.get();
		};
	}

	/** The lid has come to rest. */
	@Override
	public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (coffin() && layout().isMain(state)) {
			pieces(level, pos).forEach(p -> p.spill(LootContainer.nearest(level, pos)));
		}
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
		if (!now.is(this) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof LootDropBlockEntity be) {
			be.spill(LootContainer.nearest(server, pos));
		}
		super.onRemove(state, level, pos, now, moved);
	}
}
