package net.shadowmage.ancientwarfare.core.block;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;

/** Minecraft asks a block twice: first with the item in the hand, then without it. */
public final class Clicks {
	private Clicks() {}

	/** For blocks that care which hand was used and what it holds. What they pass on goes its usual way. */
	public static ItemInteractionResult withItem(InteractionResult result) {
		return switch (result) {
			case SUCCESS, SUCCESS_NO_ITEM_USED -> ItemInteractionResult.SUCCESS;
			case CONSUME -> ItemInteractionResult.CONSUME;
			case CONSUME_PARTIAL -> ItemInteractionResult.CONSUME_PARTIAL;
			case PASS -> ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
			case FAIL -> ItemInteractionResult.FAIL;
		};
	}
}
