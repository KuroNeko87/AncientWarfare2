package net.shadowmage.ancientwarfare.npc.client;

import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.shadowmage.ancientwarfare.core.client.StationScreen;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.menu.NpcMenu;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;
import net.shadowmage.ancientwarfare.structure.client.ChoiceScreen;

import java.util.List;
import java.util.function.BooleanSupplier;

/** An NPC, what it carries and what it is told by hand. */
public class NpcScreen extends StationScreen<NpcMenu> {
	private static final int BUTTONS = 104;
	private static final int BUTTON_WIDTH = 104;
	private static final String[] SLOTS = {"hand", "off_hand", "head", "chest", "legs", "feet"};
	private EditBox name;
	private String sentName;
	private final java.util.Map<Button, BooleanSupplier> states = new java.util.HashMap<>();

	public NpcScreen(NpcMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 214;
		imageHeight = 222;
		inventoryLabelY = Integer.MAX_VALUE / 2;
	}

	private static Component text(String key, Object... args) {
		return Component.translatable("gui.ancientwarfarenpc.npc." + key, args);
	}

	private void ask(NpcMenu.Request what, String text) {
		PacketDistributor.sendToServer(new AWNpcNetwork.NpcRequest(menu.containerId, what, text));
	}

	/** @param otherwise shown while the state is on */
	private void button(int y, NpcMenu.Request what, String label, String otherwise, BooleanSupplier on, BooleanSupplier usable) {
		Button b = addRenderableWidget(Button.builder(text(label), self -> ask(what, "")).bounds(leftPos + BUTTONS, topPos + y, BUTTON_WIDTH, 15).build());
		b.setTooltip(Tooltip.create(text(label + ".tooltip")));
		states.put(b, usable);
		if (on != null) {
			states.put(b, () -> {
				b.setMessage(text(on.getAsBoolean() ? otherwise : label));
				return usable.getAsBoolean();
			});
		}
	}

	@Override
	protected void init() {
		super.init();
		states.clear();
		if (menu.npc == null) {
			return;
		}
		String now = name != null ? name.getValue() : menu.npc.hasCustomName() ? menu.npc.getCustomName().getString() : "";
		if (sentName == null) {
			sentName = now;
		}
		name = new EditBox(font, leftPos + BUTTONS + 1, topPos + 6, BUTTON_WIDTH - 2, 14, text("name"));
		name.setMaxLength(48);
		name.setValue(now);
		name.setHint(text("name"));
		addRenderableWidget(name);
		Button look = addRenderableWidget(Button.builder(text("look"), b -> looks()).bounds(leftPos + BUTTONS, topPos + 23, 72, 15).build());
		look.setTooltip(Tooltip.create(text("look.tooltip")));
		Button slim = addRenderableWidget(Button.builder(text("slim"), b -> ask(NpcMenu.Request.SLIM, "")).bounds(leftPos + BUTTONS + 74, topPos + 23, 30, 15).build());
		slim.setTooltip(Tooltip.create(text("slim.tooltip")));
		if (menu.npc.songs() != null) {
			button(91, NpcMenu.Request.SONGS, "songs", null, null, () -> true);
		}
		if (menu.npc instanceof HiredNpc hired) {
			button(40, NpcMenu.Request.FOLLOW, "follow", "stay", menu::follows, () -> true);
			button(57, NpcMenu.Request.HOME, "home", null, null, () -> true);
			button(74, NpcMenu.Request.NO_HOME, "no_home", null, null, menu::hasHome);
			if (hired.kind() == HiredKind.COMBAT) {
				button(91, NpcMenu.Request.STAND_GROUND, "stand_ground", "pursue", menu::standsGround, () -> true);
			}
			button(108, NpcMenu.Request.PACK_UP, "pack_up", null, null, menu::canPack);
		}
	}

	private void looks() {
		if (minecraft == null) {
			return;
		}
		List<String> all = new java.util.ArrayList<>(NpcSkins.all());
		all.add(0, NpcSkins.USUAL);
		minecraft.setScreen(new ChoiceScreen(this, text("look"), all, "", chosen -> ask(NpcMenu.Request.SKIN, chosen.equals(NpcSkins.USUAL) ? "" : chosen)));
	}

	private void sendName() {
		if (name != null && !name.getValue().equals(sentName)) {
			sentName = name.getValue();
			ask(NpcMenu.Request.NAME, sentName);
		}
	}

	@Override
	protected void containerTick() {
		if (name != null) {
			if (!name.isFocused()) {
				sendName();
			}
		}
		states.forEach((button, usable) -> button.active = usable.getAsBoolean());
	}

	@Override
	public void onClose() {
		sendName();
		super.onClose();
	}

	/** Letters belong to the name while it is being written, also the one that closes windows. */
	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (name != null && name.isFocused() && key != 256) {
			if (key == 257 || key == 335) {
				sendName();
				name.setFocused(false);
				return true;
			}
			return name.keyPressed(key, scan, modifiers) || name.canConsumeInput();
		}
		return super.keyPressed(key, scan, modifiers);
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
		super.renderBg(graphics, partial, mouseX, mouseY);
		inset(graphics, leftPos + 30, topPos + 17, 44, 72, 0xFF1A1A1A);
		if (menu.npc != null) {
			int size = (int) (32.0F * 1.8F / Math.max(1.0F, menu.npc.height()));
			InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, leftPos + 31, topPos + 18, leftPos + 73, topPos + 88, size, 0.0625F, mouseX, mouseY, menu.npc);
		}
		if (menu.npc instanceof HiredNpc && menu.needsFood()) {
			int full = Math.max(1, menu.appetite());
			inset(graphics, leftPos + 30, topPos + 92, 44, 7, 0xFF3A2A1A);
			graphics.fill(leftPos + 31, topPos + 93, leftPos + 31 + Math.min(42, 42 * menu.food() / full), topPos + 98, 0xFFC8862A);
		}
		inset(graphics, leftPos + 30, topPos + 101, 44, 7, 0xFF1A2A1A);
		graphics.fill(leftPos + 31, topPos + 102, leftPos + 31 + 42 * menu.progress() / 100, topPos + 107, 0xFF55B040);
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, font.plainSubstrByWidth(title.getString(), 92), titleLabelX, titleLabelY, TEXT, false);
		graphics.drawString(font, text("level", menu.level(), menu.skill()), 30, 112, TEXT, false);
	}

	@Override
	protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderTooltip(graphics, mouseX, mouseY);
		Slot slot = getSlotUnderMouse();
		int x = mouseX - leftPos;
		int y = mouseY - topPos;
		if (slot != null && !slot.hasItem() && menu.getCarried().isEmpty() && !(slot.container instanceof Inventory)) {
			int i = slot.getContainerSlot();
			graphics.renderTooltip(font, text("slot." + (i == 0 && menu.npc instanceof HiredNpc h && (h.kind() == HiredKind.COURIER || h.kind() == HiredKind.TRADER) ? "backpack" : i < SLOTS.length ? SLOTS[i] : i == SLOTS.length ? "orders." + ((HiredNpc) menu.npc).kind().key() : "upkeep")), mouseX, mouseY);
		} else if (x >= 30 && x < 74 && y >= 92 && y < 99 && menu.needsFood()) {
			graphics.renderTooltip(font, menu.food() == 0 ? text("hungry") : text("food", menu.food() / 60, menu.appetite() / 60), mouseX, mouseY);
		} else if (x >= 30 && x < 74 && y >= 101 && y < 120) {
			graphics.renderTooltip(font, text("level.tooltip", menu.level(), menu.skill(), menu.progress()), mouseX, mouseY);
		}
	}
}
