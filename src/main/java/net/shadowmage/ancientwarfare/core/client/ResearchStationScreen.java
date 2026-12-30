package net.shadowmage.ancientwarfare.core.client;

import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.core.blockentity.ResearchStationBlockEntity;
import net.shadowmage.ancientwarfare.core.menu.ResearchStationMenu;
import net.shadowmage.ancientwarfare.core.network.AWNetwork;
import net.shadowmage.ancientwarfare.core.research.ClientResearch;
import net.shadowmage.ancientwarfare.core.research.CountedIngredient;
import net.shadowmage.ancientwarfare.core.research.ResearchEntry;
import net.shadowmage.ancientwarfare.core.research.ResearchGoal;

import java.util.ArrayList;
import java.util.List;

public class ResearchStationScreen extends StationScreen<ResearchStationMenu> {
	private static final int ROW = 11, ROWS = 7, LIST_Y = 46, LIST_WIDTH = 100, LEARN_X = 68, QUEUE_X = 175;
	private int learnScroll, queueScroll;
	private Button adjacent, direction, side;

	public ResearchStationScreen(ResearchStationMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 283;
		imageHeight = 222;
		inventoryLabelX = 59;
		inventoryLabelY = 129;
	}

	@Override
	protected void init() {
		super.init();
		adjacent = button(8, 38, 54, ResearchStationMenu.BUTTON_ADJACENT, "guistrings.research.use_adjacent_inventory");
		direction = button(8, 54, 26, ResearchStationMenu.BUTTON_DIRECTION, "guistrings.research.invDir");
		side = button(36, 54, 26, ResearchStationMenu.BUTTON_SIDE, "guistrings.research.invSide");
	}

	private Button button(int x, int y, int width, int id, String tooltip) {
		return addRenderableWidget(Button.builder(Component.empty(), b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
				.bounds(leftPos + x, topPos + y, width, 14).tooltip(Tooltip.create(Component.translatable(tooltip))).build());
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		adjacent.setMessage(Component.translatable("guistrings.research.adj_inv").withStyle(menu.useAdjacent() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
		direction.setMessage(Component.literal(menu.direction().getName().substring(0, 1).toUpperCase()));
		side.setMessage(Component.literal(menu.side().getName().substring(0, 1).toUpperCase()));
		direction.active = side.active = menu.useAdjacent();
	}

	private ResearchEntry entry() {return ClientResearch.entry(menu.researcher());}

	private List<ResourceLocation> learnable() {
		return menu.researcher() == null ? List.of() : entry().available(ClientResearch.goals()).stream().map(ResearchGoal::id).toList();
	}

	private List<ResourceLocation> queue() {return menu.researcher() == null ? List.of() : entry().queue();}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
		super.renderBg(graphics, partialTick, mouseX, mouseY);
		inset(graphics, leftPos + LEARN_X - 1, topPos + 17, QUEUE_X + LIST_WIDTH - LEARN_X + 2, 14, 0xFF6B6B6B);
		int full = QUEUE_X + LIST_WIDTH - LEARN_X;
		graphics.fill(leftPos + LEARN_X, topPos + 18, leftPos + LEARN_X + full * menu.progressPermille() / 1000, topPos + 30, 0xFF3F9F3F);
		learnScroll = list(graphics, LEARN_X, learnable(), learnScroll, mouseX, mouseY);
		queueScroll = list(graphics, QUEUE_X, queue(), queueScroll, mouseX, mouseY);
	}

	private int list(GuiGraphics graphics, int x, List<ResourceLocation> goals, int scroll, int mouseX, int mouseY) {
		scroll = Math.max(0, Math.min(scroll, goals.size() - ROWS));
		inset(graphics, leftPos + x - 1, topPos + LIST_Y - 1, LIST_WIDTH + 2, ROWS * ROW + 2, 0xFF2B2B2B);
		for (int i = 0; i < ROWS && i + scroll < goals.size(); i++) {
			boolean hovered = row(x, mouseX, mouseY) == i;
			String name = font.plainSubstrByWidth(ResearchGoal.name(goals.get(i + scroll)).getString(), LIST_WIDTH - 4);
			graphics.drawString(font, name, leftPos + x + 2, topPos + LIST_Y + 2 + i * ROW, hovered ? 0xFFFFA0 : 0xFFFFFF, false);
		}
		return scroll;
	}

	/** Visible row under the mouse, or -1. */
	private int row(int x, double mouseX, double mouseY) {
		double dx = mouseX - leftPos - x, dy = mouseY - topPos - LIST_Y;
		return dx >= 0 && dx < LIST_WIDTH && dy >= 0 && dy < ROWS * ROW ? (int) (dy / ROW) : -1;
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderLabels(graphics, mouseX, mouseY);
		heading(graphics, "guistrings.research.learnable_research", LEARN_X);
		heading(graphics, "guistrings.research.research_queue", QUEUE_X);
		ResourceLocation current = entry().current();
		Component status = menu.researcher() == null ? Component.translatable("gui.ancientwarfare.research.no_book")
				: current == null ? Component.translatable("guistrings.research.no_research") : ResearchGoal.name(current);
		graphics.drawString(font, status, LEARN_X + 3, 20, 0xFFFFFF, false);
	}

	/** Cut to the list width, because translations vary in length. */
	private void heading(GuiGraphics graphics, String key, int x) {
		graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(key).getString(), LIST_WIDTH + 5), x, 35, TEXT, false);
	}

