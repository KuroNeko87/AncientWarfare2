package net.shadowmage.ancientwarfare.core.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.research.ClientResearch;
import net.shadowmage.ancientwarfare.core.research.CountedIngredient;
import net.shadowmage.ancientwarfare.core.research.ResearchGoal;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** What there is to research and what it is good for, or all things that need research and how they are made. */
public class ResearchBookScreen extends BookScreen {
	private static final int WIDTH = 400;
	private static final int HEIGHT = 240;
	private static final int TEXT = 0xFF404040;
	private static final int LIST_X = 8;
	private static final int LIST_Y = 26;
	private static final int LIST_WIDTH = 180;
	private static final int ROW = 12;
	private static final int ROWS = 17;
	private static final int BOX_X = 200;
	private static final int BOX_WIDTH = 192;

	private interface Action {
		void run();
	}

	private record Spot(int x, int y, int width, int height, Action action) {}

	private final List<Spot> spots = new ArrayList<>();
	private List<ResearchGoal> goals = List.of();
	private List<ResearchRecipe> recipes = List.of();
	private boolean byItem;
	@Nullable
	private ResearchGoal goal;
	@Nullable
	private ResearchRecipe recipe;
	private int scroll;
	private ItemStack hovered = ItemStack.EMPTY;

	public ResearchBookScreen() {
		super(Component.translatable("item.ancientwarfare.research_book"), WIDTH, HEIGHT);
	}

	@Override
	protected void init() {
		super.init();
		goals = ClientResearch.goals().values().stream().sorted(Comparator.comparing(g -> ResearchGoal.name(g.id()).getString())).toList();
		recipes = minecraft.level.getRecipeManager().getAllRecipesFor(AWCoreRegistries.RESEARCH_CRAFTING.get()).stream().map(h -> h.value()).sorted(Comparator.comparing(r -> made(r).getHoverName().getString())).toList();
	}

	private ItemStack made(ResearchRecipe recipe) {
		return recipe.getResultItem(minecraft.level.registryAccess());
	}

	private static boolean known(ResourceLocation goal) {
		return !AWCoreConfig.researchEnabled() || ClientResearch.knows(goal);
	}

	private void choose(ResearchGoal to) {
		goal = to;
		byItem = false;
		scroll = Mth.clamp(goals.indexOf(to) - ROWS / 2, 0, Math.max(0, goals.size() - ROWS));
	}

	private void choose(ResearchRecipe to) {
		recipe = to;
		byItem = true;
		scroll = Mth.clamp(recipes.indexOf(to) - ROWS / 2, 0, Math.max(0, recipes.size() - ROWS));
	}

	// ---- drawing; what is drawn says where it can be clicked

	private void line(GuiGraphics graphics, Component text, int x, int y, int width, int color) {
		graphics.drawString(font, font.plainSubstrByWidth(text.getString(), width), x, y, color, false);
	}

	private void item(GuiGraphics graphics, ItemStack stack, int x, int y, int mouseX, int mouseY) {
		StationScreen.inset(graphics, x, y, 18, 18, 0xFF8B8B8B);
		graphics.renderItem(stack, x + 1, y + 1);
		graphics.renderItemDecorations(font, stack, x + 1, y + 1);
		if (!stack.isEmpty() && over(mouseX, mouseY, x, y, 18, 18)) {
			hovered = stack;
		}
	}

	private static ItemStack shown(Ingredient ingredient) {
		ItemStack[] options = ingredient.getItems();
		return options.length == 0 ? ItemStack.EMPTY : options[(int) (System.currentTimeMillis() / 1000L % options.length)];
	}

	private void tab(GuiGraphics graphics, String key, int x, boolean on, Action action, int mouseX, int mouseY) {
		int width = (LIST_WIDTH - 4) / 2;
		StationScreen.inset(graphics, x, 8, width, 14, on ? 0xFF6B6B6B : over(mouseX, mouseY, x, 8, width, 14) ? 0xFFB0B0B0 : 0xFF9B9B9B);
		line(graphics, Component.translatable("gui.ancientwarfare.research." + key), x + 4, 11, width - 8, on ? 0xFFFFFFFF : TEXT);
		spots.add(new Spot(x, 8, width, 14, action));
	}

