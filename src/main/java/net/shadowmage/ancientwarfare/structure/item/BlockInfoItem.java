package net.shadowmage.ancientwarfare.structure.item;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.shadowmage.ancientwarfare.core.api.KeyItem;
import org.slf4j.Logger;

/** Writes the block one points at, and the class of what stands behind it, into the log of the server. */
public class BlockInfoItem extends Item {
	private static final Logger LOG = LogUtils.getLogger();

	public BlockInfoItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		BlockHitResult hit = KeyItem.target(player, true);
		if (!level.isClientSide && hit != null) {
			BlockEntity be = level.getBlockEntity(hit.getBlockPos());
			String text = level.getBlockState(hit.getBlockPos()) + (be == null ? "" : ", " + be.getClass().getName());
			LOG.info("block: {}", text);
			player.sendSystemMessage(Component.literal(text));
		}
		return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
	}
}
