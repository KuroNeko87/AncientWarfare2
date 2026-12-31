package net.shadowmage.ancientwarfare.automation.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.automation.warehouse.FilterMenu;
import net.shadowmage.ancientwarfare.automation.warehouse.InterfaceBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.StockSignBlockEntity;
import net.shadowmage.ancientwarfare.core.client.StationScreen;

/** For interface, stock viewer and stock linker. */
public class FilterScreen extends StationScreen<FilterMenu> {
	private FilterLines lines;

	public FilterScreen(FilterMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 176;
		imageHeight = 222;
	}

	@Override
	protected void init() {
		super.init();
		if (lines == null) {
			boolean door = menu.part instanceof InterfaceBlockEntity;
			boolean linker = menu.part instanceof StockSignBlockEntity sign && sign.isLinker();
			lines = new FilterLines(menu, font, door ? 4 : 5, 160, door || linker, linker, !door);
		}
		lines.init(leftPos + 8, topPos + 20, w -> addRenderableWidget((GuiEventListener & Renderable & NarratableEntry) w));
	}

	@Override
	protected void containerTick() {
		if (lines.isStale()) {
			rebuildWidgets();
		}
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		return lines.click(x, y) || super.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double by) {
		if (lines.scroll(x, y, by)) {
			rebuildWidgets();
			return true;
		}
		return super.mouseScrolled(x, y, sideways, by);
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		return getFocused() instanceof EditBox box && box.isFocused() && key != 256 ? box.keyPressed(key, scan, modifiers) || true : super.keyPressed(key, scan, modifiers);
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
		super.renderBg(graphics, partial, mouseX, mouseY);
		lines.draw(graphics, TEXT);
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, title, (imageWidth - font.width(title)) / 2, 7, TEXT, false);
	}

	@Override
	protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderTooltip(graphics, mouseX, mouseY);
		ItemStack under = lines.under(mouseX, mouseY);
		if (under != null) {
			graphics.renderTooltip(font, under, mouseX, mouseY);
		}
	}
}
