package net.shadowmage.ancientwarfare.automation.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.shadowmage.ancientwarfare.automation.warehouse.AutoCraftingMenu;
import net.shadowmage.ancientwarfare.core.client.StationScreen;
import net.shadowmage.ancientwarfare.core.menu.CraftingMenu;

public class AutoCraftingScreen extends StationScreen<AutoCraftingMenu> {
	private Button previous;
	private Button next;

	public AutoCraftingScreen(AutoCraftingMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 176;
		imageHeight = 230;
	}

	@Override
	protected void init() {
		super.init();
		addRenderableWidget(Button.builder(Component.translatable("guistrings.automation.craft"), b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0)).bounds(leftPos + 114, topPos + 48, 40, 14).build());
		previous = arrow("<", 109, CraftingMenu.PREVIOUS);
		next = arrow(">", 143, CraftingMenu.NEXT);
		containerTick();
	}

	private Button arrow(String text, int x, int id) {
		return addRenderableWidget(Button.builder(Component.literal(text), b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
				.bounds(leftPos + x, topPos + 27, 12, 14).tooltip(Tooltip.create(Component.translatable("gui.ancientwarfare.other_recipe"))).build());
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		previous.visible = next.visible = menu.choices() > 1;
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, title, (imageWidth - font.width(title)) / 2, 6, TEXT, false);
		graphics.drawString(font, "→", 100, 30, TEXT, false);
		graphics.drawString(font, Component.translatable("gui.ancientwarfareautomation.energy", menu.energy()), 8, 138, TEXT, false);
	}

	@Override
	protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderTooltip(graphics, mouseX, mouseY);
		if (hoveredSlot != null && hoveredSlot.getItem().isEmpty()) {
			int i = hoveredSlot.index;
			String what = i == 1 ? "book" : i >= AutoCraftingMenu.MATRIX && i < AutoCraftingMenu.PRODUCTS ? "pattern" : i >= AutoCraftingMenu.PRODUCTS && i < AutoCraftingMenu.RESOURCES ? "products" : i >= AutoCraftingMenu.RESOURCES && i < AutoCraftingMenu.PLAYER ? "resources" : null;
			if (what != null && menu.getCarried().isEmpty()) {
				graphics.renderTooltip(font, Component.translatable("gui.ancientwarfareautomation.auto_crafting." + what), mouseX, mouseY);
			}
		}
	}
}
