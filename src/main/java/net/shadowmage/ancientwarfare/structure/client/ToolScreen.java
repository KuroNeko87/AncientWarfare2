package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Shared parts of the building tool screens: labelled text boxes and the message area. */
abstract class ToolScreen extends Screen {
	private record Label(Component text, int x, int y) {}

	private final List<Label> labels = new ArrayList<>();
	private int scroll;

	ToolScreen(Component title) {
		super(title);
	}

	static Component text(String key, Object... args) {
		return Component.translatable("gui.ancientwarfarestructure." + key, args);
	}

	@Override
	protected void init() {
		labels.clear();
	}

	EditBox field(String key, int x, int y, int width, String value, int limit) {
		labels.add(new Label(text(key), x, y));
		EditBox box = new EditBox(font, x + 1, y + 10, width - 2, 14, text(key));
		box.setMaxLength(limit);
		box.setValue(value);
		return addRenderableWidget(box);
	}

	void messages(GuiGraphics graphics, List<Component> messages, int x, int y, int width, int bottom) {
		graphics.fill(x, y, x + width, bottom, 0xA0000000);
		List<FormattedCharSequence> lines = new ArrayList<>();
		messages.forEach(m -> lines.addAll(font.split(m, width - 8)));
		int room = (bottom - y - 6) / 10;
		scroll = Math.max(0, Math.min(scroll, lines.size() - room));
		for (int i = 0; i < room && i + scroll < lines.size(); i++) {
			graphics.drawString(font, lines.get(i + scroll), x + 4, y + 4 + i * 10, 0xFFFFFF);
		}
		if (lines.size() > room && room > 0) {
			int height = Math.max(8, (bottom - y) * room / lines.size());
			int at = y + (bottom - y - height) * scroll / (lines.size() - room);
			graphics.fill(x + width - 2, at, x + width, at + height, 0xFFAAAAAA);
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double amount) {
		if (super.mouseScrolled(x, y, sideways, amount)) {
			return true;
		}
		scroll -= (int) Math.signum(amount) * 2;
		return true;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		super.render(graphics, mouseX, mouseY, partial);
		graphics.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
		labels.forEach(l -> graphics.drawString(font, l.text, l.x, l.y, 0xC0C0C0));
	}

	/** Without the blur, because these screens are about something in the world. */
	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		renderTransparentBackground(graphics);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
