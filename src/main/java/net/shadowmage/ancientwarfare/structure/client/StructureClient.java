package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.marker.BuildingMarkerBlockEntity;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

import java.util.List;

/** Everything the common code may call on the client. */
@Mod.EventBusSubscriber(modid = AncientWarfareStructure.MOD_ID, value = Dist.CLIENT)
public final class StructureClient {
	private static List<Component> messages = List.of();
	private static List<ResourceLocation> buildings = List.of();

	private StructureClient() {}

	public static void openScanner(InteractionHand hand, ItemStack stack) {
		messages = List.of();
		Minecraft.getInstance().setScreen(new ScannerScreen(hand, stack));
	}

	public static void openBuilder(InteractionHand hand, ItemStack stack) {
		messages = List.of();
		Minecraft.getInstance().setScreen(new BuilderScreen(hand, stack));
	}

	public static void openMarker(BuildingMarkerBlockEntity marker) {
		Minecraft.getInstance().setScreen(new MarkerScreen(marker));
	}

	/** Shown in the open tool screen, otherwise in chat. */
	public static void messages(List<Component> lines) {
		messages = lines;
		Minecraft mc = Minecraft.getInstance();
		if (!(mc.screen instanceof ToolScreen) && mc.player != null) {
			lines.forEach(l -> mc.player.displayClientMessage(l, false));
		}
	}

	public static List<Component> messages() {
		return messages;
	}

	public static void setBuildings(List<ResourceLocation> ids) {
		buildings = ids;
		if (Minecraft.getInstance().screen instanceof BuilderScreen screen) {
			screen.refresh();
		}
	}

	public static List<ResourceLocation> buildings() {
		return buildings;
	}

	public static void setPreview(AWStructureNetwork.Preview preview) {
		GhostRenderer.set(preview);
	}

	@SubscribeEvent
	public static void render(RenderLevelStageEvent event) {
		if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
			GhostRenderer.render(event);
		}
	}

	@SubscribeEvent
	public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
		GhostRenderer.set(null);
		messages = List.of();
		buildings = List.of();
	}
}
