package net.shadowmage.ancientwarfare.core.compat.jei;

import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.automation.warehouse.Storages;
import net.shadowmage.ancientwarfare.automation.warehouse.WarehouseCraftingMenu;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.network.AWNetwork;
import net.shadowmage.ancientwarfare.core.research.ClientResearch;
import net.shadowmage.ancientwarfare.core.research.ResearchGoal;

import javax.annotation.Nullable;
import java.util.Optional;

/** For the crafting table of a warehouse. Only the server knows what the warehouse has, so it decides whether the recipe can be laid out. */
public class WarehouseTransferHandler<R extends Recipe<?>> implements IRecipeTransferHandler<WarehouseCraftingMenu, RecipeHolder<R>> {
	private final IRecipeTransferHandlerHelper helper;
	private final RecipeType<RecipeHolder<R>> type;

	WarehouseTransferHandler(IRecipeTransferHandlerHelper helper, RecipeType<RecipeHolder<R>> type) {
		this.helper = helper;
		this.type = type;
	}

	@Override
	public Class<? extends WarehouseCraftingMenu> getContainerClass() {return WarehouseCraftingMenu.class;}

	@Override
	public Optional<MenuType<WarehouseCraftingMenu>> getMenuType() {return Optional.of(Storages.CRAFTING_MENU.get());}

	@Override
	public RecipeType<RecipeHolder<R>> getRecipeType() {return type;}

	@Nullable
	@Override
	public IRecipeTransferError transferRecipe(WarehouseCraftingMenu menu, RecipeHolder<R> holder, IRecipeSlotsView slots, Player player, boolean maxTransfer, boolean doTransfer) {
		if (holder.value() instanceof ResearchRecipe recipe && !ClientResearch.isUnlocked(menu.researcher(), recipe.research())) {
			return helper.createUserErrorWithTooltip(Component.translatable("gui.ancientwarfare.research.locked", ResearchGoal.name(recipe.research())));
		}
		if (doTransfer) {
			PacketDistributor.sendToServer(new AWNetwork.TransferRecipe(menu.containerId, holder.id()));
		}
		return null;
	}
}
