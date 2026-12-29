package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.structure.item.StructureBuilderItem;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork.BuilderAction;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork.Button;

import java.util.Locale;

/** Picks any structure, moves its preview, places it and takes it back. */
class BuilderScreen extends ToolScreen {
	private final InteractionHand hand;
	private final ItemStack stack;
	private EditBox search;
	private Choices choices;

	BuilderScreen(InteractionHand hand, ItemStack stack) {
		super(text("builder"));
		this.hand = hand;
		this.stack = stack;
	}

	private int left() {
		return Math.max(6, width / 2 - 210);
	}

	private int column() {
		return Math.min(205, (width - 18) / 2);
	}

	private int bottom() {
		return Math.min(height - 6, 246);
	}

	@Override
	protected void init() {
		super.init();
		int x = left();
		int w = column();
		search = field("builder.search", x, 22, w, search == null ? "" : search.getValue(), 100);
		search.setResponder(s -> refresh());
		choices = addRenderableWidget(new Choices(minecraft, w, 50, bottom()));
		choices.setLeftPos(x);
		int right = x + w + 6;
		int third = (w - 4) / 3;
		int y = 22;
		Button[][] rows = {{Button.ROTATE, Button.MIRROR, Button.CLEAR}, {Button.NORTH, Button.SOUTH, Button.UP}, {Button.WEST, Button.EAST, Button.DOWN}, {Button.PLACE, Button.UNDO}};
		for (Button[] row : rows) {
			int each = row.length == 3 ? third : (w - 2) / 2;
			for (int i = 0; i < row.length; i++) {
				Button button = row[i];
				addRenderableWidget(net.minecraft.client.gui.components.Button.builder(text("builder." + button.name().toLowerCase(Locale.ROOT)), b -> send(button, ""))
						.bounds(right + i * (each + 2), y, each, 18).build());
			}
			y += 20;
		}
		setInitialFocus(search);
		refresh();
		if (StructureClient.buildings().isEmpty()) {
			send(Button.LIST, "");
		}
	}

	private void send(Button button, String id) {
		AWStructureNetwork.CHANNEL.sendToServer(new BuilderAction(hand, button, id));
	}

	void refresh() {
		if (choices != null) {
			choices.fill(search.getValue().trim().toLowerCase(Locale.ROOT));
		}
	}

	@Override
	public void tick() {
		search.tick();
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		super.render(graphics, mouseX, mouseY, partial);
		messages(graphics, StructureClient.messages(), left() + column() + 6, 104, column(), bottom());
	}

	private class Choices extends ObjectSelectionList<Choices.Choice> {
		Choices(Minecraft mc, int width, int top, int bottom) {
			super(mc, width, BuilderScreen.this.height, top, bottom, 12);
			setRenderBackground(false);
			setRenderTopAndBottom(false);
		}

		void fill(String filter) {
			clearEntries();
			ResourceLocation selected = StructureBuilderItem.selected(stack);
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

		private class Choice extends ObjectSelectionList.Entry<Choice> {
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
				Choices.this.setSelected(this);
				BuilderScreen.this.stack.getOrCreateTag().putString("building", id.toString()); // the server confirms with its own copy
				send(Button.SELECT, id.toString());
				return true;
			}
		}
	}
}
