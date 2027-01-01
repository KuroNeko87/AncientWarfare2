package net.shadowmage.ancientwarfare.core.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/** The manual, two pages at a time, laid out as in 1.12.2. */
public class ManualScreen extends BookScreen {
	private static final ResourceLocation BOOK = ResourceLocation.fromNamespaceAndPath(AncientWarfareCore.MOD_ID, "textures/gui/manual.png");
	private static final int SHEET = 512;
	private static final int WIDTH = 412;
	private static final int HEIGHT = 254;
	private static final int TOP = 14;
	private static final int[] LEFT = {15, WIDTH / 2 + 7};
	private static final int PAGE_WIDTH = WIDTH / 2 - 8 - 14;
	private static final int PAGE_HEIGHT = HEIGHT - 2 * 7 - 2 * 7 - 14;
	private static final int FOOTER = TOP + PAGE_HEIGHT + 4;
	private static final int LINE = 9;
	private static final int ARROW_WIDTH = 18;
	private static final int ARROW_HEIGHT = 10;
	private static final int BLACK = 0xFF000000;
	private static final int LINK = 0xFF007F8F;

	private interface Drawn {
		void draw(GuiGraphics graphics, int x, int y, int mouseX, int mouseY);
	}

	private record Part(int y, Drawn drawn) {}

	private record Link(int page, int y, int width, String chapter) {}

	private final List<List<Part>> pages = new ArrayList<>();
	private final List<Link> links = new ArrayList<>();
	private final Deque<String> before = new ArrayDeque<>();
	private String chapter = ManualPages.CONTENTS;
	private int page;
	private int y;
	private ItemStack hovered = ItemStack.EMPTY;

	public ManualScreen() {
		super(Component.translatable("item.ancientwarfare.manual"), WIDTH, HEIGHT);
	}

	@Override
	protected void init() {
		super.init();
		lay();
		page = Math.min(page, Math.max(0, (pages.size() - 1) / 2 * 2));
	}

	public void open(String name) {
		chapter = name;
		page = 0;
		lay();
	}

	public int pages() {
		return pages.size();
	}

	public String chapter() {
		return chapter;
	}

	// ---- layout

	private static MutableComponent small(String text) {
		return Component.literal(text).withStyle(s -> s.withFont(Minecraft.UNIFORM_FONT));
	}

	private void turn() {
		pages.add(new ArrayList<>());
		y = 0;
	}

	private void room(int height) {
		if (y > 0 && y + height > PAGE_HEIGHT) {
			turn();
		}
	}

	private void put(int height, Drawn drawn) {
		room(height);
		pages.get(pages.size() - 1).add(new Part(y, drawn));
		y += height;
	}

	private int first(ManualPages.Element element) {
		return switch (element) {
			case ManualPages.Text t -> 2 * LINE;
			case ManualPages.Items i -> 20;
			case ManualPages.Image i -> tall(i) + 4;
			case ManualPages.Heading h -> font.split(small(h.text()), PAGE_WIDTH).size() * LINE + 6;
			case ManualPages.Chapters c -> LINE + 5;
		};
	}

	private static int wide(ManualPages.Image image) {
		return Math.min(PAGE_WIDTH, image.width());
	}

	private static int tall(ManualPages.Image image) {
		return Math.min(PAGE_HEIGHT - 4, image.height() * wide(image) / image.width());
	}

	private void lines(List<FormattedCharSequence> lines) {
		for (FormattedCharSequence line : lines) {
			if (y > 0 || line != FormattedCharSequence.EMPTY) {
				put(LINE, (graphics, x, top, mouseX, mouseY) -> graphics.drawString(font, line, x, top, BLACK, false));
			}
		}
	}

