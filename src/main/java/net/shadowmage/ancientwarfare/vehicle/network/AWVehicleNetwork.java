package net.shadowmage.ancientwarfare.vehicle.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.client.VehicleClient;
import net.shadowmage.ancientwarfare.vehicle.data.DataFolder;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.entity.Vehicle;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** What vehicles are goes to clients; which keys a driver holds down comes from them. */
public final class AWVehicleNetwork {
	private AWVehicleNetwork() {}

	public static void register(RegisterPayloadHandlersEvent event) {
		event.registrar("1").playToClient(Data.TYPE, Data.CODEC, Data::handle).playToServer(Steer.TYPE, Steer.CODEC, Steer::handle).playToServer(Aim.TYPE, Aim.CODEC, Aim::handle).playToServer(Act.TYPE, Act.CODEC, Act::handle)
				.playToServer(Choose.TYPE, Choose.CODEC, Choose::handle).playToClient(Loaded.TYPE, Loaded.CODEC, Loaded::handle);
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

	/** What the player drives, if he may: the server asks itself. */
	private static void driven(IPayloadContext context, Consumer<Vehicle> what) {
		if (context.player().getVehicle() instanceof Vehicle vehicle && vehicle.driver() == context.player() && !vehicle.isSettingUp()) {
			what.accept(vehicle);
		}
	}

	/** Where the driver looks. */
	public record Aim(Vec3 at) implements CustomPacketPayload {
		public static final Type<Aim> TYPE = new Type<>(AncientWarfareVehicle.id("aim"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Aim> CODEC = StreamCodec.of((buf, a) -> buf.writeVec3(a.at), buf -> new Aim(buf.readVec3()));

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			driven(context, v -> {
				if (at.distanceToSqr(v.position()) < 200 * 200) { // not for nonsense either
					v.armament.aimAt(at);
				}
			});
		}
	}

	public enum Deed { FIRE, NEXT, PREVIOUS, LIST }

	public record Act(Deed deed) implements CustomPacketPayload {
		public static final Type<Act> TYPE = new Type<>(AncientWarfareVehicle.id("act"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(NeoForgeStreamCodecs.enumCodec(Deed.class), Act::deed, Act::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			driven(context, v -> {
				switch (deed) {
					case FIRE -> v.armament.fire();
					case NEXT -> v.armament.choose(1);
					case PREVIOUS -> v.armament.choose(-1);
					case LIST -> context.reply(new Loaded(new LinkedHashMap<>(v.armament.loaded())));
				}
			});
		}
	}

	public record Choose(ResourceLocation kind) implements CustomPacketPayload {
		public static final Type<Choose> TYPE = new Type<>(AncientWarfareVehicle.id("choose"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Choose> CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, Choose::kind, Choose::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			driven(context, v -> v.armament.choose(kind));
		}
	}

	/** What one can choose from. */
	public record Loaded(Map<ResourceLocation, Integer> kinds) implements CustomPacketPayload {
		public static final Type<Loaded> TYPE = new Type<>(AncientWarfareVehicle.id("loaded"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Loaded> CODEC = StreamCodec.composite(ByteBufCodecs.map(LinkedHashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.VAR_INT), Loaded::kinds, Loaded::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			VehicleClient.choose(kinds);
		}
	}

	/** -1, 0 or 1 each: ahead, to the right, the weapon up, the weapon to the right. */
	public record Steer(int ahead, int aside, int raise, int turn) implements CustomPacketPayload {
		public static final Type<Steer> TYPE = new Type<>(AncientWarfareVehicle.id("steer"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Steer> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Steer::ahead, ByteBufCodecs.VAR_INT, Steer::aside, ByteBufCodecs.VAR_INT, Steer::raise, ByteBufCodecs.VAR_INT, Steer::turn, Steer::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			if (context.player().getVehicle() instanceof Vehicle vehicle) {
				vehicle.steer(context.player(), ahead, aside, raise, turn);
			}
		}
	}
}
