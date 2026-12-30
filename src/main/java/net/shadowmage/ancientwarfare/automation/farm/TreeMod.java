package net.shadowmage.ancientwarfare.automation.farm;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.automation.compat.DynamicTrees;
import net.shadowmage.ancientwarfare.core.access.Integration;

import javax.annotation.Nullable;
import java.util.List;

/** Trees that another mod grows, fells and plants in its own way, as a whole. */
public interface TreeMod {
	/** @param logs how much wood is in it; @param grown whether it has stopped growing; @param branches every block of wood */
	record Tree(double logs, boolean grown, List<BlockPos> branches) {}

	/** Null if there is none, or if it is switched off; then its trees are left alone. */
	@Nullable
	static TreeMod get() {
		return Integration.DYNAMIC_TREES.active() ? DynamicTrees.INSTANCE : null;
	}

	boolean isSeed(ItemStack stack);

	/** Whether that ground is its own, with or without a tree on it. */
	boolean isGround(BlockState state);

	/** Plants one, if it can grow there and stands far enough from other trees. */
	boolean plant(ServerLevel level, BlockPos pos, ItemStack seed, int spacing);

	/** A sapling that can be fertilized. */
	boolean isSapling(BlockState state);

	/** The tree whose foot is there. */
	@Nullable
	Tree tree(ServerLevel level, BlockPos foot);

	/** The logs and sticks it would give, about as many as it will. */
	List<ItemStack> wood(ServerLevel level, BlockPos foot, ItemStack axe);

	/** Takes the tree away. @return all it gives */
	List<ItemStack> fell(ServerLevel level, BlockPos foot, Player by, ItemStack axe);

	boolean isFruit(BlockState state);

	boolean isRipe(BlockState state);
}
