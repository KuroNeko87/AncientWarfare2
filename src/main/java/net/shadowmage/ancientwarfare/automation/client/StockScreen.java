package net.shadowmage.ancientwarfare.automation.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.automation.network.AWAutomationNetwork;
import net.shadowmage.ancientwarfare.automation.warehouse.StockMenu;
import net.shadowmage.ancientwarfare.core.client.StationScreen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Everything a warehouse or a storage block holds. The search looks at names and tooltips; `@` in front looks for the mod. */
public class StockScreen extends StationScreen<StockMenu> {
	private static final int CELL = 18;
	private static final int WIDE = 9;
	private static final int ROWS = 5;
	private static final int GRID_Y = 42;
	private EditBox search;
	private String searched = "";
	private boolean filters;
	private FilterLines lines;
	private int firstRow;
	private int seen = -1;
	private List<StockMenu.Entry> shown = List.of();

	public StockScreen(StockMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 182;
		imageHeight = 238;
	}

	private static Component text(String key, Object... args) {
		return Component.translatable("gui.ancientwarfareautomation." + key, args);
	}

	private void press(int button) {
		minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
	}

	@Override
	protected void init() {
		super.init();
		if (filters) {
			if (lines == null) {
				lines = new FilterLines(menu, font, 6, 160, false, false, false);
			}
			lines.init(leftPos + 8, topPos + 22, w -> addRenderableWidget((GuiEventListener & Renderable & NarratableEntry) w));
			search = null;
		} else {
			search = addRenderableWidget(new EditBox(font, leftPos + 8, topPos + 22, menu.site == null ? 162 : 78, 14, Component.translatable("itemGroup.search")));
			search.setMaxLength(50);
			search.setValue(searched);
			search.setHint(Component.translatable("gui.recipebook.search_hint"));
			search.setResponder(s -> {
				searched = s;
				firstRow = 0;
				sort();
			});
			if (menu.site != null) {
				addRenderableWidget(Button.builder(text("sort." + menu.sort().name().toLowerCase(Locale.ROOT)), b -> press(StockMenu.BUTTON_SORT)).bounds(leftPos + 89, topPos + 22, 64, 14).build());
				addRenderableWidget(Button.builder(Component.literal(menu.backwards() ? "▲" : "▼"), b -> press(StockMenu.BUTTON_ORDER)).bounds(leftPos + 155, topPos + 22, 15, 14).build());
				addRenderableWidget(Button.builder(text("page.area"), b -> press(StockMenu.BUTTON_AREA)).bounds(leftPos + 132, topPos + 136, 38, 14).build());
			}
		}
		if (menu.part != null) {
			addRenderableWidget(Button.builder(filters ? text("page.storage") : Component.translatable("guistrings.automation.filter_setup"), b -> {
				filters = !filters;
				rebuildWidgets();
			}).bounds(leftPos + 120, topPos + (filters ? 141 : 136), 50, 14).build());
		}
		sort();
	}

	private static String id(StockMenu.Entry e) {
		return BuiltInRegistries.ITEM.getKey(e.stack().getItem()).toString();
	}

	private void sort() {
		String wanted = searched.toLowerCase(Locale.ROOT).trim();
		String mod = wanted.startsWith("@") ? wanted.substring(1).split(" ", 2)[0] : "";
		String words = !wanted.startsWith("@") ? wanted : wanted.contains(" ") ? wanted.split(" ", 2)[1].trim() : "";
		List<StockMenu.Entry> all = new ArrayList<>();
		for (StockMenu.Entry e : menu.entries()) {
			if (id(e).split(":")[0].contains(mod) && (words.isEmpty() || described(e.stack()).contains(words))) {
				all.add(e);
			}
		}
		Comparator<StockMenu.Entry> by = Comparator.comparing(StockScreen::id).thenComparing(StockMenu.Entry::number);
		by = switch (menu.sort()) {
			case ID -> by;
			case NAME -> Comparator.comparing((StockMenu.Entry e) -> e.stack().getHoverName().getString()).thenComparing(by);
			case QUANTITY -> Comparator.comparingInt((StockMenu.Entry e) -> -e.count()).thenComparing(by);
		};
		all.sort(menu.backwards() ? by.reversed() : by);
		shown = all;
		firstRow = Math.clamp(firstRow, 0, lastRow());
	}

