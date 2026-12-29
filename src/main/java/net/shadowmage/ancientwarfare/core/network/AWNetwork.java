package net.shadowmage.ancientwarfare.core.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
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
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(AncientWarfareCore.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);

	private AWNetwork() {}

	public static void register() {
		CHANNEL.registerMessage(0, Goals.class, Goals::write, Goals::read, Goals::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(1, Entry.class, Entry::write, Entry::read, Entry::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(2, ChangeQueue.class, ChangeQueue::write, ChangeQueue::read, ChangeQueue::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(3, TransferRecipe.class, TransferRecipe::write, TransferRecipe::read, TransferRecipe::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(4, WeaponSwing.class, WeaponSwing::write, WeaponSwing::read, WeaponSwing::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	public static void sendGoals(ServerPlayer player, Collection<ResearchGoal> goals) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Goals(List.copyOf(goals)));
	}

	public static void sendEntry(ServerPlayer player, UUID researcher, ResearchEntry entry) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Entry(researcher, entry));
	}

	public record Goals(List<ResearchGoal> goals) {
		void write(FriendlyByteBuf buf) {buf.writeCollection(goals, (b, g) -> g.write(b));}

		static Goals read(FriendlyByteBuf buf) {return new Goals(buf.readList(ResearchGoal::read));}

		void handle(Supplier<NetworkEvent.Context> context) {
			context.get().enqueueWork(() -> ClientResearch.setGoals(goals));
			context.get().setPacketHandled(true);
		}
	}

	public record Entry(UUID researcher, ResearchEntry entry) {
		void write(FriendlyByteBuf buf) {
			buf.writeUUID(researcher);
			entry.write(buf);
		}

		static Entry read(FriendlyByteBuf buf) {return new Entry(buf.readUUID(), ResearchEntry.read(buf));}

		void handle(Supplier<NetworkEvent.Context> context) {
			context.get().enqueueWork(() -> ClientResearch.setEntry(researcher, entry));
			context.get().setPacketHandled(true);
		}
	}

	public record ChangeQueue(int containerId, ResourceLocation goal, boolean add) {
		void write(FriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeResourceLocation(goal);
			buf.writeBoolean(add);
		}

		static ChangeQueue read(FriendlyByteBuf buf) {return new ChangeQueue(buf.readVarInt(), buf.readResourceLocation(), buf.readBoolean());}

		void handle(Supplier<NetworkEvent.Context> context) {
			ServerPlayer player = context.get().getSender();
			context.get().enqueueWork(() -> {
				if (player != null && player.containerMenu.containerId == containerId && player.containerMenu instanceof ResearchStationMenu menu) {
					menu.changeQueue(player, goal, add);
				}
			});
			context.get().setPacketHandled(true);
		}
	}

	public record TransferRecipe(int containerId, ResourceLocation recipe) {
		void write(FriendlyByteBuf buf) {
			buf.writeVarInt(containerId);
			buf.writeResourceLocation(recipe);
		}

		static TransferRecipe read(FriendlyByteBuf buf) {return new TransferRecipe(buf.readVarInt(), buf.readResourceLocation());}

		void handle(Supplier<NetworkEvent.Context> context) {
			ServerPlayer player = context.get().getSender();
			context.get().enqueueWork(() -> {
				if (player != null && player.containerMenu.containerId == containerId && player.containerMenu instanceof EngineeringStationMenu menu) {
					menu.transferRecipe(player, recipe);
				}
			});
			context.get().setPacketHandled(true);
		}
	}
}
