package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** A searchable list of names in the tool screens. */
class BuildingChoices extends ObjectSelectionList<BuildingChoices.Choice> {
	/** A screen whose list is filled when the server answers. */
	interface Holder {
		void refresh();
	}

	private final Font font;
	private final Supplier<List<String>> ids;
	private final Supplier<String> current;
	private final Consumer<String> chosen;

	BuildingChoices(Minecraft mc, int width, int height, int top, int bottom, Supplier<List<String>> ids, Supplier<String> current, Consumer<String> chosen) {
		super(mc, width, bottom - top, top, 12);
		font = mc.font;
		this.ids = ids;
		this.current = current;
		this.chosen = chosen;
	}

	void fill(String filter) {
		clearEntries();
		String selected = current.get();
		for (String id : ids.get()) {
			if (id.contains(filter)) {
				Choice choice = new Choice(id);
				addEntry(choice);
				if (id.equals(selected)) {
					setSelected(choice);
				}
			}
		}
		setScrollAmount(0);
		if (getSelected() != null) {
			centerScrollOn(getSelected());
		}
	}

	@Override
	protected void renderListBackground(GuiGraphics graphics) {
		graphics.fill(getX(), getY(), getRight(), getBottom(), 0xA0000000);
	}

	@Override
	protected void renderListSeparators(GuiGraphics graphics) {}

	@Override
	public int getRowWidth() {
		return width - 10;
	}

	@Override
	protected int getScrollbarPosition() {
		return getRight() - 6;
	}

	class Choice extends ObjectSelectionList.Entry<Choice> {
		private final String id;

		Choice(String id) {
			this.id = id;
		}

		@Override
		public Component getNarration() {
			return Component.literal(id);
		}

		@Override
		public void render(GuiGraphics graphics, int index, int top, int left, int w, int h, int mouseX, int mouseY, boolean hovered, float partial) {
			String shown = id;
			if (font.width(shown) > w - 6) { // the end of the name says the most
				shown = "..." + font.plainSubstrByWidth(shown, w - 12 - font.width("..."), true);
			}
			graphics.drawString(font, shown, left + 2, top, hovered ? 0xFFFFA0 : 0xE0E0E0);
		}

		@Override
		public boolean mouseClicked(double x, double y, int button) {
			BuildingChoices.this.setSelected(this);
			chosen.accept(id);
			return true;
		}
	}
}
