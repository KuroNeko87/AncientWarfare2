package net.shadowmage.ancientwarfare.structure.building;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** What a building costs. {@code unknown} blocks have no item, so a building with any of them cannot be offered for survival construction. */
public record Materials(Map<Item, Integer> items, Map<String, Integer> unknown) {
	public static Materials of(CompoundTag resolved, HolderLookup.Provider registries) {
		ListTag palette = resolved.getList("palette", Tag.TAG_COMPOUND);
		int[] counts = new int[palette.size()];
		for (Tag t : resolved.getList("blocks", Tag.TAG_COMPOUND)) {
			counts[((CompoundTag) t).getInt("state")]++;
		}
		Map<Item, Integer> items = new LinkedHashMap<>();
		Map<String, Integer> unknown = new TreeMap<>();
		for (int i = 0; i < counts.length; i++) {
			BlockState state = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), palette.getCompound(i));
			int each = perBlock(state);
			if (counts[i] == 0 || state.isAir() || each == 0) {
				continue;
			}
			Item item = state.getBlock() instanceof LiquidBlock liquid ? liquid.getFluid().getBucket() : state.getBlock().asItem();
			if (item == Items.AIR) {
				unknown.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), counts[i], Integer::sum);
			} else {
				items.merge(item, counts[i] * each, Integer::sum);
			}
		}
		Map<Item, Integer> sorted = new LinkedHashMap<>();
		items.entrySet().stream().sorted(Map.Entry.<Item, Integer>comparingByValue(Comparator.reverseOrder()).thenComparing(e -> Item.getId(e.getKey())))
				.forEach(e -> sorted.put(e.getKey(), e.getValue()));
		return new Materials(sorted, unknown);
	}

	/** Two-block things cost one item, stacked things cost several. Flowing fluid is free. */
	private static int perBlock(BlockState state) {
		if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
				|| state.hasProperty(BlockStateProperties.BED_PART) && state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD
				|| state.getBlock() instanceof LiquidBlock && !state.getFluidState().isSource()) {
			return 0;
		}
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
