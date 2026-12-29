package net.shadowmage.ancientwarfare.core.crafting;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;

import java.util.Optional;

/** With the research system off, 1.12 registered gated recipes as normal ones. This makes the vanilla table accept them. */
public class UngatedResearchRecipe extends CustomRecipe {
	public UngatedResearchRecipe(ResourceLocation id, CraftingBookCategory category) {
		super(id, category);
	}

	private static Optional<ResearchRecipe> find(CraftingContainer container, Level level) {
		return AWCoreConfig.researchEnabled() ? Optional.empty()
				: level.getRecipeManager().getRecipeFor(AWCoreRegistries.RESEARCH_CRAFTING.get(), container, level);
	}

	private static Optional<ResearchRecipe> findOnServer(CraftingContainer container) {
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		return server == null ? Optional.empty() : find(container, server.overworld());
	}

	@Override
	public boolean matches(CraftingContainer container, Level level) {
		return find(container, level).isPresent();
	}

	@Override
	public ItemStack assemble(CraftingContainer container, RegistryAccess access) {
		return findOnServer(container).map(r -> r.assemble(container, access)).orElse(ItemStack.EMPTY);
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingContainer container) {
		return findOnServer(container).map(r -> r.getRemainingItems(container)).orElseGet(() -> super.getRemainingItems(container));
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
