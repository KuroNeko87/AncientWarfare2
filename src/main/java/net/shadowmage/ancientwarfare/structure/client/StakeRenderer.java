package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.world.phys.AABB;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.shadowmage.ancientwarfare.structure.block.StakeBlockEntity;

/** Draws whoever is tied to it, a little in front of the post. */
public class StakeRenderer implements BlockEntityRenderer<StakeBlockEntity> {
	private final EntityRenderDispatcher entities;

	public StakeRenderer(BlockEntityRendererProvider.Context context) {
		entities = context.getEntityRenderer();
	}

	@Override
	public void render(StakeBlockEntity stake, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		Entity figure = stake.figure();
		if (figure == null) {
			return;
		}
		Direction facing = stake.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
		float yaw = facing.toYRot();
		figure.setYRot(yaw);
		figure.yRotO = yaw;
		figure.setYBodyRot(yaw);
		figure.setYHeadRot(yaw);
		if (figure instanceof LivingEntity living) {
			living.yBodyRotO = yaw;
			living.yHeadRotO = yaw;
		}
		figure.setRemainingFireTicks(stake.onFire() ? 1 : 0);
		pose.pushPose();
		entities.render(figure, 0.5D + facing.getStepX() * 0.3D, 0.6D, 0.5D + facing.getStepZ() * 0.3D, yaw, 1.0F, pose, buffers, light);
		pose.popPose();
	}

	@Override
	public AABB getRenderBoundingBox(StakeBlockEntity block) {
		return block.renderBox();
	}
}
