package net.shadowmage.ancientwarfare.npc.client;

import net.shadowmage.ancientwarfare.npc.item.Route;
import net.shadowmage.ancientwarfare.npc.menu.OrderMenu;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ShieldItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;

@EventBusSubscriber(modid = AncientWarfareNpc.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class NpcClient {
	private NpcClient() {}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		AncientWarfareNpc.PEOPLE.values().forEach(type -> event.registerEntityRenderer(type.get(), NpcRenderer::new));
		AncientWarfareNpc.HIRED.values().forEach(type -> event.registerEntityRenderer(type.get(), NpcRenderer::new));
	}

	@SubscribeEvent
	public static void reload(RegisterClientReloadListenersEvent event) {
		event.registerReloadListener(new NpcSkins());
	}

	@SubscribeEvent
	public static void overlays(RegisterGuiLayersEvent event) {
		event.registerAboveAll(AncientWarfareNpc.id("baton"), NpcScreens.BATON);
	}

	@SubscribeEvent
	public static void screens(RegisterMenuScreensEvent event) {
		event.register(AncientWarfareNpc.TRADE_MENU.get(), TradeScreen::new);
		event.register(AncientWarfareNpc.NPC_MENU.get(), NpcScreen::new);
		event.<OrderMenu, PaperScreen>register(AncientWarfareNpc.ORDER_MENU.get(), (menu, inventory, title) -> Route.read(menu.paper()) != null ? new RouteScreen(menu, inventory, title) : new ShopScreen(menu, inventory, title));
		event.register(AncientWarfareNpc.TOWN_HALL_MENU.get(), TownHallScreen::new);
	}

	@SubscribeEvent
	public static void setup(FMLClientSetupEvent event) {
		event.enqueueWork(NpcAnimator::setup);
		event.enqueueWork(() -> ItemProperties.register(AncientWarfareNpc.CONTRACT.get(), AncientWarfareNpc.id("kind"), (stack, level, entity, seed) -> NpcContractItem.picture(stack)));
		event.enqueueWork(() -> AncientWarfareNpc.items().filter(ShieldItem.class::isInstance).forEach(shield -> ItemProperties.register(shield, ResourceLocation.parse("blocking"),
				(stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F)));
	}
}
