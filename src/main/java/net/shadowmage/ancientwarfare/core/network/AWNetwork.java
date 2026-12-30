package net.shadowmage.ancientwarfare.core.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;
import net.shadowmage.ancientwarfare.core.menu.ResearchStationMenu;
import net.shadowmage.ancientwarfare.core.research.ClientResearch;
import net.shadowmage.ancientwarfare.core.research.ResearchEntry;
import net.shadowmage.ancientwarfare.core.research.ResearchGoal;
import net.shadowmage.ancientwarfare.npc.combat.WeaponSwing;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Every packet Core sends. Requests from clients carry only IDs; the server works everything else out itself. */
public final class AWNetwork {
	private static final String VERSION = "2";

	private AWNetwork() {}

	public static void register(RegisterPayloadHandlersEvent event) {
		PayloadRegistrar registrar = event.registrar(VERSION);
		registrar.playToClient(Goals.TYPE, Goals.CODEC, Goals::handle);
		registrar.playToClient(Entry.TYPE, Entry.CODEC, Entry::handle);
		registrar.playToServer(ChangeQueue.TYPE, ChangeQueue.CODEC, ChangeQueue::handle);
		registrar.playToServer(TransferRecipe.TYPE, TransferRecipe.CODEC, TransferRecipe::handle);
		registrar.playToClient(WeaponSwing.TYPE, WeaponSwing.CODEC, WeaponSwing::handle);
	}

	public static void sendGoals(ServerPlayer player, Collection<ResearchGoal> goals) {
		PacketDistributor.sendToPlayer(player, new Goals(List.copyOf(goals)));
	}

	public static void sendEntry(ServerPlayer player, UUID researcher, ResearchEntry entry) {
		PacketDistributor.sendToPlayer(player, new Entry(researcher, entry));
	}

	public record Goals(List<ResearchGoal> goals) implements CustomPacketPayload {
		public static final Type<Goals> TYPE = new Type<>(AncientWarfareCore.id("goals"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Goals> CODEC = StreamCodec.ofMember(Goals::write, Goals::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {buf.writeCollection(goals, (b, g) -> g.write(buf));}

		static Goals read(RegistryFriendlyByteBuf buf) {return new Goals(buf.readList(b -> ResearchGoal.read(buf)));}

		void handle(IPayloadContext context) {
			ClientResearch.setGoals(goals);
		}
	}

	public record Entry(UUID researcher, ResearchEntry entry) implements CustomPacketPayload {
		public static final Type<Entry> TYPE = new Type<>(AncientWarfareCore.id("entry"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.ofMember(Entry::write, Entry::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeUUID(researcher);
			entry.write(buf);
		}

		static Entry read(RegistryFriendlyByteBuf buf) {return new Entry(buf.readUUID(), ResearchEntry.read(buf));}

		void handle(IPayloadContext context) {
			ClientResearch.setEntry(researcher, entry);
		}
	}

	public record ChangeQueue(int containerId, ResourceLocation goal, boolean add) implements CustomPacketPayload {
		public static final Type<ChangeQueue> TYPE = new Type<>(AncientWarfareCore.id("change_queue"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ChangeQueue> CODEC = StreamCodec.ofMember(ChangeQueue::write, ChangeQueue::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeResourceLocation(goal);
			buf.writeBoolean(add);
		}

		static ChangeQueue read(RegistryFriendlyByteBuf buf) {return new ChangeQueue(buf.readVarInt(), buf.readResourceLocation(), buf.readBoolean());}

		void handle(IPayloadContext context) {
			ServerPlayer player = (ServerPlayer) context.player();
			if (player.containerMenu.containerId == containerId && player.containerMenu instanceof ResearchStationMenu menu) {
				menu.changeQueue(player, goal, add);
			}
		}
	}

	public record TransferRecipe(int containerId, ResourceLocation recipe) implements CustomPacketPayload {
		public static final Type<TransferRecipe> TYPE = new Type<>(AncientWarfareCore.id("transfer_recipe"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TransferRecipe> CODEC = StreamCodec.ofMember(TransferRecipe::write, TransferRecipe::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeResourceLocation(recipe);
		}

		static TransferRecipe read(RegistryFriendlyByteBuf buf) {return new TransferRecipe(buf.readVarInt(), buf.readResourceLocation());}

		void handle(IPayloadContext context) {
			ServerPlayer player = (ServerPlayer) context.player();
			if (player.containerMenu.containerId == containerId && player.containerMenu instanceof EngineeringStationMenu menu) {
				menu.transferRecipe(player, recipe);
			}
		}
	}
}
