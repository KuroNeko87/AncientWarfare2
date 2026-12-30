package net.shadowmage.ancientwarfare.automation.farm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.SpecialPlantable;
import net.neoforged.neoforge.common.Tags;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Harvests, then fertilizes, then plants, then tills. What it plants again comes out of the harvest. */
public class CropFarmBlockEntity extends WorkSiteBlockEntity {
	/** How high cane and the like is harvested at once. */
	private static final int HIGHEST = 10;
	private final Set<BlockPos> harvest = new LinkedHashSet<>();
	private final Set<BlockPos> fertilize = new LinkedHashSet<>();
	private final Set<BlockPos> plant = new LinkedHashSet<>();
	private final Set<BlockPos> till = new LinkedHashSet<>();

	public CropFarmBlockEntity(BlockPos pos, BlockState state) {
		super(AncientWarfareAutomation.CROP_FARM_ENTITY.get(), pos, state);
	}

	@Override
	public WorkType getWorkType() {
		return WorkType.FARMING;
	}

	@Override
	protected double cost() {
		return super.cost() / 5.0D;
	}

	@Override
	protected void areaChanged() {
		harvest.clear();
		fertilize.clear();
		plant.clear();
		till.clear();
	}

	// ---- what is what

	@Override
	protected boolean isPlant(ItemStack stack) {
		if (stack.getItem() instanceof SpecialPlantable) {
			return true;
		}
		if (!(stack.getItem() instanceof BlockItem item)) {
			return false;
		}
		Block block = item.getBlock();
		Farming.Entry special = Farming.crop(block.defaultBlockState());
		return special == null ? stack.is(AncientWarfareAutomation.PLANTS) || block instanceof BushBlock && age(block.defaultBlockState()) != null || block instanceof SugarCaneBlock || block instanceof CactusBlock : special.kind() != Farming.Kind.TAKE && special.kind() != Farming.Kind.IGNORE;
	}

	@Override
	protected boolean isTool(ItemStack stack) {
		return isFertilizer(stack);
	}

	private static boolean isFertilizer(ItemStack stack) {
		return stack.is(Items.BONE_MEAL) || stack.is(Tags.Items.FERTILIZERS);
	}

	private static boolean isGourd(BlockState state) {
		return state.is(Blocks.PUMPKIN) || state.is(Blocks.MELON) || state.is(Blocks.CARVED_PUMPKIN) || state.is(AncientWarfareAutomation.GOURDS);
	}

	/** The property in which ordinary plants count how far they are. */
	@Nullable
	private static IntegerProperty age(BlockState state) {
		return state.getBlock().getStateDefinition().getProperty("age") instanceof IntegerProperty p ? p : null;
	}

	private static boolean isRipe(BlockState state) {
		if (state.getBlock() instanceof CropBlock crop) {
			return crop.isMaxAge(state);
		}
		IntegerProperty age = state.getBlock() instanceof BushBlock ? age(state) : null;
		return age != null && state.getValue(age).equals(age.getPossibleValues().stream().max(Integer::compare).orElseThrow());
	}

	private static boolean isFree(BlockState state) {
		return state.canBeReplaced() && state.getFluidState().isEmpty();
	}

	// ---- looking

	@Override
	protected void look(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (isFree(state) && may(pos)) {
			BlockState ground = level.getBlockState(pos.below());
			Farming.Entry soil = Farming.soil(ground);
			if (soil != null && soil.tilled() != null) {
				if (may(pos.below())) {
					till.add(pos.below());
				}
			} else if (soil != null || ground.is(Blocks.FARMLAND)) {
				plant.add(pos);
			}
		}
		if (state.isAir()) {
			return;
		}
		Farming.Entry special = Farming.crop(state);
		if (special != null) {
			boolean ready = switch (special.kind()) {
				case KEEP_BOTTOM -> special.matches(level.getBlockState(pos.above()));
				case TALL -> isRipe(state);
				case RIPE -> special.isRipe(state);
				case TAKE -> true;
				default -> false;
			};
			if (ready && may(pos)) {
				harvest.add(pos);
			}
			if (special.kind() == Farming.Kind.KEEP_BOTTOM || special.kind() == Farming.Kind.TAKE || special.kind() == Farming.Kind.IGNORE) {
				return;
			}
		} else if (state.getBlock() instanceof StemBlock || state.getBlock() instanceof AttachedStemBlock) {
			for (Direction side : Direction.Plane.HORIZONTAL) {
				if (isGourd(level.getBlockState(pos.relative(side))) && may(pos.relative(side))) {
					harvest.add(pos.relative(side));
				}
			}
		} else if ((isGourd(state) || isRipe(state)) && may(pos)) {
			harvest.add(pos);
		}
		if (grows(level, pos, state) && may(pos)) {
			fertilize.add(pos);
		}
	}

	private static boolean grows(ServerLevel level, BlockPos pos, BlockState state) {
		return state.getBlock() instanceof BushBlock && state.getBlock() instanceof BonemealableBlock b && b.isValidBonemealTarget(level, pos, state) && age(state) != null;
	}

	// ---- doing

	@Nullable
	@Override
	protected Job next() {
		return !harvest.isEmpty() ? this::harvest : !fertilize.isEmpty() && find(tools, CropFarmBlockEntity::isFertilizer) >= 0 ? this::fertilize : !plant.isEmpty() && find(plants, this::isPlant) >= 0 ? this::plant
				: !till.isEmpty() ? this::till : null;
	}

