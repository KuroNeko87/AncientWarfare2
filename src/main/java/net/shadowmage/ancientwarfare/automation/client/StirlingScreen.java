package net.shadowmage.ancientwarfare.automation.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.shadowmage.ancientwarfare.automation.torque.StirlingMenu;
import net.shadowmage.ancientwarfare.core.client.StationScreen;

import java.util.Locale;

/** Energy above, the fire below it. */
public class StirlingScreen extends StationScreen<StirlingMenu> {
	public StirlingScreen(StirlingMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 176;
		imageHeight = 154;
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
		super.renderBg(graphics, partial, mouseX, mouseY);
		bar(graphics, 20, menu.energy() / 16000.0F, 0xFF4F7FBF);
		bar(graphics, 32, menu.burning() / 1000.0F, 0xFFD07020);
	}

	private void bar(GuiGraphics graphics, int y, float full, int color) {
		inset(graphics, leftPos + 8, topPos + y, imageWidth - 16, 10, 0xFF8B8B8B);
		graphics.fill(leftPos + 9, topPos + y + 1, leftPos + 9 + (int) ((imageWidth - 18) * Math.clamp(full, 0.0F, 1.0F)), topPos + y + 9, color);
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, title, (imageWidth - font.width(title)) / 2, 7, TEXT, false);
		Component energy = Component.translatable("guistrings.automation.current_energy", String.format(Locale.ROOT, "%.1f", menu.energy() / 10.0D));
		graphics.drawString(font, energy, (imageWidth - font.width(energy)) / 2, 21, 0xFFFFFFFF);
	}
}
