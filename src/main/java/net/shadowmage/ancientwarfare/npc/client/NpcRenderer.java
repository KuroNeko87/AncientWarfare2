package net.shadowmage.ancientwarfare.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.npc.entity.Npc;

public class NpcRenderer extends HumanoidMobRenderer<Npc, PlayerModel<Npc>> {
	/** Height of the player model, which the skins are made for. */
	private static final float MODEL_HEIGHT = 1.8F;
	private final PlayerModel<Npc> wide;
	private final PlayerModel<Npc> slim;

	public NpcRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
		wide = model;
		slim = new Model(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
		addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)), new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
				context.getModelManager()));
		layers.removeIf(layer -> layer.getClass() == ItemInHandLayer.class);
		addLayer(new Hands(this, context.getItemInHandRenderer()));
	}

	private static class Model extends PlayerModel<Npc> {
		private Model(ModelPart root, boolean slim) {
			super(root, slim);
		}

		@Override
		public void setupAnim(Npc npc, float walk, float speed, float age, float headYaw, float headPitch) {
			super.setupAnim(npc, walk, speed, age, headYaw, headPitch);
			NpcAnimator.with(a -> a.pose(npc, this));
		}
	}

	/** Like vanilla's, but an animation can also turn the weapon in the hand. */
	private static class Hands extends ItemInHandLayer<Npc, PlayerModel<Npc>> {
		private final ItemInHandRenderer items;

		private Hands(NpcRenderer parent, ItemInHandRenderer items) {
			super(parent, items);
			this.items = items;
		}

		@Override
		protected void renderArmWithItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light) {
			if (stack.isEmpty()) {
				return;
			}
			pose.pushPose();
			getParentModel().translateToHand(arm, pose);
			pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
			pose.mulPose(Axis.YP.rotationDegrees(180.0F));
			boolean left = arm == HumanoidArm.LEFT;
			pose.translate((left ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);
			NpcAnimator.with(a -> a.heldItem(left, pose));
			items.renderItem(entity, stack, context, left, pose, buffers, light);
			pose.popPose();
		}
	}

	@Override
	protected void setupRotations(Npc npc, PoseStack pose, float age, float yaw, float partial, float scale) {
		super.setupRotations(npc, pose, age, yaw, partial, scale);
		NpcAnimator.with(a -> a.body(pose));
	}

	@Override
	public void render(Npc npc, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		model = NpcSkins.slim(npc) ? slim : wide;
		HumanoidModel.ArmPose right = npc.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
		if (npc.getMainHandItem().getItem() instanceof BowItem && npc.isAggressive()) {
			right = HumanoidModel.ArmPose.BOW_AND_ARROW;
		}
		HumanoidModel.ArmPose left = npc.getOffhandItem().isEmpty() || right == HumanoidModel.ArmPose.BOW_AND_ARROW ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
		if (npc.shielding()) {
			left = HumanoidModel.ArmPose.BLOCK;
		}
		model.rightArmPose = npc.isLeftHanded() ? left : right;
		model.leftArmPose = npc.isLeftHanded() ? right : left;
		NpcAnimator.with(a -> a.prepare(npc, partial));
		super.render(npc, yaw, partial, pose, buffers, light);
		Overhead.tasks(npc, pose, buffers);
	}

	@Override
	protected boolean shouldShowName(Npc npc) {
		return super.shouldShowName(npc) || Overhead.label(npc) != null && !npc.isInvisible() && npc.distanceToSqr(entityRenderDispatcher.camera.getEntity()) < 48.0D * 48.0D && !Minecraft.getInstance().options.hideGui;
	}

	@Override
	protected void renderNameTag(Npc npc, Component name, PoseStack pose, MultiBufferSource buffers, int light, float partial) {
		Component label = Overhead.label(npc);
		super.renderNameTag(npc, label == null ? name : label, pose, buffers, light, partial);
	}

	@Override
	protected void scale(Npc npc, PoseStack pose, float partial) {
		float s = npc.height() / MODEL_HEIGHT * 0.9375F;
		pose.scale(s * npc.thinness(), s, s * npc.thinness());
	}

	@Override
	public ResourceLocation getTextureLocation(Npc npc) {
		return NpcSkins.of(npc);
	}
}
