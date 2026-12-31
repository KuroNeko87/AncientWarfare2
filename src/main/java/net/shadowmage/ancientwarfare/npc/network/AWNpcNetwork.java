package net.shadowmage.ancientwarfare.npc.network;

import net.shadowmage.ancientwarfare.npc.entity.Songs;
import net.shadowmage.ancientwarfare.npc.item.NpcComponents;
import net.shadowmage.ancientwarfare.npc.item.Shop;
import net.shadowmage.ancientwarfare.npc.item.Route;
import net.shadowmage.ancientwarfare.npc.menu.OrderMenu;
import net.minecraft.network.codec.ByteBufCodecs;
import java.util.UUID;
import java.util.Optional;
import java.util.Map;
import net.shadowmage.ancientwarfare.npc.client.NpcScreens;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.npc.item.OrderItem;
import net.shadowmage.ancientwarfare.npc.menu.NpcMenu;
import net.shadowmage.ancientwarfare.npc.town.TownHallMenu;
import net.shadowmage.ancientwarfare.npc.trade.TradeMenu;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Packets about NPCs. A request counts only for the menu the player has open or the item in the hand; the menu or item checks the rest. */
public final class AWNpcNetwork {
	private static final String VERSION = "5";

	private AWNpcNetwork() {}

	public static void register(RegisterPayloadHandlersEvent event) {
		PayloadRegistrar registrar = event.registrar(VERSION);
		registrar.playToClient(OffersMessage.TYPE, OffersMessage.CODEC, OffersMessage::handle);
		registrar.playToServer(Trade.TYPE, Trade.CODEC, Trade::handle);
		registrar.playToServer(SetOffers.TYPE, SetOffers.CODEC, SetOffers::handle);
		registrar.playToServer(LoadList.TYPE, LoadList.CODEC, LoadList::handle);
		registrar.playToServer(SaveList.TYPE, SaveList.CODEC, SaveList::handle);
		registrar.playToServer(NpcRequest.TYPE, NpcRequest.CODEC, NpcRequest::handle);
		registrar.playToServer(TownHallRequest.TYPE, TownHallRequest.CODEC, TownHallRequest::handle);
		registrar.playToClient(TownHallMessage.TYPE, TownHallMessage.CODEC, TownHallMessage::handle);
		registrar.playToServer(TurnBaton.TYPE, TurnBaton.CODEC, TurnBaton::handle);
		registrar.playToClient(ShowGroup.TYPE, ShowGroup.CODEC, ShowGroup::handle);
		registrar.playToServer(LeaveGroup.TYPE, LeaveGroup.CODEC, LeaveGroup::handle);
		registrar.playToServer(ChangeOrder.TYPE, ChangeOrder.CODEC, ChangeOrder::handle);
		registrar.playToClient(ShowSongs.TYPE, ShowSongs.CODEC, ShowSongs::handle);
		registrar.playToServer(SetSongs.TYPE, SetSongs.CODEC, SetSongs::handle);
		registrar.playToServer(WriteOrder.TYPE, WriteOrder.CODEC, WriteOrder::handle);
		registrar.playToClient(Views.Message.TYPE, Views.Message.CODEC, (m, context) -> Views.show(m));
	}

	private static <T extends AbstractContainerMenu> void inMenu(IPayloadContext context, int containerId, Class<T> type, BiConsumer<T, ServerPlayer> action) {
		withPlayer(context, player -> {
			if (player.containerMenu.containerId == containerId && type.isInstance(player.containerMenu)) {
				action.accept(type.cast(player.containerMenu), player);
			}
		});
	}

	private static void withPlayer(IPayloadContext context, Consumer<ServerPlayer> action) {
		ServerPlayer player = (ServerPlayer) context.player();
		if (player.isAlive() && !player.isSpectator()) {
			action.accept(player);
		}
	}

	public static void send(ServerPlayer player, CustomPacketPayload message) {
		PacketDistributor.sendToPlayer(player, message);
	}

