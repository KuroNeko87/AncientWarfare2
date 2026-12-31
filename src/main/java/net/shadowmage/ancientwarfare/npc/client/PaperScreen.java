package net.shadowmage.ancientwarfare.npc.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.core.client.StationScreen;
import net.shadowmage.ancientwarfare.npc.item.Wanted;
import net.shadowmage.ancientwarfare.npc.menu.OrderMenu;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;

/** An order with pictures of things on it. A click with a thing draws it, one without rubs it out, the mouse wheel changes the number. */
public abstract class PaperScreen extends StationScreen<OrderMenu> {
	/** A place for one picture. */
	private record Place(int x, int y, Supplier<Wanted> now, Consumer<Wanted> change) {}

	protected static final int TOP = 24;
	private static final int SAVE_EVERY = 10;
	private final List<Place> places = new ArrayList<>();
	protected int scroll;
	private boolean changed;
	private int age;

	PaperScreen(OrderMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 256;
		imageHeight = 236;
		inventoryLabelY = Integer.MAX_VALUE / 2;
	}

	protected static Component text(String key, Object... args) {
		return Component.translatable("gui.ancientwarfarenpc.order." + key, args);
	}

	/** Puts the buttons and pictures of what is to be seen now. */
	protected abstract void build();

	protected abstract int furthest();

	protected abstract AWNpcNetwork.WriteOrder message();

	@Override
	protected final void init() {
		super.init();
		places.clear();
		scroll = Math.max(0, Math.min(scroll, furthest()));
		build();
	}

	protected final void changed() {
		changed = true;
		rebuildWidgets();
	}

	protected final Button button(Component label, int x, int y, int width, @Nullable Component tooltip, Runnable action) {
		Button b = addRenderableWidget(Button.builder(label, self -> action.run()).bounds(leftPos + x, topPos + y, width, 14).build());
		if (tooltip != null) {
			b.setTooltip(Tooltip.create(tooltip));
		}
		return b;
	}

	/** @param change is told null when the picture is rubbed out */
	protected final void place(int x, int y, Supplier<Wanted> now, Consumer<Wanted> change) {
		places.add(new Place(x, y, now, change));
	}

	/** For a list that grows at its end and closes up when something is taken out. */
	protected static List<Wanted> put(List<Wanted> list, int index, @Nullable Wanted thing) {
		List<Wanted> all = new ArrayList<>(list);
		if (index < all.size()) {
			if (thing == null) {
				all.remove(index);
			} else {
				all.set(index, thing);
			}
		} else if (thing != null) {
			all.add(thing);
		}
		return all;
	}

	@Nullable
	protected static Wanted at(List<Wanted> list, int index) {
		return index < list.size() ? list.get(index) : null;
	}

	protected static <T> List<T> with(List<T> list, int index, @Nullable T value) {
		List<T> all = new ArrayList<>(list);
		if (value == null) {
			all.remove(index);
		} else {
			all.set(index, value);
		}
		return all;
	}

	protected static <T> List<T> swapped(List<T> list, int index, int other) {
		List<T> all = new ArrayList<>(list);
		if (other >= 0 && other < all.size()) {
			java.util.Collections.swap(all, index, other);
		}
		return all;
	}

	private void save() {
		if (changed) {
			changed = false;
			PacketDistributor.sendToServer(message());
		}
	}

	@Override
	protected void containerTick() {
		if (++age % SAVE_EVERY == 0) {
			save();
		}
	}

	@Override
	public void onClose() {
		save();
		super.onClose();
	}

	@Nullable
	private Place under(double x, double y) {
		for (Place p : places) {
			if (x >= leftPos + p.x && x < leftPos + p.x + 18 && y >= topPos + p.y && y < topPos + p.y + 18) {
				return p;
			}
		}
		return null;
	}

	/** Where the pictures are, for tests. */
	public List<int[]> pictures() {
		return places.stream().map(p -> new int[] {leftPos + p.x + 9, topPos + p.y + 9}).toList();
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		Place p = under(x, y);
		if (p == null) {
			return super.mouseClicked(x, y, button);
		}
		ItemStack carried = menu.getCarried();
		Wanted now = p.now.get();
		if (!carried.isEmpty() || now != null) {
			p.change.accept(carried.isEmpty() ? null : button == 1 ? Wanted.of(carried.copyWithCount(1)) : Wanted.of(carried));
			changed();
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double by) {
		Place p = under(x, y);
		Wanted now = p == null ? null : p.now.get();
		int up = by > 0.0D ? 1 : -1;
		if (now != null && !now.lost()) {
			int step = hasShiftDown() ? now.item().getMaxStackSize() == 1 ? 10 : now.item().getMaxStackSize() : 1;
			p.change.accept(now.with(step > 1 && now.amount() == 1 && up > 0 ? step : now.amount() + up * step));
			changed();
		} else {
			scroll -= up;
			rebuildWidgets();
		}
		return true;
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
		super.renderBg(graphics, partial, mouseX, mouseY);
		for (Place p : places) {
			int x = leftPos + p.x;
			int y = topPos + p.y;
			Wanted now = p.now.get();
			inset(graphics, x, y, 18, 18, now != null && now.lost() ? 0xFFB08080 : 0xFFA8A08B);
			if (now != null && now.lost()) {
				graphics.drawString(font, "?", x + 7, y + 5, 0xFFFFFF, false);
			} else if (now != null) {
				graphics.renderItem(now.item(), x + 1, y + 1);
				String n = now.amount() == 1 ? null : now.amount() < 1000 ? String.valueOf(now.amount()) : now.amount() / 1000 + "k";
				graphics.renderItemDecorations(font, now.item(), x + 1, y + 1, n);
			}
			if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) {
				graphics.fill(x + 1, y + 1, x + 17, y + 17, 0x60FFFFFF);
			}
		}
	}

	@Override
	protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderTooltip(graphics, mouseX, mouseY);
		Place p = under(mouseX, mouseY);
		if (p != null && menu.getCarried().isEmpty()) {
			Wanted now = p.now.get();
			List<Component> lines = new ArrayList<>();
			if (now != null && !now.lost()) {
				lines.addAll(getTooltipFromItem(minecraft, now.item()));
				lines.add(text("picture.amount", now.amount()));
			} else {
				lines.add(text(now == null ? "picture" : "picture.lost"));
			}
			graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
		}
	}

	/** How far down one is. */
	protected final void bar(GuiGraphics graphics, int shown, int all, int height) {
		if (all > shown) {
			int grip = Math.max(8, height * shown / all);
			int x = 251;
			graphics.fill(x, TOP, x + 2, TOP + height, 0xFF8B8B8B);
			int y = TOP + (height - grip) * scroll / (all - shown);
			graphics.fill(x, y, x + 2, y + grip, 0xFF404040);
		}
	}
}
