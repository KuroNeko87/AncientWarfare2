package net.shadowmage.ancientwarfare.npc.client;

import net.minecraft.core.HolderLookup;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.core.client.StationScreen;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;
import net.shadowmage.ancientwarfare.npc.trade.Offer;
import net.shadowmage.ancientwarfare.npc.trade.Offers;
import net.shadowmage.ancientwarfare.npc.trade.Money;
import net.shadowmage.ancientwarfare.npc.trade.TradeMenu;
import net.shadowmage.ancientwarfare.npc.trade.Trading;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The offers of a trader one under the other; in creative mode also a page to change them, one offer at a time. */
public class TradeScreen extends StationScreen<TradeMenu> {
	private static final int TOP = 18;
	private static final int BOTTOM = 142;
	private static final int PRICE = 8;
	private static final int GOODS = 82;
	private static final int BUTTON = 192;
	private static final int BUTTON_WIDTH = 50;
	private static final int BAR = 246;
	private static final int BAD = 0xFFB02020;
	private static final int NAMES = 8;

	private int scroll;
	private boolean dragging;
	/** Not null while editing. A copy: the server hears of it when the page is left. */
	@Nullable
	private Offers draft;
	private int page;
	private boolean changed;
	private EditBox stock;
	private EditBox restock;
	private EditBox list;
	/** Item under the mouse, for the tooltip. */
	private ItemStack hovered = ItemStack.EMPTY;

	public TradeScreen(TradeMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 258;
		imageHeight = 230;
		inventoryLabelY = Integer.MAX_VALUE / 2;
	}

	private static Component text(String key, Object... args) {
		return Component.translatable("gui.ancientwarfarenpc.trade." + key, args);
	}

	private Button button(String key, int x, int y, int width, Runnable action) {
		return addRenderableWidget(Button.builder(text(key), b -> action.run()).bounds(leftPos + x, topPos + y, width, 14).build());
	}

	@Override
	protected void init() {
		super.init();
		if (draft != null) {
			editor();
		} else if (menu.editable) {
			button("edit", 210, 3, 42, () -> {
				if (menu.shown() != null) {
					draft = Offers.read(menu.shown().save(registries()), registries());
					page = 0;
					changed = false;
					rebuildWidgets();
				}
			});
		}
	}

	// ---- buying

	private List<Offer> offers() {
		return menu.shown() == null ? List.of() : menu.shown().list().stream().filter(TradeScreen::listed).toList();
	}

	/** Exchanging coins is left out where all money is one. */
	private static boolean listed(Offer offer) {
		return offer.usable() && !offer.blank();
	}

	private static int rows(Offer offer) {
		return Math.max(1, (Math.max(Trading.shown(offer.price()).size(), Trading.shown(offer.goods()).size()) + 2) / 3);
	}

	private static int height(Offer offer) {
		return Math.max(24, rows(offer) * 18 + 6);
	}

	private int furthest() {
		return Math.max(0, offers().stream().mapToInt(TradeScreen::height).sum() - (BOTTOM - TOP));
	}

