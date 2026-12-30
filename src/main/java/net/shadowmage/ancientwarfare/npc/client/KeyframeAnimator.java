// SPDX-License-Identifier: GPL-3.0-only
package net.shadowmage.ancientwarfare.npc.client;

import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.MirrorModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.impl.animation.AnimationApplier;
import net.bettercombat.api.WeaponAttributes;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.bettercombat.logic.WeaponRegistry;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.shadowmage.ancientwarfare.npc.combat.WeaponSwing;
import net.shadowmage.ancientwarfare.npc.entity.Npc;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Plays the keyframe animations made for players on an NPC's model. playerAnimator itself only animates players, so
 * timing, limbs and the held item are applied here. After KeyframeAnimator of Bannerhost 0.2.2 by KuroNeko87; new here
 * are the stance between blows, the movement of the whole body and the timing of the wind-up.
 */
final class KeyframeAnimator extends NpcAnimator {
	private record Playing(KeyframeAnimation data, WeaponSwing swing, int startedAt) {
		/** The moment to show now, or a negative number when it is over. */
		private float moment(Npc npc, float partial) {
			float age = Math.max(0.0F, npc.tickCount - startedAt + partial);
			float turn = data.endTick * swing.strike();
			// The part before the blow lands is squeezed or stretched into the wind-up, the rest into what is left of the time.
			float at = age < swing.windup() ? turn * age / swing.windup() : turn + (data.endTick - turn) * (age - swing.windup()) / Math.max(1, swing.length() - swing.windup());
			return at < data.stopTick ? at : -1.0F;
		}
	}

	/** One animation at one moment. If not `whole`, it only turns the item. */
	private record Layer(AnimationApplier applier, boolean whole) {}

	private final Map<Npc, Playing> playing = new WeakHashMap<>();
	/** Of the NPC being drawn: the stance first, the blow over it. */
	private final List<Layer> now = new ArrayList<>();

	@Nullable
	private static KeyframeAnimation find(@Nullable String id) {
		ResourceLocation key = id == null ? null : ResourceLocation.tryParse(id);
		return key != null && PlayerAnimationRegistry.getAnimation(key) instanceof KeyframeAnimation a ? a : null;
	}

	@Override
	protected void start(Npc npc, WeaponSwing swing) {
		KeyframeAnimation data = find(swing.animation());
		if (data != null) {
			playing.put(npc, new Playing(data, swing, npc.tickCount));
		}
	}

	@Override
	protected void prepare(Npc npc, float partial) {
		now.clear();
		if (!npc.isAlive() || npc.isUsingItem() || npc.getMainHandItem().getItem() instanceof ProjectileWeaponItem) {
			return;
		}
		WeaponAttributes weapon = WeaponRegistry.getAttributes(npc.getMainHandItem());
		KeyframeAnimation stance = weapon == null ? null : find(weapon.pose());
		if (stance != null) {
			now.add(new Layer(applier(stance, npc.isLeftHanded(), stance.endTick), weapon.isTwoHanded() || !npc.walkAnimation.isMoving()));
		}
		Playing p = playing.get(npc);
		if (p != null) {
			float at = p.moment(npc, partial);
			if (at < 0.0F) {
				playing.remove(npc);
			} else {
				now.add(new Layer(applier(p.data, p.swing.offHand() != npc.isLeftHanded(), at), true));
			}
		}
	}

	private static AnimationApplier applier(KeyframeAnimation data, boolean mirrored, float at) {
		IAnimation a = new KeyframeAnimationPlayer(data, (int) at);
		AnimationApplier applier = new AnimationApplier(mirrored ? new ModifierLayer<>(a, new MirrorModifier(true)) : a);
		applier.setTickDelta(at - (int) at);
		return applier;
	}

	@Override
	protected void body(PoseStack stack) {
		Vec3f move = Vec3f.ZERO;
		Vec3f turn = Vec3f.ZERO;
		for (Layer layer : now) {
			if (layer.whole) {
				move = layer.applier.get3DTransform("body", TransformType.POSITION, move);
				turn = layer.applier.get3DTransform("body", TransformType.ROTATION, turn);
			}
		}
		stack.translate(move.getX(), move.getY() + 0.7F, move.getZ());
		turn(stack, turn);
		stack.translate(0.0F, -0.7F, 0.0F);
	}

	@Override
	protected void pose(Npc npc, PlayerModel<Npc> model) {
		for (Layer layer : now) {
			if (layer.whole) {
				layer.applier.updatePart("head", model.head);
				layer.applier.updatePart("torso", model.body);
				layer.applier.updatePart("rightArm", model.rightArm);
				layer.applier.updatePart("leftArm", model.leftArm);
				if (!npc.isPassenger()) { // riding, the legs stay where they are
					layer.applier.updatePart("rightLeg", model.rightLeg);
					layer.applier.updatePart("leftLeg", model.leftLeg);
				}
			}
		}
		if (!now.isEmpty()) {
			model.hat.copyFrom(model.head);
			model.jacket.copyFrom(model.body);
			model.rightSleeve.copyFrom(model.rightArm);
			model.leftSleeve.copyFrom(model.leftArm);
			model.rightPants.copyFrom(model.rightLeg);
			model.leftPants.copyFrom(model.leftLeg);
		}
	}

	@Override
	protected void heldItem(boolean left, PoseStack stack) {
		String part = left ? "leftItem" : "rightItem";
		Vec3f move = Vec3f.ZERO;
		Vec3f turn = Vec3f.ZERO;
		for (Layer layer : now) {
			move = layer.applier.get3DTransform(part, TransformType.POSITION, move);
			turn = layer.applier.get3DTransform(part, TransformType.ROTATION, turn);
		}
		stack.translate(move.getX() / 16.0F, move.getY() / 16.0F, move.getZ() / 16.0F);
		turn(stack, turn);
	}

	private static void turn(PoseStack stack, Vec3f angles) {
		stack.mulPose(Axis.ZP.rotation(angles.getZ()));
		stack.mulPose(Axis.YP.rotation(angles.getY()));
		stack.mulPose(Axis.XP.rotation(angles.getX()));
	}
}
