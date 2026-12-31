package net.shadowmage.ancientwarfare.core;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.shadowmage.ancientwarfare.core.access.Integration;
import net.shadowmage.ancientwarfare.core.command.CompatCommand;
import net.shadowmage.ancientwarfare.core.command.ResearchCommand;
import net.shadowmage.ancientwarfare.core.network.AWNetwork;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.core.research.ResearchData;
import net.shadowmage.ancientwarfare.core.research.ResearchGoals;

@EventBusSubscriber(modid = AncientWarfareCore.MOD_ID)
public final class CoreEvents {
	private CoreEvents() {}

	@SubscribeEvent
	public static void addReloadListeners(AddReloadListenerEvent event) {
		event.addListener(new ResearchGoals(event.getConditionContext()));
		event.addListener(new Replacements(event.getConditionContext()));
	}

	/** Fires on login (one player) and after /reload (everyone). */
	@SubscribeEvent
	public static void syncDatapack(OnDatapackSyncEvent event) {
		if (event.getPlayer() != null) {
			sync(event.getPlayer());
		} else {
			event.getPlayerList().getPlayers().forEach(CoreEvents::sync);
		}
	}

	private static void sync(ServerPlayer player) {
		ResearchData data = ResearchData.get(player.server);
		data.updateName(player.getUUID(), player.getGameProfile().getName());
		AWNetwork.sendGoals(player, ResearchGoals.all().values());
		AWNetwork.sendEntry(player, player.getUUID(), data.entry(player.getUUID()));
	}

	@SubscribeEvent
	public static void registerCommands(RegisterCommandsEvent event) {
		ResearchCommand.register(event.getDispatcher());
		CompatCommand.register(event.getDispatcher());
	}

	@SubscribeEvent
	public static void serverStarted(ServerStartedEvent event) {
		Integration.check();
		net.shadowmage.ancientwarfare.structure.encounter.SpellCasting.prepare();
	}

	/** So a broken datapack in the next world cannot fall back to this world's goals. */
	@SubscribeEvent
	public static void serverStopped(ServerStoppedEvent event) {
		ResearchGoals.clear();
		Replacements.clear();
	}
}
