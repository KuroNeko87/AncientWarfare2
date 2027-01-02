package net.shadowmage.ancientwarfare.vehicle.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.vehicle.network.AWVehicleNetwork;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** What is loaded, at most six kinds as there are six places; a click chooses. */
class AmmunitionScreen extends Screen {
	private static final int WIDTH = 200;
	private final List<Map.Entry<ResourceLocation, Integer>> kinds;

	AmmunitionScreen(Map<ResourceLocation, Integer> kinds) {
		super(Component.translatable("gui.ancientwarfarevehicle.choose"));
		this.kinds = new ArrayList<>(kinds.entrySet());
	}

	private int top() {
		return height / 2 - kinds.size() * 11;
	}

	@Override
	protected void init() {
		for (int i = 0; i < kinds.size(); i++) {
			ResourceLocation id = kinds.get(i).getKey();
			Component name = Component.literal(kinds.get(i).getValue() + " × ").append(BuiltInRegistries.ITEM.get(id).getDescription());
			addRenderableWidget(Button.builder(name, b -> {
				PacketDistributor.sendToServer(new AWVehicleNetwork.Choose(id));
				onClose();
			}).bounds(width / 2 - WIDTH / 2 + 22, top() + i * 22, WIDTH - 22, 20).build());
		}
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		super.render(graphics, mouseX, mouseY, partial);
		graphics.drawCenteredString(font, title, width / 2, top() - 16, 0xFFFFFF);
		for (int i = 0; i < kinds.size(); i++) {
			graphics.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(kinds.get(i).getKey())), width / 2 - WIDTH / 2, top() + i * 22 + 2);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
