package net.shadowmage.ancientwarfare.structure.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.shadowmage.ancientwarfare.structure.block.SoundBlockEntity;

/** Draws the disguise around the block, a hair larger so that it covers it. */
class SoundBlockRenderer implements BlockEntityRenderer<SoundBlockEntity> {
	private static final float SCALE = 1.0015F;

	SoundBlockRenderer(BlockEntityRendererProvider.Context context) {}

	@Override
	public void render(SoundBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		BlockState state = be.disguise();
		if (state == null || be.getLevel() == null) {
			return;
		}
		pose.pushPose();
		pose.translate(0.5F - SCALE / 2, 0.5F - SCALE / 2, 0.5F - SCALE / 2);
		pose.scale(SCALE, SCALE, SCALE);
		var dispatcher = Minecraft.getInstance().getBlockRenderer();
		var model = dispatcher.getBlockModel(state);
		RandomSource random = RandomSource.create(state.getSeed(be.getBlockPos()));
		for (RenderType layer : model.getRenderTypes(state, random, ModelData.EMPTY)) {
			dispatcher.getModelRenderer().tesselateBlock(be.getLevel(), model, state, be.getBlockPos(), pose, buffers.getBuffer(layer), true, random, state.getSeed(be.getBlockPos()), overlay, ModelData.EMPTY, layer);
		}
		pose.popPose();
	}
}
