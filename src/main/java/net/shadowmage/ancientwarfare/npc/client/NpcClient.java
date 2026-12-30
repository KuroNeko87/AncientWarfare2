package net.shadowmage.ancientwarfare.npc.client;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ShieldItem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;

@Mod.EventBusSubscriber(modid = AncientWarfareNpc.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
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
	public static void overlays(RegisterGuiOverlaysEvent event) {
		event.registerAboveAll("baton", NpcScreens.BATON);
	}

	@SubscribeEvent
	public static void setup(FMLClientSetupEvent event) {
		event.enqueueWork(NpcAnimator::setup);
		event.enqueueWork(() -> MenuScreens.register(AncientWarfareNpc.TRADE_MENU.get(), TradeScreen::new));
		event.enqueueWork(() -> MenuScreens.register(AncientWarfareNpc.NPC_MENU.get(), NpcScreen::new));
		event.enqueueWork(() -> MenuScreens.register(AncientWarfareNpc.TOWN_HALL_MENU.get(), TownHallScreen::new));
		event.enqueueWork(() -> ItemProperties.register(AncientWarfareNpc.CONTRACT.get(), new ResourceLocation(AncientWarfareNpc.MOD_ID, "kind"), (stack, level, entity, seed) -> NpcContractItem.picture(stack)));
		event.enqueueWork(() -> AncientWarfareNpc.items().filter(ShieldItem.class::isInstance).forEach(shield -> ItemProperties.register(shield, new ResourceLocation("blocking"),
				(stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F)));
	}
}
