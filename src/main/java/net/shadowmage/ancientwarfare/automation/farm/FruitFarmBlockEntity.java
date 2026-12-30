package net.shadowmage.ancientwarfare.automation.farm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;

import javax.annotation.Nullable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Picks what is ripe and leaves the plant, then plants cocoa on jungle logs, then fertilizes. Looks up to seven blocks high. */
public class FruitFarmBlockEntity extends WorkSiteBlockEntity {
	private static final int HIGH = 7;
	private final Set<BlockPos> pick = new LinkedHashSet<>();
	private final Set<BlockPos> plant = new LinkedHashSet<>();
	private final Set<BlockPos> fertilize = new LinkedHashSet<>();

	public FruitFarmBlockEntity(BlockPos pos, BlockState state) {
		super(AncientWarfareAutomation.FRUIT_FARM_ENTITY.get(), pos, state);
	}

	@Override
	public WorkType getWorkType() {
		return WorkType.FARMING;
	}

	@Override
	protected void areaChanged() {
		pick.clear();
		plant.clear();
		fertilize.clear();
	}

	@Override
	protected boolean isPlant(ItemStack stack) {
		return stack.is(Items.COCOA_BEANS);
	}

	@Override
	protected boolean isTool(ItemStack stack) {
		return isFertilizer(stack);
	}

	// ---- looking

	/** Hangs on a tree that brings forth new fruit by itself, so it is taken as a whole. */
	private static boolean isWhole(BlockState state) {
		return TreeMod.get() != null && TreeMod.get().isFruit(state);
	}

	private static boolean isRipe(BlockState state) {
		if (isWhole(state)) {
			return TreeMod.get().isRipe(state);
		}
		if (state.is(Blocks.COCOA)) {
			return state.getValue(CocoaBlock.AGE) == CocoaBlock.MAX_AGE;
		}
		Farming.Entry fruit = Farming.fruit(state);
		return fruit != null && fruit.isRipe(state);
	}

	/** The log it would hang on. */
	@Nullable
	private static Direction trunk(ServerLevel level, BlockPos pos) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (level.getBlockState(pos.relative(side)).is(BlockTags.JUNGLE_LOGS)) {
				return side;
			}
		}
		return null;
	}

	private static boolean grows(ServerLevel level, BlockPos pos, BlockState state) {
		return (state.is(Blocks.COCOA) || isWhole(state) || Farming.fruit(state) != null) && !isRipe(state) && state.getBlock() instanceof BonemealableBlock b && b.isValidBonemealTarget(level, pos, state);
	}

	@Override
	protected void look(ServerLevel level, BlockPos field) {
		for (int i = 0; i < HIGH; i++) {
			BlockPos pos = field.above(i);
			BlockState state = level.getBlockState(pos);
			Set<BlockPos> list = isRipe(state) ? pick : state.isAir() && trunk(level, pos) != null ? plant : grows(level, pos, state) ? fertilize : null;
			if (list != null && may(pos)) {
				list.add(pos);
			}
		}
	}

	// ---- doing

	@Nullable
	@Override
	protected Job next() {
		return !pick.isEmpty() ? new Job(1.0D, this::pick) : !plant.isEmpty() && find(plants, this::isPlant) >= 0 ? new Job(1.0D, this::plant)
				: !fertilize.isEmpty() && find(tools, WorkSiteBlockEntity::isFertilizer) >= 0 ? new Job(1.0D, this::fertilize) : null;
	}

	private boolean pick(ServerLevel level) {
		BlockPos pos = first(pick);
		BlockState state = level.getBlockState(pos);
		if (!isRipe(state) || !may(pos)) {
			return false;
		}
		if (isWhole(state)) {
			List<ItemStack> all = drops(level, pos, state);
			if (!fits(all) || !take(level, pos, state)) {
				return false;
			}
			store(level, pos, all);
			return true;
		}
		Farming.Entry fruit = Farming.fruit(state);
		boolean cocoa = fruit == null;
		List<ItemStack> goods = !cocoa && fruit.drop() != null ? new java.util.ArrayList<>(List.of(fruit.dropped(level.random))) : drops(level, pos, state);
		if (goods.isEmpty() || !fits(goods)) {
			return false;
		}
		BlockState after = cocoa ? state.setValue(CocoaBlock.AGE, 0) : fruit.picked(state);
		if (after == state || !level.setBlock(pos, after, Block.UPDATE_ALL)) {
			return false;
		}
		level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F, 0.9F);
		if (cocoa || fruit.keepsOne()) {
			goods.stream().filter(s -> !cocoa || isPlant(s)).findFirst().ifPresent(s -> s.shrink(1)); // the one that grows again
			goods.removeIf(ItemStack::isEmpty);
		}
		store(level, pos, goods);
		return true;
	}

	private boolean plant(ServerLevel level) {
		BlockPos pos = first(plant);
		int slot = find(plants, this::isPlant);
		Direction side = trunk(level, pos);
		if (slot < 0 || side == null || !level.getBlockState(pos).isAir() || !may(pos) || !level.setBlock(pos, Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, side), Block.UPDATE_ALL)) {
			return false;
		}
		plants.extractItem(slot, 1, false);
		level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 0.8F);
		return true;
	}

	private boolean fertilize(ServerLevel level) {
		BlockPos pos = first(fertilize);
		return grows(level, pos, level.getBlockState(pos)) && boneMeal(level, pos);
	}
}
