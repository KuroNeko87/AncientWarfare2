package net.shadowmage.ancientwarfare.core.crafting;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;

/** A shaped or shapeless recipe plus the research it needs. Has its own type, so vanilla crafting never sees it. */
public class ResearchRecipe implements Recipe<CraftingInput> {
	private final CraftingRecipe inner;
	private final ResourceLocation research;
	private final RecipeSerializer<?> serializer;

	public ResearchRecipe(CraftingRecipe inner, ResourceLocation research, RecipeSerializer<?> serializer) {
		this.inner = inner;
		this.research = research;
		this.serializer = serializer;
	}

	public ResourceLocation research() {return research;}

	/** Not null if places of the grid may have to hold several of a thing. */
	@Nullable
	public CountedRecipe counted() {return inner instanceof CountedRecipe c ? c : null;}

	/** How many of {@link #grid} each place wants. */
	public int count(int place) {
		return inner instanceof CountedRecipe c && place < c.needed().size() ? c.needed().get(place).count() : 1;
	}

	/** What may lie in a place, in the right number, to show it. */
	public List<ItemStack> shown(int place) {
		return Arrays.stream(grid().get(place).getItems()).map(s -> s.copyWithCount(count(place))).toList();
	}

	public boolean isShaped() {return inner instanceof ShapedRecipe;}

	/** Ingredients laid out on the 3x3 grid, empty where nothing goes. */
	public NonNullList<Ingredient> grid() {
		return grid(inner);
	}

	public static NonNullList<Ingredient> grid(CraftingRecipe inner) {
		NonNullList<Ingredient> grid = NonNullList.withSize(9, Ingredient.EMPTY);
		int width = inner instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
		NonNullList<Ingredient> ingredients = inner.getIngredients();
		for (int i = 0; i < ingredients.size(); i++) {
			grid.set(i / width * 3 + i % width, ingredients.get(i));
		}
		return grid;
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {return inner.matches(input, level);}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {return inner.assemble(input, registries);}

	@Override
	public boolean canCraftInDimensions(int width, int height) {return inner.canCraftInDimensions(width, height);}

	@Override
	public ItemStack getResultItem(HolderLookup.Provider registries) {return inner.getResultItem(registries);}

	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {return inner.getRemainingItems(input);}

	@Override
	public NonNullList<Ingredient> getIngredients() {return inner.getIngredients();}

	/** Keeps it out of the vanilla recipe book, which has no page for this type. */
	@Override
	public boolean isSpecial() {return true;}

	@Override
	public RecipeSerializer<?> getSerializer() {return serializer;}

	@Override
	public RecipeType<?> getType() {return AWCoreRegistries.RESEARCH_CRAFTING.get();}

	/** Reuses the vanilla format and adds one "research" field. */
	public static class Serializer<T extends CraftingRecipe> implements RecipeSerializer<ResearchRecipe> {
		private final MapCodec<ResearchRecipe> codec;
		private final StreamCodec<RegistryFriendlyByteBuf, ResearchRecipe> streamCodec;

		@SuppressWarnings("unchecked") // a recipe of this serializer always wraps one of its base
		public Serializer(RecipeSerializer<T> base) {
			codec = RecordCodecBuilder.mapCodec(i -> i.group(base.codec().forGetter(r -> (T) r.inner), ResourceLocation.CODEC.fieldOf("research").forGetter(ResearchRecipe::research))
					.apply(i, (inner, research) -> new ResearchRecipe(inner, research, this)));
			streamCodec = StreamCodec.composite(ResourceLocation.STREAM_CODEC, ResearchRecipe::research, base.streamCodec(), r -> (T) r.inner, (research, inner) -> new ResearchRecipe(inner, research, this));
		}

		@Override
		public MapCodec<ResearchRecipe> codec() {return codec;}

		@Override
		public StreamCodec<RegistryFriendlyByteBuf, ResearchRecipe> streamCodec() {return streamCodec;}
	}
}
