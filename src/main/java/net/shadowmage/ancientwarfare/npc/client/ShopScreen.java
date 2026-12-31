package net.shadowmage.ancientwarfare.npc.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.shadowmage.ancientwarfare.npc.item.Shop;
import net.shadowmage.ancientwarfare.npc.menu.OrderMenu;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;

/** What a trader sells, where he goes, and where he gets his goods: three pages. */
public class ShopScreen extends PaperScreen {
	private enum Page { DEALS, STOPS, STORES }

	private static final int DEAL = 62;
	private static final int STOP = 16;
	private static final int STOPS = 7;
	private static final int MOVE = 20;
	private static final int MOVES = 4;
	private static final int MINUTE = 1200;
	private static final int MOST_MINUTES = Shop.LONGEST_STAY / MINUTE;
	private Page page = Page.DEALS;
	private Shop shop;

	public ShopScreen(OrderMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		shop = Shop.read(menu.paper());
		if (shop == null) {
			shop = Shop.BLANK;
		}
	}

	@Override
	protected AWNpcNetwork.WriteOrder message() {
		return new AWNpcNetwork.WriteOrder(menu.containerId, Optional.empty(), Optional.of(shop));
	}

	private void set(Shop shop) {
		this.shop = shop;
		changed();
	}

	private int moves() {
		return Math.max(shop.bring().moves().size(), shop.fetch().moves().size());
	}

	@Override
	protected int furthest() {
		return Math.max(0, switch (page) {
			case DEALS -> (shop.deals().size() + 1) / 2 - 2;
			case STOPS -> shop.stops().size() - STOPS;
			case STORES -> moves() + 1 - MOVES;
		});
	}

	/** For tests. */
	public void turn(int to) {
		page = Page.values()[to];
		scroll = 0;
		rebuildWidgets();
	}

	@Override
	protected void build() {
		for (Page p : Page.values()) {
			String name = "page." + p.name().toLowerCase(java.util.Locale.ROOT);
			button(text(name), 76 + p.ordinal() * 58, 6, 56, text(name + ".tooltip"), () -> turn(p.ordinal())).active = p != page;
		}
		switch (page) {
			case DEALS -> deals();
			case STOPS -> stops();
			case STORES -> {
				store("bring", 7, shop.bring(), Shop.Mark.BRING, 3, s -> shop = shop.withBring(s));
				store("fetch", 130, shop.fetch(), Shop.Mark.FETCH, 2, s -> shop = shop.withFetch(s));
			}
		}
	}

	private void deals() {
		for (int cell = 0; cell < 4; cell++) {
			int i = scroll * 2 + cell;
			int x = 7 + cell % 2 * 122;
			int y = TOP + cell / 2 * DEAL;
			if (i == shop.deals().size() && i < Shop.MOST_DEALS) {
				button(text("deal.new"), x, y + 20, 108, null, () -> {
					List<Shop.Deal> all = new ArrayList<>(shop.deals());
					all.add(new Shop.Deal(List.of(), List.of()));
					set(shop.withDeals(all));
				});
			}
			if (i >= shop.deals().size()) {
				continue;
			}
			Shop.Deal deal = shop.deals().get(i);
			for (int slot = 0; slot < Shop.SIDE; slot++) {
				int n = slot;
				int sx = x + slot % 3 * 18;
				int sy = y + slot / 3 * 18;
				place(sx, sy, () -> at(shop.deals().get(i).price(), n), w -> shop = shop.withDeals(with(shop.deals(), i, new Shop.Deal(put(deal.price(), n, w), deal.goods()))));
				place(sx + 55, sy, () -> at(shop.deals().get(i).goods(), n), w -> shop = shop.withDeals(with(shop.deals(), i, new Shop.Deal(deal.price(), put(deal.goods(), n, w)))));
			}
			button(Component.literal("x"), x + 110, y, 10, text("deal.remove"), () -> set(shop.withDeals(with(shop.deals(), i, null))));
			button(Component.literal("<"), x + 110, y + 20, 10, null, () -> set(shop.withDeals(swapped(shop.deals(), i, i - 1)))).active = i > 0;
			button(Component.literal(">"), x + 110, y + 40, 10, null, () -> set(shop.withDeals(swapped(shop.deals(), i, i + 1)))).active = i < shop.deals().size() - 1;
		}
	}

