package net.shadowmage.ancientwarfare.automation.farm;

import net.neoforged.neoforge.common.SpecialPlantable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.FungusBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.IShearable;
import net.neoforged.neoforge.common.Tags;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Fells a tree as a whole, leaves first, then plants, then fertilizes. Only the foot of a tree has to be in the area. */
public class TreeFarmBlockEntity extends WorkSiteBlockEntity {
	/** What is left of the tree at work. Saved, because without its foot nobody would find the rest again. */
	private final Set<BlockPos> leaves = new LinkedHashSet<>();
	private final Set<BlockPos> trunk = new LinkedHashSet<>();
	private final Set<BlockPos> plant = new LinkedHashSet<>();
	private final Set<BlockPos> fertilize = new LinkedHashSet<>();

	public TreeFarmBlockEntity(BlockPos pos, BlockState state) {
		super(AncientWarfareAutomation.TREE_FARM_ENTITY.get(), pos, state);
	}

	@Override
	public WorkType getWorkType() {
		return WorkType.FORESTRY;
	}

	@Override
	protected void areaChanged() {
		leaves.clear();
		trunk.clear();
		plant.clear();
		fertilize.clear();
	}

	@Override
	protected boolean isPlant(ItemStack stack) {
		return stack.getItem() instanceof SpecialPlantable || stack.getItem() instanceof BlockItem item && (stack.is(ItemTags.SAPLINGS) || stack.is(AncientWarfareAutomation.SAPLINGS) || item.getBlock() instanceof SaplingBlock || item.getBlock() instanceof MushroomBlock || item.getBlock() instanceof FungusBlock);
	}

	private static boolean isShears(ItemStack stack) {
		return stack.is(Items.SHEARS) || stack.is(Tags.Items.TOOLS_SHEAR);
	}

	@Override
	protected boolean isTool(ItemStack stack) {
		return isFertilizer(stack) || isShears(stack);
	}

	// ---- looking

	@Override
	protected void look(ServerLevel level, BlockPos pos) {
		if (!may(pos)) {
			return;
		}
		BlockState state = level.getBlockState(pos);
		if (isFree(state)) {
			if (Farming.isTreeSoil(level.getBlockState(pos.below()))) {
				plant.add(pos);
			}
		} else if (grows(level, pos, state)) {
			fertilize.add(pos);
		} else if (trunk.isEmpty() && leaves.isEmpty()) {
			TreeFinder.Tree tree = TreeFinder.find(level, pos);
			trunk.addAll(tree.trunk());
			leaves.addAll(tree.leaves());
			if (!trunk.isEmpty()) {
				setChanged();
			}
		}
	}

	private static boolean grows(ServerLevel level, BlockPos pos, BlockState state) {
		return (state.getBlock() instanceof SaplingBlock || state.getBlock() instanceof MushroomBlock || state.getBlock() instanceof FungusBlock || state.is(BlockTags.SAPLINGS))
				&& state.getBlock() instanceof BonemealableBlock b && b.isValidBonemealTarget(level, pos, state);
	}

	// ---- doing

	@Nullable
	@Override
	protected Job next() {
		forgetGone(leaves);
		forgetGone(trunk);
		if (!leaves.isEmpty()) {
			return find(tools, TreeFarmBlockEntity::isShears) >= 0 && level.getBlockState(leaves.iterator().next()).getBlock() instanceof IShearable ? new Job(1.0D, l -> cut(l, leaves, true)) : new Job(0.1D, l -> cut(l, leaves, false));
		}
		return !trunk.isEmpty() ? new Job(0.5D, l -> cut(l, trunk, false)) : !plant.isEmpty() && find(plants, this::isPlant) >= 0 ? new Job(1.0D, this::plant)
				: !fertilize.isEmpty() && find(tools, WorkSiteBlockEntity::isFertilizer) >= 0 ? new Job(1.0D, this::fertilize) : null;
	}

	/** Leaves wither while others are cut. That is no work. */
	private void forgetGone(Set<BlockPos> blocks) {
		while (!blocks.isEmpty() && level.isLoaded(blocks.iterator().next()) && level.getBlockState(blocks.iterator().next()).isAir()) {
			first(blocks);
		}
	}

	private boolean cut(ServerLevel level, Set<BlockPos> from, boolean shear) {
		BlockPos pos = from.iterator().next();
		if (!level.isLoaded(pos)) {
			return false; // goes on when it is
		}
		BlockState state = level.getBlockState(pos);
		if (!may(pos) || !belongs(state)) {
			first(from); // beyond a border, or something else stands there now
			return false;
		}
		// What shears give is written in the loot table of the leaves. They do not wear out, as in 1.12.2.
		List<ItemStack> goods = shear ? drops(level, pos, state, tools.getStackInSlot(find(tools, TreeFarmBlockEntity::isShears)).copy()) : drops(level, pos, state);
		if (state.is(Blocks.CHORUS_FLOWER)) {
			goods.add(new ItemStack(Items.CHORUS_FLOWER)); // the game gives it only to somebody who breaks it
		}
		if (!fits(goods)) {
			return false; // stays on the list until there is room
		}
		first(from);
		if (!take(level, pos, state)) {
			return false;
		}
		store(level, pos, goods);
		return true;
	}

	/** Still a part of some tree. A player may have built something there in the meantime. */
	private static boolean belongs(BlockState state) {
		return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(Blocks.CHORUS_PLANT) || state.is(Blocks.CHORUS_FLOWER) || Farming.isPartOfTree(state);
	}

	private boolean plant(ServerLevel level) {
		while (!plant.isEmpty()) {
			BlockPos pos = first(plant);
			for (int i = 0; i < plants.getSlots(); i++) {
				ItemStack stack = plants.getStackInSlot(i).copy();
				if (!stack.isEmpty() && isPlant(stack) && put(level, pos, stack)) {
					plants.setStackInSlot(i, stack);
					return true;
				}
			}
		}
		return false;
	}

	private boolean fertilize(ServerLevel level) {
		BlockPos pos = first(fertilize);
		return grows(level, pos, level.getBlockState(pos)) && boneMeal(level, pos);
	}

	// ---- saving

	private long[] save(Collection<BlockPos> blocks) {
		return blocks.stream().mapToLong(p -> p.subtract(worldPosition).asLong()).toArray();
	}

	private void load(Collection<BlockPos> blocks, long[] saved) {
		blocks.clear();
		for (long l : saved) {
			blocks.add(BlockPos.of(l).offset(worldPosition));
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putLongArray("treeTrunk", save(trunk));
		tag.putLongArray("treeLeaves", save(leaves));
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		load(trunk, tag.getLongArray("treeTrunk"));
		load(leaves, tag.getLongArray("treeLeaves"));
	}
}
