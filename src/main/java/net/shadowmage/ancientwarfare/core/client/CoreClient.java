package net.shadowmage.ancientwarfare.core.client;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.research.ClientResearch;

public final class CoreClient {
	private CoreClient() {}

	@Mod.EventBusSubscriber(modid = AncientWarfareCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
	public static final class ModEvents {
		@SubscribeEvent
		public static void setup(FMLClientSetupEvent event) {
			event.enqueueWork(() -> {
				MenuScreens.register(AWCoreRegistries.ENGINEERING_STATION_MENU.get(), EngineeringStationScreen::new);
				MenuScreens.register(AWCoreRegistries.RESEARCH_STATION_MENU.get(), ResearchStationScreen::new);
			});
		}
	}

	@Mod.EventBusSubscriber(modid = AncientWarfareCore.MOD_ID, value = Dist.CLIENT)
	public static final class GameEvents {
		@SubscribeEvent
		public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
			ClientResearch.clear();
		}
	}
}
