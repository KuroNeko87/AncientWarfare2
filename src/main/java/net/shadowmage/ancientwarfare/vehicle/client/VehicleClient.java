package net.shadowmage.ancientwarfare.vehicle.client;

import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.data.VehicleData;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;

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
	}

	@SubscribeEvent
	public static void keys(RegisterKeyMappingsEvent event) {
		VehicleKeys.ALL.forEach(event::register);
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
	}
}
