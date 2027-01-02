package net.shadowmage.ancientwarfare.core.compat.jei;

import net.minecraft.world.item.crafting.RecipeHolder;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.research.ClientResearch;
import net.shadowmage.ancientwarfare.core.research.ResearchGoal;

public class ResearchRecipeCategory implements IRecipeCategory<RecipeHolder<ResearchRecipe>> {
	private final IDrawable background, icon, slot, arrow;

	ResearchRecipeCategory(IGuiHelper gui) {
		background = gui.createBlankDrawable(140, 68);
		icon = gui.createDrawableItemStack(new ItemStack(AWCoreRegistries.ENGINEERING_STATION_ITEM.get()));
		slot = gui.getSlotDrawable();
		arrow = gui.getRecipeArrow();
	}

	@Override
	public RecipeType<RecipeHolder<ResearchRecipe>> getRecipeType() {return AWJeiPlugin.RESEARCH;}

	@Override
	public Component getTitle() {return Component.translatable("gui.ancientwarfare.jei.research_crafting");}

	@Override
	public IDrawable getBackground() {return background;}

	@Override
	public IDrawable getIcon() {return icon;}

	@Override
	public ResourceLocation getRegistryName(RecipeHolder<ResearchRecipe> holder) {return holder.id();}

	@Override
	public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ResearchRecipe> holder, IFocusGroup focuses) {
		ResearchRecipe recipe = holder.value();
		NonNullList<Ingredient> grid = recipe.grid();
		for (int i = 0; i < 9; i++) {
			builder.addSlot(RecipeIngredientRole.INPUT, 1 + i % 3 * 18, 1 + i / 3 * 18).setBackground(slot, -1, -1).addItemStacks(grid.get(i).isEmpty() ? java.util.List.of() : recipe.shown(i));
		}
		builder.addSlot(RecipeIngredientRole.OUTPUT, 95, 19).setBackground(slot, -1, -1)
				.addItemStack(recipe.getResultItem(Minecraft.getInstance().level.registryAccess()));
		if (!recipe.isShaped()) {
			builder.setShapeless();
		}
	}

	@Override
	public void draw(RecipeHolder<ResearchRecipe> holder, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
		ResearchRecipe recipe = holder.value();
		arrow.draw(graphics, 62, 19);
		boolean known = ClientResearch.isUnlocked(Minecraft.getInstance().player.getUUID(), recipe.research());
		graphics.drawString(Minecraft.getInstance().font, Component.translatable("gui.ancientwarfare.research.requires", ResearchGoal.name(recipe.research())),
				0, 58, known ? 0x207020 : 0xA02020, false);
	}
}
