package net.shadowmage.ancientwarfare.vehicle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.data.Ammunition;
import net.shadowmage.ancientwarfare.vehicle.entity.Missile;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.HashMap;

/** Balls and bolts of 1.12.2. */
class MissileRenderer extends EntityRenderer<Missile> {
	@Nullable
	private final ModelPart ball;
	@Nullable
	private final ModelPart bolt;

	MissileRenderer(EntityRendererProvider.Context context) {
		super(context);
		ball = model(context, "shot");
		bolt = model(context, "bolt");
	}

	@Nullable
	private static ModelPart model(EntityRendererProvider.Context context, String name) {
		try {
			return VehicleLooks.model(context.getResourceManager(), AncientWarfareVehicle.id(name), new HashMap<>());
		}
		catch (IOException | RuntimeException e) {
			AncientWarfareCore.LOG.error("Model {} of missiles: {}", name, e.toString());
			return null;
		}
	}

	@Override
	public void render(Missile missile, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		Ammunition kind = missile.kind();
		ModelPart model = kind.bolt() ? bolt : ball;
		if (model != null) {
			pose.pushPose();
			if (kind.bolt()) { // its head is in the middle of the model, and its shaft goes to +x
				pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partial, missile.yRotO, missile.getYRot()) + 90));
				pose.mulPose(Axis.ZP.rotationDegrees(-Mth.lerp(partial, missile.xRotO, missile.getXRot())));
			}
			pose.scale(kind.size(), kind.size(), kind.size());
			model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(kind.texture())), light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		super.render(missile, yaw, partial, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(Missile missile) {
		return missile.kind().texture();
	}
}