	private void lay() {
		pages.clear();
		links.clear();
		turn();
		List<ManualPages.Element> elements = ManualPages.chapter(minecraft.getLanguageManager().getSelected(), chapter);
		if (elements.isEmpty()) {
			lines(font.split(Component.translatable("gui.ancientwarfare.manual.missing"), PAGE_WIDTH));
		}
		for (int i = 0; i < elements.size(); i++) {
			switch (elements.get(i)) {
				case ManualPages.Heading heading -> {
					int together = 0; // a heading stays with what it is about
					int next = i;
					do {
						together += first(elements.get(next++));
					}
					while (next < elements.size() && elements.get(next - 1) instanceof ManualPages.Heading);
					room(Math.min(together, PAGE_HEIGHT));
					y += y > 0 ? 3 : 0;
					lines(font.split(small(heading.text()).withStyle(heading.level() == 1 ? ChatFormatting.BOLD : ChatFormatting.UNDERLINE), PAGE_WIDTH));
					y += 3;
				}
				case ManualPages.Text text -> {
					lines(font.split(small(text.text()), PAGE_WIDTH));
					y += LINE;
				}
				case ManualPages.Image image -> put(tall(image) + 4, (graphics, x, top, mouseX, mouseY) -> {
					graphics.pose().pushPose();
					graphics.pose().translate(x + (PAGE_WIDTH - wide(image)) / 2.0F, top, 0.0F);
					graphics.blit(image.texture(), 0, 0, 0.0F, 0.0F, wide(image), tall(image), wide(image), tall(image));
					graphics.pose().popPose();
				});
				case ManualPages.Items items -> {
					List<ItemStack> stacks = items.stacks(minecraft.level.registryAccess());
					for (int from = 0; from < stacks.size(); from += 9) {
						List<ItemStack> row = stacks.subList(from, Math.min(stacks.size(), from + 9));
						put(20, (graphics, x, top, mouseX, mouseY) -> {
							for (int k = 0; k < row.size(); k++) {
								graphics.renderItem(row.get(k), x + k * 20, top);
								if (over(mouseX, mouseY, x + k * 20, top, 16, 16)) {
									hovered = row.get(k);
								}
							}
						});
					}
				}
				case ManualPages.Chapters chapters -> {
					for (Map.Entry<String, String> entry : chapters.chapters()) {
						FormattedCharSequence name = small(entry.getValue()).getVisualOrderText();
						int width = font.width(name);
						put(LINE + 5, (graphics, x, top, mouseX, mouseY) -> graphics.drawString(font, name, x, top, over(mouseX, mouseY, x, top, width, LINE) ? LINK : BLACK, false));
						links.add(new Link(pages.size() - 1, y - LINE - 5, width, entry.getKey()));
					}
				}
			}
		}
	}

	// ---- reading

	private void arrow(GuiGraphics graphics, int x, int y, int u, int v, int width, int height, int mouseX, int mouseY) {
		boolean over = over(mouseX, mouseY, x, y, width, height);
		graphics.setColor(over ? 0.0F : 0.5F, over ? 0.8F : 0.5F, over ? 0.8F : 0.5F, 1.0F);
		graphics.blit(BOOK, x, y, u, v, width, height, SHEET, SHEET);
		graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
	}

	private boolean further() {
		return page + 2 < pages.size();
	}

	@Override
	protected void draw(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.blit(BOOK, 0, 0, 0.0F, 0.0F, WIDTH, HEIGHT, SHEET, SHEET);
		hovered = ItemStack.EMPTY;
		for (int side = 0; side < 2; side++) {
			if (page + side < pages.size()) {
				for (Part part : pages.get(page + side)) {
					part.drawn.draw(graphics, LEFT[side], TOP + part.y, mouseX, mouseY);
				}
			}
			String number = String.valueOf(page + side + 1);
			graphics.drawString(font, number, LEFT[side] + (PAGE_WIDTH - font.width(number)) / 2, FOOTER, 0xFF808080, false);
		}
		if (page > 0) {
			arrow(graphics, LEFT[0], FOOTER, WIDTH, ARROW_HEIGHT, ARROW_WIDTH, ARROW_HEIGHT, mouseX, mouseY);
		}
		if (further()) {
			arrow(graphics, LEFT[1] + PAGE_WIDTH - ARROW_WIDTH, FOOTER, WIDTH, 0, ARROW_WIDTH, ARROW_HEIGHT, mouseX, mouseY);
		}
		if (!before.isEmpty()) {
			arrow(graphics, 0, 0, WIDTH, 41, 14, 16, mouseX, mouseY);
			if (over(mouseX, mouseY, 0, 0, 14, 16)) {
				graphics.renderTooltip(font, Component.translatable("gui.ancientwarfare.manual.back"), mouseX, mouseY);
			}
		}
		if (!hovered.isEmpty()) {
			graphics.renderTooltip(font, hovered, mouseX, mouseY);
		}
	}

	private void go(int to) {
		if (to != page && to >= 0 && to < pages.size()) {
			page = to;
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
		}
	}

	@Override
	protected boolean clicked(int mouseX, int mouseY) {
		if (!before.isEmpty() && over(mouseX, mouseY, 0, 0, 14, 16)) {
			open(before.pop());
			return true;
		}
		if (page > 0 && over(mouseX, mouseY, LEFT[0], FOOTER, ARROW_WIDTH, ARROW_HEIGHT)) {
			go(page - 2);
			return true;
		}
		if (further() && over(mouseX, mouseY, LEFT[1] + PAGE_WIDTH - ARROW_WIDTH, FOOTER, ARROW_WIDTH, ARROW_HEIGHT)) {
			go(page + 2);
			return true;
		}
		for (Link link : links) {
			if (link.page >= page && link.page < page + 2 && over(mouseX, mouseY, LEFT[link.page - page], TOP + link.y, link.width, LINE)) {
				before.push(chapter);
				open(link.chapter);
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
				return true;
			}
		}
		return false;
	}

	@Override
	protected boolean scrolled(int mouseX, int mouseY, int by) {
		go(page + 2 * by);
		return true;
	}
}
