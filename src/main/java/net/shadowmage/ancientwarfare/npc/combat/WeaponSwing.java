package net.shadowmage.ancientwarfare.npc.combat;

import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Supplier;

/**
 * "Play this swing", told to everyone who sees the NPC.
 *
 * @param length ticks until the next blow
 * @param windup ticks until this one lands
 * @param strike the part of the animation that belongs before that, 0 to 1
 */
public record WeaponSwing(int entity, String animation, boolean offHand, int length, int windup, float strike) implements CustomPacketPayload {
	public static final Type<WeaponSwing> TYPE = new Type<>(AncientWarfareNpc.id("weapon_swing"));
	public static final StreamCodec<RegistryFriendlyByteBuf, WeaponSwing> CODEC = StreamCodec.ofMember(WeaponSwing::write, WeaponSwing::read);

	@Override
	public Type<? extends CustomPacketPayload> type() {return TYPE;}

	public void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(entity);
		buf.writeUtf(animation);
		buf.writeBoolean(offHand);
		buf.writeVarInt(length);
		buf.writeVarInt(windup);
		buf.writeFloat(strike);
	}

	public static WeaponSwing read(RegistryFriendlyByteBuf buf) {
		return new WeaponSwing(buf.readVarInt(), buf.readUtf(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readFloat());
	}

	public void handle(IPayloadContext context) {
		net.shadowmage.ancientwarfare.npc.client.NpcAnimator.swing(this);
	}
}