	private void stops() {
		for (int row = 0; row < STOPS && scroll + row < shop.stops().size(); row++) {
			int i = scroll + row;
			int y = TOP + row * STOP;
			Shop.Stop s = shop.stops().get(i);
			button(Component.literal("-"), 134, y, 12, text("stay.tooltip"), () -> stop(i, new Shop.Stop(s.pos(), Math.max(0, s.ticks() - MINUTE * (hasShiftDown() ? 10 : 1)), s.eat())));
			button(Component.literal("+"), 147, y, 12, text("stay.tooltip"), () -> stop(i, new Shop.Stop(s.pos(), Math.min(MOST_MINUTES, s.ticks() / MINUTE + (hasShiftDown() ? 10 : 1)) * MINUTE, s.eat())));
			button(text(s.eat() ? "stop.supplies" : "stop.next"), 161, y, 49, text(s.eat() ? "stop.supplies.tooltip" : "stop.next.tooltip"), () -> stop(i, new Shop.Stop(s.pos(), s.ticks(), !s.eat())));
			button(Component.literal("\u2191"), 211, y, 12, null, () -> set(shop.withStops(swapped(shop.stops(), i, i - 1)))).active = i > 0;
			button(Component.literal("\u2193"), 224, y, 12, null, () -> set(shop.withStops(swapped(shop.stops(), i, i + 1)))).active = i < shop.stops().size() - 1;
			button(Component.literal("x"), 237, y, 12, null, () -> stop(i, null));
		}
	}

	private void stop(int i, Shop.Stop stop) {
		set(shop.withStops(with(shop.stops(), i, stop)));
	}

	private void store(String key, int x, Shop.Store store, Shop.Mark mark, int ways, Consumer<Shop.Store> change) {
		boolean marked = shop.mark() == mark;
		button(text(marked ? "store.waits" : "store.write"), x, TOP + 22, 56, text("store.write.tooltip"), () -> set(shop.with(marked ? Shop.Mark.STOP : mark)));
		button(text(store.pos() == null ? "store.nowhere" : "side." + store.side().getName()), x + 58, TOP + 22, 42, store.pos() == null ? null : text("side.tooltip"), () -> {
			change.accept(store.at(store.pos(), Direction.values()[(store.side().ordinal() + 1) % 6]));
			changed();
		}).active = store.pos() != null;
		button(Component.literal("x"), x + 102, TOP + 22, 12, text("store.clear"), () -> {
			change.accept(store.at(null, Direction.UP));
			changed();
		}).active = store.pos() != null;
		for (int row = 0; row < MOVES; row++) {
			int i = scroll + row;
			int y = TOP + 40 + row * MOVE;
			if (i > store.moves().size() || i >= Shop.MOST_MOVES) {
				return;
			}
			Shop.Move move = i < store.moves().size() ? store.moves().get(i) : null;
			place(x, y, () -> move == null ? null : move.thing(), w -> {
				if (move != null) {
					change.accept(store.with(with(store.moves(), i, w == null ? null : new Shop.Move(w, move.much()))));
				} else if (w != null) {
					List<Shop.Move> all = new ArrayList<>(store.moves());
					all.add(new Shop.Move(w, Shop.Much.ALL));
					change.accept(store.with(all));
				}
			});
			if (move != null) {
				String much = key + "." + move.much().getSerializedName();
				button(text(much), x + 20, y + 2, 94, text(much + ".tooltip"), () -> {
					change.accept(store.with(with(store.moves(), i, new Shop.Move(move.thing(), Shop.Much.values()[(move.much().ordinal() + 1) % ways]))));
					changed();
				});
			}
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, font.plainSubstrByWidth(title.getString(), 66), 8, 9, TEXT, false);
		switch (page) {
			case DEALS -> {
				for (int cell = 0; cell < 4 && scroll * 2 + cell < shop.deals().size(); cell++) {
					graphics.fill(7 + cell % 2 * 122 + 54, TOP + cell / 2 * DEAL, 7 + cell % 2 * 122 + 55, TOP + cell / 2 * DEAL + 54, 0xFF404040);
				}
				bar(graphics, 2, (shop.deals().size() + 1) / 2, 2 * DEAL);
			}
			case STOPS -> {
				if (shop.stops().isEmpty()) {
					graphics.drawWordWrap(font, text("no_stops"), 8, TOP + 8, 236, TEXT);
				}
				for (int row = 0; row < STOPS && scroll + row < shop.stops().size(); row++) {
					Shop.Stop s = shop.stops().get(scroll + row);
					int y = TOP + row * STOP + 3;
					graphics.drawString(font, font.plainSubstrByWidth(scroll + row + 1 + ". " + s.pos().toShortString().replace(", ", " "), 86), 7, y, TEXT, false);
					graphics.drawString(font, text("minutes", s.ticks() / MINUTE), 94, y, TEXT, false);
				}
				bar(graphics, STOPS, shop.stops().size(), STOPS * STOP);
			}
			case STORES -> {
				head(graphics, "bring", 7, shop.bring());
				head(graphics, "fetch", 130, shop.fetch());
				bar(graphics, MOVES, moves() + 1, 2 * DEAL);
			}
		}
	}

	private void head(GuiGraphics graphics, String key, int x, Shop.Store store) {
		graphics.drawString(font, text(key), x, TOP, TEXT, false);
		graphics.drawString(font, store.pos() == null ? text("store.unset") : Component.literal(store.pos().toShortString()), x, TOP + 11, 0x606060, false);
	}
}
