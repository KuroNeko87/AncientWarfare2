package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties.Coffin;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties.Part;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties.RackPart;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties.Totem;

import java.util.LinkedHashMap;
import java.util.Map;

import static net.shadowmage.ancientwarfare.structure.block.DecorProperties.*;

/** How a piece of furniture fills more than one block. The main block is always the lowest, or the one that was clicked. */
public enum Layout {
	SINGLE {
		@Override
		public boolean isMain(BlockState state) {
			return true;
		}

		@Override
		void parts(BlockState main, Direction facing, Map<BlockPos, BlockState> out) {}
	},
	/** Two high, the upper half unseen. */
	TALL {
		@Override
		void parts(BlockState main, Direction facing, Map<BlockPos, BlockState> out) {
			out.put(BlockPos.ZERO.above(), main.setValue(VISIBLE, false));
		}
	},
	THRONE {
		@Override
		public boolean isMain(BlockState state) {
			return state.getValue(PART) == Part.BOTTOM;
		}

		@Override
		void parts(BlockState main, Direction facing, Map<BlockPos, BlockState> out) {
			out.put(BlockPos.ZERO.above(), main.setValue(PART, Part.TOP));
		}
	},
	IDOL {
		@Override
		public boolean isMain(BlockState state) {
			return state.getValue(BOTTOM_PART);
		}

		@Override
		void parts(BlockState main, Direction facing, Map<BlockPos, BlockState> out) {
			out.put(BlockPos.ZERO.above(), main.setValue(BOTTOM_PART, false));
		}
	},
	/** Four high, made of two models of two blocks each. */
	POST {
		@Override
		public boolean isMain(BlockState state) {
			return state.getValue(VISIBLE) && state.getValue(PART) == Part.BOTTOM;
		}

		@Override
		void parts(BlockState main, Direction facing, Map<BlockPos, BlockState> out) {
			out.put(BlockPos.ZERO.above(), main.setValue(VISIBLE, false));
			out.put(BlockPos.ZERO.above(2), main.setValue(PART, Part.TOP));
			out.put(BlockPos.ZERO.above(3), main.setValue(PART, Part.TOP).setValue(VISIBLE, false));
		}
	},
	STAKE {
		@Override
		public boolean isMain(BlockState state) {
			return state.getValue(PART) == Part.BOTTOM;
		}

		@Override
		void parts(BlockState main, Direction facing, Map<BlockPos, BlockState> out) {
			BlockState top = main.setValue(PART, Part.TOP).setValue(ON_FIRE, false);
			out.put(BlockPos.ZERO.above(), top);
			out.put(BlockPos.ZERO.above(2), top.setValue(VISIBLE, false));
		}
	},
	RACK {
		@Override
		public boolean isMain(BlockState state) {
			return state.getValue(VISIBLE) && state.getValue(RACK_PART) == RackPart.SOUTH;
		}

		@Override
		void parts(BlockState main, Direction facing, Map<BlockPos, BlockState> out) {
			Direction back = facing.getOpposite();
			out.put(BlockPos.ZERO.relative(back), main.setValue(VISIBLE, false));
			out.put(BlockPos.ZERO.relative(back, 2), main.setValue(RACK_PART, RackPart.NORTH));
			out.put(BlockPos.ZERO.relative(back, 3), main.setValue(RACK_PART, RackPart.NORTH).setValue(VISIBLE, false));
		}
	},
	TOTEM {
		@Override
		void parts(BlockState main, Direction facing, Map<BlockPos, BlockState> out) {
			BlockPos zero = BlockPos.ZERO;
			BlockPos right = zero.relative(facing.getClockWise());
			BlockPos left = zero.relative(facing.getCounterClockWise());
			BlockState hidden = main.setValue(VISIBLE, false);
			switch (main.getValue(TOTEM_PART)) {
				case BASE -> out.put(zero.above(), hidden);
				case TOP -> {
					out.put(zero.above(), hidden.setValue(TOTEM_PART, Totem.BASE));
					out.put(right, turned(main, Totem.WINGS, facing.getOpposite()));
					out.put(left, turned(main, Totem.WINGS, facing));
				}
				case IRMINSUL_TOP -> {
					out.put(right, turned(main, Totem.IRMINSUL_SIDE, facing.getOpposite()));
					out.put(left, turned(main, Totem.IRMINSUL_SIDE, facing));
				}
				case ELEPHANT_BODY -> {
					out.put(zero.above(), hidden);
					out.put(right, turned(main, Totem.ELEPHANT_RIGHT, facing));
					out.put(right.above(), turned(hidden, Totem.ELEPHANT_RIGHT, facing));
					out.put(left, turned(main, Totem.ELEPHANT_LEFT, facing));
					out.put(left.above(), turned(hidden, Totem.ELEPHANT_LEFT, facing));
				}
				case XOLTEC_IDOL_BODY_LEFT -> {
					out.put(right, turned(main, Totem.XOLTEC_IDOL_BODY_RIGHT, facing));
					out.put(right.above(), turned(main, Totem.XOLTEC_IDOL_HEAD_RIGHT, facing));
					out.put(right.above(2), turned(hidden, Totem.XOLTEC_IDOL_HEAD_RIGHT, facing));
					out.put(zero.above(), turned(main, Totem.XOLTEC_IDOL_HEAD_LEFT, facing));
					out.put(zero.above(2), turned(hidden, Totem.XOLTEC_IDOL_HEAD_LEFT, facing));
				}
				default -> {}
			}
		}
	},
	/** Lying three long, or standing three high. */
	WOODEN_COFFIN {
		@Override
		public boolean isMain(BlockState state) {
			return state.getValue(COFFIN_PART) == 0;
		}

		@Override
		void parts(BlockState main, Direction facing, Map<BlockPos, BlockState> out) {
			Coffin way = main.getValue(COFFIN_DIRECTION);
			for (int i = 1; i < 3; i++) {
				out.put(main.getValue(UPRIGHT) ? BlockPos.ZERO.above(i) : BlockPos.ZERO.relative(way.facing(), i), main.setValue(COFFIN_PART, i));
			}
		}
	},
	/** Four long and two wide. */
	STONE_COFFIN {
		@Override
		public boolean isMain(BlockState state) {
			return state.getValue(STONE_COFFIN_PART) == 0;
		}

		@Override
		void parts(BlockState main, Direction facing, Map<BlockPos, BlockState> out) {
			for (int i = 1; i < 8; i++) {
				BlockPos at = BlockPos.ZERO.relative(facing, i & 3);
				out.put(i < 4 ? at : at.relative(facing.getCounterClockWise()), main.setValue(STONE_COFFIN_PART, i));
			}
		}
	};

