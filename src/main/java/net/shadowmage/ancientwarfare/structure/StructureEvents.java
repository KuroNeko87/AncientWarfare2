package net.shadowmage.ancientwarfare.structure;

import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.command.StructureCommand;

@Mod.EventBusSubscriber(modid = AncientWarfareStructure.MOD_ID)
public final class StructureEvents {
	private StructureEvents() {}

	@SubscribeEvent
	public static void addReloadListeners(AddReloadListenerEvent event) {
		event.addListener(new Buildings(event.getConditionContext()));
	}

	@SubscribeEvent
	public static void registerCommands(RegisterCommandsEvent event) {
		StructureCommand.register(event.getDispatcher());
	}

	@SubscribeEvent
	public static void serverStopped(ServerStoppedEvent event) {
		Buildings.clear();
		BuildingPlacer.clearUndo();
	}
}
