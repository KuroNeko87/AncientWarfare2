package net.shadowmage.ancientwarfare.automation.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.automation.network.AWAutomationNetwork;
import net.shadowmage.ancientwarfare.automation.warehouse.Filter;
import net.shadowmage.ancientwarfare.automation.warehouse.FilteredMenu;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Lines of filters in a window: click the place with something on the cursor. The wheel moves the list. */
final class FilterLines {
	static final int LINE = 20;
	private final FilteredMenu menu;
	private final Font font;
	private final int rows;
	private final int width;
	private final boolean amounts;
	private final boolean signs;
	private final boolean counts;
	private int x;
	private int y;
	private int first;
	private List<Filter> shown = List.of();
	private final List<EditBox> boxes = new ArrayList<>();

	FilterLines(FilteredMenu menu, Font font, int rows, int width, boolean amounts, boolean signs, boolean counts) {
		this.menu = menu;
		this.font = font;
		this.rows = rows;
		this.width = width;
		this.amounts = amounts;
		this.signs = signs;
		this.counts = counts;
	}

	private void ask(FilteredMenu.Request what, int line, int number) {
		PacketDistributor.sendToServer(new AWAutomationNetwork.FilterRequest(menu.containerId, what, line, number));
	}

	/** Puts its buttons into the window. */
	void init(int x, int y, Consumer<GuiEventListener> add) {
		this.x = x;
		this.y = y;
		shown = menu.filters();
		boxes.clear();
		first = Math.clamp(first, 0, Math.max(0, shown.size() + 1 - rows));
		for (int row = 0; row < rows && first + row <= shown.size(); row++) {
			int line = first + row;
			int top = y + row * LINE;
			if (line == shown.size()) {
				if (menu.part != null && line < menu.part.mostFilters()) {
					add.accept(Button.builder(Component.translatable("guistrings.automation.new_filter"), b -> ask(FilteredMenu.Request.ADD, 0, 0)).bounds(x, top + 2, 110, 14).build());
				}
				break;
			}
			add.accept(Button.builder(Component.literal("-"), b -> ask(FilteredMenu.Request.REMOVE, line, 0)).bounds(x + width - 14, top + 2, 14, 14).build());
			if (signs) {
				add.accept(Button.builder(Component.literal(shown.get(line).sign().text), b -> ask(FilteredMenu.Request.SIGN, line, 1)).bounds(x + width - 74, top + 2, 14, 14).build());
			}
			if (amounts) {
				EditBox box = new EditBox(font, x + width - 58, top + 2, 42, 14, Component.translatable("guistrings.automation.quantity"));
				box.setMaxLength(7);
				box.setFilter(s -> s.chars().allMatch(c -> c >= '0' && c <= '9'));
				box.setValue(Integer.toString(shown.get(line).amount()));
				box.setResponder(s -> ask(FilteredMenu.Request.AMOUNT, line, s.isEmpty() ? 0 : Integer.parseInt(s)));
				boxes.add(box);
				add.accept(box);
			}
		}
	}

	/** @return whether the buttons have to be made anew. A number somebody is typing stays. */
	boolean isStale() {
		List<Filter> now = menu.filters();
		if (now == shown) {
			return false;
		}
		boolean stale = now.size() != shown.size();
		for (int i = 0; !stale && i < now.size(); i++) {
			stale = now.get(i).sign() != shown.get(i).sign();
		}
		shown = now;
		return stale;
	}

	/** The line under the mouse, if it is on the place for the thing, or -1. */
	private int place(double mouseX, double mouseY) {
		int row = (int) Math.floor((mouseY - y) / LINE);
		return mouseX >= x && mouseX < x + 18 && row >= 0 && row < rows && first + row < shown.size() ? first + row : -1;
	}

	boolean click(double mouseX, double mouseY) {
		int line = place(mouseX, mouseY);
		if (line >= 0) {
			ask(FilteredMenu.Request.ITEM, line, 0);
		}
		return line >= 0;
	}

	/** @return whether the list has moved, so that the buttons have to be made anew */
	boolean scroll(double mouseX, double mouseY, double by) {
		if (mouseX < x || mouseX > x + width || mouseY < y || mouseY > y + rows * LINE) {
			return false;
		}
		int to = Math.clamp(first - (int) Math.signum(by), 0, Math.max(0, shown.size() + 1 - rows));
		boolean moved = to != first;
		first = to;
		return moved;
	}

	void draw(GuiGraphics graphics, int text) {
		for (int row = 0; row < rows && first + row < shown.size(); row++) {
			Filter f = shown.get(first + row);
			int top = y + row * LINE;
			graphics.fill(x, top, x + 18, top + 18, 0xFFFFFFFF);
			graphics.fill(x, top, x + 17, top + 17, 0xFF373737);
			graphics.fill(x + 1, top + 1, x + 17, top + 17, 0xFF9B8B8B);
			graphics.renderItem(f.item(), x + 1, top + 1);
			int room = width - 22 - (signs ? 76 : amounts ? 60 : 16);
			if (counts) {
				String n = Integer.toString(f.seen());
				room -= font.width(n) + 4;
				graphics.drawString(font, n, x + 22 + room + 2, top + 5, text, false);
			}
			Component name = f.item().isEmpty() ? Component.translatable("gui.ancientwarfareautomation.filter.empty") : f.item().getHoverName();
			graphics.drawString(font, font.plainSubstrByWidth(name.getString(), room), x + 21, top + 5, text, false);
		}
	}

	/** What the mouse is over, for its tooltip. */
	@Nullable
	ItemStack under(double mouseX, double mouseY) {
		int line = place(mouseX, mouseY);
		return line < 0 || shown.get(line).item().isEmpty() ? null : shown.get(line).item();
	}
}
