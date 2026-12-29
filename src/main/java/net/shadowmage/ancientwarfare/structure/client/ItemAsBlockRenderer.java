package net.shadowmage.ancientwarfare.structure.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.structure.block.DecorBlock;

import java.util.HashMap;
import java.util.Map;

/** Draws an item with the renderer of its block. */
public final class ItemAsBlockRenderer extends BlockEntityWithoutLevelRenderer {
	private static ItemAsBlockRenderer instance;
	private record Look(net.minecraft.world.item.Item item, CompoundTag tag) {}
	private final Map<Look, BlockEntity> shown = new HashMap<>();

	private ItemAsBlockRenderer() {
		super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
	}

	public static ItemAsBlockRenderer get() {
		if (instance == null) {
			instance = new ItemAsBlockRenderer();
		}
		return instance;
	}

	@Override
	public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		if (shown.size() > 256) {
			shown.clear();
		}
		BlockEntity be = shown.computeIfAbsent(new Look(stack.getItem(), stack.hasTag() ? stack.getTag().copy() : new CompoundTag()), l -> {
			BlockState state = DecorBlock.fromItem(((BlockItem) stack.getItem()).getBlock().defaultBlockState(), stack);
			BlockEntity made = ((EntityBlock) state.getBlock()).newBlockEntity(BlockPos.ZERO, state);
			CompoundTag tag = stack.getTagElement("BlockEntityTag");
			if (tag != null) {
				made.load(tag);
			}
			return made;
		});
		Minecraft.getInstance().getBlockEntityRenderDispatcher().renderItem(be, pose, buffers, light, overlay);
	}
}
