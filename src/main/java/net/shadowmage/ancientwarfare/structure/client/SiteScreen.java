package net.shadowmage.ancientwarfare.structure.client;

import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork.SiteAction;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork.SiteState;

/** How far a construction site is and what it needs. Asks again once a second. */
class SiteScreen extends ToolScreen {
	private static final int WIDTH = 240;
	private SiteState state;
	private Button pause;
	private int age;

	SiteScreen(SiteState state) {
		super(state.title());
		this.state = state;
	}

	boolean update(SiteState now) {
		if (!now.pos().equals(state.pos())) {
			return false;
		}
		state = now;
		pause.setMessage(text(state.paused() ? "site.resume" : "site.pause"));
		return true;
	}

	@Override
	protected void init() {
		super.init();
		pause = addRenderableWidget(Button.builder(text(state.paused() ? "site.resume" : "site.pause"), b -> PacketDistributor.sendToServer(new SiteAction(state.pos(), true)))
				.bounds((width - WIDTH) / 2, 42, WIDTH, 20).build());
		pause.active = state.manage();
	}

	@Override
	public void tick() {
		if (++age % 20 == 0) {
			PacketDistributor.sendToServer(new SiteAction(state.pos(), false));
		}
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		super.render(graphics, mouseX, mouseY, partial);
		int x = (width - WIDTH) / 2;
		graphics.fill(x, 24, x + WIDTH, 36, 0xFF202020);
		graphics.fill(x + 1, 25, x + 1 + (WIDTH - 2) * state.percent() / 100, 35, 0xFF4C8C3A);
		graphics.drawCenteredString(font, state.percent() + " %", width / 2, 26, 0xFFFFFF);
		messages(graphics, state.lines(), x, 66, WIDTH, Math.min(height - 6, 246));
	}
}
