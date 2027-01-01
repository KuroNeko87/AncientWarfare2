package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.marker.BuildingMarkerBlockEntity;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

import java.util.List;

/** Everything the common code may call on the client. */
@EventBusSubscriber(modid = AncientWarfareStructure.MOD_ID, value = Dist.CLIENT)
public final class StructureClient {
	private static List<Component> messages = List.of();
	private static List<String> buildings = List.of();
	private static boolean draftList;

	private StructureClient() {}

	public static void openScanner(InteractionHand hand, ItemStack stack) {
		messages = List.of();
		Minecraft.getInstance().setScreen(new ScannerScreen(hand, stack));
	}

	public static void openBuilder(InteractionHand hand, ItemStack stack) {
		messages = List.of();
		listFor(false);
		Minecraft.getInstance().setScreen(new BuilderScreen(hand, stack));
	}

	public static void openDrafting(BlockPos pos) {
		messages = List.of();
		listFor(true);
		buildings = List.of(); // may differ after a /reload
		Minecraft.getInstance().setScreen(new DraftScreen(pos));
	}

	/** The two screens show different lists. */
	private static void listFor(boolean drafting) {
		if (drafting != draftList) {
			buildings = List.of();
			draftList = drafting;
		}
	}

	public static void openSite(AWStructureNetwork.SiteState state) {
		boolean shown = Minecraft.getInstance().screen instanceof SiteScreen screen && screen.update(state);
		if (!shown && state.first()) {
			Minecraft.getInstance().setScreen(new SiteScreen(state));
		}
	}

	public static void openMarker(BuildingMarkerBlockEntity marker) {
		Minecraft.getInstance().setScreen(new MarkerScreen(marker));
	}

	public static void openSettings(BlockSettings settings) {
		Minecraft.getInstance().setScreen(switch (settings.kind()) {
			case SPAWNER -> new SpawnerScreen(settings);
			case LOOT -> new LootScreen(settings);
			case SOUND -> new SoundScreen(settings);
			case GATE -> new GateScreen(settings);
			case STAKE -> new StakeScreen(settings);
			case STATUE -> new StatueScreen(settings);
		});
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
		buildings = ids.stream().map(ResourceLocation::toString).toList();
		if (Minecraft.getInstance().screen instanceof BuildingChoices.Holder screen) {
			screen.refresh();
		}
	}

	public static List<String> buildings() {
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
		net.shadowmage.ancientwarfare.structure.conquest.Protection.show(List.of());
		GhostRenderer.set(null);
		messages = List.of();
		buildings = List.of();
	}

	/** What the keys of the construction tool do, with the names they have for this player. */
	public static void constructionKeys(java.util.List<net.minecraft.network.chat.Component> tooltip) {
		String[] what = {"do_action", "toggle_mode", "set_fill_block", "set_pos_1", "set_pos_2", "clear_positions"};
		for (int i = 0; i < what.length; i++) {
			net.minecraft.network.chat.Component key = i == 0 ? net.minecraft.client.Minecraft.getInstance().options.keyUse.getTranslatedKeyMessage() : net.shadowmage.ancientwarfare.core.client.ItemKeys.name(i);
			tooltip.add(key.copy().append(" = ").append(net.minecraft.network.chat.Component.translatable("guistrings.construction." + what[i])).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
		}
	}
}
