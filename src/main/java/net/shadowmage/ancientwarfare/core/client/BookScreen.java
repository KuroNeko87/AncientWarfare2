package net.shadowmage.ancientwarfare.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Something to read. Drawn smaller where the window is smaller than the book, as on most screens with the usual size of things. */
public abstract class BookScreen extends Screen {
	protected final int bookWidth;
	protected final int bookHeight;
	private float scale = 1.0F;
	private int left;
	private int top;

	protected BookScreen(Component title, int width, int height) {
		super(title);
		bookWidth = width;
		bookHeight = height;
	}

	/** Kept apart from the items, which the server knows as well. */
	public static void openManual() {
		Minecraft.getInstance().setScreen(new ManualScreen());
	}

	public static void openResearch() {
		Minecraft.getInstance().setScreen(new ResearchBookScreen());
	}

	@Override
	protected void init() {
		scale = Math.min(1.0F, Math.min((width - 4) / (float) bookWidth, (height - 4) / (float) bookHeight));
		left = Math.round((width - bookWidth * scale) / 2.0F);
		top = Math.round((height - bookHeight * scale) / 2.0F);
	}

	@Override
	public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.pose().pushPose();
		graphics.pose().translate(left, top, 0.0F);
		graphics.pose().scale(scale, scale, 1.0F);
		draw(graphics, (int) x(mouseX), (int) y(mouseY));
		graphics.pose().popPose();
	}

	private double x(double mouse) {
		return Math.floor((mouse - left) / scale);
	}

	private double y(double mouse) {
		return Math.floor((mouse - top) / scale);
	}

	/** In places of the book, from its upper left corner. */
	protected abstract void draw(GuiGraphics graphics, int mouseX, int mouseY);

	protected abstract boolean clicked(int mouseX, int mouseY);

	protected abstract boolean scrolled(int mouseX, int mouseY, int by);

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		return button == 0 && clicked((int) x(mouseX), (int) y(mouseY)) || super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double delta) {
		return scrolled((int) x(mouseX), (int) y(mouseY), -(int) Math.signum(delta)) || super.mouseScrolled(mouseX, mouseY, sideways, delta);
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (minecraft.options.keyInventory.matches(key, scan)) {
			onClose();
			return true;
		}
		return super.keyPressed(key, scan, modifiers);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	protected static boolean over(int mouseX, int mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	/** For tests: clicks a place of the book. */
	public boolean press(int x, int y) {
		return clicked(x, y);
	}
}
