package net.shadowmage.ancientwarfare.automation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.shadowmage.ancientwarfare.automation.warehouse.Filter;
import net.shadowmage.ancientwarfare.automation.warehouse.StockSignBlock;
import net.shadowmage.ancientwarfare.automation.warehouse.StockSignBlockEntity;

/** Up to four lines on the board: the thing, its name, how many there are. */
public class StockSignRenderer implements BlockEntityRenderer<StockSignBlockEntity> {
	/** 200 dots for a block, as in 1.12.2. */
	private static final float DOT = 0.005F;
	private final Font font;
	private final ItemRenderer items;

	public StockSignRenderer(BlockEntityRendererProvider.Context context) {
		font = context.getFont();
		items = context.getItemRenderer();
	}

	@Override
	public void render(StockSignBlockEntity sign, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		pose.pushPose();
		pose.translate(0.5F, 0.5F, 0.5F);
		pose.mulPose(Axis.YP.rotationDegrees(-sign.getBlockState().getValue(StockSignBlock.FACING).toYRot()));
		pose.translate(-0.5F, 0.375F, -0.372F); // upper left corner of the board, seen from the front
		int line = 0;
		for (Filter f : sign.filters()) {
			int top = 4 + line++ * 18;
			if (!f.item().isEmpty()) {
				pose.pushPose();
				pose.translate(32 * DOT, -(top + 8) * DOT, 0.002F);
				pose.scale(16 * DOT, 16 * DOT, 0.001F);
				items.renderStatic(f.item(), ItemDisplayContext.GUI, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, sign.getLevel(), 0);
				pose.popPose();
			}
			pose.pushPose();
			pose.translate(0.0F, 0.0F, 0.003F);
			pose.scale(DOT, -DOT, DOT);
			String count = Integer.toString(f.seen());
			String name = f.item().isEmpty() ? net.minecraft.client.resources.language.I18n.get("gui.ancientwarfareautomation.filter.empty") : font.plainSubstrByWidth(f.item().getHoverName().getString(), 125 - font.width(count));
			font.drawInBatch(name, 44, top + 4, 0xFFFFFFFF, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
			font.drawInBatch(count, 175 - font.width(count), top + 4, 0xFFFFFFFF, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
			pose.popPose();
		}
		pose.popPose();
	}
}
