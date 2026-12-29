package net.shadowmage.ancientwarfare.core.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/** Draws a vanilla-style panel and slots, so layouts need no background texture. */
public abstract class StationScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
	protected static final int TEXT = 0x404040;

	protected StationScreen(T menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		renderBackground(graphics);
		super.render(graphics, mouseX, mouseY, partialTick);
		renderTooltip(graphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
		int x = leftPos, y = topPos, r = x + imageWidth, b = y + imageHeight;
		graphics.fill(x, y, r, b, 0xFF000000);
		graphics.fill(x + 1, y + 1, r - 1, b - 1, 0xFFFFFFFF);
		graphics.fill(x + 3, y + 3, r - 1, b - 1, 0xFF555555);
		graphics.fill(x + 3, y + 3, r - 3, b - 3, 0xFFC6C6C6);
		for (Slot slot : menu.slots) {
			inset(graphics, x + slot.x - 1, y + slot.y - 1, 18, 18, 0xFF8B8B8B);
		}
	}

	protected static void inset(GuiGraphics graphics, int x, int y, int width, int height, int fill) {
		graphics.fill(x, y, x + width, y + height, 0xFFFFFFFF);
		graphics.fill(x, y, x + width - 1, y + height - 1, 0xFF373737);
		graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, fill);
	}
}
