package net.shadowmage.ancientwarfare.gametest;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;

import java.util.List;

@JeiPlugin
public class JeiSmoke implements IModPlugin {
	private static IJeiRuntime runtime;

	@Override
	public ResourceLocation getPluginUid() {return ResourceLocation.fromNamespaceAndPath("ancientwarfare", "smoke");}

	@Override
	public void onRuntimeAvailable(IJeiRuntime jei) {runtime = jei;}

	private static RecipeType<ResearchRecipe> type() {return RecipeType.create("ancientwarfare", "research_crafting", ResearchRecipe.class);}

	static void show() {runtime.getRecipesGui().showTypes(List.of(type()));}

	/** Same path as pressing JEI's "+" button. True if JEI reported no problem. */
	static boolean transfer(Minecraft mc) {
		IRecipeCategory<ResearchRecipe> category = runtime.getRecipeManager().getRecipeCategory(type());
		ResearchRecipe recipe = (ResearchRecipe) mc.level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("ancientwarfare", "core/iron_hammer")).orElseThrow().value();
		var layout = runtime.getRecipeManager().createRecipeLayoutDrawable(category, recipe, runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup()).orElseThrow();
		EngineeringStationMenu menu = (EngineeringStationMenu) mc.player.containerMenu;
		var handler = runtime.getRecipeTransferManager().getRecipeTransferHandler(menu, category).orElseThrow();
		return handler.transferRecipe(menu, recipe, layout.getRecipeSlotsView(), mc.player, false, true) == null;
	}
}
