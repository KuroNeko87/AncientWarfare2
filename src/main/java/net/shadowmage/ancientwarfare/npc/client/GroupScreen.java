package net.shadowmage.ancientwarfare.npc.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Who is in the group of a baton, also those who are away. The baton in the hand is the truth; each button asks the server. */
class GroupScreen extends Screen {
	private static final int WIDTH = 260;
	private static final int ROW = 20;
	private final InteractionHand hand;
	/** As it was when the window opened. */
	private final Map<UUID, CommandBatonItem.Whereabouts> places;
	private List<CommandBatonItem.Member> shown = List.of();
	private int scroll;

	GroupScreen(InteractionHand hand, Map<UUID, CommandBatonItem.Whereabouts> places) {
		super(Component.translatable("gui.ancientwarfarenpc.group"));
		this.hand = hand;
		this.places = places;
	}

	private ItemStack baton() {
		return minecraft.player.getItemInHand(hand);
	}

	private void ask(Optional<UUID> person) {
		PacketDistributor.sendToServer(new AWNpcNetwork.LeaveGroup(hand, person));
	}

	private int rows() {
		return Math.max(1, (height - 80) / ROW);
	}

	@Override
	protected void init() {
		shown = CommandBatonItem.members(baton());
		scroll = Math.max(0, Math.min(scroll, shown.size() - rows()));
		int x = (width - WIDTH) / 2;
		for (int i = scroll; i < shown.size() && i < scroll + rows(); i++) {
			Optional<UUID> person = Optional.of(shown.get(i).person());
			addRenderableWidget(Button.builder(Component.literal("x"), b -> ask(person)).bounds(x + WIDTH - 20, 36 + (i - scroll) * ROW, 20, 18).build());
		}
		addRenderableWidget(Button.builder(Component.translatable("gui.ancientwarfarenpc.group.clear"), b -> ask(Optional.empty())).bounds(width / 2 - 104, height - 28, 100, 20).build()).active = !shown.isEmpty();
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 + 4, height - 28, 100, 20).build());
	}

	@Override
	public void tick() {
		if (!(baton().getItem() instanceof CommandBatonItem)) {
			onClose();
		} else if (!CommandBatonItem.members(baton()).equals(shown)) {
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
		graphics.drawCenteredString(font, Component.translatable("gui.ancientwarfarenpc.group.size", shown.size(), CommandBatonItem.MAX_GROUP), width / 2, 14, 0xFFFFFF);
		for (int i = scroll; i < shown.size() && i < scroll + rows(); i++) {
			CommandBatonItem.Member member = shown.get(i);
			CommandBatonItem.Whereabouts place = places.getOrDefault(member.person(), CommandBatonItem.Whereabouts.GONE);
			int y = 41 + (i - scroll) * ROW;
			graphics.drawString(font, font.plainSubstrByWidth(member.label().getString(), 108), x, y, place == CommandBatonItem.Whereabouts.HERE ? 0xFFFFFF : 0xA0A0A0);
			graphics.drawString(font, font.plainSubstrByWidth(place.text().getString(), 124), x + 112, y, place == CommandBatonItem.Whereabouts.HERE ? 0x80E080 : 0xA0A0A0);
		}
		if (shown.isEmpty()) {
			graphics.drawCenteredString(font, Component.translatable("message.ancientwarfarenpc.group_empty"), width / 2, 50, 0xC0C0C0);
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
