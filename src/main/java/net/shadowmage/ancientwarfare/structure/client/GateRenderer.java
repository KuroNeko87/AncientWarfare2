package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.util.FastColor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.gate.GateEntity;
import net.shadowmage.ancientwarfare.structure.gate.GateType;

/** The 1.12.2 gate models, one piece per block. Row 0 is the bottom, y points down as in all entity models. */
class GateRenderer extends EntityRenderer<GateEntity> {
	static final ModelLayerLocation LAYER = new ModelLayerLocation(AncientWarfareStructure.id("gate"), "main");
	private static final ResourceLocation WOOD = AncientWarfareStructure.id("textures/entity/gate/gate_wood_1.png");
	private static final ResourceLocation IRON = AncientWarfareStructure.id("textures/entity/gate/gate_iron_1.png");
	private static final ResourceLocation BRIDGE = AncientWarfareStructure.id("textures/entity/gate/gate_bridge_wood_1.png");

	private final ModelPart root;

	GateRenderer(EntityRendererProvider.Context context) {
		super(context);
		root = context.bakeLayer(LAYER);
	}

	private static void part(MeshDefinition mesh, String name, float[]... boxes) {
		CubeListBuilder cubes = CubeListBuilder.create();
		for (float[] b : boxes) {
			cubes.texOffs((int) b[0], (int) b[1]).addBox(b[2], b[3], b[4], b[5], b[6], b[7]);
		}
		mesh.getRoot().addOrReplaceChild(name, cubes, PartPose.ZERO);
	}

	private static float[] box(float... values) {
		return values;
	}

	static LayerDefinition layer() {
		MeshDefinition mesh = new MeshDefinition();
		part(mesh, "wall", box(0, 0, -1, -16, -8, 2, 16, 16));
		part(mesh, "bars", box(0, 75, -1, -13, -8, 2, 2, 16), box(0, 52, -1, -16, -5, 2, 3, 2), box(0, 58, -1, -11, -5, 2, 6, 2), box(0, 67, -1, -3, -5, 2, 3, 2), box(27, 52, -1, -16, 3, 2, 3, 2),
				box(27, 58, -1, -11, 3, 2, 6, 2), box(27, 67, -1, -3, 3, 2, 3, 2), box(0, 33, -1, -5, -8, 2, 2, 16));
		part(mesh, "top", box(41, 26, 4, -16, -8, 2, 6, 16), box(39, 0, 1, -16, -8, 3, 8, 16), box(39, 0, -4, -16, -8, 3, 8, 16), box(41, 26, -6, -16, -8, 2, 6, 16));
		part(mesh, "corner", box(39, 49, 1, -16, 0, 3, 8, 8), box(39, 66, 4, -16, -2, 2, 6, 10), box(62, 83, 4, -16, -8, 2, 16, 6), box(39, 83, 1, -16, -8, 3, 16, 8), box(62, 49, -4, -16, 0, 3, 8, 8),
				box(64, 66, -6, -16, -2, 2, 6, 10), box(39, 108, -4, -16, -8, 3, 16, 8), box(62, 108, -6, -16, -8, 2, 16, 6));
		part(mesh, "side", box(39, 83, 1, -16, -8, 3, 16, 8), box(62, 83, 4, -16, -8, 2, 16, 6), box(39, 108, -4, -16, -8, 3, 16, 8), box(62, 108, -6, -16, -8, 2, 16, 6));
		part(mesh, "bridge_block", box(0, 0, -8, -8, -8, 16, 16, 16));
		part(mesh, "bridge_wall", box(0, 33, -8, -8, -8, 16, 16, 8));
		part(mesh, "bridge_top", box(49, 58, -8, -8, 0, 16, 9, 3), box(49, 72, -8, -8, 3, 16, 6, 3));
		part(mesh, "bridge_side", box(0, 58, -2, -8, 0, 10, 16, 3), box(27, 58, 2, -8, 3, 6, 16, 3));
		part(mesh, "bridge_side2", box(0, 58, -8, -8, 0, 10, 16, 3), box(27, 58, -8, -8, 3, 6, 16, 3));
		part(mesh, "bridge_corner", box(49, 34, -8, -8, 0, 6, 9, 3), box(49, 47, -8, -8, 3, 10, 6, 3), box(0, 58, -2, -8, 0, 10, 16, 3), box(27, 58, 2, -8, 3, 6, 16, 3));
		part(mesh, "bridge_corner2", box(49, 34, 2, -8, 0, 6, 9, 3), box(49, 47, -2, -8, 3, 10, 6, 3), box(0, 58, -8, -8, 0, 10, 16, 3), box(27, 58, -8, -8, 3, 6, 16, 3));
		return LayerDefinition.create(mesh, 256, 256);
	}