	private void goal(GuiGraphics graphics, ResourceLocation id, int x, int y, int width, int mouseX, int mouseY, int color) {
		boolean over = over(mouseX, mouseY, x, y, width, ROW);
		line(graphics, ResearchGoal.name(id), x, y + 2, width, over ? 0xFF2060C0 : color);
		ResearchGoal there = ClientResearch.goals().get(id);
		if (there != null) {
			spots.add(new Spot(x, y, width, ROW, () -> choose(there)));
		}
	}

	@Override
	protected void draw(GuiGraphics graphics, int mouseX, int mouseY) {
		spots.clear();
		hovered = ItemStack.EMPTY;
		graphics.fill(0, 0, WIDTH, HEIGHT, 0xFF000000);
		graphics.fill(1, 1, WIDTH - 1, HEIGHT - 1, 0xFFFFFFFF);
		graphics.fill(3, 3, WIDTH - 1, HEIGHT - 1, 0xFF555555);
		graphics.fill(3, 3, WIDTH - 3, HEIGHT - 3, 0xFFC6C6C6);
		tab(graphics, "by_research", LIST_X, !byItem, () -> tab(false), mouseX, mouseY);
		tab(graphics, "by_item", LIST_X + LIST_WIDTH / 2 + 2, byItem, () -> tab(true), mouseX, mouseY);
		int size = byItem ? recipes.size() : goals.size();
		scroll = Mth.clamp(scroll, 0, Math.max(0, size - ROWS));
		StationScreen.inset(graphics, LIST_X, LIST_Y, LIST_WIDTH, ROWS * ROW + 2, 0xFF2B2B2B);
		for (int i = 0; i < ROWS && i + scroll < size; i++) {
			int y = LIST_Y + 1 + i * ROW;
			boolean over = over(mouseX, mouseY, LIST_X, y, LIST_WIDTH, ROW);
			ResourceLocation needs = byItem ? recipes.get(i + scroll).research() : goals.get(i + scroll).id();
			boolean chosen = byItem ? recipes.get(i + scroll) == recipe : goals.get(i + scroll) == goal;
			if (chosen) {
				graphics.fill(LIST_X + 1, y, LIST_X + LIST_WIDTH - 1, y + ROW, 0xFF50505C);
			}
			line(graphics, byItem ? made(recipes.get(i + scroll)).getHoverName() : ResearchGoal.name(needs), LIST_X + 4, y + 2, LIST_WIDTH - 12, over ? 0xFFFFFFA0 : known(needs) ? 0xFF90E090 : 0xFFFFFFFF);
			int index = i + scroll;
			spots.add(new Spot(LIST_X, y, LIST_WIDTH, ROW, () -> {
				if (byItem) {
					recipe = recipes.get(index);
				} else {
					goal = goals.get(index);
				}
			}));
		}
		if (size > ROWS) {
			int track = ROWS * ROW;
			int grip = Math.max(10, track * ROWS / size);
			int y = LIST_Y + 1 + (track - grip) * scroll / (size - ROWS);
			graphics.fill(LIST_X + LIST_WIDTH - 4, y, LIST_X + LIST_WIDTH - 1, y + grip, 0xFFA0A0A0);
		}
		if (byItem ? recipe == null : goal == null) {
			line(graphics, Component.translatable("gui.ancientwarfare.research.choose"), BOX_X, 30, BOX_WIDTH, TEXT);
		} else if (byItem) {
			recipe(graphics, recipe, mouseX, mouseY);
		} else {
			goal(graphics, goal, mouseX, mouseY);
		}
		if (!hovered.isEmpty()) {
			graphics.renderTooltip(font, hovered, mouseX, mouseY);
		}
	}

