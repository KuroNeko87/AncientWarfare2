package net.shadowmage.ancientwarfare.npc.network;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.npc.item.OrderItem;
import net.shadowmage.ancientwarfare.npc.menu.NpcMenu;
import net.shadowmage.ancientwarfare.npc.town.TownHallMenu;
import net.shadowmage.ancientwarfare.npc.trade.TradeMenu;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Packets about NPCs. A request counts only for the menu the player has open or the item in the hand; the menu or item checks the rest. */
public final class AWNpcNetwork {
	private static final String VERSION = "2";
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(AncientWarfareNpc.MOD_ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	private AWNpcNetwork() {}

	public static void register() {
		CHANNEL.registerMessage(0, OffersMessage.class, OffersMessage::write, OffersMessage::read, OffersMessage::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(1, Trade.class, Trade::write, Trade::read, Trade::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(2, SetOffers.class, SetOffers::write, SetOffers::read, SetOffers::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(3, LoadList.class, LoadList::write, LoadList::read, LoadList::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(4, SaveList.class, SaveList::write, SaveList::read, SaveList::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(5, NpcRequest.class, NpcRequest::write, NpcRequest::read, NpcRequest::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(6, TownHallRequest.class, TownHallRequest::write, TownHallRequest::read, TownHallRequest::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(7, TownHallMessage.class, TownHallMessage::write, TownHallMessage::read, TownHallMessage::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(8, TurnBaton.class, TurnBaton::write, TurnBaton::read, TurnBaton::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(9, ChangeOrder.class, ChangeOrder::write, ChangeOrder::read, ChangeOrder::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(10, Views.Message.class, Views.Message::write, Views.Message::read, (m, context) -> onClient(context, () -> () -> Views.show(m)), Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	private static <T extends AbstractContainerMenu> void inMenu(Supplier<NetworkEvent.Context> context, int containerId, Class<T> type, BiConsumer<T, ServerPlayer> action) {
		withPlayer(context, player -> {
			if (player.containerMenu.containerId == containerId && type.isInstance(player.containerMenu)) {
				action.accept(type.cast(player.containerMenu), player);
			}
		});
	}

	private static void withPlayer(Supplier<NetworkEvent.Context> context, Consumer<ServerPlayer> action) {
		ServerPlayer player = context.get().getSender();
		context.get().enqueueWork(() -> {
			if (player != null && player.isAlive() && !player.isSpectator()) {
				action.accept(player);
			}
		});
		context.get().setPacketHandled(true);
	}

	private static void onClient(Supplier<NetworkEvent.Context> context, Supplier<Runnable> what) {
		context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, what));
		context.get().setPacketHandled(true);
	}

	public static void send(ServerPlayer player, Object message) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
	}

	/** @param lists names of all lists for the editor; empty if they were sent before or are of no use */
	public record OffersMessage(int containerId, CompoundTag offers, List<String> lists) {
		void write(FriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeNbt(offers);
			buf.writeCollection(lists, FriendlyByteBuf::writeUtf);
		}

		static OffersMessage read(FriendlyByteBuf buf) {return new OffersMessage(buf.readVarInt(), buf.readNbt(), buf.readList(FriendlyByteBuf::readUtf));}

		void handle(Supplier<NetworkEvent.Context> context) {
			context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> OnClient.show(this)));
			context.get().setPacketHandled(true);
		}
	}

	private static final class OnClient {
		private static void show(OffersMessage message) {
			if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof TradeMenu menu && menu.containerId == message.containerId && message.offers != null) {
				menu.show(message.offers, message.lists);
			}
		}
	}

	public record Trade(int containerId, int index, boolean repeat) {
		void write(FriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeVarInt(index);
			buf.writeBoolean(repeat);
		}

		static Trade read(FriendlyByteBuf buf) {return new Trade(buf.readVarInt(), buf.readVarInt(), buf.readBoolean());}

		void handle(Supplier<NetworkEvent.Context> context) {
			inMenu(context, containerId, TradeMenu.class, (menu, player) -> menu.trade(player, index, repeat));
		}
	}

	public record SetOffers(int containerId, CompoundTag offers) {
		void write(FriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeNbt(offers);
		}

		static SetOffers read(FriendlyByteBuf buf) {return new SetOffers(buf.readVarInt(), buf.readNbt());}

		void handle(Supplier<NetworkEvent.Context> context) {
			inMenu(context, containerId, TradeMenu.class, (menu, player) -> menu.setOffers(player, offers == null ? new CompoundTag() : offers));
		}
	}

	public record LoadList(int containerId, ResourceLocation list) {
		void write(FriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeResourceLocation(list);
		}

		static LoadList read(FriendlyByteBuf buf) {return new LoadList(buf.readVarInt(), buf.readResourceLocation());}

		void handle(Supplier<NetworkEvent.Context> context) {
			inMenu(context, containerId, TradeMenu.class, (menu, player) -> menu.loadList(player, list));
		}
	}

	public record SaveList(int containerId, String name, boolean factionOnly) {
		void write(FriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeUtf(name, 48);
			buf.writeBoolean(factionOnly);
		}

		static SaveList read(FriendlyByteBuf buf) {return new SaveList(buf.readVarInt(), buf.readUtf(48), buf.readBoolean());}

		void handle(Supplier<NetworkEvent.Context> context) {
			inMenu(context, containerId, TradeMenu.class, (menu, player) -> menu.saveList(player, name, factionOnly));
		}
	}

	/** A button in the window of an NPC. */
	public record NpcRequest(int containerId, NpcMenu.Request what, String text) {
		void write(FriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeEnum(what);
			buf.writeUtf(text, 256);
		}

		static NpcRequest read(FriendlyByteBuf buf) {return new NpcRequest(buf.readVarInt(), buf.readEnum(NpcMenu.Request.class), buf.readUtf(256));}

		void handle(Supplier<NetworkEvent.Context> context) {
			inMenu(context, containerId, NpcMenu.class, (menu, player) -> menu.request(player, what, text));
		}
	}

	public record TownHallRequest(int containerId, TownHallMenu.Request what, String text) {
		void write(FriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeEnum(what);
			buf.writeUtf(text, 256);
		}

		static TownHallRequest read(FriendlyByteBuf buf) {return new TownHallRequest(buf.readVarInt(), buf.readEnum(TownHallMenu.Request.class), buf.readUtf(256));}

		void handle(Supplier<NetworkEvent.Context> context) {
			inMenu(context, containerId, TownHallMenu.class, (menu, player) -> menu.request(player, what, text));
		}
	}

	public record TownHallMessage(int containerId, ListTag dead, String name) {
		void write(FriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			CompoundTag tag = new CompoundTag();
			tag.put("dead", dead);
			buf.writeNbt(tag);
			buf.writeUtf(name);
		}

		static TownHallMessage read(FriendlyByteBuf buf) {
			int id = buf.readVarInt();
			CompoundTag tag = buf.readNbt();
			return new TownHallMessage(id, tag == null ? new ListTag() : tag.getList("dead", Tag.TAG_COMPOUND), buf.readUtf());
		}

		void handle(Supplier<NetworkEvent.Context> context) {
			onClient(context, () -> () -> {
				if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu instanceof TownHallMenu menu && menu.containerId == containerId) {
					menu.show(dead, name);
				}
			});
		}
	}

	/** The mouse wheel was turned while sneaking with a baton. */
	public record TurnBaton(boolean forward) {
		void write(FriendlyByteBuf buf) {buf.writeBoolean(forward);}

		static TurnBaton read(FriendlyByteBuf buf) {return new TurnBaton(buf.readBoolean());}

		void handle(Supplier<NetworkEvent.Context> context) {
			withPlayer(context, player -> {
				if (player.getMainHandItem().getItem() instanceof CommandBatonItem) {
					CommandBatonItem.turn(player, player.getMainHandItem(), forward ? 1 : -1);
				}
			});
		}
	}

	public record ChangeOrder(InteractionHand hand, OrderItem.Change change, int index) {
		void write(FriendlyByteBuf buf) {
			buf.writeEnum(hand);
			buf.writeEnum(change);
			buf.writeVarInt(index);
		}

		static ChangeOrder read(FriendlyByteBuf buf) {return new ChangeOrder(buf.readEnum(InteractionHand.class), buf.readEnum(OrderItem.Change.class), buf.readVarInt());}

		void handle(Supplier<NetworkEvent.Context> context) {
			withPlayer(context, player -> {
				if (player.getItemInHand(hand).getItem() instanceof OrderItem order) {
					order.change(player.getItemInHand(hand), change, index);
				}
			});
		}
	}
}
