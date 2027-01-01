package net.shadowmage.ancientwarfare.core.crafting;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.research.ResearchData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Which recipe is meant where several fit what lies on the grid. Research recipes come first, then the one a crafting table would take. */
public final class RecipeChoice {
	private RecipeChoice() {}

	/** What a recipe is found by. */
	public record Found(ResourceLocation id, Recipe<CraftingInput> recipe) {}

	private static boolean unlocked(ServerLevel level, @Nullable UUID researcher, Recipe<?> recipe) {
		return !(recipe instanceof ResearchRecipe gated) || ResearchData.isUnlocked(level.getServer(), researcher, gated.research());
	}

	/** @param chosen counts as long as it fits and may be made */
	@Nullable
	@SuppressWarnings("unchecked") // both types of recipe asked for here take a grid
	public static Recipe<CraftingInput> find(ServerLevel level, CraftingInput input, @Nullable UUID researcher, @Nullable ResourceLocation chosen) {
		if (input.isEmpty()) {
			return null;
		}
		if (chosen != null) {
			Recipe<?> recipe = level.getRecipeManager().byKey(chosen).map(RecipeHolder::value).orElse(null);
			if (recipe != null && (recipe.getType() == RecipeType.CRAFTING || recipe.getType() == AWCoreRegistries.RESEARCH_CRAFTING.get()) && ((Recipe<CraftingInput>) recipe).matches(input, level)
					&& unlocked(level, researcher, recipe)) {
				return (Recipe<CraftingInput>) recipe;
			}
		}
		for (RecipeHolder<ResearchRecipe> holder : level.getRecipeManager().getRecipesFor(AWCoreRegistries.RESEARCH_CRAFTING.get(), input, level)) {
			if (unlocked(level, researcher, holder.value())) {
				return holder.value();
			}
		}
		return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).map(RecipeHolder::value).orElse(null);
	}

	/** All that fit, the usual one first. Of several that make the very same thing only the first. */
	public static List<Found> all(ServerLevel level, CraftingInput input, @Nullable UUID researcher) {
		List<Found> out = new ArrayList<>();
		if (input.isEmpty()) {
			return out;
		}
		List<Found> fit = new ArrayList<>();
		level.getRecipeManager().getRecipesFor(AWCoreRegistries.RESEARCH_CRAFTING.get(), input, level).stream().filter(h -> unlocked(level, researcher, h.value())).forEach(h -> fit.add(new Found(h.id(), h.value())));
		level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).ifPresent(h -> fit.add(new Found(h.id(), h.value())));
		level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level).forEach(h -> fit.add(new Found(h.id(), h.value())));
		List<ItemStack> made = new ArrayList<>();
		for (Found found : fit) {
			ItemStack result = found.recipe.assemble(input, level.registryAccess());
			if (!result.isEmpty() && result.isItemEnabled(level.enabledFeatures()) && made.stream().noneMatch(m -> ItemStack.matches(m, result))) {
				made.add(result);
				out.add(found);
			}
		}
		return out;
	}

	/** The next one, or with -1 the one before. @return null if there is nothing to choose */
	@Nullable
	public static ResourceLocation turn(ServerLevel level, CraftingInput input, @Nullable UUID researcher, @Nullable ResourceLocation chosen, int by) {
		List<Found> all = all(level, input, researcher);
		if (all.size() < 2) {
			return null;
		}
		Recipe<CraftingInput> now = find(level, input, researcher, chosen);
		int at = 0;
		for (int i = 0; i < all.size(); i++) {
			if (all.get(i).recipe == now) {
				at = i;
			}
		}
		return all.get(Math.floorMod(at + by, all.size())).id;
	}
}
