package net.shadowmage.ancientwarfare.vehicle.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.shadowmage.ancientwarfare.core.client.StationScreen;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.data.Stats;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Bay;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Kind;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Weapon;
import net.shadowmage.ancientwarfare.vehicle.entity.Vehicle;
import net.shadowmage.ancientwarfare.vehicle.item.VehicleItem;
import net.shadowmage.ancientwarfare.vehicle.menu.VehicleMenu;

import java.util.ArrayList;
import java.util.List;

/** What a vehicle holds, and what it can do. */
public class VehicleScreen extends StationScreen<VehicleMenu> {
	private boolean stats;

	public VehicleScreen(VehicleMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 195;
		imageHeight = menu.playerY + 84;
		inventoryLabelY = menu.playerY - 10;
	}

	private static Component text(String key, Object... args) {
		return Component.translatable("gui.ancientwarfarevehicle." + key, args);
	}

	@Override
	protected void init() {
		super.init();
		menu.showSlots(!stats);
		addRenderableWidget(Button.builder(stats ? CommonComponents.GUI_BACK : text("stats"), b -> {
			stats = !stats;
			rebuildWidgets();
		}).bounds(leftPos + 8, topPos + 5, 50, 14).build());
		if (stats) {
			return;
		}
		addRenderableWidget(Button.builder(text("pack"), b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, VehicleMenu.PACK)).bounds(leftPos + 60, topPos + 5, 50, 14).build());
		if (menu.pages() > 1) {
			addRenderableWidget(Button.builder(Component.literal("-"), b -> turn(-1)).bounds(leftPos + 172, topPos + menu.storageY - 1, 16, 16).build()).active = menu.page() > 0;
			addRenderableWidget(Button.builder(Component.literal("+"), b -> turn(1)).bounds(leftPos + 172, topPos + menu.storageY + 37, 16, 16).build()).active = menu.page() < menu.pages() - 1;
		}
	}

	private void turn(int by) {
		menu.turn(by);
		rebuildWidgets();
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
		int x = leftPos, y = topPos, r = x + imageWidth, b = y + imageHeight;
		graphics.fill(x, y, r, b, 0xFF000000);
		graphics.fill(x + 1, y + 1, r - 1, b - 1, 0xFFC6C6C6);
		menu.slots.stream().filter(s -> s.isActive()).forEach(slot -> inset(graphics, x + slot.x - 1, y + slot.y - 1, 18, 18, 0xFF8B8B8B));
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		if (stats) {
			int y = 24;
			for (Component line : lines()) {
				for (FormattedCharSequence part : font.split(line, imageWidth - 16)) {
					graphics.drawString(font, part, 8, y, TEXT, false);
					y += 9;
				}
				y += 1;
			}
			return;
		}
		if (menu.size(Bay.STORAGE) > 0) {
			graphics.drawString(font, text("storage"), 8, menu.storageY - 11, TEXT, false);
			if (menu.pages() > 1) {
				Component page = text("page", menu.page() + 1, menu.pages());
				graphics.drawString(font, page, 169 - font.width(page), menu.storageY - 11, TEXT, false);
			}
		}
		for (Bay bay : List.of(Bay.AMMUNITION, Bay.UPGRADE, Bay.ARMOR)) {
			if (menu.size(bay) > 0) {
				graphics.drawString(font, text(bay.key()), 8 + bay.ordinal() * 59, menu.bayY - 11, TEXT, false);
			}
		}
		graphics.drawString(font, playerInventoryTitle, 8, inventoryLabelY - 1, TEXT, false);
	}

	private List<Component> lines() {
		Vehicle v = menu.vehicle;
		List<Component> out = new ArrayList<>();
		if (v == null) {
			return out;
		}
		Kind kind = v.kind();
		Stats s = v.stats();
		out.add(title);
		out.add(text("stats.material", AncientWarfareVehicle.material(kind.material(), v.materialLevel())));
		out.add(text("stats.health", n(v.health()), n(s.health())));
		out.add(text("stats.weight", n(s.weight()), n(s.baseWeight())));
		if (s.speed() > 0) {
			out.add(text("stats.speed", n(Math.abs(v.motion()) * 20), n(s.speed() * s.drag() * 20)));
		}
		if (s.turning() > 0) {
			out.add(text("stats.turning", n(s.turning() * s.drag() * 20)));
		}
		out.add(text("stats.armor", n(s.general()), n(s.fire()), n(s.explosion())));
		Weapon w = kind.weapon();
		if (w != null) {
			if (w.mechanism() != Vehicles.Mechanism.RAM) {
				out.add(text("stats.launch", n(s.launchSpeed())));
				out.add(text("stats.accuracy", n(s.accuracy() * 100)));
				out.add(text("stats.weightiest", n(w.mostWeight())));
				out.add(w.aims() == Vehicles.Aims.PITCH ? text("stats.pitch", n(s.pitchMin()), n(s.pitchMax())) : text("stats.pitch_fixed", n(s.pitchMax())));
			}
			out.add(text("stats.reload", n(s.reload() / 20.0F)));
			if (w.turret() > 0) {
				out.add(text("stats.turret", n(w.turret())));
			}
		}
		return out;
	}

	private static String n(float value) {
		return VehicleItem.number(Math.round(value * 10) / 10.0F);
	}
}