	private record Brush(ModelPart root, PoseStack pose, VertexConsumer out, int light, float tint) {
		void draw(String part, float degrees) {
			ModelPart p = root.getChild(part);
			p.yRot = degrees * ((float) Math.PI / 180.0F);
			p.render(pose, out, light, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.colorFromFloat(1.0F, 1.0F, tint, tint));
		}
	}

	@Override
	public void render(GateEntity gate, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		pose.pushPose();
		pose.scale(-1.0F, -1.0F, 1.0F);
		Brush brush = new Brush(root, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(gate))), light, 1.0F - gate.hurtTime());
		BoundingBox box = gate.opening();
		boolean wideOnX = gate.wideOnX();
		int width = wideOnX ? box.getXSpan() : box.getZSpan();
		if (gate.type().motion == GateType.Motion.DOWN) {
			bridge(gate, brush, wideOnX, width, box.getYSpan(), gate.edge(partial));
		} else {
			wall(gate, brush, wideOnX, width, box.getYSpan(), gate.edge(partial));
		}
		pose.popPose();
		super.render(gate, yaw, partial, pose, buffers, light);
	}

	private void wall(GateEntity gate, Brush brush, boolean wideOnX, int width, int height, float edge) {
		PoseStack pose = brush.pose;
		float turn = wideOnX ? 90 : 0;
		String leaf = gate.type().wood ? "wall" : "bars";
		BlockPos first = gate.first();
		BlockPos second = gate.second();
		boolean reverse = first.getX() > second.getX() || first.getZ() < second.getZ();
		pose.translate(wideOnX ? 0.5F - width * 0.5F : 0, 0, wideOnX ? 0 : 0.5F - width * 0.5F);
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				pose.pushPose();
				pose.translate(wideOnX ? x : 0, -y, wideOnX ? 0 : x);
				boolean last = x == width - 1;
				if (y == height - 1) {
					brush.draw(x > 0 && !last ? "top" : "corner", x == 0 ? turn : last ? turn + 180 : turn);
				} else if (x == 0 || last) {
					brush.draw("side", x == 0 ? turn : turn + 180);
				}
				float up = 0;
				float aside = 0;
				boolean visible;
				switch (gate.type().motion) {
					case UP -> {
						up = edge;
						visible = y + edge <= height - 0.475F;
					}
					case APART -> {
						aside = x < width * 0.5F ? -edge : edge;
						visible = x + aside > -0.5F && x + aside <= width - 0.475F;
					}
					default -> {
						aside = reverse ? -edge : edge;
						visible = x + aside > -0.5F && x + aside < width - 0.5F;
					}
				}
				if (visible) {
					pose.translate(wideOnX ? aside : 0, -up, wideOnX ? 0 : aside);
					brush.draw(leaf, turn);
				}
				pose.popPose();
			}
		}
	}

	private void bridge(GateEntity gate, Brush brush, boolean wideOnX, int width, int height, float edge) {
		PoseStack pose = brush.pose;
		boolean invert = gate.facing() == Direction.SOUTH || gate.facing() == Direction.EAST;
		float angle = invert ? -edge : edge;
		pose.translate(0, -0.5F, 0);
		pose.mulPose(wideOnX ? Axis.XP.rotationDegrees(angle) : Axis.ZP.rotationDegrees(angle));
		if (invert) {
			pose.mulPose(Axis.YP.rotationDegrees(180));
		}
		pose.translate(wideOnX ? 0.5F - width * 0.5F : 0, 0, wideOnX ? 0 : 0.5F - width * 0.5F);
		float turn = wideOnX ? 180 : 90;
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				pose.pushPose();
				pose.translate(wideOnX ? x : 0, -y, wideOnX ? 0 : x);
				if (y == 0) {
					brush.draw("bridge_block", turn);
				} else {
					brush.draw("bridge_wall", turn);
				}
				if (y == height - 1) {
					brush.draw(x == 0 ? "bridge_corner" : x == width - 1 ? "bridge_corner2" : "bridge_top", turn);
				} else if (y > 0 && x == 0) {
					brush.draw("bridge_side", turn);
				} else if (y > 0 && x == width - 1) {
					brush.draw("bridge_side2", turn);
				}
				pose.popPose();
			}
		}
	}

	@Override
	public ResourceLocation getTextureLocation(GateEntity gate) {
		return gate.type() == GateType.DRAWBRIDGE ? BRIDGE : gate.type().wood ? WOOD : IRON;
	}
}
