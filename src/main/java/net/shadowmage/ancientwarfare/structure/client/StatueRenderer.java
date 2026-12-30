package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.world.phys.AABB;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.GuardianModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.VexModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.block.StatueBlockEntity;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Draws a creature's own model in a recorded pose. Any creature works as a whole; the parts can be moved of everything shaped like a person,
 * and of vexes and guardians, under the names 1.12.2 gave them.
 */
public class StatueRenderer implements BlockEntityRenderer<StatueBlockEntity> {
	/** How much larger or smaller than its model a creature is drawn. */
	private static final Method SCALE = ObfuscationReflectionHelper.findMethod(LivingEntityRenderer.class, "scale", LivingEntity.class, PoseStack.class, float.class);
	private static final Set<Class<?>> BROKEN = new HashSet<>();

	public StatueRenderer(BlockEntityRendererProvider.Context context) {}

	/** The parts of a model that can be moved, by name. */
	static Map<String, ModelPart> parts(EntityModel<?> model) {
		Map<String, ModelPart> out = new LinkedHashMap<>();
		if (model instanceof HumanoidModel<?> m) {
			out.put("Head", m.head);
			out.put("Headwear", m.hat);
			out.put("Body", m.body);
			out.put("Right Arm", m.rightArm);
			out.put("Left Arm", m.leftArm);
			out.put("Right Leg", m.rightLeg);
			out.put("Left Leg", m.leftLeg);
		} else if (model instanceof VexModel m) {
			for (String name : new String[] {"Head", "Body", "Right Arm", "Left Arm", "Left Wing", "Right Wing"}) {
				find(out, m, name, name.toLowerCase(java.util.Locale.ROOT).replace(' ', '_'));
			}
		} else if (model instanceof GuardianModel m) {
			find(out, m, "Body", "head");
			find(out, m, "Eye", "eye");
			for (int i = 0; i < 12; i++) {
				find(out, m, "Spine " + (i + 1), "spike" + i);
			}
			for (int i = 0; i < 3; i++) {
				find(out, m, "Tail " + (i + 1), "tail" + i);
			}
		}
		return out;
	}

	private static void find(Map<String, ModelPart> out, HierarchicalModel<?> model, String name, String id) {
		model.getAnyDescendantWithName(id).ifPresent(p -> out.put(name, p));
	}

	@SuppressWarnings("unchecked")
	static EntityModel<LivingEntity> model(StatueBlockEntity statue) {
		return statue.figure() instanceof LivingEntity living && Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(living) instanceof LivingEntityRenderer<?, ?> renderer
				? (EntityModel<LivingEntity>) renderer.getModel() : null;
	}

	@Override
	public void render(StatueBlockEntity statue, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		EntityModel<LivingEntity> model = model(statue);
		if (model == null || BROKEN.contains(model.getClass())) {
			return;
		}
		LivingEntity figure = (LivingEntity) statue.figure();
		Map<String, ModelPart> parts = parts(model);
		Map<ModelPart, PartPose> before = new java.util.IdentityHashMap<>(); // living creatures use the same model
		parts.values().forEach(p -> before.put(p, p.storePose()));
		pose.pushPose();
		try {
			draw(statue, figure, model, parts, pose, buffers, light);
		}
		catch (Exception e) {
			BROKEN.add(model.getClass());
			AncientWarfareCore.LOG.error("{} cannot be drawn as a statue", statue.creature(), e);
		}
		finally {
			pose.popPose();
			before.forEach(ModelPart::loadPose);
		}
	}

	private static void draw(StatueBlockEntity statue, LivingEntity figure, EntityModel<LivingEntity> model, Map<String, ModelPart> parts, PoseStack pose, MultiBufferSource buffers, int light) throws ReflectiveOperationException {
		model.young = false;
		model.riding = false;
		model.attackTime = 0.0F;
		if (model instanceof HumanoidModel<?> person) { // stands straight, whatever this creature usually does with its arms
			person.setAllVisible(true);
			parts.values().forEach(ModelPart::resetPose);
		} else {
			model.prepareMobModel(figure, 0.0F, 0.0F, 0.0F);
			model.setupAnim(figure, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
			if (parts.containsKey("Eye")) {
				parts.get("Eye").resetPose(); // or it would follow whoever looks at it
			}
		}
		for (Tag t : statue.parts()) {
			ModelPart part = parts.get(((CompoundTag) t).getString("name"));
			if (part != null) {
				CompoundTag by = ((CompoundTag) t).getCompound("transform");
				part.x += by.getFloat("offsetX") * 16.0F;
				part.y += by.getFloat("offsetY") * 16.0F;
				part.z += by.getFloat("offsetZ") * 16.0F;
				part.xRot += by.getFloat("rotationX");
				part.yRot += by.getFloat("rotationY");
				part.zRot += by.getFloat("rotationZ");
			}
		}
		CompoundTag whole = statue.whole();
		float scale = StatueBlockEntity.scale(whole);
		pose.translate(0.5F + whole.getFloat("offsetX"), whole.getFloat("offsetY"), 0.5F + whole.getFloat("offsetZ"));
		pose.mulPose(Axis.YP.rotationDegrees(180.0F - whole.getFloat("rotationY") - statue.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
		pose.mulPose(Axis.XP.rotationDegrees(whole.getFloat("rotationX")));
		pose.mulPose(Axis.ZP.rotationDegrees(whole.getFloat("rotationZ")));
		pose.scale(-scale, -scale, scale);
		LivingEntityRenderer<LivingEntity, EntityModel<LivingEntity>> renderer = renderer(figure);
		SCALE.invoke(renderer, figure, pose, 0.0F);
		pose.translate(0.0F, -1.501F, 0.0F);
		RenderType type = model.renderType(renderer.getTextureLocation(figure));
		model.renderToBuffer(pose, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY);
	}

	@SuppressWarnings("unchecked")
	private static LivingEntityRenderer<LivingEntity, EntityModel<LivingEntity>> renderer(LivingEntity figure) {
		return (LivingEntityRenderer<LivingEntity, EntityModel<LivingEntity>>) (Object) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(figure);
	}

	@Override
	public AABB getRenderBoundingBox(StatueBlockEntity block) {
		return block.renderBox();
	}
}
