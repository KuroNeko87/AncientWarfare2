package net.shadowmage.ancientwarfare.core.compat.jei;

import net.shadowmage.ancientwarfare.automation.warehouse.Storages;
import net.minecraft.world.item.crafting.RecipeHolder;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.core.init.AWComponents;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.data.VehicleData;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;

import javax.annotation.Nullable;
import java.util.function.Function;

/** Only JEI ever loads this package, so the mod runs without it. */
@JeiPlugin
public class AWJeiPlugin implements IModPlugin {
	static final RecipeType<RecipeHolder<ResearchRecipe>> RESEARCH = RecipeType.createRecipeHolderType(AncientWarfareCore.id("research_crafting"));

	@Override
	public ResourceLocation getPluginUid() {
		return AncientWarfareCore.id("jei");
	}

	/** One item that is many things: JEI would take all vehicles for the same, and show one. */
	@Override
	public void registerItemSubtypes(ISubtypeRegistration registration) {
		by(registration, AncientWarfareVehicle.SPAWNER.get(), stack -> stack.get(AncientWarfareVehicle.DATA.get()) instanceof VehicleData d ? d.kind() + "/" + d.level() : null);
		by(registration, AncientWarfareNpc.CONTRACT.get(), stack -> NpcContractItem.kind(stack));
		by(registration, AncientWarfareAutomation.UPGRADE.get(), stack -> stack.get(AncientWarfareAutomation.SITE_UPGRADE.get()));
		by(registration, AWCoreRegistries.RESEARCH_NOTE.get(), stack -> stack.get(AWComponents.RESEARCH.get()));
	}

	private static void by(ISubtypeRegistration registration, Item item, Function<ItemStack, Object> what) {
		registration.registerSubtypeInterpreter(item, new ISubtypeInterpreter<>() {
			@Nullable
			@Override
			public Object getSubtypeData(ItemStack stack, UidContext context) {
				return what.apply(stack);
			}

			@Override
			public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
				Object o = what.apply(stack);
				return o == null ? "" : o.toString();
			}
		});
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