	private void tab(boolean item) {
		byItem = item;
		scroll = 0;
	}

	private void recipe(GuiGraphics graphics, ResearchRecipe recipe, int mouseX, int mouseY) {
		graphics.drawString(font, font.plainSubstrByWidth(made(recipe).getHoverName().getString(), BOX_WIDTH), BOX_X, 11, TEXT, false);
		boolean open = known(recipe.research());
		if (open) { // who has not researched it sees only what it is
			var grid = recipe.grid();
			for (int i = 0; i < 9; i++) {
				item(graphics, shown(grid.get(i)).copyWithCount(recipe.count(i)), BOX_X + i % 3 * 18, LIST_Y + i / 3 * 18, mouseX, mouseY);
			}
			graphics.drawString(font, "\u2192", BOX_X + 64, LIST_Y + 23, TEXT, false);
		}
		item(graphics, made(recipe), BOX_X + (open ? 82 : 0), LIST_Y + (open ? 18 : 0), mouseX, mouseY);
		int y = LIST_Y + (open ? 62 : 26);
		line(graphics, Component.translatable("guistrings.research.research_needed"), BOX_X, y, BOX_WIDTH, TEXT);
		goal(graphics, recipe.research(), BOX_X + 6, y + ROW, BOX_WIDTH - 6, mouseX, mouseY, open ? 0xFF206020 : 0xFF802020);
	}

	private void goal(GuiGraphics graphics, ResearchGoal goal, int mouseX, int mouseY) {
		line(graphics, ResearchGoal.name(goal.id()).append(" (").append(Component.translatable("guistrings.research." + (known(goal.id()) ? "known_research" : "unknown_research"))).append(")"), BOX_X, 11, BOX_WIDTH, TEXT);
		int y = LIST_Y;
		List<ResearchRecipe> gives = recipes.stream().filter(r -> r.research().equals(goal.id())).toList();
		if (!gives.isEmpty()) {
			line(graphics, Component.translatable("guistrings.research.researched_items"), BOX_X, y, BOX_WIDTH, TEXT);
			y += ROW;
			for (int i = 0; i < gives.size(); i++) {
				ResearchRecipe r = gives.get(i);
				int x = BOX_X + i % 10 * 18;
				int at = y + i / 10 * 18;
				item(graphics, made(r).copyWithCount(1), x, at, mouseX, mouseY);
				spots.add(new Spot(x, at, 18, 18, () -> choose(r)));
			}
			y += (gives.size() + 9) / 10 * 18 + 6;
		}
		if (!goal.dependencies().isEmpty()) {
			line(graphics, Component.translatable("guistrings.research.research_needed"), BOX_X, y, BOX_WIDTH, TEXT);
			y += ROW;
			for (ResourceLocation before : goal.dependencies()) {
				goal(graphics, before, BOX_X + 6, y, BOX_WIDTH - 6, mouseX, mouseY, known(before) ? 0xFF206020 : 0xFF802020);
				y += ROW;
			}
			y += 6;
		}
		if (!goal.resources().isEmpty() && y + ROW + 18 < HEIGHT) {
			line(graphics, Component.translatable("guistrings.research.resources_needed"), BOX_X, y, BOX_WIDTH, TEXT);
			y += ROW;
			int x = BOX_X;
			for (CountedIngredient need : goal.resources()) {
				item(graphics, shown(need.ingredient()).copyWithCount(need.count()), x, y, mouseX, mouseY);
				x += 18;
			}
		}
	}

	@Override
	protected boolean clicked(int mouseX, int mouseY) {
		for (Spot spot : List.copyOf(spots)) {
			if (over(mouseX, mouseY, spot.x, spot.y, spot.width, spot.height)) {
				spot.action.run();
				minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
				return true;
			}
		}
		return false;
	}

	@Override
	protected boolean scrolled(int mouseX, int mouseY, int by) {
		scroll += by * 3;
		return true;
	}
}
