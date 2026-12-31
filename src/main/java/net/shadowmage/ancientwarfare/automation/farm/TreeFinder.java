package net.shadowmage.ancientwarfare.automation.farm;

import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.function.Predicate;

/** Which blocks belong to a tree. As in 1.12.2, with a limit to how many blocks are looked at. */
public final class TreeFinder {
	/** Sideways from the block where it starts. */
	private static final int WIDEST = 15;
	private static final int MOST = 20_000;

	/** The farthest blocks first, the lowest trunk last. */
	public record Tree(List<BlockPos> trunk, List<BlockPos> leaves) {
		static final Tree NONE = new Tree(List.of(), List.of());
	}

	private TreeFinder() {}

	public static Tree find(ServerLevel level, BlockPos from) {
		BlockState state = level.getBlockState(from);
		if (state.is(AncientWarfareAutomation.NOT_FELLED)) {
			return Tree.NONE;
		}
		if (state.is(Blocks.CHORUS_PLANT)) {
			return new Tree(chorus(level, from), List.of());
		}
		Farming.Entry known = Farming.tree(state);
		if (known != null) {
			return find(level, from, known::matches, known.leaves()::has, known.search(), known.height());
		}
		if (!isLog(state)) {
			return Tree.NONE;
		}
		// Logs of the same mod, but not what somebody has stripped: that is a house, not a tree.
		String mod = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace();
		return find(level, from, s -> isLog(s) && BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals(mod), s -> s.is(BlockTags.LEAVES), Farming.Search.CONNECTED_UP_OR_LEVEL, 5);
	}

	private static boolean isLog(BlockState state) {
		ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		return state.is(BlockTags.LOGS) && !id.getPath().contains("stripped");
	}

	private static Tree find(ServerLevel level, BlockPos from, Predicate<BlockState> trunk, Predicate<BlockState> leaf, Farming.Search search, int leafDistance) {
		ArrayDeque<BlockPos> trunks = new ArrayDeque<>();
		ArrayDeque<BlockPos> leaves = new ArrayDeque<>();
		trunks.add(from);
		// The trunk itself, which may be two or more blocks thick; branches do not count for how far away leaves may be.
		int[] thick = {from.getX(), from.getZ(), from.getX(), from.getZ()};
		Set<BlockPos> seen = new HashSet<>(Set.of(from));
		Queue<BlockPos> open = new ArrayDeque<>(Set.of(from));
		while (!open.isEmpty() && seen.size() < MOST) {
			BlockPos at = open.remove();
			for (int y = -1; y <= 1; y++) {
				for (int z = -1; z <= 1; z++) {
					for (int x = -1; x <= 1; x++) {
						BlockPos p = at.offset(x, y, z);
						if (!search.takes(x, y, z) || Math.abs(p.getX() - from.getX()) > WIDEST || Math.abs(p.getZ() - from.getZ()) > WIDEST || !seen.add(p) || !level.isLoaded(p)) {
							continue;
						}
						BlockState state = level.getBlockState(p);
						if (trunk.test(state)) {
							trunks.addFirst(p);
							open.add(p);
							if (away(thick, p) <= 1) {
								thick[0] = Math.min(thick[0], p.getX());
								thick[1] = Math.min(thick[1], p.getZ());
								thick[2] = Math.max(thick[2], p.getX());
								thick[3] = Math.max(thick[3], p.getZ());
							}
						} else if (leaf.test(state) && away(thick, p) <= leafDistance) {
							leaves.addFirst(p);
							open.add(p);
						}
					}
				}
			}
		}
		return new Tree(List.copyOf(trunks), List.copyOf(leaves));
	}

	private static int away(int[] box, BlockPos p) {
		return Math.max(Math.max(box[0] - p.getX(), p.getX() - box[2]), Math.max(box[1] - p.getZ(), p.getZ() - box[3]));
	}

	// ---- chorus: only branches that have finished growing

	private static List<BlockPos> chorus(ServerLevel level, BlockPos from) {
		List<BlockPos> out = new ArrayList<>();
		branch(level, from, Direction.DOWN, new HashSet<>(), out);
		return out;
	}

	/** @return whether everything from here on has finished growing; what has is in the list, the ends first */
	private static boolean branch(ServerLevel level, BlockPos start, Direction back, Set<BlockPos> seen, List<BlockPos> out) {
		List<BlockPos> stalk = new ArrayList<>();
		BlockPos at = start;
		boolean done = true;
		while (seen.size() < MOST && seen.add(at)) {
			stalk.add(0, at);
			BlockState state = level.getBlockState(at);
			if (state.is(Blocks.CHORUS_FLOWER)) {
				done = state.getValue(ChorusFlowerBlock.AGE) == 5;
				break;
			}
			List<Direction> on = new ArrayList<>();
			for (Direction d : Direction.values()) {
				BlockState there = level.getBlockState(at.relative(d));
				if (d != Direction.DOWN && d != back && (there.is(Blocks.CHORUS_PLANT) || there.is(Blocks.CHORUS_FLOWER))) {
					on.add(d);
				}
			}
			if (on.size() == 1) {
				at = at.relative(on.get(0));
				back = on.get(0).getOpposite();
				continue;
			}
			for (Direction d : on) {
				done &= branch(level, at.relative(d), d.getOpposite(), seen, out);
			}
			break;
		}
		if (done) {
			out.addAll(stalk);
		}
		return done;
	}
}
