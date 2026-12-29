package net.shadowmage.ancientwarfare.core.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;

public class EngineeringStationScreen extends StationScreen<EngineeringStationMenu> {
	public EngineeringStationScreen(EngineeringStationMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageHeight = 208;
		inventoryLabelY = 115;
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