	private static int find(net.neoforged.neoforge.items.ItemStackHandler in, java.util.function.Predicate<ItemStack> what) {
		for (int i = 0; i < in.getSlots(); i++) {
			if (!in.getStackInSlot(i).isEmpty() && what.test(in.getStackInSlot(i))) {
				return i;
			}
		}
		return -1;
	}

	private static BlockPos first(Set<BlockPos> from) {
		Iterator<BlockPos> it = from.iterator();
		BlockPos pos = it.next();
		it.remove();
		return pos;
	}

	private boolean harvest(ServerLevel level) {
		BlockPos pos = first(harvest);
		BlockState state = level.getBlockState(pos);
		Farming.Entry special = Farming.crop(state);
		List<BlockPos> blocks = new ArrayList<>();
		boolean again = true;
		// It may have changed since it was looked at.
		if (special == null) {
			if (!isRipe(state) && !isGourd(state)) {
				return false;
			}
			blocks.add(pos);
			again = !isGourd(state);
		} else {
			switch (special.kind()) {
				case KEEP_BOTTOM -> {
					for (BlockPos p = pos.above(); p.getY() < pos.getY() + HIGHEST && special.matches(level.getBlockState(p)); p = p.above()) {
						blocks.add(0, p); // from the top, or the rest would fall down
					}
					again = false;
				}
				case TALL -> {
					if (isRipe(state)) {
						for (int i = special.height() - 1; i >= 0; i--) {
							if (special.matches(level.getBlockState(pos.above(i)))) {
								blocks.add(pos.above(i));
							}
						}
					}
				}
				case RIPE -> {
					if (special.isRipe(state)) {
						blocks.add(pos);
					}
				}
				case TAKE -> {
					blocks.add(pos);
					again = false;
				}
				default -> {}
			}
		}
		if (blocks.isEmpty()) {
			return false;
		}
		List<List<ItemStack>> each = blocks.stream().map(p -> drops(level, p, level.getBlockState(p))).toList();
		if (!fits(each.stream().flatMap(List::stream).toList())) {
			return false;
		}
		List<ItemStack> goods = new ArrayList<>();
		boolean all = true;
		for (int i = 0; i < blocks.size() && all; i++) {
			all = take(level, blocks.get(i), level.getBlockState(blocks.get(i)));
			if (all) {
				goods.addAll(each.get(i));
			}
		}
		if (goods.isEmpty() && !all) {
			return false; // somebody objects
		}
		if (again && all) {
			for (ItemStack seed : goods) {
				if (isSeedOf(seed, state) && put(level, pos, seed)) {
					break;
				}
			}
			goods.removeIf(ItemStack::isEmpty);
		}
		store(level, pos, goods);
		return true;
	}

	/** Not every plant that comes out of a harvest: a ripe pitcher crop gives a flower. */
	private static boolean isSeedOf(ItemStack stack, BlockState crop) {
		return stack.getItem() instanceof SpecialPlantable || stack.getItem() instanceof BlockItem item && item.getBlock() == crop.getBlock();
	}

	/** Plants one of them. */
	private boolean put(ServerLevel level, BlockPos pos, ItemStack stack) {
		if (!isFree(level.getBlockState(pos)) || !may(pos)) {
			return false;
		}
		if (stack.getItem() instanceof SpecialPlantable special) {
			if (!special.canPlacePlantAtPosition(stack, level, pos, Direction.DOWN)) {
				return false;
			}
			special.spawnPlantAtPosition(stack, level, pos, Direction.DOWN);
			stack.shrink(1);
			return true;
		}
		BlockState state = ((BlockItem) stack.getItem()).getBlock().defaultBlockState();
		if (!state.canSurvive(level, pos) || !level.isUnobstructed(state, pos, CollisionContext.empty()) || !level.setBlock(pos, state, Block.UPDATE_ALL)) {
			return false;
		}
		state.getBlock().setPlacedBy(level, pos, state, null, stack);
		level.playSound(null, pos, state.getSoundType(level, pos, null).getPlaceSound(), SoundSource.BLOCKS, 0.7F, 0.8F);
		level.gameEvent(null, GameEvent.BLOCK_PLACE, pos);
		stack.shrink(1);
		return true;
	}

	private boolean plant(ServerLevel level) {
		BlockPos pos = first(plant);
		for (int i = 0; i < plants.getSlots(); i++) {
			ItemStack stack = plants.getStackInSlot(i).copy();
			if (!stack.isEmpty() && isPlant(stack) && put(level, pos, stack)) {
				plants.setStackInSlot(i, stack);
				return true;
			}
		}
		return false;
	}

	private boolean fertilize(ServerLevel level) {
		BlockPos pos = first(fertilize);
		BlockState state = level.getBlockState(pos);
		int slot = find(tools, CropFarmBlockEntity::isFertilizer);
		if (slot < 0 || !grows(level, pos, state) || !may(pos)) {
			return false;
		}
		ItemStack stack = tools.getStackInSlot(slot).copy();
		if (!BoneMealItem.applyBonemeal(stack, level, pos, hand(level))) {
			return false;
		}
		tools.setStackInSlot(slot, stack);
		level.levelEvent(net.minecraft.world.level.block.LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 15);
		look(level, pos); // ripe now, or once more
		return true;
	}

	private boolean till(ServerLevel level) {
		BlockPos pos = first(till);
		Farming.Entry soil = Farming.soil(level.getBlockState(pos));
		if (soil == null || soil.tilled() == null || !isFree(level.getBlockState(pos.above())) || !may(pos)) {
			return false;
		}
		level.setBlockAndUpdate(pos, soil.tilled().defaultBlockState());
		level.playSound(null, pos, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1.0F, 1.0F);
		return true;
	}
}
