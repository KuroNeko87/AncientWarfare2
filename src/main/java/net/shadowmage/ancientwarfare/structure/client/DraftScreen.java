package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork.Draft;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork.DraftAction;

import java.util.Locale;

/** The drafting station: what may be built, what it costs and what will be missing. */
class DraftScreen extends ToolScreen implements BuildingChoices.Holder {
	private final BlockPos pos;
	private ResourceLocation selected;
	private EditBox search;
	private BuildingChoices choices;
	private Button draw;

	DraftScreen(BlockPos pos) {
		super(text("drafting"));
		this.pos = pos;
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
		choices = addRenderableWidget(new BuildingChoices(minecraft, w, height, 50, bottom(), () -> selected, id -> {
			selected = id;
			draw.active = true;
			send(Draft.SELECT);
		}));
		choices.setLeftPos(x);
		draw = addRenderableWidget(Button.builder(text("drafting.draw"), b -> send(Draft.DRAW)).bounds(x + w + 6, 22, w, 20).build());
		draw.active = selected != null;
		setInitialFocus(search);
		refresh();
		if (StructureClient.buildings().isEmpty()) {
			send(Draft.LIST);
		}
	}

	private void send(Draft action) {
		AWStructureNetwork.CHANNEL.sendToServer(new DraftAction(pos, action, selected == null ? "" : selected.toString()));
	}

	@Override
	public void refresh() {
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
		messages(graphics, StructureClient.messages(), left() + column() + 6, 50, column(), bottom());
	}
}
