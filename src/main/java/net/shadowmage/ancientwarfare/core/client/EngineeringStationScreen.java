package net.shadowmage.ancientwarfare.core.client;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;

public class EngineeringStationScreen extends CraftingScreen<EngineeringStationMenu> {
	public EngineeringStationScreen(EngineeringStationMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}
}
