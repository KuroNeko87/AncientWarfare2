package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** The searchable list of buildings in the tool screens. */
class BuildingChoices extends ObjectSelectionList<BuildingChoices.Choice> {
	/** A screen whose list is filled when the server answers. */
	interface Holder {
		void refresh();
	}

	private final Font font;
	private final Supplier<ResourceLocation> current;
	private final Consumer<ResourceLocation> chosen;

	BuildingChoices(Minecraft mc, int width, int height, int top, int bottom, Supplier<ResourceLocation> current, Consumer<ResourceLocation> chosen) {
		super(mc, width, height, top, bottom, 12);
		font = mc.font;
		this.current = current;
		this.chosen = chosen;
		setRenderBackground(false);
		setRenderTopAndBottom(false);
	}

	void fill(String filter) {
		clearEntries();
		ResourceLocation selected = current.get();
		for (ResourceLocation id : StructureClient.buildings()) {
			if (id.toString().contains(filter)) {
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
	protected void renderBackground(GuiGraphics graphics) {
		graphics.fill(x0, y0, x1, y1, 0xA0000000);
	}

	@Override
	public int getRowWidth() {
		return width - 10;
	}

	@Override
	protected int getScrollbarPosition() {
		return x1 - 6;
	}

	class Choice extends ObjectSelectionList.Entry<Choice> {
		private final ResourceLocation id;

		Choice(ResourceLocation id) {
			this.id = id;
		}

		@Override
		public Component getNarration() {
			return Component.literal(id.toString());
		}

		@Override
		public void render(GuiGraphics graphics, int index, int top, int left, int w, int h, int mouseX, int mouseY, boolean hovered, float partial) {
			String shown = id.toString();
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
