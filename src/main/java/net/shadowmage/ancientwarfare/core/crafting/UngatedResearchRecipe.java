package net.shadowmage.ancientwarfare.core.crafting;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;

import java.util.Optional;

/** With the research system off, 1.12 registered gated recipes as normal ones. This makes the vanilla table accept them. */
public class UngatedResearchRecipe extends CustomRecipe {
	public UngatedResearchRecipe(CraftingBookCategory category) {
		super(category);
	}

	private static Optional<ResearchRecipe> find(CraftingInput input, Level level) {
		return AWCoreConfig.researchEnabled() ? Optional.empty()
				: level.getRecipeManager().getRecipesFor(AWCoreRegistries.RESEARCH_CRAFTING.get(), input, level).stream().map(RecipeHolder::value).filter(r -> r.counted() == null).findFirst(); // a table takes one from each place
	}

	private static Optional<ResearchRecipe> findOnServer(CraftingInput input) {
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		return server == null ? Optional.empty() : find(input, server.overworld());
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return find(input, level).isPresent();
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
		return findOnServer(input).map(r -> r.assemble(input, registries)).orElse(ItemStack.EMPTY);
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
		return findOnServer(input).map(r -> r.getRemainingItems(input)).orElseGet(() -> super.getRemainingItems(input));
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return true;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return AWCoreRegistries.UNGATED_RESEARCH.get();
	}
}
