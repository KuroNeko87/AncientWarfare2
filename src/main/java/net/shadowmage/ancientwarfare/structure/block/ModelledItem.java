package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.shadowmage.ancientwarfare.structure.client.ItemAsBlockRenderer;

import java.util.function.Consumer;

/** Item of a block that is drawn by code. */
public class ModelledItem extends DecorItem {
	public ModelledItem(Block block, Properties properties) {
		super(block, properties);
	}

	@Override
	public void initializeClient(Consumer<IClientItemExtensions> consumer) {
		consumer.accept(new IClientItemExtensions() {
			@Override
			public BlockEntityWithoutLevelRenderer getCustomRenderer() {
				return ItemAsBlockRenderer.get();
			}
		});
	}
}
