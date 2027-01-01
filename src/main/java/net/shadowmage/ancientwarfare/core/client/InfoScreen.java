package net.shadowmage.ancientwarfare.core.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.shadowmage.ancientwarfare.core.menu.InfoMenu;

public class InfoScreen extends StationScreen<InfoMenu> {
	public InfoScreen(InfoMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageHeight = 104;
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, Component.translatable("guistrings.info_tool.click_to_print_stack_info"), 8, 7, TEXT, false);
	}
}
