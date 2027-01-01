package net.shadowmage.ancientwarfare.core.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Something in the hand that listens to the five keys for special functions. In 1.12.2 that was IItemKeyInterface. */
public interface KeyItem {
	int KEYS = 5;

	/** @param key from 1 to 5 */
	boolean listensTo(ItemStack stack, int key);

	/** On the server, which has checked nothing but that the player holds it. */
	void onKey(ServerPlayer player, InteractionHand hand, ItemStack stack, int key);

	/** The block the player looks at, as far as he can reach; null if there is none. */
	@Nullable
	static BlockHitResult target(Player player, boolean fluids) {
		Vec3 eye = player.getEyePosition();
		BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getViewVector(1.0F).scale(Math.max(5.0D, player.blockInteractionRange()))), ClipContext.Block.OUTLINE, fluids ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.BLOCK ? hit : null;
	}

	/** As if the thing had been used on the block the player looks at; null if there is none. */
	@Nullable
	static UseOnContext use(ServerPlayer player, InteractionHand hand, ItemStack stack) {
		BlockHitResult hit = target(player, false);
		return hit == null ? null : new UseOnContext(player.level(), player, hand, stack, hit);
	}
}
