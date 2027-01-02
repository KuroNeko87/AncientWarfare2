package net.shadowmage.ancientwarfare.vehicle.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.data.DataFolder;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.entity.Vehicle;

import java.util.LinkedHashMap;
import java.util.Map;

/** What vehicles are goes to clients; which keys a driver holds down comes from them. */
public final class AWVehicleNetwork {
	private AWVehicleNetwork() {}

	public static void register(RegisterPayloadHandlersEvent event) {
		event.registrar("1").playToClient(Data.TYPE, Data.CODEC, Data::handle).playToServer(Steer.TYPE, Steer.CODEC, Steer::handle);
	}

	public static void sendData(ServerPlayer player) {
		for (DataFolder<?> folder : Vehicles.FOLDERS) {
			PacketDistributor.sendToPlayer(player, new Data(folder.folder, folder.source()));
		}
	}

	/** One folder of datapack files. */
	public record Data(String folder, Map<ResourceLocation, String> files) implements CustomPacketPayload {
		public static final Type<Data> TYPE = new Type<>(AncientWarfareVehicle.id("data"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Data> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Data::folder,
				ByteBufCodecs.map(LinkedHashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.stringUtf8(65536)), Data::files, Data::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			if (!context.connection().isMemoryConnection()) { // in one's own world the server has filled them
				Vehicles.FOLDERS.stream().filter(f -> f.folder.equals(folder)).forEach(f -> f.receive(files));
			}
		}
	}

	/** -1, 0 or 1 each: ahead, to the right. */
	public record Steer(int ahead, int aside) implements CustomPacketPayload {
		public static final Type<Steer> TYPE = new Type<>(AncientWarfareVehicle.id("steer"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Steer> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Steer::ahead, ByteBufCodecs.VAR_INT, Steer::aside, Steer::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			if (context.player().getVehicle() instanceof Vehicle vehicle) {
				vehicle.steer(context.player(), ahead, aside);
			}
		}
	}
}
