package net.shadowmage.ancientwarfare.npc.client;

import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.npc.item.OrderItem;
import net.shadowmage.ancientwarfare.npc.item.Orders;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;

import java.util.List;

/** What is written on an order. The paper in the hand is the truth; every button asks the server to change it, and the change shows when it comes back. */
class OrderScreen extends Screen {
	private static final int WIDTH = 220;
	private static final int ROW = 20;
	private final InteractionHand hand;
	private int scroll;
	private Object shown;

	OrderScreen(InteractionHand hand) {
		super(Component.empty());
		this.hand = hand;
	}

	private static Component text(String key, Object... args) {
		return Component.translatable("gui.ancientwarfarenpc.order." + key, args);
	}

	private ItemStack paper() {
		return minecraft.player.getItemInHand(hand);
	}

	@Override
	public Component getTitle() {
		return minecraft == null ? super.getTitle() : paper().getHoverName();
	}

	private Object content() {
		return paper().getItem() instanceof OrderItem order ? order.kind == OrderItem.Kind.WORK ? Orders.Work.read(paper()) : order.kind == OrderItem.Kind.PATROL ? Orders.Patrol.read(paper()) : String.valueOf(Orders.Upkeep.read(paper())) : null;
	}

	private void ask(OrderItem.Change change, int index) {
		PacketDistributor.sendToServer(new AWNpcNetwork.ChangeOrder(hand, change, index));
	}

	private Button button(Component label, int x, int y, int width, OrderItem.Change change, int index) {
		return addRenderableWidget(Button.builder(label, b -> ask(change, index)).bounds((this.width - WIDTH) / 2 + x, y, width, 18).build());
	}

	private int rows() {
		return Math.max(1, (height - 80) / ROW);
	}

	@Override
	protected void init() {
		shown = content();
		if (shown instanceof Orders.Patrol patrol) {
			scroll = Math.max(0, Math.min(scroll, patrol.points().size() - rows()));
			for (int i = scroll; i < patrol.points().size() && i < scroll + rows(); i++) {
				int y = 36 + (i - scroll) * ROW;
				button(Component.literal("\u2191"), 154, y, 20, OrderItem.Change.UP, i).active = i > 0;
				button(Component.literal("\u2193"), 176, y, 20, OrderItem.Change.DOWN, i).active = i < patrol.points().size() - 1;
				button(Component.literal("x"), 198, y, 20, OrderItem.Change.REMOVE, i);
			}
		} else if (shown instanceof Orders.Work work) {
			button(text("turn." + work.turn().getSerializedName()), 0, 34, 138, OrderItem.Change.TURN, 0);
			button(text(work.night() ? "night" : "day"), 142, 34, 78, OrderItem.Change.SHIFT, 0);
			for (int i = 0; i < work.places().size(); i++) {
				int y = 56 + i * ROW;
				if (work.turn() == Orders.Turn.TIMED) {
					button(Component.literal("-"), 110, y, 20, OrderItem.Change.SHORTER, i);
					button(Component.literal("+"), 132, y, 20, OrderItem.Change.LONGER, i);
				}
				button(Component.literal("\u2191"), 154, y, 20, OrderItem.Change.UP, i).active = i > 0;
				button(Component.literal("\u2193"), 176, y, 20, OrderItem.Change.DOWN, i).active = i < work.places().size() - 1;
				button(Component.literal("x"), 198, y, 20, OrderItem.Change.REMOVE, i);
			}
		} else if (Orders.Upkeep.read(paper()) != null) {
			button(Component.literal("-"), 154, 56, 20, OrderItem.Change.SHORTER, 0);
			button(Component.literal("+"), 176, 56, 20, OrderItem.Change.LONGER, 0);
			button(text("next"), 154, 76, 64, OrderItem.Change.SIDE, 0);
			button(text("remove"), 154, 36, 64, OrderItem.Change.REMOVE, 0);
		}
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - 50, height - 28, 100, 20).build());
	}

	@Override
	public void tick() {
		if (!(paper().getItem() instanceof OrderItem)) {
			onClose();
		} else if (!content().equals(shown)) {
			rebuildWidgets();
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double amount) {
		scroll -= (int) Math.signum(amount);
		rebuildWidgets();
		return true;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		super.render(graphics, mouseX, mouseY, partial);
		int x = (width - WIDTH) / 2;
		graphics.drawCenteredString(font, getTitle(), width / 2, 14, 0xFFFFFF);
		Orders.Upkeep upkeep = Orders.Upkeep.read(paper());
		if (shown instanceof Orders.Patrol patrol) {
			List<BlockPos> points = patrol.points();
			for (int i = scroll; i < points.size() && i < scroll + rows(); i++) {
				graphics.drawString(font, (i + 1) + ".  " + points.get(i).toShortString(), x, 41 + (i - scroll) * ROW, 0xE0E0E0);
			}
			if (points.isEmpty()) {
				graphics.drawCenteredString(font, text("no_points"), width / 2, 50, 0xC0C0C0);
			}
		} else if (shown instanceof Orders.Work work) {
			for (int i = 0; i < work.places().size(); i++) {
				Orders.Place place = work.places().get(i);
				String line = place.pos().toShortString() + (work.turn() == Orders.Turn.TIMED ? "  " + place.ticks() / 1200 + " min" : "");
				graphics.drawString(font, line, x, 61 + i * ROW, 0xE0E0E0);
			}
			if (work.places().isEmpty()) {
				graphics.drawCenteredString(font, text("no_places"), width / 2, 70, 0xC0C0C0);
			}
		} else if (upkeep != null) {
			graphics.drawString(font, text("larder", upkeep.pos().toShortString()), x, 41, 0xE0E0E0);
			graphics.drawString(font, text("amount", upkeep.amount() / 1200), x, 61, 0xE0E0E0);
			graphics.drawString(font, text("side", upkeep.side() == null ? text("any_side") : Component.literal(upkeep.side().getName())), x, 81, 0xE0E0E0);
		} else {
			graphics.drawCenteredString(font, text("no_larder"), width / 2, 50, 0xC0C0C0);
		}
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		renderTransparentBackground(graphics);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
