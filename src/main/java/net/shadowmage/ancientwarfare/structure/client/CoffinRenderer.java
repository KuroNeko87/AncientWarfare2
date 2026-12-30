package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.world.phys.AABB;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.block.DecorBlock;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties.Coffin;
import net.shadowmage.ancientwarfare.structure.loot.LootDropBlock;
import net.shadowmage.ancientwarfare.structure.loot.LootDropBlockEntity;

/** Both kinds of coffin, with the models and movements of 1.12.2. */
public class CoffinRenderer implements BlockEntityRenderer<LootDropBlockEntity> {
	static final ModelLayerLocation WOODEN = new ModelLayerLocation(AncientWarfareStructure.id("wooden_coffin"), "main");
	static final ModelLayerLocation STONE = new ModelLayerLocation(AncientWarfareStructure.id("stone_coffin"), "main");
	private static final float OPEN_ANGLE = 15.0F;

	private final ModelPart wooden;
	private final ModelPart stone;

	public CoffinRenderer(BlockEntityRendererProvider.Context context) {
		wooden = context.bakeLayer(WOODEN);
		stone = context.bakeLayer(STONE);
	}

	private static void add(PartDefinition to, String name, int u, int v, float x, float y, float z, int w, int h, int d, float turn) {
		to.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(0.0F, 0.0F, 0.0F, w, h, d), PartPose.offsetAndRotation(x, y, z, 0.0F, turn, 0.0F));
	}

	static LayerDefinition wooden() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		add(root, "side_r2", 0, 35, -5.0F, 15.0F, -7.89F, 1, 9, 26, -0.11519173F);
		add(root, "bottom", 24, 47, -8.0F, 22.9F, -8.0F, 16, 1, 32, 0.0F);
		add(root, "side_l2", 0, 0, 4.0F, 15.0F, -7.89F, 1, 9, 26, 0.11519173F);
		add(root, "side_bottom", 0, 10, -5.0F, 15.0F, -8.0F, 10, 9, 1, 0.0F);
		add(root, "side_top", 0, 0, -5.0F, 15.0F, 23.0F, 10, 9, 1, 0.0F);
		add(root, "side_r1", 28, 45, -7.96F, 15.0F, 17.75F, 1, 9, 7, 0.43633232F);
		add(root, "side_l1", 28, 10, 7.05F, 15.0F, 17.3F, 1, 9, 7, -0.43633232F);
		add(root, "lid", 24, 0, -8.0F, 14.1F, -8.0F, 16, 0, 32, 0.0F);
		PartDefinition lid = root.getChild("lid");
		add(lid, "r1", 118, 45, 0.0F, -0.1F, 25.6F, 1, 1, 7, 0.43633232F);
		add(lid, "r2", 90, 27, 3.0F, -0.1F, 0.0F, 1, 1, 26, -0.11519173F);
		add(lid, "l2", 90, 0, 12.0F, -0.09F, 0.0F, 1, 1, 26, 0.11519173F);
		add(lid, "bottom", 90, 2, 3.0F, -0.11F, 0.0F, 10, 1, 1, 0.0F);
		add(lid, "l1", 118, 18, 15.1F, -0.1F, 25.2F, 1, 1, 7, -0.43633232F);
		add(lid, "top", 90, 0, 3.0F, -0.11F, 31.0F, 10, 1, 1, 0.0F);
		return LayerDefinition.create(mesh, 144, 80);
	}

	static LayerDefinition stone() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition lid = root.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(48, 0).addBox(-10.0F, -37.0F, -4.0F, 20, 44, 4), PartPose.offsetAndRotation(0.0F, 12.0F, -15.0F, -Mth.HALF_PI, 0.0F, 0.0F));
		lid.addOrReplaceChild("inside", CubeListBuilder.create().texOffs(2, 1).mirror().addBox(-9.5F, -36.5F, -3.5F, 19, 43, 3), PartPose.ZERO);
		PartDefinition base = root.addOrReplaceChild("base", CubeListBuilder.create().texOffs(-48, 0).addBox(-12.0F, -4.0F, -24.0F, 24, 4, 48), PartPose.offset(0.0F, 24.0F, 0.0F));
		CubeListBuilder end = CubeListBuilder.create().texOffs(0, 52).addBox(-12.0F, -12.0F, -24.0F, 24, 12, 4);
		CubeListBuilder side = CubeListBuilder.create().texOffs(0, 68).addBox(-24.0F, -12.0F, -12.0F, 48, 12, 4);
		base.addOrReplaceChild("south", end, PartPose.ZERO);
		base.addOrReplaceChild("north", end, PartPose.rotation(0.0F, -Mth.PI, 0.0F));
		base.addOrReplaceChild("left", side, PartPose.rotation(0.0F, Mth.HALF_PI, 0.0F));
		base.addOrReplaceChild("right", side, PartPose.rotation(0.0F, -Mth.HALF_PI, 0.0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Slow at both ends, as the lid always moved. */
	private static float lid(LootDropBlockEntity be, float partial, int total) {
		if (!be.isOpen() || be.getLevel() == null) {
			return 0.0F;
		}
		float t = Mth.clamp((be.getLevel().getGameTime() - be.openedAt() + partial) / total, 0.0F, 1.0F);
		float eased = t < 0.5F ? 2.0F * t * t : 1.0F - 2.0F * (1.0F - t) * (1.0F - t);
		return -eased * OPEN_ANGLE * Mth.DEG_TO_RAD;
	}

	@Override
	public void render(LootDropBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		BlockState state = be.getBlockState();
		if (!(state.getBlock() instanceof DecorBlock block) || !block.layout().isMain(state)) {
			return;
		}
		pose.pushPose();
		if (state.hasProperty(DecorProperties.COFFIN_DIRECTION)) {
			Coffin way = state.getValue(DecorProperties.COFFIN_DIRECTION);
			boolean upright = state.getValue(DecorProperties.UPRIGHT);
			pose.translate(0.5D, 2.16D, 0.5D);
			pose.mulPose(Axis.YP.rotationDegrees(-way.angle()));
			if (upright) {
				pose.translate(0.0D, -1.25D, way.angle() % 90 == 0 ? 1.85D : 2.1D);
			} else {
				pose.translate(0.0D, 0.0D, -0.22D);
			}
			pose.mulPose(Axis.XP.rotationDegrees(upright ? 265.0F : 180.0F));
			pose.scale(1.44F, 1.44F, 1.44F); // the old model was drawn at 0.09 blocks per unit
			wooden.getChild("lid").zRot = lid(be, partial, LootDropBlock.WOODEN_LID);
			draw(wooden, "coffin_" + state.getValue(DecorProperties.WOOD).getSerializedName(), pose, buffers, light, overlay);
		} else if (state.hasProperty(DecorProperties.STONE)) {
			int angle = Math.floorMod((int) state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot() + 180, 360);
			pose.translate(0.0D, 1.78D, 0.0D);
			pose.mulPose(Axis.YP.rotationDegrees(-angle));
			switch (angle) {
				case 0 -> pose.translate(0.0D, 0.0D, -1.0D);
				case 90 -> pose.translate(0.0D, 0.0D, -2.0D);
				case 180 -> pose.translate(-1.0D, 0.0D, -2.0D);
				default -> pose.translate(-1.0D, 0.0D, -1.0D);
			}
			pose.mulPose(Axis.XP.rotationDegrees(180.0F));
			pose.scale(1.184F, 1.184F, 1.184F);
			stone.getChild("lid").yRot = lid(be, partial, LootDropBlock.STONE_LID);
			draw(stone, "stone_coffin_" + state.getValue(DecorProperties.STONE).getSerializedName(), pose, buffers, light, overlay);
		}
		pose.popPose();
	}

	private static void draw(ModelPart model, String texture, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		VertexConsumer to = buffers.getBuffer(RenderType.entityCutoutNoCull(AncientWarfareStructure.id("textures/entity/coffin/" + texture + ".png")));
		model.render(pose, to, light, overlay);
	}

	@Override
	public boolean shouldRenderOffScreen(LootDropBlockEntity be) {
		return true;
	}

	@Override
	public AABB getRenderBoundingBox(LootDropBlockEntity block) {
		return block.renderBox();
	}
}