	private void side(GuiGraphics graphics, List<ItemStack> items, int x, int y, boolean price, int mouseX, int mouseY) {
		for (int i = 0; i < items.size(); i++) {
			ItemStack stack = items.get(i);
			int sx = x + i % 3 * 18;
			int sy = y + i / 3 * 18;
			inset(graphics, sx, sy, 18, 18, price && (!menu.ofPlayer && Money.is(stack) ? !Money.enough(minecraft.player, items) : Trading.count(minecraft.player, stack) < stack.getCount()) ? 0xFFB08080 : 0xFF8B8B8B);
			graphics.renderItem(stack, sx + 1, sy + 1);
			graphics.renderItemDecorations(font, stack, sx + 1, sy + 1);
			if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18 && mouseY >= topPos + TOP && mouseY < topPos + BOTTOM) {
				hovered = stack;
			}
		}
	}

	private boolean canTrade(Offer offer) {
		return offer.stock() > 0 && (menu.ofPlayer ? Trading.canPay(minecraft.player, offer) : Trading.canAfford(minecraft.player, offer));
	}

	/** Two largest units are enough to decide whether to wait. */
	private static String time(long ticks) {
		long s = Math.max(0L, ticks) / 20L;
		long[] parts = {s / 86400L, s / 3600L % 24L, s / 60L % 60L, s % 60L};
		String units = "dhms";
		int first = 0;
		while (first < 3 && parts[first] == 0L) {
			first++;
		}
		return parts[first] + "" + units.charAt(first) + (first < 3 && parts[first + 1] > 0 ? " " + parts[first + 1] + units.charAt(first + 1) : "");
	}

	private void listing(GuiGraphics graphics, int mouseX, int mouseY) {
		List<Offer> offers = offers();
		if (menu.shown() == null) {
			return;
		}
		if (offers.isEmpty()) {
			graphics.drawString(font, text("none"), leftPos + 8, topPos + TOP + 6, TEXT, false);
			return;
		}
		scroll = Mth.clamp(scroll, 0, furthest());
		graphics.enableScissor(leftPos + 4, topPos + TOP, leftPos + BAR, topPos + BOTTOM);
		int y = topPos + TOP - scroll;
		for (Offer offer : offers) {
			int h = height(offer);
			if (y + h > topPos + TOP && y < topPos + BOTTOM) {
				side(graphics, Trading.shown(offer.price()), leftPos + PRICE, y + 3, true, mouseX, mouseY);
				graphics.drawString(font, "\u2192", leftPos + 68, y + 8, TEXT, false);
				side(graphics, Trading.shown(offer.goods()), leftPos + GOODS, y + 3, false, mouseX, mouseY);
				int x = leftPos + 141;
				if (offer.stock() > 0) {
					if (offer.restockTicks() != 0) {
						graphics.drawString(font, text("left", offer.stock()), x, y + 8, TEXT, false);
					}
				} else {
					graphics.drawString(font, text("sold_out"), x, y + 3, BAD, false);
					Component when = offer.restockTicks() < 0 || offer.most() == 0 ? text("never") : text("back_in", time(offer.restockAt() - minecraft.level.getGameTime()));
					if (!menu.ofPlayer) {
						graphics.drawString(font, when, x, y + 13, TEXT, false);
					}
				}
				if (offer.stock() > 0) {
					boolean can = canTrade(offer);
					boolean over = can && overButton(y, mouseX, mouseY);
					int bx = leftPos + BUTTON;
					graphics.fill(bx, y + 3, bx + BUTTON_WIDTH, y + 21, over ? 0xFFFFFFFF : 0xFF000000);
					graphics.fill(bx + 1, y + 4, bx + BUTTON_WIDTH - 1, y + 20, can ? 0xFF6F6F6F : 0xFF3A3A3A);
					graphics.drawCenteredString(font, text("trade"), bx + BUTTON_WIDTH / 2, y + 8, can ? 0xFFFFFF : 0xA0A0A0);
					if (over) {
						setTooltipForNextRenderPass(text("trade.tooltip"));
					}
				}
				graphics.fill(leftPos + 6, y + h - 1, leftPos + BAR - 2, y + h, 0xFF9A9A9A);
			}
			y += h;
		}
		graphics.disableScissor();
		int far = furthest();
		if (far > 0) {
			int track = BOTTOM - TOP;
			int grip = Math.max(10, track * track / (track + far));
			graphics.fill(leftPos + BAR, topPos + TOP, leftPos + BAR + 6, topPos + BOTTOM, 0xFF8B8B8B);
			int gy = topPos + TOP + (track - grip) * scroll / far;
			graphics.fill(leftPos + BAR, gy, leftPos + BAR + 6, gy + grip, 0xFF404040);
		}
	}

	private boolean overButton(int y, double mouseX, double mouseY) {
		return mouseX >= leftPos + BUTTON && mouseX < leftPos + BUTTON + BUTTON_WIDTH && mouseY >= y + 3 && mouseY < y + 21 && mouseY >= topPos + TOP && mouseY < topPos + BOTTOM;
	}

	/** Where the button of an offer is now, or null if it is scrolled away. For tests. */
	@Nullable
	public int[] buttonOf(int offer) {
		int y = topPos + TOP - scroll + offers().stream().limit(offer).mapToInt(TradeScreen::height).sum();
		return overButton(y, leftPos + BUTTON + 5, y + 10) ? new int[] {leftPos + BUTTON + 5, y + 10} : null;
	}

	private boolean clickTrade(double mouseX, double mouseY) {
		if (menu.shown() == null) {
			return false;
		}
		int y = topPos + TOP - scroll;
		List<Offer> all = menu.shown().list();
		for (int i = 0; i < all.size(); i++) {
			if (listed(all.get(i))) {
				if (overButton(y, mouseX, mouseY) && canTrade(all.get(i))) {
					click();
					PacketDistributor.sendToServer(new AWNpcNetwork.Trade(menu.containerId, i, hasShiftDown()));
					return true;
				}
				y += height(all.get(i));
			}
		}
		return false;
	}

	private void click() {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
	}

	// ---- changing the offers

	@Nullable
	private Offer edited() {
		return draft == null || draft.isEmpty() ? null : draft.list().get(page = Mth.clamp(page, 0, draft.list().size() - 1));
	}

	private void turn(int to) {
		page = to;
		rebuildWidgets();
	}

	private EditBox number(int y, int value, boolean negative, java.util.function.IntConsumer changes) {
		EditBox box = new EditBox(font, leftPos + 202, topPos + y, 50, 14, Component.empty());
		box.setMaxLength(8);
		box.setFilter(s -> s.matches(negative ? "-?[0-9]*" : "[0-9]*"));
		box.setValue(String.valueOf(value));
		box.setResponder(s -> {
			if (s.matches("-?[0-9]+")) {
				changes.accept(Integer.parseInt(s));
				changed = true;
			}
		});
		return addRenderableWidget(box);
	}

	private void editor() {
		String name = list == null ? "" : list.getValue();
		stock = restock = null;
		button("done", 210, 3, 42, () -> {
			flush();
			draft = null;
			rebuildWidgets();
		});
		button("new", 138, 58, 26, () -> {
			if (draft.list().size() < Offers.MOST) {
				Offer fresh = Offer.read(new net.minecraft.nbt.CompoundTag(), registries());
				fresh.setMost(1);
				fresh.setRestockTicks(6000);
				draft.list().add(Math.min(draft.list().size(), page + 1), fresh);
				changed = true;
				turn(draft.list().size() == 1 ? 0 : page + 1);
			}
		});
		Offer offer = edited();
		if (offer != null) {
			button("delete", 165, 58, 36, () -> {
				draft.list().remove(page);
				changed = true;
				turn(page);
			});
			button("earlier", 202, 58, 18, () -> move(-1));
			button("later", 221, 58, 31, () -> move(1));
			addRenderableWidget(Button.builder(Component.literal("<"), b -> turn((page + draft.list().size() - 1) % draft.list().size())).bounds(leftPos + 142, topPos + 3, 14, 14).build());
			addRenderableWidget(Button.builder(Component.literal(">"), b -> turn((page + 1) % draft.list().size())).bounds(leftPos + 157, topPos + 3, 14, 14).build());
			if (offer.usable()) {
				stock = number(24, offer.most(), false, offer::setMost);
				restock = number(41, offer.restockTicks(), true, offer::setRestockTicks);
				restock.setTooltip(Tooltip.create(text("restock.tooltip")));
			}
		}
		list = addRenderableWidget(new EditBox(font, leftPos + 8, topPos + 78, 110, 14, text("list")));
		list.setMaxLength(100);
		list.setHint(text("list"));
		list.setValue(name);
		button("save", 121, 78, 36, () -> save(false));
		button("save_faction", 159, 78, 93, () -> save(true));
	}

	private void move(int by) {
		int to = page + by;
		if (to >= 0 && to < draft.list().size()) {
			java.util.Collections.swap(draft.list(), page, to);
			changed = true;
			turn(to);
		}
	}

	private void flush() {
		if (draft != null && changed) {
			PacketDistributor.sendToServer(new AWNpcNetwork.SetOffers(menu.containerId, draft.save(registries())));
			changed = false;
		}
	}

	private void save(boolean factionOnly) {
		flush();
		PacketDistributor.sendToServer(new AWNpcNetwork.SaveList(menu.containerId, list.getValue().trim().toLowerCase(Locale.ROOT).replace(' ', '_'), factionOnly));
	}

	private List<String> found() {
		String wanted = list.getValue().trim().toLowerCase(Locale.ROOT);
		return menu.lists().stream().filter(s -> s.contains(wanted)).limit(NAMES).toList();
	}

	private static int nameX(int i) {
		return 8 + i % 2 * 122;
	}

	private static int nameY(int i) {
		return 96 + i / 2 * 11;
	}

	private void editing(GuiGraphics graphics, int mouseX, int mouseY) {
		Offer offer = edited();
		graphics.drawString(font, offer == null ? text("none") : text("offer", page + 1, draft.list().size()), leftPos + 8, topPos + 6, TEXT, false);
		if (offer != null && !offer.usable()) {
			graphics.drawWordWrap(font, text("closed"), leftPos + 8, topPos + 24, 128, BAD);
		} else if (offer != null) {
			for (int i = 0; i < Offer.SLOTS * 2; i++) {
				int x = leftPos + slotX(i);
				int y = topPos + slotY(i);
				ItemStack stack = place(offer, i);
				inset(graphics, x, y, 18, 18, 0xFF8B8B8B);
				graphics.renderItem(stack, x + 1, y + 1);
				graphics.renderItemDecorations(font, stack, x + 1, y + 1);
				if (slotAt(mouseX, mouseY) == i) {
					graphics.fill(x + 1, y + 1, x + 17, y + 17, 0x60FFFFFF);
					if (stack.isEmpty()) {
						setTooltipForNextRenderPass(font.split(text("slot"), 180));
					} else {
						hovered = stack;
					}
				}
			}
			graphics.drawString(font, "\u2192", leftPos + 68, topPos + 44, TEXT, false);
			graphics.drawString(font, text("stock"), leftPos + 140, topPos + 27, TEXT, false);
			graphics.drawString(font, text("restock"), leftPos + 140, topPos + 44, TEXT, false);
		}
		List<String> names = found();
		for (int i = 0; i < names.size(); i++) {
			boolean over = nameAt(mouseX, mouseY) == i;
			String shown = names.get(i).replace("ancientwarfarenpc:", "");
			graphics.drawString(font, font.plainSubstrByWidth(shown, 118), leftPos + nameX(i), topPos + nameY(i), over ? 0xFFFFFF : 0x303080, false);
			if (over) {
				setTooltipForNextRenderPass(Component.literal(names.get(i)));
			}
		}
	}

	private static ItemStack place(Offer offer, int slot) {
		return slot < Offer.SLOTS ? offer.price().get(slot) : offer.goods().get(slot - Offer.SLOTS);
	}

	private static int slotX(int i) {
		return (i < Offer.SLOTS ? PRICE : GOODS) + i % 3 * 18;
	}

	private static int slotY(int i) {
		return 21 + i % Offer.SLOTS / 3 * 18;
	}

	private int slotAt(double mouseX, double mouseY) {
		for (int i = 0; i < Offer.SLOTS * 2; i++) {
			if (mouseX >= leftPos + slotX(i) && mouseX < leftPos + slotX(i) + 18 && mouseY >= topPos + slotY(i) && mouseY < topPos + slotY(i) + 18) {
				return i;
			}
		}
		return -1;
	}

	private int nameAt(double mouseX, double mouseY) {
		for (int i = 0; i < found().size(); i++) {
			if (mouseX >= leftPos + nameX(i) && mouseX < leftPos + nameX(i) + 118 && mouseY >= topPos + nameY(i) && mouseY < topPos + nameY(i) + 11) {
				return i;
			}
		}
		return -1;
	}

	private void put(Offer offer, int slot, ItemStack stack) {
		(slot < Offer.SLOTS ? offer.price() : offer.goods()).set(slot % Offer.SLOTS, stack);
		changed = true;
	}

	// ---- both

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (draft == null) {
			if (button == 0 && clickTrade(mouseX, mouseY)) {
				return true;
			}
			if (furthest() > 0 && mouseX >= leftPos + BAR && mouseX < leftPos + BAR + 6 && mouseY >= topPos + TOP && mouseY < topPos + BOTTOM) {
				dragging = true;
				return true;
			}
		} else {
			Offer offer = edited();
			int slot = slotAt(mouseX, mouseY);
			if (offer != null && offer.usable() && slot >= 0) {
				put(offer, slot, menu.getCarried().copy());
				return true;
			}
			int name = nameAt(mouseX, mouseY);
			if (name >= 0) {
				click();
				PacketDistributor.sendToServer(new AWNpcNetwork.LoadList(menu.containerId, ResourceLocation.parse(found().get(name))));
				draft = null; // the offers come back from the server; back to the list to see them
				changed = false;
				rebuildWidgets();
				return true;
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
		if (dragging) {
			scroll = Mth.clamp((int) ((mouseY - topPos - TOP) * furthest() / (BOTTOM - TOP)), 0, furthest());
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		dragging = false;
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double delta) {
		if (draft == null) {
			scroll = Mth.clamp(scroll - (int) (delta * 18), 0, furthest());
			return true;
		}
		Offer offer = edited();
		int slot = slotAt(mouseX, mouseY);
		if (offer != null && offer.usable() && slot >= 0 && !place(offer, slot).isEmpty()) {
			place(offer, slot).setCount(Mth.clamp(place(offer, slot).getCount() + (int) Math.signum(delta), 1, 64));
			changed = true;
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, sideways, delta);
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (key != 256 && getFocused() instanceof EditBox box && box.isFocused()) {
			return box.keyPressed(key, scan, modifiers) || box.canConsumeInput(); // or "e" would close the window
		}
		return super.keyPressed(key, scan, modifiers);
	}

	private HolderLookup.Provider registries() {
		return minecraft.level.registryAccess();
	}

	@Override
	public void onClose() {
		flush();
		super.onClose();
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		hovered = ItemStack.EMPTY;
		super.render(graphics, mouseX, mouseY, partial);
		if (!hovered.isEmpty() && menu.getCarried().isEmpty()) {
			graphics.renderTooltip(font, hovered, mouseX, mouseY);
		}
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
		super.renderBg(graphics, partial, mouseX, mouseY);
		if (draft == null) {
			listing(graphics, mouseX, mouseY);
		} else {
			editing(graphics, mouseX, mouseY);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		if (draft == null) {
			graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT, false);
		}
	}
}
