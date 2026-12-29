package net.shadowmage.ancientwarfare.structure.building;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.Fluids;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.block.DecorBlock;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** What a building costs. {@code unknown} blocks have no price; construction leaves them out and says so. */
public record Materials(Map<Item, Integer> items, Map<String, Integer> unknown) {
	/** Spawners, treasure and operator blocks: nobody may build those from materials. */
	public static final TagKey<Block> NOT_CONSTRUCTIBLE = BlockTags.create(AncientWarfareStructure.id("not_constructible"));

	public static Materials of(CompoundTag resolved, HolderLookup.Provider registries) {
		Materials out = new Materials(new LinkedHashMap<>(), new TreeMap<>());
		out.add(resolved, registries);
		return out.sorted();
	}

	/** Adds the blocks of one more piece. */
	public void add(CompoundTag resolved, HolderLookup.Provider registries) {
		ListTag palette = resolved.getList("palette", Tag.TAG_COMPOUND);
		int[] counts = new int[palette.size()];
		for (Tag t : resolved.getList("blocks", Tag.TAG_COMPOUND)) {
			counts[((CompoundTag) t).getInt("state")]++;
		}
		for (int i = 0; i < counts.length; i++) {
			if (counts[i] == 0) {
				continue;
			}
			BlockState state = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), palette.getCompound(i));
			List<ItemStack> cost = cost(state);
			if (cost == null) {
				unknown.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), counts[i], Integer::sum);
				continue;
			}
			for (ItemStack each : cost) {
				items.merge(each.getItem(), counts[i] * each.getCount(), Integer::sum);
			}
		}
	}

	public Materials sorted() {
		Map<Item, Integer> sorted = new LinkedHashMap<>();
		items.entrySet().stream().sorted(Map.Entry.<Item, Integer>comparingByValue(Comparator.reverseOrder()).thenComparing(e -> Item.getId(e.getKey())))
				.forEach(e -> sorted.put(e.getKey(), e.getValue()));
		return new Materials(sorted, unknown);
	}

	/** What one block costs: an empty list if it is free, null if it cannot be bought. Things of several blocks are paid once. */
	@Nullable
	public static List<ItemStack> cost(BlockState state) {
		Block block = state.getBlock();
		if (state.is(NOT_CONSTRUCTIBLE)) {
			return null;
		}
		if (state.isAir() || block instanceof BaseFireBlock) {
			return List.of();
		}
		if (block instanceof LiquidBlock liquid) { // water is everywhere; other fluids are worth something
			return !state.getFluidState().isSource() || liquid.getFluid().isSame(Fluids.WATER) ? List.of()
					: liquid.getFluid().getBucket() == Items.AIR ? null : List.of(new ItemStack(liquid.getFluid().getBucket()));
		}
		if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM) || state.is(Blocks.DIRT_PATH) || block instanceof FarmBlock) {
			return List.of(new ItemStack(Items.DIRT));
		}
		if (block instanceof FlowerPotBlock pot) {
			Item plant = pot.getContent().asItem();
			return plant == Items.AIR ? List.of(new ItemStack(Items.FLOWER_POT)) : List.of(new ItemStack(Items.FLOWER_POT), new ItemStack(plant));
		}
		if (block instanceof DecorBlock decor && !decor.layout().isMain(state)
				|| state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
				|| state.hasProperty(BlockStateProperties.BED_PART) && state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) {
			return List.of();
		}
		return block.asItem() == Items.AIR ? null : List.of(new ItemStack(block.asItem(), amount(state)));
	}

	private static int amount(BlockState state) {
		if (state.hasProperty(BlockStateProperties.SLAB_TYPE)) {
			return state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE ? 2 : 1;
		}
		for (var property : List.of(BlockStateProperties.LAYERS, BlockStateProperties.CANDLES, BlockStateProperties.PICKLES, BlockStateProperties.EGGS)) {
			if (state.hasProperty(property)) {
				return state.getValue(property);
			}
		}
		return 1;
	}

	public boolean payable() {
		return unknown.isEmpty();
	}
}
