package net.shadowmage.ancientwarfare.npc.network;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.trade.TradeMenu;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Packets about NPCs. A request counts only for the menu the player has open; {@link TradeMenu} checks the rest. */
public final class AWNpcNetwork {
	private static final String VERSION = "1";
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(AncientWarfareNpc.MOD_ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

	private AWNpcNetwork() {}

	public static void register() {
		CHANNEL.registerMessage(0, OffersMessage.class, OffersMessage::write, OffersMessage::read, OffersMessage::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(1, Trade.class, Trade::write, Trade::read, Trade::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(2, SetOffers.class, SetOffers::write, SetOffers::read, SetOffers::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(3, LoadList.class, LoadList::write, LoadList::read, LoadList::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(4, SaveList.class, SaveList::write, SaveList::read, SaveList::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
	}

	public static void send(ServerPlayer player, Object message) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
	}

	private static void inMenu(Supplier<NetworkEvent.Context> context, int containerId, BiConsumer<TradeMenu, ServerPlayer> action) {
		ServerPlayer player = context.get().getSender();
		context.get().enqueueWork(() -> {
			if (player != null && player.containerMenu.containerId == containerId && player.containerMenu instanceof TradeMenu menu) {
				action.accept(menu, player);
			}
		});
		context.get().setPacketHandled(true);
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
			inMenu(context, containerId, (menu, player) -> menu.trade(player, index, repeat));
		}
	}

	public record SetOffers(int containerId, CompoundTag offers) {
		void write(FriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeNbt(offers);
		}

		static SetOffers read(FriendlyByteBuf buf) {return new SetOffers(buf.readVarInt(), buf.readNbt());}

		void handle(Supplier<NetworkEvent.Context> context) {
			inMenu(context, containerId, (menu, player) -> menu.setOffers(player, offers == null ? new CompoundTag() : offers));
		}
	}

	public record LoadList(int containerId, ResourceLocation list) {
		void write(FriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeResourceLocation(list);
		}

		static LoadList read(FriendlyByteBuf buf) {return new LoadList(buf.readVarInt(), buf.readResourceLocation());}

		void handle(Supplier<NetworkEvent.Context> context) {
			inMenu(context, containerId, (menu, player) -> menu.loadList(player, list));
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
			inMenu(context, containerId, (menu, player) -> menu.saveList(player, name, factionOnly));
		}
	}
}
