package net.shadowmage.ancientwarfare.structure.client;

import net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.netty.buffer.Unpooled;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** A long form that scrolls. It works on a copy of the settings, and sends that only if something was changed. */
abstract class SettingsScreen extends ToolScreen {
	static final int WIDTH = 310;
	private static final int TOP = 24;

	private record Placed(AbstractWidget widget, int y) {}

	private record Caption(Component text, int x, int y) {}

	final BlockSettings settings;
	final CompoundTag tag;
	/** As it was after the form filled in what was missing. */
	private CompoundTag before;
	private final List<Placed> placed = new ArrayList<>();
	private final List<Caption> captions = new ArrayList<>();
	private int y;
	private int scroll;
	private Component problem = CommonComponents.EMPTY;

	SettingsScreen(String title, BlockSettings settings) {
		super(text(title));
		this.settings = settings;
		tag = settings.tag();
	}

	/** For forms about something else than a block; {@link #save} has to be replaced. */
	SettingsScreen(String title, CompoundTag tag) {
		super(text(title));
		settings = null;
		this.tag = tag;
	}

	/** Adds the rows, from top to bottom. Called again whenever a choice changes what else there is to set. */
	abstract void form();

	@Override
	protected void init() {
		super.init();
		placed.clear();
		captions.clear();
		y = 0;
		form();
		if (before == null) {
			before = tag.copy();
		}
		layout();
		int x = left();
		int half = formWidth() / 2;
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> save()).bounds(x, height - 26, half - 2, 20).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(x + half + 2, height - 26, half - 2, 20).build());
	}

	private int bottom() {
		return height - 30;
	}

	private void layout() {
		scroll = Math.max(0, Math.min(scroll, y - (bottom() - TOP)));
		for (Placed p : placed) {
			int at = TOP + p.y - scroll;
			p.widget.setY(at);
			p.widget.visible = at >= TOP && at + p.widget.getHeight() <= bottom();
			if (!p.widget.visible && p.widget.isFocused()) {
				setFocused(null);
			}
		}
	}

	void save() {
		if (tag.equals(before)) {
			onClose();
			return;
		}
		BlockSettings changed = new BlockSettings(settings.kind(), settings.pos(), tag);
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		buf.writeNbt(tag);
		int size = buf.readableBytes();
		buf.release();
		if (size > BlockSettings.MAX_BYTES) {
			problem = text("settings.too_large");
			return;
		}
		PacketDistributor.sendToServer(changed);
		onClose();
	}

	// ---- parts of a form; x counts from the left edge

	void next(int height) {
		y += height;
	}

	private <T extends AbstractWidget> T place(T widget) {
		placed.add(new Placed(widget, y));
		return addRenderableWidget(widget);
	}

	int formWidth() {
		return WIDTH;
	}

	int left() {
		return (width - formWidth()) / 2;
	}

	void caption(int x, Component text) {
		captions.add(new Caption(text, left() + x, y + 5));
	}

	void caption(int x, String key) {
		caption(x, text(key));
	}

	Button button(int x, int width, Component label, Runnable action) {
		return place(Button.builder(label, b -> action.run()).bounds(left() + x, 0, width, 18).build());
	}

	/** @param redraw whether other parts of the form depend on it */
	void toggle(int x, int width, String key, CompoundTag in, String name, boolean redraw) {
		Button[] self = new Button[1];
		self[0] = button(x, width, CommonComponents.optionStatus(text(key), in.getBoolean(name)), () -> {
			in.putBoolean(name, !in.getBoolean(name));
			self[0].setMessage(CommonComponents.optionStatus(text(key), in.getBoolean(name)));
			if (redraw) {
				rebuildWidgets();
			}
		});
	}

	/** One of several words, the next with every click. */
	void cycle(int x, int width, String key, String[] options, int current, Consumer<Integer> set) {
		button(x, width, text(key).copy().append(": ").append(text(key + "." + options[current])), () -> {
			set.accept((current + 1) % options.length);
			rebuildWidgets();
		});
	}

	EditBox box(int x, int width, String value, int limit, Consumer<String> set) {
		EditBox box = new EditBox(font, left() + x + 1, 0, width - 2, 16, CommonComponents.EMPTY);
		box.setMaxLength(limit);
		box.setValue(value);
		box.moveCursorToStart(false);
		box.setResponder(set);
		return place(box);
	}

	EditBox number(int x, int width, CompoundTag in, String name) {
		EditBox box = box(x, width, String.valueOf(in.getInt(name)), 7, s -> in.putInt(name, s.isEmpty() || s.equals("-") ? 0 : Integer.parseInt(s)));
		box.setFilter(s -> s.matches("-?\\d{0,6}"));
		return box;
	}

	/** A number with a fraction. The mouse wheel over it changes it by {@code step}. */
	void decimal(int x, int width, float value, float step, Consumer<Float> set) {
		EditBox box = new EditBox(font, left() + x + 1, 0, width - 2, 16, CommonComponents.EMPTY) {
			@Override
			public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double amount) {
				if (!isMouseOver(mouseX, mouseY)) {
					return false;
				}
				setValue(plain(number(getValue()) + step * (float) Math.signum(amount)));
				return true;
			}
		};
		box.setMaxLength(8);
		box.setValue(plain(value));
		box.moveCursorToStart(false);
		box.setFilter(s -> s.matches("-?\\d{0,3}(\\.\\d{0,4})?"));
		box.setResponder(s -> set.accept(number(s)));
		place(box);
	}

	private static String plain(float value) {
		String text = String.format(java.util.Locale.ROOT, "%.4f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
		return text.equals("-0") ? "0" : text;
	}

	private static float number(String text) {
		try {
			return Float.parseFloat(text);
		}
		catch (NumberFormatException e) { // nothing yet, or only a sign
			return 0.0F;
		}
	}

	/** A caption with its number on the right half of the row. */
	void numberRow(int x, int width, String key, CompoundTag in, String name) {
		caption(x, key);
		number(x + width - 48, 48, in, name);
	}

	/** Opens a list. An empty value shows the word for nothing. */
	void choice(int x, int width, String title, String nothing, String value, List<String> ids, Consumer<String> set) {
		Button button = button(x, width, value.isEmpty() ? text(nothing) : Component.literal(value), () -> minecraft.setScreen(new ChoiceScreen(this, text(title), ids, value, set)));
		button.setTooltip(Tooltip.create(text(title)));
	}

	/** Text that has to be readable as data; red until it is, and until then the last good one counts. */
	void data(int x, int width, CompoundTag in, String name) {
		CompoundTag now = in.getCompound(name);
		EditBox[] self = new EditBox[1];
		self[0] = box(x, width, now.isEmpty() ? "" : now.toString(), BlockSettings.MAX_BYTES, s -> {
			try {
				in.put(name, s.isBlank() ? new CompoundTag() : TagParser.parseTag(s));
				self[0].setTextColor(0xE0E0E0);
			}
			catch (CommandSyntaxException e) {
				self[0].setTextColor(0xFF5555);
			}
		});
		self[0].setTooltip(Tooltip.create(text("settings.data")));
	}

	void remove(int x, ListTag from, int index) {
		button(x, 18, Component.literal("x"), () -> {
			from.remove(index);
			rebuildWidgets();
		}).setTooltip(Tooltip.create(text("settings.remove")));
	}

	/** The list itself, not a copy, also if it was not there yet. */
	static ListTag list(CompoundTag in, String name) {
		ListTag list = in.getList(name, Tag.TAG_COMPOUND);
		in.put(name, list);
		return list;
	}

	static CompoundTag child(CompoundTag in, String name) {
		CompoundTag child = in.getCompound(name);
		in.put(name, child);
		return child;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double amount) {
		if (placed.stream().anyMatch(p -> p.widget.visible && p.widget.mouseScrolled(mouseX, mouseY, sideways, amount))) {
			return true;
		}
		scroll -= (int) Math.signum(amount) * 20;
		layout();
		return true;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		super.render(graphics, mouseX, mouseY, partial);
		for (Caption c : captions) {
			int at = TOP + c.y - scroll;
			if (at >= TOP && at + 9 <= bottom()) {
				graphics.drawString(font, c.text, c.x, at, 0xC0C0C0);
			}
		}
		int room = bottom() - TOP;
		if (y > room) {
			int height = Math.max(12, room * room / y);
			int at = TOP + (room - height) * scroll / (y - room);
			graphics.fill(left() + formWidth() + 4, at, left() + formWidth() + 7, at + height, 0xFFAAAAAA);
		}
		graphics.drawCenteredString(font, problem, width / 2, 16, 0xFF5555);
	}
}