	/** @param lists names of all lists for the editor; empty if they were sent before or are of no use */
	public record OffersMessage(int containerId, CompoundTag offers, List<String> lists) implements CustomPacketPayload {
		public static final Type<OffersMessage> TYPE = new Type<>(AncientWarfareNpc.id("offers_message"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OffersMessage> CODEC = StreamCodec.ofMember(OffersMessage::write, OffersMessage::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeNbt(offers);
			buf.writeCollection(lists, FriendlyByteBuf::writeUtf);
		}

		static OffersMessage read(RegistryFriendlyByteBuf buf) {return new OffersMessage(buf.readVarInt(), buf.readNbt(), buf.readList(FriendlyByteBuf::readUtf));}

		void handle(IPayloadContext context) {
			OnClient.show(this);
		}
	}

	private static final class OnClient {
		private static void show(ShowSongs message) {
			NpcScreens.songs(message.containerId, message.songs == null ? new CompoundTag() : message.songs);
		}

		private static void show(ShowGroup message) {
			NpcScreens.group(message.hand, message.places);
		}

		private static void show(OffersMessage message) {
			if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof TradeMenu menu && menu.containerId == message.containerId && message.offers != null) {
				menu.show(message.offers, message.lists);
			}
		}
	}

	public record Trade(int containerId, int index, boolean repeat) implements CustomPacketPayload {
		public static final Type<Trade> TYPE = new Type<>(AncientWarfareNpc.id("trade"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Trade> CODEC = StreamCodec.ofMember(Trade::write, Trade::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeVarInt(index);
			buf.writeBoolean(repeat);
		}

		static Trade read(RegistryFriendlyByteBuf buf) {return new Trade(buf.readVarInt(), buf.readVarInt(), buf.readBoolean());}

		void handle(IPayloadContext context) {
			inMenu(context, containerId, TradeMenu.class, (menu, player) -> menu.trade(player, index, repeat));
		}
	}

	public record SetOffers(int containerId, CompoundTag offers) implements CustomPacketPayload {
		public static final Type<SetOffers> TYPE = new Type<>(AncientWarfareNpc.id("set_offers"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SetOffers> CODEC = StreamCodec.ofMember(SetOffers::write, SetOffers::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeNbt(offers);
		}

		static SetOffers read(RegistryFriendlyByteBuf buf) {return new SetOffers(buf.readVarInt(), buf.readNbt());}

		void handle(IPayloadContext context) {
			inMenu(context, containerId, TradeMenu.class, (menu, player) -> menu.setOffers(player, offers == null ? new CompoundTag() : offers));
		}
	}

	public record LoadList(int containerId, ResourceLocation list) implements CustomPacketPayload {
		public static final Type<LoadList> TYPE = new Type<>(AncientWarfareNpc.id("load_list"));
		public static final StreamCodec<RegistryFriendlyByteBuf, LoadList> CODEC = StreamCodec.ofMember(LoadList::write, LoadList::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeResourceLocation(list);
		}

		static LoadList read(RegistryFriendlyByteBuf buf) {return new LoadList(buf.readVarInt(), buf.readResourceLocation());}

		void handle(IPayloadContext context) {
			inMenu(context, containerId, TradeMenu.class, (menu, player) -> menu.loadList(player, list));
		}
	}

	public record SaveList(int containerId, String name, boolean factionOnly) implements CustomPacketPayload {
		public static final Type<SaveList> TYPE = new Type<>(AncientWarfareNpc.id("save_list"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SaveList> CODEC = StreamCodec.ofMember(SaveList::write, SaveList::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeUtf(name, 48);
			buf.writeBoolean(factionOnly);
		}

		static SaveList read(RegistryFriendlyByteBuf buf) {return new SaveList(buf.readVarInt(), buf.readUtf(48), buf.readBoolean());}

		void handle(IPayloadContext context) {
			inMenu(context, containerId, TradeMenu.class, (menu, player) -> menu.saveList(player, name, factionOnly));
		}
	}

	/** A button in the window of an NPC. */
	public record NpcRequest(int containerId, NpcMenu.Request what, String text) implements CustomPacketPayload {
		public static final Type<NpcRequest> TYPE = new Type<>(AncientWarfareNpc.id("npc_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, NpcRequest> CODEC = StreamCodec.ofMember(NpcRequest::write, NpcRequest::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeEnum(what);
			buf.writeUtf(text, 256);
		}

		static NpcRequest read(RegistryFriendlyByteBuf buf) {return new NpcRequest(buf.readVarInt(), buf.readEnum(NpcMenu.Request.class), buf.readUtf(256));}

		void handle(IPayloadContext context) {
			inMenu(context, containerId, NpcMenu.class, (menu, player) -> menu.request(player, what, text));
		}
	}

	public record TownHallRequest(int containerId, TownHallMenu.Request what, String text) implements CustomPacketPayload {
		public static final Type<TownHallRequest> TYPE = new Type<>(AncientWarfareNpc.id("town_hall_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TownHallRequest> CODEC = StreamCodec.ofMember(TownHallRequest::write, TownHallRequest::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeEnum(what);
			buf.writeUtf(text, 256);
		}

		static TownHallRequest read(RegistryFriendlyByteBuf buf) {return new TownHallRequest(buf.readVarInt(), buf.readEnum(TownHallMenu.Request.class), buf.readUtf(256));}

		void handle(IPayloadContext context) {
			inMenu(context, containerId, TownHallMenu.class, (menu, player) -> menu.request(player, what, text));
		}
	}

	public record TownHallMessage(int containerId, ListTag dead, String name) implements CustomPacketPayload {
		public static final Type<TownHallMessage> TYPE = new Type<>(AncientWarfareNpc.id("town_hall_message"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TownHallMessage> CODEC = StreamCodec.ofMember(TownHallMessage::write, TownHallMessage::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			CompoundTag tag = new CompoundTag();
			tag.put("dead", dead);
			buf.writeNbt(tag);
			buf.writeUtf(name);
		}

		static TownHallMessage read(RegistryFriendlyByteBuf buf) {
			int id = buf.readVarInt();
			CompoundTag tag = buf.readNbt();
			return new TownHallMessage(id, tag == null ? new ListTag() : tag.getList("dead", Tag.TAG_COMPOUND), buf.readUtf());
		}

		void handle(IPayloadContext context) {
			if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof TownHallMenu menu && menu.containerId == containerId) {
				menu.show(dead, name);
			}
		}
	}

	/** The mouse wheel was turned while sneaking with a baton. */
	public record TurnBaton(boolean forward) implements CustomPacketPayload {
		public static final Type<TurnBaton> TYPE = new Type<>(AncientWarfareNpc.id("turn_baton"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TurnBaton> CODEC = StreamCodec.ofMember(TurnBaton::write, TurnBaton::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {buf.writeBoolean(forward);}

		static TurnBaton read(RegistryFriendlyByteBuf buf) {return new TurnBaton(buf.readBoolean());}

		void handle(IPayloadContext context) {
			withPlayer(context, player -> {
				if (player.getMainHandItem().getItem() instanceof CommandBatonItem) {
					CommandBatonItem.turn(player, player.getMainHandItem(), forward ? 1 : -1);
				}
			});
		}
	}

	/** Opens the list of a baton's group. */
	public record ShowGroup(InteractionHand hand, Map<UUID, CommandBatonItem.Whereabouts> places) implements CustomPacketPayload {
		public static final Type<ShowGroup> TYPE = new Type<>(AncientWarfareNpc.id("show_group"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ShowGroup> CODEC = StreamCodec.ofMember(ShowGroup::write, ShowGroup::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeEnum(hand);
			buf.writeMap(places, (b, id) -> b.writeUUID(id), FriendlyByteBuf::writeEnum);
		}

		static ShowGroup read(RegistryFriendlyByteBuf buf) {return new ShowGroup(buf.readEnum(InteractionHand.class), buf.readMap(b -> b.readUUID(), b -> b.readEnum(CommandBatonItem.Whereabouts.class)));}

		void handle(IPayloadContext context) {
			OnClient.show(this);
		}
	}

	/** Somebody is struck off the baton's list, or everybody. */
	public record LeaveGroup(InteractionHand hand, Optional<UUID> person) implements CustomPacketPayload {
		public static final Type<LeaveGroup> TYPE = new Type<>(AncientWarfareNpc.id("leave_group"));
		public static final StreamCodec<RegistryFriendlyByteBuf, LeaveGroup> CODEC = StreamCodec.ofMember(LeaveGroup::write, LeaveGroup::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeEnum(hand);
			buf.writeOptional(person, (b, id) -> b.writeUUID(id));
		}

		static LeaveGroup read(RegistryFriendlyByteBuf buf) {return new LeaveGroup(buf.readEnum(InteractionHand.class), buf.readOptional(b -> b.readUUID()));}

		void handle(IPayloadContext context) {
			withPlayer(context, player -> {
				if (player.getItemInHand(hand).getItem() instanceof CommandBatonItem) {
					CommandBatonItem.leave(player.getItemInHand(hand), person);
				}
			});
		}
	}

	/** Opens the list of a bard. */
	public record ShowSongs(int containerId, CompoundTag songs) implements CustomPacketPayload {
		public static final Type<ShowSongs> TYPE = new Type<>(AncientWarfareNpc.id("show_songs"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ShowSongs> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ShowSongs::containerId, ByteBufCodecs.COMPOUND_TAG, ShowSongs::songs, ShowSongs::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			OnClient.show(this);
		}
	}

	public record SetSongs(int containerId, CompoundTag songs) implements CustomPacketPayload {
		public static final Type<SetSongs> TYPE = new Type<>(AncientWarfareNpc.id("set_songs"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SetSongs> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SetSongs::containerId, ByteBufCodecs.COMPOUND_TAG, SetSongs::songs, SetSongs::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			inMenu(context, containerId, NpcMenu.class, (menu, player) -> menu.setSongs(player, Songs.read(songs)));
		}
	}

	/** What stands on a routing or trade order now. One of the two. */
	public record WriteOrder(int containerId, Optional<Route> route, Optional<Shop> shop) implements CustomPacketPayload {
		public static final Type<WriteOrder> TYPE = new Type<>(AncientWarfareNpc.id("write_order"));
		public static final StreamCodec<RegistryFriendlyByteBuf, WriteOrder> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, WriteOrder::containerId, ByteBufCodecs.optional(ByteBufCodecs.fromCodecWithRegistries(Route.CODEC)), WriteOrder::route,
				ByteBufCodecs.optional(ByteBufCodecs.fromCodecWithRegistries(Shop.CODEC)), WriteOrder::shop, WriteOrder::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			inMenu(context, containerId, OrderMenu.class, (menu, player) -> {
				route.ifPresent(r -> menu.write(NpcComponents.ROUTE.get(), Route.CODEC, r));
				shop.ifPresent(s -> menu.write(NpcComponents.SHOP.get(), Shop.CODEC, s));
			});
		}
	}

	public record ChangeOrder(InteractionHand hand, OrderItem.Change change, int index) implements CustomPacketPayload {
		public static final Type<ChangeOrder> TYPE = new Type<>(AncientWarfareNpc.id("change_order"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ChangeOrder> CODEC = StreamCodec.ofMember(ChangeOrder::write, ChangeOrder::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeEnum(hand);
			buf.writeEnum(change);
			buf.writeVarInt(index);
		}

		static ChangeOrder read(RegistryFriendlyByteBuf buf) {return new ChangeOrder(buf.readEnum(InteractionHand.class), buf.readEnum(OrderItem.Change.class), buf.readVarInt());}

		void handle(IPayloadContext context) {
			withPlayer(context, player -> {
				if (player.getItemInHand(hand).getItem() instanceof OrderItem order) {
					order.change(player.getItemInHand(hand), change, index);
				}
			});
		}
	}
}
