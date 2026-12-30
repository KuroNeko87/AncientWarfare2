package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Yes or no in one line of a form; the usual one is twice as high. */
class TickBox extends AbstractButton {
	private boolean selected;

	TickBox(int x, int y, int width, Component text, boolean selected) {
		super(x, y, width, 14, text);
		this.selected = selected;
	}

	boolean selected() {
		return selected;
	}

	@Override
	public void onPress() {
		selected = !selected;
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		graphics.renderOutline(getX(), getY() + 1, 11, 11, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFA0A0A0);
		if (selected) {
			graphics.fill(getX() + 2, getY() + 3, getX() + 9, getY() + 10, 0xFF60D060);
		}
		graphics.drawString(Minecraft.getInstance().font, getMessage(), getX() + 16, getY() + 3, 0xE0E0E0);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput out) {
		defaultButtonNarrationText(out);
	}
}
