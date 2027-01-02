package net.shadowmage.ancientwarfare.core.crafting;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;

/** In any order, and a place of the grid may have to hold several of a thing. Only inside a {@link ResearchRecipe}: a crafting table takes one from each place. */
public record CountedRecipe(List<SizedIngredient> needed, ItemStack result) implements CraftingRecipe {
	/** What each place of the grid pays when this recipe is used once. */
	public static int[] cost(Recipe<?> recipe, CraftingInput input) {
		int[] cost = new int[input.size()];
		if (recipe instanceof ResearchRecipe gated && gated.counted() != null) {
			int[] paid = gated.counted().assign(input);
			return paid == null ? cost : paid;
		}
		Arrays.fill(cost, 1);
		return cost;
	}

	/** Gives each stack one of the ingredients. @return how many each stack pays, or null if it does not work out */
	@Nullable
	private int[] assign(CraftingInput input) {
		if (input.ingredientCount() != needed.size()) {
			return null;
		}
		int[] cost = new int[input.size()];
		return assign(input, 0, new boolean[input.size()], cost) ? cost : null;
	}

	private boolean assign(CraftingInput input, int next, boolean[] used, int[] cost) {
		if (next == needed.size()) {
			return true;
		}
		for (int i = 0; i < input.size(); i++) {
			if (!used[i] && needed.get(next).test(input.getItem(i))) {
				used[i] = true;
				cost[i] = needed.get(next).count();
				if (assign(input, next + 1, used, cost)) {
					return true;
				}
				used[i] = false;
				cost[i] = 0;
			}
		}
		return false;
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return assign(input) != null;
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
		return result.copy();
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return width * height >= needed.size();
	}

	@Override
	public ItemStack getResultItem(HolderLookup.Provider registries) {
		return result;
	}

	@Override
	public NonNullList<Ingredient> getIngredients() {
		NonNullList<Ingredient> out = NonNullList.create();
		needed.forEach(n -> out.add(n.ingredient()));
		return out;
	}

	@Override
	public CraftingBookCategory category() {
		return CraftingBookCategory.MISC;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return AWCoreRegistries.RESEARCH_COUNTED.get();
	}

	/** Never registered by itself, see {@link ResearchRecipe.Serializer}. */
	public static final class Serializer implements RecipeSerializer<CountedRecipe> {
		private static final MapCodec<CountedRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(ExtraCodecs.nonEmptyList(SizedIngredient.FLAT_CODEC.listOf(1, 9)).fieldOf("ingredients").forGetter(CountedRecipe::needed),
				ItemStack.STRICT_CODEC.fieldOf("result").forGetter(CountedRecipe::result)).apply(i, CountedRecipe::new));
		private static final StreamCodec<RegistryFriendlyByteBuf, CountedRecipe> STREAM_CODEC = StreamCodec.composite(SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list(9)), CountedRecipe::needed,
				ItemStack.STREAM_CODEC, CountedRecipe::result, CountedRecipe::new);

		@Override
		public MapCodec<CountedRecipe> codec() {
			return CODEC;
		}

		@Override
		public StreamCodec<RegistryFriendlyByteBuf, CountedRecipe> streamCodec() {
			return STREAM_CODEC;
		}
	}
}
