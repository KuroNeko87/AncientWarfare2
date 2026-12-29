package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

import static net.shadowmage.ancientwarfare.structure.block.DecorProperties.*;

/** Outlines of the furniture, in the measures of 1.12.2. All are given for a block facing north. */
public final class DecorShapes {
	private DecorShapes() {}

	public static Map<Direction, VoxelShape> turned(VoxelShape north) {
		Map<Direction, VoxelShape> out = new EnumMap<>(Direction.class);
		VoxelShape shape = north;
		for (Direction d = Direction.NORTH; !out.containsKey(d); d = d.getClockWise()) {
			out.put(d, shape);
			VoxelShape[] next = {Shapes.empty()};
			shape.forAllBoxes((x0, y0, z0, x1, y1, z1) -> next[0] = Shapes.or(next[0], Shapes.box(1 - z1, y0, x0, 1 - z0, y1, x1)));
			shape = next[0];
		}
		return out;
	}

	private static VoxelShape legs(double inset, double height) {
		double a = inset;
		double b = 16 - inset;
		return Shapes.or(Block.box(a, 0, a, a + 2, height, a + 2), Block.box(b - 2, 0, a, b, height, a + 2), Block.box(a, 0, b - 2, a + 2, height, b), Block.box(b - 2, 0, b - 2, b, height, b));
	}

	/** Lower half with a seat, and a back that goes on into the upper half. */
	public static Function<BlockState, VoxelShape> halves(VoxelShape lower, VoxelShape upper) {
		Map<Direction, VoxelShape> low = turned(lower);
		Map<Direction, VoxelShape> up = turned(upper);
		return s -> ((s.hasProperty(VISIBLE) ? s.getValue(VISIBLE) : s.getValue(PART) == Part.BOTTOM) ? low : up).get(s.getValue(BlockStateProperties.HORIZONTAL_FACING));
	}

	public static final Function<BlockState, VoxelShape> CHAIR = halves(Shapes.or(legs(1, 9), Block.box(1, 9, 1, 15, 11, 15), Block.box(1, 11, 13, 15, 16, 15)), Block.box(1, 0, 13, 15, 9, 15));
	public static final Function<BlockState, VoxelShape> TRIBAL_CHAIR = halves(Shapes.or(Block.box(0, 0, 1, 16, 9, 15), Block.box(0, 9, 13, 16, 16, 15), Block.box(0, 9, 1, 2, 14, 13), Block.box(14, 9, 1, 16, 14, 13)),
			Block.box(0, 0, 13, 16, 9, 15));
	public static final Function<BlockState, VoxelShape> WOODEN_THRONE = halves(Shapes.or(Block.box(0, 0, 1, 16, 8, 16), Block.box(0, 8, 13, 16, 16, 16), Block.box(0, 8, 1, 2, 13, 13), Block.box(14, 8, 1, 16, 13, 13)),
			Block.box(0, 0, 13, 16, 16, 16));
	public static final Function<BlockState, VoxelShape> GOLDEN_THRONE = halves(Shapes.or(Block.box(0, 0, 1, 16, 8, 15), Block.box(0, 8, 13, 16, 16, 15), Block.box(0, 8, 1, 2, 13, 13), Block.box(14, 8, 1, 16, 13, 13)),
			Block.box(0, 0, 13, 16, 16, 15));
	public static final VoxelShape SCISSOR_SEAT = Shapes.or(Block.box(3, 0, 3, 13, 8, 12), Block.box(1.5, 11, 12.5, 14.5, 15.5, 13.5), Block.box(2, 8, 2, 3, 11, 13), Block.box(13, 8, 2, 14, 11, 13));

