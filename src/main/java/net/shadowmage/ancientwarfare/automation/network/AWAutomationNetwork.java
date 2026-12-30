package net.shadowmage.ancientwarfare.automation.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteMenu;

/** Packets about work sites. A request counts only for the window the player has open; the window checks the rest. */
public final class AWAutomationNetwork {
	private AWAutomationNetwork() {}

	public static void register(RegisterPayloadHandlersEvent event) {
		event.registrar("1").playToServer(SiteRequest.TYPE, SiteRequest.CODEC, SiteRequest::handle);
	}

	public record SiteRequest(int containerId, WorkSiteMenu.Request what, int number) implements CustomPacketPayload {
		public static final Type<SiteRequest> TYPE = new Type<>(AncientWarfareAutomation.id("site_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SiteRequest> CODEC = StreamCodec.ofMember(SiteRequest::write, SiteRequest::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeEnum(what);
			buf.writeVarInt(number);
		}

		static SiteRequest read(RegistryFriendlyByteBuf buf) {return new SiteRequest(buf.readVarInt(), buf.readEnum(WorkSiteMenu.Request.class), buf.readVarInt());}

		void handle(IPayloadContext context) {
			if (context.player() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator() && player.containerMenu instanceof WorkSiteMenu menu && menu.containerId == containerId) {
				menu.request(player, what, number);
			}
		}
	}
}