	/** Farthest any part is from its main block. */
	private static final int REACH = 3;

	public boolean isMain(BlockState state) {
		return state.getValue(VISIBLE);
	}

	abstract void parts(BlockState main, Direction facing, Map<BlockPos, BlockState> out);

	/** The other blocks of a piece, by offset from its main block. */
	public Map<BlockPos, BlockState> parts(BlockState main) {
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		if (this != SINGLE && isMain(main)) {
			parts(main, main.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? main.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH, out);
		}
		return out;
	}

	/** Where the main block of the piece at {@code pos} stands, or null if this is a leftover part. */
	@javax.annotation.Nullable
	public BlockPos main(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
		if (this == SINGLE) {
			return pos;
		}
		for (BlockPos at : BlockPos.betweenClosed(pos.offset(-REACH, -REACH, -REACH), pos.offset(REACH, 0, REACH))) {
			BlockState other = level.getBlockState(at);
			if (other.is(state.getBlock()) && isMain(other) && !at.equals(pos) && state.equals(parts(other).get(pos.subtract((Vec3i) at)))) {
				return at.immutable();
			}
		}
		return isMain(state) ? pos : null;
	}

	private static BlockState turned(BlockState state, Totem part, Direction facing) {
		return state.setValue(TOTEM_PART, part).setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
	}

}
