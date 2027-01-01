package net.shadowmage.ancientwarfare.automation.client;

import net.shadowmage.ancientwarfare.automation.mail.Mailboxes;
import net.shadowmage.ancientwarfare.core.client.CraftingScreen;
import net.shadowmage.ancientwarfare.automation.warehouse.WarehouseCraftingMenu;
import net.shadowmage.ancientwarfare.automation.warehouse.Storages;
import net.shadowmage.ancientwarfare.automation.torque.Machines;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgradeItem;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;
import net.shadowmage.ancientwarfare.core.item.HammerItem;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;

@EventBusSubscriber(modid = AncientWarfareAutomation.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class AutomationClient {
	private AutomationClient() {}

	/** Shows or hides the areas of work sites, as in 1.12.2. */
	private static final net.minecraft.client.KeyMapping AREAS = new net.minecraft.client.KeyMapping("keybind.awAutomation.toggle_workbounds_render", net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME,
			com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, org.lwjgl.glfw.GLFW.GLFW_KEY_F8, "keybind.category.awCore");

	@SubscribeEvent
	public static void keys(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event) {
		event.register(AREAS);
	}

	@SubscribeEvent
	public static void screens(RegisterMenuScreensEvent event) {
		event.register(AncientWarfareAutomation.SITE_MENU.get(), WorkSiteScreen::new);
		event.register(AncientWarfareAutomation.LOADER_MENU.get(), ChunkLoaderScreen::new);
		event.register(Machines.STIRLING_MENU.get(), StirlingScreen::new);
		event.register(Mailboxes.MAILBOX_MENU.get(), MailboxScreen::new);
		event.register(Storages.STOCK_MENU.get(), StockScreen::new);
		event.register(Storages.FILTER_MENU.get(), FilterScreen::new);
		event.register(Storages.CRAFTING_MENU.get(), CraftingScreen<WarehouseCraftingMenu>::new);
		event.register(Storages.AUTO_CRAFTING_MENU.get(), AutoCraftingScreen::new);
	}

	@SubscribeEvent
	public static void models(ModelEvent.RegisterAdditional event) {
		TorqueRenderer.models(event);
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		TorqueRenderer.renderers(event);
		event.registerBlockEntityRenderer(Storages.SIGN_ENTITY.get(), StockSignRenderer::new);
	}

	@SubscribeEvent
	public static void setup(FMLClientSetupEvent event) {
		event.enqueueWork(() -> ItemProperties.register(AncientWarfareAutomation.UPGRADE.get(), AncientWarfareAutomation.id("upgrade"), (stack, level, entity, seed) -> SiteUpgradeItem.upgrade(stack) == null ? 0.0F : SiteUpgradeItem.upgrade(stack).ordinal() / 100.0F));
	}

	@EventBusSubscriber(modid = AncientWarfareAutomation.MOD_ID, value = Dist.CLIENT)
	public static final class InWorld {
		private InWorld() {}

		private static boolean shows(Item item) {
			return item instanceof HammerItem || item instanceof SiteUpgradeItem || item == AncientWarfareNpc.WORK_ORDER.get() || net.minecraft.world.level.block.Block.byItem(item) instanceof net.shadowmage.ancientwarfare.automation.site.WorkSiteBlock;
		}

		/** Borders of the work sites around, while one holds something that has to do with them. */
		@SubscribeEvent
		public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
			while (AREAS.consumeClick()) {
				AWAutomationConfig.SHOW_AREAS.set(!AWAutomationConfig.SHOW_AREAS.get());
				AWAutomationConfig.SHOW_AREAS.save();
			}
		}

		@SubscribeEvent
		public static void areas(RenderLevelStageEvent event) {
			LocalPlayer player = Minecraft.getInstance().player;
			if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || player == null || !AWAutomationConfig.SHOW_AREAS.get() || !shows(player.getMainHandItem().getItem())) {
				return;
			}
			PoseStack pose = event.getPoseStack();
			Vec3 camera = event.getCamera().getPosition();
			var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
			VertexConsumer lines = buffers.getBuffer(RenderType.lines());
			pose.pushPose();
			pose.translate(-camera.x, -camera.y, -camera.z);
			BlockPos here = player.blockPosition();
			for (int x = (here.getX() >> 4) - 4; x <= (here.getX() >> 4) + 4; x++) {
				for (int z = (here.getZ() >> 4) - 4; z <= (here.getZ() >> 4) + 4; z++) {
					LevelChunk chunk = player.level().getChunkSource().getChunkNow(x, z);
					for (BlockEntity be : chunk == null ? java.util.List.<BlockEntity>of() : chunk.getBlockEntities().values()) {
						if (be instanceof WorkSiteBlockEntity site && site.min() != null) {
							LevelRenderer.renderLineBox(pose, lines, AABB.encapsulatingFullBlocks(site.min(), site.max()).inflate(0.01D), 1.0F, 1.0F, 1.0F, 0.9F);
						}
					}
				}
			}
			pose.popPose();
			buffers.endBatch(RenderType.lines());
		}
	}
}
