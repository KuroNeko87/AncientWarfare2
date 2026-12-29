package net.shadowmage.ancientwarfare.core.crafting;

import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;

/** A shaped or shapeless recipe plus the research it needs. Has its own type, so vanilla crafting never sees it. */
public class ResearchRecipe implements Recipe<CraftingContainer> {
	private final CraftingRecipe inner;
	private final ResourceLocation research;
	private final RecipeSerializer<?> serializer;

	public ResearchRecipe(CraftingRecipe inner, ResourceLocation research, RecipeSerializer<?> serializer) {
		this.inner = inner;
		this.research = research;
		this.serializer = serializer;
	}

	public ResourceLocation research() {return research;}

	public boolean isShaped() {return inner instanceof ShapedRecipe;}

	/** Ingredients laid out on the 3x3 grid, empty where nothing goes. */
	public NonNullList<Ingredient> grid() {
		NonNullList<Ingredient> grid = NonNullList.withSize(9, Ingredient.EMPTY);
		int width = inner instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
		NonNullList<Ingredient> ingredients = inner.getIngredients();
		for (int i = 0; i < ingredients.size(); i++) {
			grid.set(i / width * 3 + i % width, ingredients.get(i));
		}
		return grid;
	}

	@Override
	public boolean matches(CraftingContainer container, Level level) {return inner.matches(container, level);}

	@Override
	public ItemStack assemble(CraftingContainer container, RegistryAccess access) {return inner.assemble(container, access);}

	@Override
	public boolean canCraftInDimensions(int width, int height) {return inner.canCraftInDimensions(width, height);}

	@Override
	public ItemStack getResultItem(RegistryAccess access) {return inner.getResultItem(access);}

	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingContainer container) {return inner.getRemainingItems(container);}

	@Override
	public NonNullList<Ingredient> getIngredients() {return inner.getIngredients();}

	/** Keeps it out of the vanilla recipe book, which has no page for this type. */
	@Override
	public boolean isSpecial() {return true;}

	@Override
	public ResourceLocation getId() {return inner.getId();}

	@Override
	public RecipeSerializer<?> getSerializer() {return serializer;}

	@Override
	public RecipeType<?> getType() {return AWCoreRegistries.RESEARCH_CRAFTING.get();}

	/** Reuses the vanilla JSON format and adds one "research" field. */
	public static class Serializer implements RecipeSerializer<ResearchRecipe> {
		private final RecipeSerializer<? extends CraftingRecipe> base;

		public Serializer(RecipeSerializer<? extends CraftingRecipe> base) {
			this.base = base;
		}

		@Override
		public ResearchRecipe fromJson(ResourceLocation id, JsonObject json) {
			return new ResearchRecipe(base.fromJson(id, json), new ResourceLocation(GsonHelper.getAsString(json, "research")), this);
		}

		@Override
		public ResearchRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
			ResourceLocation research = buf.readResourceLocation();
			return new ResearchRecipe(base.fromNetwork(id, buf), research, this);
		}

		@Override
		public void toNetwork(FriendlyByteBuf buf, ResearchRecipe recipe) {
			buf.writeResourceLocation(recipe.research);
			writeInner(base, buf, recipe.inner);
		}

		@SuppressWarnings("unchecked")
		private static <T extends CraftingRecipe> void writeInner(RecipeSerializer<T> base, FriendlyByteBuf buf, CraftingRecipe inner) {
			base.toNetwork(buf, (T) inner);
		}
	}
}
