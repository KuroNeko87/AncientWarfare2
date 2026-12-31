package net.shadowmage.ancientwarfare.core.compat.jei;

import net.shadowmage.ancientwarfare.automation.warehouse.Storages;
import net.minecraft.world.item.crafting.RecipeHolder;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;

/** Only JEI ever loads this package, so the mod runs without it. */
@JeiPlugin
public class AWJeiPlugin implements IModPlugin {
	static final RecipeType<RecipeHolder<ResearchRecipe>> RESEARCH = RecipeType.createRecipeHolderType(AncientWarfareCore.id("research_crafting"));

	@Override
	public ResourceLocation getPluginUid() {
		return AncientWarfareCore.id("jei");
	}

	@Override
	public void registerCategories(IRecipeCategoryRegistration registration) {
		registration.addRecipeCategories(new ResearchRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		registration.addRecipes(RESEARCH, Minecraft.getInstance().level.getRecipeManager().getAllRecipesFor(AWCoreRegistries.RESEARCH_CRAFTING.get()));
	}

	@Override
	public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
		registration.addRecipeCatalyst(new ItemStack(AWCoreRegistries.ENGINEERING_STATION_ITEM.get()), RESEARCH, RecipeTypes.CRAFTING);
		registration.addRecipeCatalyst(new ItemStack(Storages.CRAFTING.get()), RESEARCH, RecipeTypes.CRAFTING);
		registration.addRecipeCatalyst(new ItemStack(Storages.AUTO_CRAFTING.get()), RESEARCH, RecipeTypes.CRAFTING);
	}

	@Override
	public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
		registration.addRecipeTransferHandler(new ResearchTransferHandler(registration.getTransferHelper()), RESEARCH);
		registration.addRecipeTransferHandler(new WarehouseTransferHandler<>(registration.getTransferHelper(), RESEARCH), RESEARCH);
		registration.addRecipeTransferHandler(new WarehouseTransferHandler<>(registration.getTransferHelper(), RecipeTypes.CRAFTING), RecipeTypes.CRAFTING);
		registration.addRecipeTransferHandler(EngineeringStationMenu.class, AWCoreRegistries.ENGINEERING_STATION_MENU.get(), RecipeTypes.CRAFTING,
				EngineeringStationMenu.MATRIX_START, 9, EngineeringStationMenu.STORAGE_START, EngineeringStationMenu.PLAYER_END - EngineeringStationMenu.STORAGE_START);
	}
}
