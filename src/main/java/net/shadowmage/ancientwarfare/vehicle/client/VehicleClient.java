package net.shadowmage.ancientwarfare.vehicle.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.data.VehicleData;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;

import java.util.Map;

@EventBusSubscriber(modid = AncientWarfareVehicle.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class VehicleClient {
	private VehicleClient() {}

	@SubscribeEvent
	public static void screens(RegisterMenuScreensEvent event) {
		event.register(AncientWarfareVehicle.VEHICLE_MENU.get(), VehicleScreen::new);
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(AncientWarfareVehicle.VEHICLE.get(), VehicleRenderer::new);
		event.registerEntityRenderer(AncientWarfareVehicle.MISSILE.get(), MissileRenderer::new);
	}

	@SubscribeEvent
	public static void keys(RegisterKeyMappingsEvent event) {
		VehicleKeys.ALL.forEach(event::register);
	}

	/** The list of what is loaded, asked for with a key. */
	public static void choose(Map<ResourceLocation, Integer> kinds) {
		if (VehicleKeys.driven() == null) {
			return;
		}
		if (kinds.isEmpty()) {
			Minecraft.getInstance().player.displayClientMessage(Component.translatable("message.ancientwarfarevehicle.no_ammunition"), true);
		} else {
			Minecraft.getInstance().setScreen(new AmmunitionScreen(kinds));
		}
	}

	@SubscribeEvent
	public static void layers(RegisterGuiLayersEvent event) {
		event.registerAbove(VanillaGuiLayers.HOTBAR, AncientWarfareVehicle.id("driving"), (graphics, time) -> DrivingOverlay.numbers(graphics));
	}

	/** Which icon: five for each look, in the order of vehicle_looks.json. */
	@SubscribeEvent
	public static void setup(FMLClientSetupEvent event) {
		event.enqueueWork(() -> ItemProperties.register(AncientWarfareVehicle.SPAWNER.get(), AncientWarfareVehicle.id("vehicle"), (stack, level, entity, seed) -> {
			VehicleData data = stack.get(AncientWarfareVehicle.DATA.get());
			Vehicles.Kind kind = data == null ? null : Vehicles.KINDS.get(data.kind());
			VehicleLooks.Look look = kind == null ? null : VehicleLooks.get(kind.looks());
			return look == null ? 0.0F : look.number() * 5 + Math.min(data.level(), 4);
		}));
	}

	@EventBusSubscriber(modid = AncientWarfareVehicle.MOD_ID, value = Dist.CLIENT)
	public static final class InWorld {
		private InWorld() {}

		@SubscribeEvent
		public static void tick(ClientTickEvent.Pre event) {
			VehicleKeys.tick();
		}

		@SubscribeEvent
		public static void flight(RenderLevelStageEvent event) {
			if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
				DrivingOverlay.flight(event);
			}
		}
	}
}
