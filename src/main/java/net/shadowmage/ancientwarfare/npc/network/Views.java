package net.shadowmage.ancientwarfare.npc.network;

import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.Npc;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** What each player is to the NPCs nearby. Only the server can ask teams and factions, but names and icons over heads depend on it. */
public final class Views {
	private static final double RANGE = 64.0D;

	public enum View { NEUTRAL, MINE, HOSTILE }

	public record Message(Map<Integer, View> views) implements CustomPacketPayload {
		public static final Type<Message> TYPE = new Type<>(AncientWarfareNpc.id("views"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Message> CODEC = StreamCodec.ofMember(Message::write, Message::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeMap(views, FriendlyByteBuf::writeVarInt, FriendlyByteBuf::writeEnum);
		}

		static Message read(RegistryFriendlyByteBuf buf) {
			return new Message(buf.readMap(FriendlyByteBuf::readVarInt, b -> b.readEnum(View.class)));
		}
	}

	private static final Map<ServerPlayer, Map<Integer, View>> SENT = new WeakHashMap<>();
	/** On the client. */
	private static volatile Map<Integer, View> known = Map.of();

	private Views() {}

	public static void show(Message message) {
		known = message.views;
	}

	public static View of(Entity npc) {
		return known.getOrDefault(npc.getId(), View.NEUTRAL);
	}

	private static View view(Npc npc, Player player) {
		return npc instanceof HiredNpc hired && hired.mayCommand(player) ? View.MINE : npc.isEnemy(player) ? View.HOSTILE : View.NEUTRAL;
	}

	/** Once a second for each player; nothing is sent while nothing changes. */
	public static void tell(ServerPlayer player) {
		Map<Integer, View> now = new HashMap<>();
		for (Npc npc : player.level().getEntitiesOfClass(Npc.class, player.getBoundingBox().inflate(RANGE))) {
			View view = view(npc, player);
			if (view != View.NEUTRAL) {
				now.put(npc.getId(), view);
			}
		}
		if (!now.equals(SENT.getOrDefault(player, Map.of()))) {
			SENT.put(player, now);
			AWNpcNetwork.send(player, new Message(now));
		}
	}
}