	@Override
	protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderTooltip(graphics, mouseX, mouseY);
		tooltip(graphics, LEARN_X, learnable(), learnScroll, mouseX, mouseY, "gui.ancientwarfare.research.click_to_queue");
		tooltip(graphics, QUEUE_X, queue(), queueScroll, mouseX, mouseY, "gui.ancientwarfare.research.click_to_unqueue");
		if (isHovering(LEARN_X, 17, QUEUE_X + LIST_WIDTH - LEARN_X, 14, mouseX, mouseY)) {
			graphics.renderTooltip(font, Component.translatable("gui.ancientwarfare.research.energy", menu.energy(), (int) ResearchStationBlockEntity.MAX_ENERGY), mouseX, mouseY);
		}
	}

	private void tooltip(GuiGraphics graphics, int x, List<ResourceLocation> goals, int scroll, int mouseX, int mouseY, String action) {
		int index = row(x, mouseX, mouseY) + scroll;
		if (row(x, mouseX, mouseY) < 0 || index >= goals.size()) {
			return;
		}
		List<Component> lines = new ArrayList<>();
		lines.add(ResearchGoal.name(goals.get(index)));
		ResearchGoal goal = ClientResearch.goals().get(goals.get(index));
		if (goal != null) {
			for (CountedIngredient need : goal.resources()) {
				ItemStack[] options = need.ingredient().getItems();
				Component name = options.length == 0 ? Component.literal("?") : options[(int) (System.currentTimeMillis() / 1000 % options.length)].getHoverName();
				lines.add(Component.literal(need.count() + " x ").append(name).withStyle(ChatFormatting.GRAY));
			}
		}
		lines.add(Component.translatable(action).withStyle(ChatFormatting.DARK_GRAY));
		graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		return click(LEARN_X, learnable(), learnScroll, mouseX, mouseY, true) || click(QUEUE_X, queue(), queueScroll, mouseX, mouseY, false)
				|| super.mouseClicked(mouseX, mouseY, button);
	}

	private boolean click(int x, List<ResourceLocation> goals, int scroll, double mouseX, double mouseY, boolean add) {
		int row = row(x, mouseX, mouseY);
		if (row < 0 || row + scroll >= goals.size()) {
			return false;
		}
		PacketDistributor.sendToServer(new AWNetwork.ChangeQueue(menu.containerId, goals.get(row + scroll), add));
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double delta) {
		if (row(LEARN_X, mouseX, mouseY) >= 0) {
			learnScroll -= (int) Math.signum(delta);
			return true;
		}
		if (row(QUEUE_X, mouseX, mouseY) >= 0) {
			queueScroll -= (int) Math.signum(delta);
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, sideways, delta);
	}
}
