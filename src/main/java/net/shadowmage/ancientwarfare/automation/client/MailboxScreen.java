package net.shadowmage.ancientwarfare.automation.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.automation.mail.MailboxBlockEntity;
import net.shadowmage.ancientwarfare.automation.mail.MailboxMenu;
import net.shadowmage.ancientwarfare.automation.network.AWAutomationNetwork;
import net.shadowmage.ancientwarfare.core.client.StationScreen;
import net.shadowmage.ancientwarfare.structure.client.ChoiceScreen;

public class MailboxScreen extends StationScreen<MailboxMenu> {
	private static final String[] SIDES = {"top", "bottom", "front", "back", "left", "right"};
	private static final ChatFormatting[] COLORS = {ChatFormatting.GRAY, ChatFormatting.GOLD, ChatFormatting.GREEN};
	private Object shown;

	public MailboxScreen(MailboxMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 244;
		imageHeight = 212;
		inventoryLabelX = 41;
		inventoryLabelY = 120;
	}

	private static Component text(String key, Object... args) {
		return Component.translatable("gui.ancientwarfareautomation.mailbox." + key, args);
	}

	private void ask(MailboxMenu.Request what, int number, String text) {
		PacketDistributor.sendToServer(new AWAutomationNetwork.MailRequest(menu.containerId, what, number, text));
	}

	private Object state() {
		StringBuilder s = new StringBuilder().append(menu.secret());
		for (int i = 0; i < SIDES.length; i++) {
			s.append(menu.side(i).ordinal());
		}
		return s.append(menu.names()).toString();
	}

	private void names(String key, int x, String now, MailboxMenu.Request what) {
		Component label = now.isEmpty() ? text(key + ".none") : Component.literal(font.plainSubstrByWidth(now, 78));
		addRenderableWidget(Button.builder(label, b -> minecraft.setScreen(new ChoiceScreen(this, text(key), menu.names().all(), now, chosen -> ask(what, 0, chosen))))
				.bounds(leftPos + x, topPos + 18, 92, 16).tooltip(Tooltip.create(text(key + ".tooltip"))).build());
		addRenderableWidget(Button.builder(Component.literal("x"), b -> ask(what, 0, "")).bounds(leftPos + x + 93, topPos + 18, 15, 16).build()).active = !now.isEmpty();
	}

	@Override
	protected void init() {
		super.init();
		shown = state();
		names("name", 8, menu.names().name(), MailboxMenu.Request.NAME);
		names("target", 128, menu.names().target(), MailboxMenu.Request.TARGET);
		addRenderableWidget(Button.builder(text(menu.secret() ? "private" : "public"), b -> ask(MailboxMenu.Request.SECRET, 0, "")).bounds(leftPos + 8, topPos + 36, 42, 16)
				.tooltip(Tooltip.create(text("secret.tooltip"))).build());
		for (int i = 0; i < SIDES.length; i++) {
			int which = i;
			MailboxBlockEntity.Side use = menu.side(i);
			addRenderableWidget(Button.builder(text("side." + SIDES[i]).copy().withStyle(COLORS[use.ordinal()]), b -> ask(MailboxMenu.Request.SIDE, which, "")).bounds(leftPos + 52 + i * 31, topPos + 36, 31, 16)
					.tooltip(Tooltip.create(text("use." + use.ordinal(), text("side." + SIDES[i])))).build());
		}
	}

	@Override
	protected void containerTick() {
		if (!state().equals(shown)) {
			rebuildWidgets();
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderLabels(graphics, mouseX, mouseY);
		graphics.drawString(font, text("outgoing"), 8, 54, TEXT, false);
		graphics.drawString(font, text("arrived"), 128, 54, TEXT, false);
	}
}
