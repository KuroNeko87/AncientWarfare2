package net.shadowmage.ancientwarfare.automation.network;

import net.shadowmage.ancientwarfare.automation.mail.MailboxMenu;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.minecraft.network.codec.ByteBufCodecs;
import net.shadowmage.ancientwarfare.automation.warehouse.StockMenu;
import net.shadowmage.ancientwarfare.automation.warehouse.FilteredMenu;
import net.shadowmage.ancientwarfare.automation.warehouse.Filter;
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
		event.registrar("1").playToServer(SiteRequest.TYPE, SiteRequest.CODEC, SiteRequest::handle)
				.playToServer(FilterRequest.TYPE, FilterRequest.CODEC, FilterRequest::handle).playToServer(StockClick.TYPE, StockClick.CODEC, StockClick::handle)
				.playToServer(MailRequest.TYPE, MailRequest.CODEC, MailRequest::handle).playToClient(MailNames.TYPE, MailNames.CODEC, MailNames::handle)
				.playToClient(Filters.TYPE, Filters.CODEC, Filters::handle).playToClient(StockChange.TYPE, StockChange.CODEC, StockChange::handle);
	}

	@Nullable
	private static <M extends AbstractContainerMenu> M open(IPayloadContext context, Class<M> type, int id) {
		return context.player().isAlive() && !context.player().isSpectator() && type.isInstance(context.player().containerMenu) && context.player().containerMenu.containerId == id ? type.cast(context.player().containerMenu) : null;
	}

	/** A button in the window of a mailbox. */
	public record MailRequest(int containerId, MailboxMenu.Request what, int number, String text) implements CustomPacketPayload {
		public static final Type<MailRequest> TYPE = new Type<>(AncientWarfareAutomation.id("mail_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, MailRequest> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MailRequest::containerId, NeoForgeStreamCodecs.enumCodec(MailboxMenu.Request.class), MailRequest::what,
				ByteBufCodecs.VAR_INT, MailRequest::number, ByteBufCodecs.stringUtf8(256), MailRequest::text, MailRequest::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			MailboxMenu menu = open(context, MailboxMenu.class, containerId);
			if (menu != null) {
				menu.request(what, number, text);
			}
		}
	}

	public record MailNames(int containerId, MailboxMenu.Names names) implements CustomPacketPayload {
		public static final Type<MailNames> TYPE = new Type<>(AncientWarfareAutomation.id("mail_names"));
		public static final StreamCodec<RegistryFriendlyByteBuf, MailNames> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MailNames::containerId, StreamCodec.composite(ByteBufCodecs.STRING_UTF8, MailboxMenu.Names::name,
				ByteBufCodecs.STRING_UTF8, MailboxMenu.Names::target, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), MailboxMenu.Names::all, MailboxMenu.Names::new), MailNames::names, MailNames::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			if (context.player().containerMenu instanceof MailboxMenu menu && menu.containerId == containerId) {
				menu.show(names);
			}
		}
	}

	/** Changes a line in the list of filters. */
	public record FilterRequest(int containerId, FilteredMenu.Request what, int line, int number) implements CustomPacketPayload {
		public static final Type<FilterRequest> TYPE = new Type<>(AncientWarfareAutomation.id("filter_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, FilterRequest> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, FilterRequest::containerId,
				NeoForgeStreamCodecs.enumCodec(FilteredMenu.Request.class), FilterRequest::what, ByteBufCodecs.VAR_INT, FilterRequest::line, ByteBufCodecs.VAR_INT, FilterRequest::number, FilterRequest::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			FilteredMenu menu = open(context, FilteredMenu.class, containerId);
			if (menu != null) {
				menu.change(what, line, number);
			}
		}
	}

	/** A click on a thing in a warehouse, by the number the server gave it, or -1 beside all of them. */
	public record StockClick(int containerId, int thing, boolean shift, boolean right) implements CustomPacketPayload {
		public static final Type<StockClick> TYPE = new Type<>(AncientWarfareAutomation.id("stock_click"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StockClick> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, StockClick::containerId, ByteBufCodecs.VAR_INT, StockClick::thing,
				ByteBufCodecs.BOOL, StockClick::shift, ByteBufCodecs.BOOL, StockClick::right, StockClick::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			StockMenu menu = open(context, StockMenu.class, containerId);
			if (menu != null) {
				menu.click(thing, shift, right);
			}
		}
	}

	public record Filters(int containerId, List<Filter> filters) implements CustomPacketPayload {
		public static final Type<Filters> TYPE = new Type<>(AncientWarfareAutomation.id("filters"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Filters> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Filters::containerId, Filter.STREAM.apply(ByteBufCodecs.list(16)), Filters::filters, Filters::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			FilteredMenu menu = open(context, FilteredMenu.class, containerId);
			if (menu != null) {
				menu.show(filters);
			}
		}
	}

	/** @param sort twice the kind of order, and one more for backwards; @param entries only what is new or different */
	public record StockChange(int containerId, int stored, int most, int energy, int sort, List<StockMenu.Entry> entries) implements CustomPacketPayload {
		public static final Type<StockChange> TYPE = new Type<>(AncientWarfareAutomation.id("stock_change"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StockChange> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, StockChange::containerId, ByteBufCodecs.VAR_INT, StockChange::stored,
				ByteBufCodecs.VAR_INT, StockChange::most, ByteBufCodecs.VAR_INT, StockChange::energy, ByteBufCodecs.VAR_INT, StockChange::sort, StockMenu.Entry.STREAM.apply(ByteBufCodecs.list()), StockChange::entries, StockChange::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			StockMenu menu = open(context, StockMenu.class, containerId);
			if (menu != null) {
				menu.show(this);
			}
		}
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
