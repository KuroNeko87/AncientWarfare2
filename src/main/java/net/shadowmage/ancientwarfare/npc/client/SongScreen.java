package net.shadowmage.ancientwarfare.npc.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.npc.entity.Songs;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;
import net.shadowmage.ancientwarfare.structure.client.ChoiceScreen;

/** What a bard plays. Sent when it is closed. */
public class SongScreen extends Screen {
	private static final int WIDTH = 310;
	private static final int ROW = 20;
	private static final int TOP = 88;
	private final Screen parent;
	private final int containerId;
	private final Songs before;
	private Songs songs;
	private int scroll;

	public SongScreen(Screen parent, int containerId, Songs songs) {
		super(text("title"));
		this.parent = parent;
		this.containerId = containerId;
		this.before = songs;
		this.songs = songs;
	}

	private static Component text(String key, Object... args) {
		return Component.translatable("gui.ancientwarfarenpc.songs." + key, args);
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int rows() {
		return Math.max(1, (height - TOP - 58) / ROW);
	}

	private void set(Songs now) {
		songs = now;
		rebuildWidgets();
	}

	private void number(int x, int y, int width, int value, String tooltip, IntConsumer changed) {
		EditBox box = new EditBox(font, left() + x, y, width, 16, Component.empty());
		box.setMaxLength(5);
		box.setFilter(s -> s.matches("[0-9]*"));
		box.setValue(String.valueOf(value));
		box.setTooltip(Tooltip.create(text(tooltip)));
		box.setResponder(s -> {
			if (!s.isEmpty()) {
				changed.accept(Integer.parseInt(s));
			}
		});
		addRenderableWidget(box);
	}

	private Button button(Component label, int x, int y, int width, Runnable action) {
		return addRenderableWidget(Button.builder(label, b -> action.run()).bounds(left() + x, y, width, 18).build());
	}

	private void song(int i, Songs.Song song) {
		List<Songs.Song> all = new ArrayList<>(songs.list());
		all.set(i, song);
		songs = songs.with(all);
	}

	@Override
	protected void init() {
		button(text(songs.arrival() ? "arrival" : "always"), 0, 30, 153, () -> set(new Songs(songs.random(), !songs.arrival(), songs.minDelay(), songs.maxDelay(), songs.list())));
		button(text(songs.random() ? "random" : "in_order"), 157, 30, 153, () -> set(new Songs(!songs.random(), songs.arrival(), songs.minDelay(), songs.maxDelay(), songs.list())));
		number(150, 54, 50, songs.minDelay() / 20, "pause.min", n -> songs = new Songs(songs.random(), songs.arrival(), n * 20, Math.max(n * 20, songs.maxDelay()), songs.list()));
		number(224, 54, 50, songs.maxDelay() / 20, "pause.max", n -> songs = new Songs(songs.random(), songs.arrival(), songs.minDelay(), n * 20, songs.list()));
		scroll = Math.max(0, Math.min(scroll, songs.list().size() - rows()));
		for (int row = 0; row < rows() && scroll + row < songs.list().size(); row++) {
			int i = scroll + row;
			int y = TOP + row * ROW;
			Songs.Song s = songs.list().get(i);
			Component name = s.sound().isEmpty() ? text("choose") : Component.literal(font.plainSubstrByWidth(s.sound().replace("minecraft:", ""), 154));
			button(name, 0, y, 164, () -> minecraft.setScreen(new ChoiceScreen(this, text("choose"), BuiltInRegistries.SOUND_EVENT.keySet().stream().map(ResourceLocation::toString).sorted().toList(), s.sound(),
					id -> song(i, new Songs.Song(id, length(id, songs.list().get(i).length()), songs.list().get(i).volume())))));
			number(168, y + 1, 36, (int) Math.ceil(s.length()), "length", n -> song(i, new Songs.Song(songs.list().get(i).sound(), n, songs.list().get(i).volume())));
			number(208, y + 1, 32, s.volume(), "volume", n -> song(i, new Songs.Song(songs.list().get(i).sound(), songs.list().get(i).length(), n)));
			button(Component.literal("\u2191"), 244, y, 20, () -> swap(i, i - 1)).active = i > 0;
			button(Component.literal("\u2193"), 266, y, 20, () -> swap(i, i + 1)).active = i < songs.list().size() - 1;
			button(Component.literal("x"), 290, y, 20, () -> {
				List<Songs.Song> all = new ArrayList<>(songs.list());
				all.remove(i);
				set(songs.with(all));
			});
		}
		button(text("add"), 0, height - 50, 120, () -> {
			List<Songs.Song> all = new ArrayList<>(songs.list());
			all.add(new Songs.Song("", 5.0F, 100));
			scroll = all.size();
			set(songs.with(all));
		}).active = songs.list().size() < Songs.MOST;
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - 50, height - 26, 100, 20).build());
	}

	/** Records say how long they are; of other sounds nobody knows. */
	private float length(String id, float otherwise) {
		return minecraft.level.registryAccess().registryOrThrow(Registries.JUKEBOX_SONG).stream().filter(s -> s.soundEvent().value().getLocation().toString().equals(id)).findFirst().map(s -> s.lengthInSeconds()).orElse(otherwise);
	}

	private void swap(int i, int other) {
		List<Songs.Song> all = new ArrayList<>(songs.list());
		java.util.Collections.swap(all, i, other);
		set(songs.with(all));
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double amount) {
		scroll -= (int) Math.signum(amount);
		rebuildWidgets();
		return true;
	}

	@Override
	public void onClose() {
		if (!songs.equals(before)) {
			PacketDistributor.sendToServer(new AWNpcNetwork.SetSongs(containerId, songs.save()));
		}
		minecraft.setScreen(parent);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		super.render(graphics, mouseX, mouseY, partial);
		graphics.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
		graphics.drawString(font, text("pause"), left(), 58, 0xE0E0E0);
		graphics.drawString(font, text("to"), left() + 206, 58, 0xE0E0E0);
		graphics.drawString(font, text("sound"), left(), TOP - 10, 0xA0A0A0);
		graphics.drawString(font, text("seconds"), left() + 168, TOP - 10, 0xA0A0A0);
		graphics.drawString(font, "%", left() + 208, TOP - 10, 0xA0A0A0);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
