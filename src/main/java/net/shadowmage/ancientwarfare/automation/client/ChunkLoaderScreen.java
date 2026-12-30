package net.shadowmage.ancientwarfare.automation.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.shadowmage.ancientwarfare.automation.chunk.ChunkLoaderBlockEntity;
import net.shadowmage.ancientwarfare.automation.chunk.ChunkLoaderMenu;
import net.shadowmage.ancientwarfare.core.client.StationScreen;

/** The chunks around, north at the top; green ones are kept loaded. */
public class ChunkLoaderScreen extends StationScreen<ChunkLoaderMenu> {
	private static final int CELL = 18;
	private static final int WIDE = ChunkLoaderBlockEntity.WIDE;
	private static final int OWN = WIDE * WIDE / 2;

	public ChunkLoaderScreen(ChunkLoaderMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 140;
		imageHeight = 122;
	}

	private int gridX() {
		return leftPos + (imageWidth - WIDE * CELL) / 2;
	}

	private int gridY() {
		return topPos + 22;
	}

	private int chunk(double mouseX, double mouseY) {
		int x = (int) Math.floor((mouseX - gridX()) / CELL);
		int z = (int) Math.floor((mouseY - gridY()) / CELL);
		return x >= 0 && z >= 0 && x < WIDE && z < WIDE ? z * WIDE + x : -1;
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		int chunk = chunk(x, y);
		if (chunk >= 0) {
			if (chunk != OWN) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, chunk);
			}
			return true;
		}
		return super.mouseClicked(x, y, button);
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
		super.renderBg(graphics, partial, mouseX, mouseY);
		int hovered = chunk(mouseX, mouseY);
		for (int i = 0; i < WIDE * WIDE; i++) {
			int color = i == OWN ? 0xFF3F6F2F : menu.isKept(i) ? 0xFF5F9F3F : 0xFF808080;
			inset(graphics, gridX() + i % WIDE * CELL, gridY() + i / WIDE * CELL, CELL, CELL, i == hovered && i != OWN ? color + 0x202020 : color);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, title, (imageWidth - font.width(title)) / 2, 8, TEXT, false);
	}

	@Override
	protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderTooltip(graphics, mouseX, mouseY);
		int i = chunk(mouseX, mouseY);
		if (i >= 0) {
			graphics.renderTooltip(font, Component.translatable("gui.ancientwarfareautomation.chunk." + (i == OWN ? "own" : menu.isKept(i) ? "kept" : "free")), mouseX, mouseY);
		}
	}
}