	public static VoxelShape table(BlockState s) {
		VoxelShape out = Block.box(0, 14, 0, 16, 16, 16);
		out = s.getValue(LEG_NORTHWEST) ? Shapes.or(out, Block.box(0, 0, 0, 2, 14, 2)) : out;
		out = s.getValue(LEG_NORTHEAST) ? Shapes.or(out, Block.box(14, 0, 0, 16, 14, 2)) : out;
		out = s.getValue(LEG_SOUTHEAST) ? Shapes.or(out, Block.box(14, 0, 14, 16, 14, 16)) : out;
		return s.getValue(LEG_SOUTHWEST) ? Shapes.or(out, Block.box(0, 0, 14, 2, 14, 16)) : out;
	}

	public static VoxelShape bench(BlockState s) {
		return s.getValue(BlockStateProperties.HORIZONTAL_AXIS) == Direction.Axis.X ? Block.box(0, 0, 3, 16, 9, 13) : Block.box(3, 0, 0, 13, 9, 16);
	}

	public static VoxelShape coins(BlockState s) {
		double[] heights = {1.6, 4, 6, 9, 13, 13, 15, 16};
		return Block.box(0, 0, 0, 16, heights[s.getValue(SIZE) / 8 - 1], 16);
	}

	/** Base plate, pole or cage, and the arm at the top that points to the back. */
	public static Function<BlockState, VoxelShape> post(VoxelShape base, VoxelShape middle, VoxelShape arm) {
		Map<Direction, VoxelShape> foot = turned(base);
		Map<Direction, VoxelShape> top = turned(arm);
		return s -> {
			boolean visible = s.getValue(VISIBLE);
			boolean bottom = s.getValue(PART) == Part.BOTTOM;
			return visible && bottom ? foot.get(s.getValue(BlockStateProperties.HORIZONTAL_FACING)) : !visible && !bottom ? top.get(s.getValue(BlockStateProperties.HORIZONTAL_FACING)) : middle;
		};
	}

	public static VoxelShape stake(BlockState s) {
		return s.getValue(PART) == Part.BOTTOM ? Block.box(0, 0, 0, 16, 16, 16) : Block.box(6, 0, 6, 10, 16, 10);
	}

	public static VoxelShape totem(BlockState s) {
		Direction facing = s.getValue(BlockStateProperties.HORIZONTAL_FACING);
		boolean x = facing.getAxis() == Direction.Axis.X;
		return switch (s.getValue(TOTEM_PART)) {
			case WINGS -> x ? Block.box(6, 4, 0, 10, 15, 16) : Block.box(0, 4, 6, 16, 15, 10);
			case IRMINSUL_BASE, IRMINSUL_MID -> x ? Block.box(4, 0, 3, 12, 16, 13) : Block.box(3, 0, 4, 13, 16, 12);
			case IRMINSUL_TOP -> x ? Block.box(4, 0, 0, 12, 14, 16) : Block.box(0, 0, 4, 16, 14, 12);
			case IRMINSUL_SIDE -> x ? Block.box(4, 3, 0, 12, 14, 16) : Block.box(0, 3, 4, 16, 14, 12);
			case ELEPHANT_LEFT, ELEPHANT_RIGHT, ELEPHANT_BODY -> Shapes.block();
			case XOLTEC_IDOL_BODY_LEFT, XOLTEC_IDOL_BODY_RIGHT, XOLTEC_IDOL_HEAD_LEFT, XOLTEC_IDOL_HEAD_RIGHT -> switch (facing) {
				case NORTH -> Block.box(0, 0, 0, 16, 16, 8);
				case SOUTH -> Block.box(0, 0, 8, 16, 16, 16);
				case WEST -> Block.box(0, 0, 0, 8, 16, 16);
				default -> Block.box(8, 0, 0, 16, 16, 16);
			};
			default -> Block.box(3, 0, 3, 13, 16, 13);
		};
	}

	public static VoxelShape coffin(BlockState s) {
		if (s.getValue(UPRIGHT)) {
			return Block.box(1, 0, 1, 15, 16, 15);
		}
		return Block.box(0, 0, 0, 16, 10, 16);
	}
}
