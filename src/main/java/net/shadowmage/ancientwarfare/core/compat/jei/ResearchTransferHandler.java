package net.shadowmage.ancientwarfare.core.compat.jei;

import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;
import net.shadowmage.ancientwarfare.core.network.AWNetwork;
import net.shadowmage.ancientwarfare.core.research.ClientResearch;
import net.shadowmage.ancientwarfare.core.research.ResearchGoal;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Explains problems up front, then sends only the recipe ID. The server repeats every check. */
public class ResearchTransferHandler implements IRecipeTransferHandler<EngineeringStationMenu, RecipeHolder<ResearchRecipe>> {
	private final IRecipeTransferHandlerHelper helper;

	ResearchTransferHandler(IRecipeTransferHandlerHelper helper) {
		this.helper = helper;
	}

	@Override
	public Class<? extends EngineeringStationMenu> getContainerClass() {return EngineeringStationMenu.class;}

	@Override
	public Optional<MenuType<EngineeringStationMenu>> getMenuType() {return Optional.of(AWCoreRegistries.ENGINEERING_STATION_MENU.get());}

	@Override
	public RecipeType<RecipeHolder<ResearchRecipe>> getRecipeType() {return AWJeiPlugin.RESEARCH;}

	@Nullable
	@Override
	public IRecipeTransferError transferRecipe(EngineeringStationMenu menu, RecipeHolder<ResearchRecipe> holder, IRecipeSlotsView slots, Player player, boolean maxTransfer, boolean doTransfer) {
		ResearchRecipe recipe = holder.value();
		if (AWCoreConfig.researchEnabled() && menu.researcher() == null) {
			return helper.createUserErrorWithTooltip(Component.translatable("jei.tooltip.error.recipe.transfer.no.research_book"));
		}
		if (!ClientResearch.isUnlocked(menu.researcher(), recipe.research())) {
			return helper.createUserErrorWithTooltip(Component.translatable("gui.ancientwarfare.research.locked", ResearchGoal.name(recipe.research())));
		}
		List<ItemStack> have = new ArrayList<>();
		for (int i = EngineeringStationMenu.MATRIX_START; i < EngineeringStationMenu.PLAYER_END; i++) {
			have.add(menu.getSlot(i).getItem().copy());
		}
		List<mezz.jei.api.gui.ingredient.IRecipeSlotView> missing = new ArrayList<>();
		var inputs = slots.getSlotViews(RecipeIngredientRole.INPUT);
		var grid = recipe.grid();
		for (int i = 0; i < grid.size(); i++) {
			Ingredient ingredient = grid.get(i);
			if (ingredient.isEmpty()) {
				continue;
			}
			ItemStack match = have.stream().filter(ingredient).findFirst().orElse(ItemStack.EMPTY);
			if (match.isEmpty()) {
				missing.add(inputs.get(i));
			} else {
				match.shrink(1);
			}
		}
		if (!missing.isEmpty()) {
			return helper.createUserErrorForMissingSlots(Component.translatable("gui.ancientwarfare.jei.missing_items"), missing);
		}
		if (doTransfer) {
			PacketDistributor.sendToServer(new AWNetwork.TransferRecipe(menu.containerId, holder.id()));
		}
		return null;
	}
}
