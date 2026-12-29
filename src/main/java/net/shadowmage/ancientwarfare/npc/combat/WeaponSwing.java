package net.shadowmage.ancientwarfare.npc.combat;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * "Play this swing", told to everyone who sees the NPC.
 *
 * @param length ticks until the next blow
 * @param windup ticks until this one lands
 * @param strike the part of the animation that belongs before that, 0 to 1
 */
public record WeaponSwing(int entity, String animation, boolean offHand, int length, int windup, float strike) {
	public void write(FriendlyByteBuf buf) {
		buf.writeVarInt(entity);
		buf.writeUtf(animation);
		buf.writeBoolean(offHand);
		buf.writeVarInt(length);
		buf.writeVarInt(windup);
		buf.writeFloat(strike);
	}

	public static WeaponSwing read(FriendlyByteBuf buf) {
		return new WeaponSwing(buf.readVarInt(), buf.readUtf(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readFloat());
	}

	public void handle(Supplier<NetworkEvent.Context> context) {
		context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> net.shadowmage.ancientwarfare.npc.client.NpcAnimator.swing(this)));
		context.get().setPacketHandled(true);
	}
}
