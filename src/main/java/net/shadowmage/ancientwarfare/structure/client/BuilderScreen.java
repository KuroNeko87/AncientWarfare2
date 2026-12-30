package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.resources.ResourceLocation;
import net.shadowmage.ancientwarfare.structure.init.AWStructureComponents;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.structure.item.StructureBuilderItem;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork.BuilderAction;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork.Button;

import java.util.Locale;

/** Picks any structure, moves its preview, places it and takes it back. */
class BuilderScreen extends ToolScreen implements BuildingChoices.Holder {
	private final InteractionHand hand;
	private final ItemStack stack;
	private EditBox search;
	private BuildingChoices choices;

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
		choices = addRenderableWidget(new BuildingChoices(minecraft, w, height, 50, bottom(), StructureClient::buildings, () -> String.valueOf(StructureBuilderItem.selected(stack)), id -> {
			stack.set(AWStructureComponents.BUILDING, ResourceLocation.parse(id)); // the server confirms with its own copy
			send(Button.SELECT, id);
		}));
		choices.setX(x);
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
		PacketDistributor.sendToServer(new BuilderAction(hand, button, id));
	}

	@Override
	public void refresh() {
		if (choices != null) {
			choices.fill(search.getValue().trim().toLowerCase(Locale.ROOT));
		}
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		super.render(graphics, mouseX, mouseY, partial);
		messages(graphics, StructureClient.messages(), left() + column() + 6, 104, column(), bottom());
	}
}
