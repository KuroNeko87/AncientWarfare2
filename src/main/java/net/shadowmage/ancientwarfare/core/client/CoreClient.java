package net.shadowmage.ancientwarfare.core.client;

import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.research.ClientResearch;

public final class CoreClient {
	private CoreClient() {}

	@EventBusSubscriber(modid = AncientWarfareCore.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
	public static final class ModEvents {
		@SubscribeEvent
		public static void reload(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) {
			event.registerReloadListener(new ManualPages());
		}

		@SubscribeEvent
		public static void keys(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event) {
			ItemKeys.ALL.forEach(event::register);
		}

		@SubscribeEvent
		public static void screens(RegisterMenuScreensEvent event) {
			event.register(AWCoreRegistries.ENGINEERING_STATION_MENU.get(), EngineeringStationScreen::new);
			event.register(AWCoreRegistries.INFO_MENU.get(), InfoScreen::new);
			event.register(AWCoreRegistries.BACKPACK_MENU.get(), BackpackScreen::new);
			event.register(AWCoreRegistries.RESEARCH_STATION_MENU.get(), ResearchStationScreen::new);
			ClientResearch.reader(() -> net.minecraft.client.Minecraft.getInstance().player == null ? null : net.minecraft.client.Minecraft.getInstance().player.getUUID());
		}
	}

	@EventBusSubscriber(modid = AncientWarfareCore.MOD_ID, value = Dist.CLIENT)
	public static final class GameEvents {
		@SubscribeEvent
		public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
			if (net.minecraft.client.Minecraft.getInstance().player != null) {
				ItemKeys.tick(net.minecraft.client.Minecraft.getInstance().player);
			}
		}

		@SubscribeEvent
		public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
			ClientResearch.clear();
		}
	}
}
