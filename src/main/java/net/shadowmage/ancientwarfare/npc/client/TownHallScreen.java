package net.shadowmage.ancientwarfare.npc.client;

import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.shadowmage.ancientwarfare.core.client.StationScreen;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;
import net.shadowmage.ancientwarfare.npc.town.TownHallMenu;

import java.util.ArrayList;
import java.util.List;

/** The stores of a town hall and those who have died in its service. */
public class TownHallScreen extends StationScreen<TownHallMenu> {
	private static final int LIST = 97;
	private static final int ROWS = 3;
	private EditBox name;
	private String sentName;
	private Button forget;
	private int scroll;

	public TownHallScreen(TownHallMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 214;
		imageHeight = 229;
		inventoryLabelY = Integer.MAX_VALUE / 2;
	}

	private static Component text(String key, Object... args) {
		return Component.translatable("gui.ancientwarfarenpc.town_hall." + key, args);
	}

	private void ask(TownHallMenu.Request what, String text) {
		PacketDistributor.sendToServer(new AWNpcNetwork.TownHallRequest(menu.containerId, what, text));
	}

	@Override
	protected void init() {
		super.init();
		String now = name == null ? menu.name() : name.getValue();
		name = new EditBox(font, leftPos + 9, topPos + 6, 100, 14, text("name"));
		name.setMaxLength(48);
		name.setValue(now);
		name.setHint(title);
		addRenderableWidget(name);
		addRenderableWidget(Button.builder(Component.literal("-"), b -> ask(TownHallMenu.Request.NARROWER, "")).bounds(leftPos + 172, topPos + 5, 16, 15).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b -> ask(TownHallMenu.Request.WIDER, "")).bounds(leftPos + 190, topPos + 5, 16, 15).build());
		forget = addRenderableWidget(Button.builder(text("forget"), b -> ask(TownHallMenu.Request.FORGET, "")).bounds(leftPos + 146, topPos + 82, 60, 13).build());
		forget.setTooltip(Tooltip.create(text("forget.tooltip")));
	}

	@Override
	protected void containerTick() {
		forget.active = !menu.dead().isEmpty();
		if (sentName == null && !menu.name().isEmpty() && !name.isFocused() && name.getValue().isEmpty()) {
			name.setValue(menu.name()); // told a moment after the window opened
			sentName = menu.name();
		}
		if (!name.isFocused()) {
			sendName();
		}
	}

	private void sendName() {
		if (!name.getValue().equals(sentName == null ? "" : sentName)) {
			sentName = name.getValue();
			ask(TownHallMenu.Request.NAME, sentName);
		}
	}

	@Override
	public void onClose() {
		sendName();
		super.onClose();
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (name.isFocused() && key != 256) {
			if (key == 257 || key == 335) {
				name.setFocused(false);
				return true;
			}
			return name.keyPressed(key, scan, modifiers) || name.canConsumeInput();
		}
		return super.keyPressed(key, scan, modifiers);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double amount) {
		scroll = Math.max(0, Math.min(menu.dead().size() - ROWS, scroll - (int) Math.signum(amount)));
		return true;
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
		super.renderBg(graphics, partial, mouseX, mouseY);
		inset(graphics, leftPos + 8, topPos + LIST, 198, ROWS * 12 + 4, 0xFF9A9A9A);
	}

	private CompoundTag row(int i) {
		return menu.dead().getCompound(menu.dead().size() - 1 - i); // the last one first
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, text("range", menu.range()), 114, 9, TEXT, false);
		graphics.drawString(font, text("dead", menu.dead().size()), 9, 85, TEXT, false);
		for (int i = 0; i < ROWS && i + scroll < menu.dead().size(); i++) {
			Component name = Component.Serializer.fromJson(row(i + scroll).getString("name"), minecraft.level.registryAccess());
			graphics.drawString(font, font.plainSubstrByWidth(name == null ? "?" : name.getString(), 190), 11, LIST + 3 + i * 12, 0xFFFFFF);
		}
	}

	@Override
	protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderTooltip(graphics, mouseX, mouseY);
		int i = (mouseY - topPos - LIST - 2) / 12;
		if (mouseX >= leftPos + 8 && mouseX < leftPos + 206 && mouseY >= topPos + LIST + 2 && i < ROWS && i + scroll < menu.dead().size()) {
			CompoundTag tag = row(i + scroll);
			List<Component> lines = new ArrayList<>();
			Component cause = Component.Serializer.fromJson(tag.getString("cause"), minecraft.level.registryAccess());
			if (cause != null) {
				lines.add(cause);
			}
			lines.add(text("died_at", BlockPos.of(tag.getLong("pos")).toShortString()));
			graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
		}
	}
}
