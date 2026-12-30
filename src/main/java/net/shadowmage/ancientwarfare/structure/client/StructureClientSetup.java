package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.item.CoinItem;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.block.ColoredBlockEntity;
import net.shadowmage.ancientwarfare.structure.block.DecorItem;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

@Mod.EventBusSubscriber(modid = AncientWarfareStructure.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class StructureClientSetup {
	private StructureClientSetup() {}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(AWStructureRegistries.SEAT.get(), NoopRenderer::new);
		event.registerEntityRenderer(AWStructureRegistries.GATE.get(), GateRenderer::new);
		event.registerBlockEntityRenderer(AWStructureRegistries.SOUND_BLOCK_BE.get(), SoundBlockRenderer::new);
		event.registerBlockEntityRenderer(AWStructureRegistries.LOOT_CHEST_BE.get(), ChestRenderer::new);
		event.registerBlockEntityRenderer(AWStructureRegistries.LOOT_DROP_BE.get(), CoffinRenderer::new);
		event.registerBlockEntityRenderer(AWStructureRegistries.FLAG_BE.get(), FlagRenderer::new);
		event.registerBlockEntityRenderer(AWStructureRegistries.STAKE_BE.get(), StakeRenderer::new);
		event.registerBlockEntityRenderer(AWStructureRegistries.STATUE_BE.get(), StatueRenderer::new);
	}

	@SubscribeEvent
	public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
		event.registerLayerDefinition(GateRenderer.LAYER, GateRenderer::layer);
		event.registerLayerDefinition(CoffinRenderer.WOODEN, CoffinRenderer::wooden);
		event.registerLayerDefinition(CoffinRenderer.STONE, CoffinRenderer::stone);
	}

	@SubscribeEvent
	public static void setup(FMLClientSetupEvent event) {
		event.enqueueWork(() -> ForgeRegistries.ITEMS.getValues().stream().filter(DecorItem.class::isInstance)
				.forEach(i -> ItemProperties.register(i, AncientWarfareStructure.id("variant"), (stack, level, entity, seed) -> DecorItem.index(stack))));
	}

	@SubscribeEvent
	public static void blockColors(RegisterColorHandlersEvent.Block event) {
		event.register((state, level, pos, index) -> level != null && pos != null && level.getBlockEntity(pos) instanceof ColoredBlockEntity be ? be.color() : 0xFFFFFF, colored());
	}

	@SubscribeEvent
	public static void itemColors(RegisterColorHandlersEvent.Item event) {
		event.register((stack, index) -> color(stack), colored());
		event.register((stack, index) -> CoinItem.metal(stack).color, AncientWarfareNpc.COIN.get());
	}

	private static int color(ItemStack stack) {
		var tag = stack.getTagElement("BlockEntityTag");
		return tag != null && tag.contains("color") ? tag.getInt("color") : 0xFFFFFF;
	}

	private static Block[] colored() {
		return new Block[] {AWStructureRegistries.ALTAR_CANDLE.get(), AWStructureRegistries.ALTAR_LONG_CLOTH.get(), AWStructureRegistries.ALTAR_SHORT_CLOTH.get()};
	}
}
