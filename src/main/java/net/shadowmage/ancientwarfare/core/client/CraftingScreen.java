package net.shadowmage.ancientwarfare.core.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.shadowmage.ancientwarfare.core.menu.CraftingMenu;

/** A grid with a book and an arrow, for each bench that crafts. */
public class CraftingScreen<T extends CraftingMenu<?>> extends StationScreen<T> {
	public CraftingScreen(T menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageHeight = menu.playerY() + 82;
		inventoryLabelY = menu.playerY() - 11;
	}

	private Button previous;
	private Button next;

	@Override
	protected void init() {
		super.init();
		previous = arrow("<", 117, CraftingMenu.PREVIOUS);
		next = arrow(">", 133, CraftingMenu.NEXT);
		containerTick();
	}

	private Button arrow(String text, int x, int id) {
		return addRenderableWidget(Button.builder(Component.literal(text), b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
				.bounds(leftPos + x, topPos + 56, 14, 12).tooltip(Tooltip.create(Component.translatable("gui.ancientwarfare.other_recipe"))).build());
	}

	/** Only where there is something to choose. */
	@Override
	protected void containerTick() {
		super.containerTick();
		previous.visible = next.visible = menu.choices() > 1;
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
		super.renderBg(graphics, partialTick, mouseX, mouseY);
		int x = leftPos + 95, y = topPos + 42;
		graphics.fill(x, y, x + 14, y + 3, 0xFF8B8B8B);
		for (int i = 0; i < 5; i++) {
			graphics.fill(x + 14 + i, y - 3 + i, x + 15 + i, y + 6 - i, 0xFF8B8B8B);
		}
	}
}