	private String described(ItemStack stack) {
		StringBuilder all = new StringBuilder();
		stack.getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL).forEach(l -> all.append(l.getString()).append('\n'));
		return all.toString().toLowerCase(Locale.ROOT);
	}

	private int lastRow() {
		return Math.max(0, (shown.size() + WIDE - 1) / WIDE - ROWS);
	}

	private int order = -1;

	@Override
	protected void containerTick() {
		if (filters && lines.isStale()) {
			rebuildWidgets();
		}
		if (menu.changes() != seen) {
			seen = menu.changes();
			int now = menu.sort().ordinal() * 2 + (menu.backwards() ? 1 : 0);
			if (now != order && !filters) {
				order = now;
				rebuildWidgets();
			}
			if (!hasShiftDown()) {
				sort(); // with shift the list stays where it is, so that one can go on clicking
			} else {
				java.util.Map<Integer, StockMenu.Entry> current = new java.util.HashMap<>();
				menu.entries().forEach(e -> current.put(e.number(), e));
				shown = shown.stream().map(e -> current.getOrDefault(e.number(), new StockMenu.Entry(e.number(), e.stack(), 0))).toList();
			}
		}
	}

	/** Number of the place under the mouse, or -1. */
	private int place(double x, double y) {
		int col = (int) Math.floor((x - leftPos - 8) / CELL);
		int row = (int) Math.floor((y - topPos - GRID_Y) / CELL);
		return !filters && col >= 0 && col < WIDE && row >= 0 && row < ROWS ? (firstRow + row) * WIDE + col : -1;
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		if (filters && lines.click(x, y)) {
			return true;
		}
		int place = place(x, y);
		if (place >= 0 && button < 2) {
			if (search != null) {
				search.setFocused(false);
			}
			PacketDistributor.sendToServer(new AWAutomationNetwork.StockClick(menu.containerId, place < shown.size() ? shown.get(place).number() : -1, hasShiftDown(), button == 1));
			return true;
		}
		return super.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double by) {
		if (filters) {
			if (lines.scroll(x, y, by)) {
				rebuildWidgets();
			}
			return true;
		}
		firstRow = Math.clamp(firstRow - (int) Math.signum(by), 0, lastRow());
		return true;
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		return search != null && search.isFocused() && key != 256 ? search.keyPressed(key, scan, modifiers) || true : super.keyPressed(key, scan, modifiers);
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
		super.renderBg(graphics, partial, mouseX, mouseY);
		if (filters) {
			lines.draw(graphics, TEXT);
			return;
		}
		int under = place(mouseX, mouseY);
		for (int i = 0; i < WIDE * ROWS; i++) {
			int x = leftPos + 8 + i % WIDE * CELL;
			int y = topPos + GRID_Y + i / WIDE * CELL;
			int n = firstRow * WIDE + i;
			inset(graphics, x - 1, y - 1, CELL, CELL, n == under ? 0xFFB0B0B0 : 0xFF8B8B8B);
			if (n < shown.size()) {
				StockMenu.Entry e = shown.get(n);
				graphics.renderItem(e.stack(), x, y);
				graphics.renderItemDecorations(font, e.stack(), x, y, "");
				String count = e.count() == 1 ? "" : e.count() < 1000 ? Integer.toString(e.count()) : e.count() < 10000 ? String.format(Locale.ROOT, "%.1fk", Math.floor(e.count() / 100.0D) / 10.0D) : e.count() / 1000 + "k";
				graphics.pose().pushPose();
				graphics.pose().translate(0.0F, 0.0F, 200.0F);
				float scale = count.length() > 2 ? 0.75F : 1.0F;
				graphics.pose().translate(x + 17 - font.width(count) * scale, y + 17 - 8 * scale, 0.0F);
				graphics.pose().scale(scale, scale, 1.0F);
				graphics.drawString(font, count, 0, 0, e.count() == 0 ? 0xFFFF5555 : 0xFFFFFFFF);
				graphics.pose().popPose();
			}
		}
		int bar = leftPos + 172;
		int high = ROWS * CELL;
		graphics.fill(bar, topPos + GRID_Y - 1, bar + 4, topPos + GRID_Y - 1 + high, 0xFF8B8B8B);
		int rows = lastRow() + ROWS;
		graphics.fill(bar, topPos + GRID_Y - 1 + high * firstRow / rows, bar + 4, topPos + GRID_Y - 1 + high * (firstRow + ROWS) / rows, 0xFFE0E0E0);
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, title, (imageWidth - font.width(title)) / 2, 7, TEXT, false);
		if (!filters) {
			graphics.drawString(font, Component.translatable("guistrings.warehouse.storage", menu.stored(), menu.most()), 8, 139, menu.stored() >= menu.most() ? 0xFFB02020 : TEXT, false);
		}
	}

	@Override
	protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderTooltip(graphics, mouseX, mouseY);
		if (filters) {
			ItemStack under = lines.under(mouseX, mouseY);
			if (under != null) {
				graphics.renderTooltip(font, under, mouseX, mouseY);
			}
			return;
		}
		int place = place(mouseX, mouseY);
		if (place >= 0 && place < shown.size() && menu.getCarried().isEmpty()) {
			List<Component> tip = new ArrayList<>(getTooltipFromContainerItem(shown.get(place).stack()));
			tip.add(1, text("stock.count", shown.get(place).count()));
			graphics.renderTooltip(font, tip, shown.get(place).stack().getTooltipImage(), shown.get(place).stack(), mouseX, mouseY);
		} else if (menu.site != null && mouseX >= leftPos + 8 && mouseX < leftPos + 130 && mouseY >= topPos + 136 && mouseY < topPos + 150) {
			graphics.renderTooltip(font, text("energy", menu.energy()), mouseX, mouseY);
		}
	}
}
