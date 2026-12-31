package net.shadowmage.ancientwarfare.core.client;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.shadowmage.ancientwarfare.core.menu.BackpackMenu;

public class BackpackScreen extends StationScreen<BackpackMenu> {
	public BackpackScreen(BackpackMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 176;
		imageHeight = 114 + menu.rows * 18;
		inventoryLabelY = imageHeight - 93;
	}
}
