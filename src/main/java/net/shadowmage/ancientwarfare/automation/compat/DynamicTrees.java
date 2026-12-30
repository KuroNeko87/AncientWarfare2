package net.shadowmage.ancientwarfare.automation.compat;

import com.dtteam.dynamictrees.api.network.BranchDestructionData;
import com.dtteam.dynamictrees.api.network.MapSignal;
import com.dtteam.dynamictrees.api.network.NodeInspector;
import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.dtteam.dynamictrees.block.fruit.FruitBlock;
import com.dtteam.dynamictrees.block.pod.PodBlock;
import com.dtteam.dynamictrees.block.sapling.DynamicSaplingBlock;
import com.dtteam.dynamictrees.block.soil.SoilBlock;
import com.dtteam.dynamictrees.item.Seed;
import com.dtteam.dynamictrees.systems.nodemapper.NetVolumeNode;
import com.dtteam.dynamictrees.tree.TreeHelper;
import com.dtteam.dynamictrees.tree.species.Species;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.automation.farm.TreeMod;

import java.util.ArrayList;
import java.util.List;

/** Dynamic Trees 1.7. Nothing outside this class names it, and nobody comes here without it. */
public final class DynamicTrees implements TreeMod {
	public static final TreeMod INSTANCE = new DynamicTrees();

	private DynamicTrees() {}

	private static final class Wood implements NodeInspector {
		final List<BlockPos> branches = new ArrayList<>();

		@Override
		public boolean run(BlockState state, LevelAccessor level, BlockPos pos, Direction from) {
			if (TreeHelper.isBranch(state)) {
				branches.add(pos.immutable());
			}
			return true;
		}

		@Override
		public boolean returnRun(BlockState state, LevelAccessor level, BlockPos pos, Direction from) {
			return false;
		}
	}

	@Override
	public boolean isSeed(ItemStack stack) {
		return stack.getItem() instanceof Seed seed && seed.getSpecies().isValid();
	}

	@Override
	public boolean isGround(BlockState state) {
		return TreeHelper.isRooty(state);
	}

	@Override
	public boolean plant(ServerLevel level, BlockPos pos, ItemStack stack, int spacing) {
		if (!(stack.getItem() instanceof Seed seed) || !seed.getSpecies().selfOrLocationOverride(level, pos).isAcceptableSoil(level, pos.below(), level.getBlockState(pos.below()))) {
			return false;
		}
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(1 - spacing, 0, 1 - spacing), pos.offset(spacing - 1, 0, spacing - 1))) {
			if (level.isLoaded(p) && (TreeHelper.isBranch(level.getBlockState(p)) || level.getBlockState(p).getBlock() instanceof DynamicSaplingBlock)) {
				return false;
			}
		}
		if (!seed.doPlanting(level, pos, null, stack)) {
			return false;
		}
		stack.shrink(1);
		return true;
	}

	@Override
	public boolean isSapling(BlockState state) {
		return state.getBlock() instanceof DynamicSaplingBlock;
	}

	@Override
	public Tree tree(ServerLevel level, BlockPos foot) {
		BlockPos root = foot.below();
		BlockState ground = level.getBlockState(root);
		SoilBlock soil = TreeHelper.getRooty(ground);
		if (soil == null || !TreeHelper.isBranch(level.getBlockState(foot))) {
			return null;
		}
		NetVolumeNode volume = new NetVolumeNode();
		Wood wood = new Wood();
		TreeHelper.startAnalysisFromRoot(level, root, new MapSignal(volume, wood));
		return new Tree(volume.getVolume().getVolume(), soil.getFertility(ground, level, root) == 0, wood.branches);
	}

	/** As that mod does for a player's axe: a quarter more for each level of Fortune. */
	private static List<ItemStack> wood(ServerLevel level, Species species, NetVolumeNode.Volume volume, ItemStack axe) {
		int fortune = axe.getEnchantmentLevel(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.FORTUNE));
		volume.multiplyVolume(1.0D + 0.25D * fortune);
		return new ArrayList<>(species.getBranchesDrops(level, volume, axe));
	}

	@Override
	public List<ItemStack> wood(ServerLevel level, BlockPos foot, ItemStack axe) {
		NetVolumeNode volume = new NetVolumeNode();
		TreeHelper.startAnalysisFromRoot(level, foot.below(), new MapSignal(volume));
		return wood(level, TreeHelper.getExactSpecies(level, foot), volume.getVolume(), axe);
	}

	@Override
	public List<ItemStack> fell(ServerLevel level, BlockPos foot, Player by, ItemStack axe) {
		BlockState state = level.getBlockState(foot);
		BranchBlock branch = TreeHelper.getBranch(state);
		if (branch == null) {
			return List.of();
		}
		level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, foot, Block.getId(state));
		by.setItemInHand(InteractionHand.MAIN_HAND, axe);
		List<ItemStack> all;
		try {
			BranchDestructionData felled = branch.destroyBranchFromNode(level, foot, Direction.DOWN, false, by);
			all = wood(level, felled.species, felled.woodVolume, axe);
			felled.leavesDrops.forEach(d -> all.add(d.stack));
		} finally {
			by.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		}
		BlockState ground = level.getBlockState(foot.below());
		SoilBlock soil = TreeHelper.getRooty(ground);
		if (soil != null) {
			soil.doDecay(level, foot.below(), ground); // else it takes a while until the ground is ordinary again
		}
		return all;
	}

	@Override
	public boolean isFruit(BlockState state) {
		return state.getBlock() instanceof FruitBlock || state.getBlock() instanceof PodBlock;
	}

	@Override
	public boolean isRipe(BlockState state) {
		return state.getBlock() instanceof FruitBlock fruit ? fruit.getAge(state) >= fruit.getMaxAge() : state.getBlock() instanceof PodBlock pod && pod.getAge(state) >= pod.getMaxAge();
	}
}
