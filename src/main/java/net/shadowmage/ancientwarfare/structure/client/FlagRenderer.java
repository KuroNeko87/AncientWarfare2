package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.world.phys.AABB;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.block.FlagBlock;
import net.shadowmage.ancientwarfare.structure.block.FlagBlockEntity;

/** A vanilla banner with the picture of a faction. */
public class FlagRenderer implements BlockEntityRenderer<FlagBlockEntity> {
	private static final ResourceLocation PLAIN = ResourceLocation.parse("textures/entity/banner_base.png");
	private final ModelPart root;

	public FlagRenderer(BlockEntityRendererProvider.Context context) {
		root = context.bakeLayer(ModelLayers.BANNER);
	}

	@Override
	public void render(FlagBlockEntity flag, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		ResourceLocation texture = FlagBlock.FACTIONS.contains(flag.faction()) ? AncientWarfareStructure.id("textures/entity/banner/" + flag.faction() + ".png") : PLAIN;
		long time = flag.getLevel() == null ? 0L : flag.getLevel().getGameTime();
		BlockPos pos = flag.getBlockPos();
		pose.pushPose();
		pose.translate(0.5D, 0.5D, 0.5D);
		pose.mulPose(Axis.YP.rotationDegrees(-flag.getBlockState().getValue(BlockStateProperties.ROTATION_16) * 22.5F));
		pose.scale(0.6666667F, -0.6666667F, -0.6666667F);
		float wave = Math.floorMod(pos.getX() * 7L + pos.getY() * 9L + pos.getZ() * 13L + time, 100L) + partial;
		ModelPart cloth = root.getChild("flag");
		cloth.xRot = (-0.0125F + 0.01F * Mth.cos(Mth.TWO_PI * wave / 100.0F)) * Mth.PI;
		cloth.y = -32.0F;
		root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, overlay);
		pose.popPose();
	}

	@Override
	public AABB getRenderBoundingBox(FlagBlockEntity block) {
		return block.renderBox();
	}
}
