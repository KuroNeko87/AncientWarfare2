package net.shadowmage.ancientwarfare.npc.client;

import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.shadowmage.ancientwarfare.npc.item.Route;
import net.shadowmage.ancientwarfare.npc.menu.OrderMenu;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;

/** The stops of a courier, three at a time. */
public class RouteScreen extends PaperScreen {
	private static final int SHOWN = 3;
	private static final int ROW = 41;
	private Route route;

	public RouteScreen(OrderMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		route = Route.read(menu.paper());
		if (route == null) {
			route = Route.BLANK;
		}
	}

	@Override
	protected int furthest() {
		return Math.max(0, route.points().size() - SHOWN);
	}

	@Override
	protected AWNpcNetwork.WriteOrder message() {
		return new AWNpcNetwork.WriteOrder(menu.containerId, Optional.of(route), Optional.empty());
	}

	private void set(int index, Route.Point point) {
		route = new Route(route.dimension(), with(route.points(), index, point));
		changed();
	}

	private void move(int index, int to) {
		route = new Route(route.dimension(), swapped(route.points(), index, to));
		changed();
	}

	@Override
	protected void build() {
		for (int row = 0; row < SHOWN && scroll + row < route.points().size(); row++) {
			int i = scroll + row;
			int y = TOP + row * ROW;
			Route.Point p = route.points().get(i);
			button(text("side." + p.side().getName()), 86, y, 36, text("side.tooltip"), () -> set(i, p.with(Direction.values()[(p.side().ordinal() + (hasShiftDown() ? 5 : 1)) % 6])));
			String way = "way." + p.way().getSerializedName();
			int ways = Route.Way.values().length;
			button(text(way), 123, y, 87, text(way + ".tooltip"), () -> set(i, p.with(Route.Way.values()[(p.way().ordinal() + (hasShiftDown() ? ways - 1 : 1)) % ways])));
			button(Component.literal("\u2191"), 211, y, 12, null, () -> move(i, i - 1)).active = i > 0;
			button(Component.literal("\u2193"), 224, y, 12, null, () -> move(i, i + 1)).active = i < route.points().size() - 1;
			button(Component.literal("x"), 237, y, 12, null, () -> set(i, null));
			for (int slot = 0; slot < Route.MOST_THINGS; slot++) {
				int n = slot;
				place(7 + slot * 18, y + 16, () -> at(route.points().get(i).things(), n), w -> route = new Route(route.dimension(), with(route.points(), i, p.with(put(p.things(), n, w)))));
			}
			button(text(p.anyWear() ? "wear.any" : "wear.same"), 224, y + 16, 12, text(p.anyWear() ? "wear.any.tooltip" : "wear.same.tooltip"), () -> set(i, p.any(!p.anyWear(), p.anyData())));
			button(text(p.anyData() ? "data.any" : "data.same"), 237, y + 16, 12, text(p.anyData() ? "data.any.tooltip" : "data.same.tooltip"), () -> set(i, p.any(p.anyWear(), !p.anyData())));
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, title, 8, 8, TEXT, false);
		if (route.points().isEmpty()) {
			graphics.drawWordWrap(font, text("no_route"), 8, TOP + 8, 236, TEXT);
		}
		for (int row = 0; row < SHOWN && scroll + row < route.points().size(); row++) {
			int i = scroll + row;
			graphics.drawString(font, font.plainSubstrByWidth(i + 1 + ". " + route.points().get(i).pos().toShortString().replace(", ", " "), 78), 7, TOP + row * ROW + 3, TEXT, false);
		}
		bar(graphics, SHOWN, route.points().size(), SHOWN * ROW);
	}
}
