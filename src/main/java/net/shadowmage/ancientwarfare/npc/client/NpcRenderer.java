package net.shadowmage.ancientwarfare.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BowItem;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;

public class NpcRenderer extends HumanoidMobRenderer<FactionNpc, PlayerModel<FactionNpc>> {
	/** Height of the player model, which the skins are made for. */
	private static final float MODEL_HEIGHT = 1.8F;
	private final PlayerModel<FactionNpc> wide;
	private final PlayerModel<FactionNpc> slim;

	public NpcRenderer(EntityRendererProvider.Context context) {
		super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
		wide = model;
		slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
		addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)), new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
				context.getModelManager()));
	}

	@Override
	public void render(FactionNpc npc, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		model = NpcSkins.slim(npc) ? slim : wide;
		HumanoidModel.ArmPose right = npc.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
		if (npc.getMainHandItem().getItem() instanceof BowItem && npc.isAggressive()) {
			right = HumanoidModel.ArmPose.BOW_AND_ARROW;
		}
		HumanoidModel.ArmPose left = npc.getOffhandItem().isEmpty() || right == HumanoidModel.ArmPose.BOW_AND_ARROW ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
		model.rightArmPose = npc.isLeftHanded() ? left : right;
		model.leftArmPose = npc.isLeftHanded() ? right : left;
		super.render(npc, yaw, partial, pose, buffers, light);
	}

	@Override
	protected void scale(FactionNpc npc, PoseStack pose, float partial) {
		float s = npc.height() / MODEL_HEIGHT * 0.9375F;
		pose.scale(s * npc.thinness(), s, s * npc.thinness());
	}

	@Override
	public ResourceLocation getTextureLocation(FactionNpc npc) {
		return NpcSkins.of(npc);
	}
}
