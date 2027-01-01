package net.shadowmage.ancientwarfare.core.network;

import net.minecraft.nbt.CompoundTag;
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
import net.shadowmage.ancientwarfare.core.api.KeyItem;
import net.shadowmage.ancientwarfare.core.menu.CraftingMenu;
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
	private static final String VERSION = "3";

	private AWNetwork() {}

	public static void register(RegisterPayloadHandlersEvent event) {
		PayloadRegistrar registrar = event.registrar(VERSION);
		registrar.playToClient(Goals.TYPE, Goals.CODEC, Goals::handle);
		registrar.playToClient(Entry.TYPE, Entry.CODEC, Entry::handle);
		registrar.playToServer(ChangeQueue.TYPE, ChangeQueue.CODEC, ChangeQueue::handle);
		registrar.playToServer(TransferRecipe.TYPE, TransferRecipe.CODEC, TransferRecipe::handle);
		registrar.playToServer(ItemKey.TYPE, ItemKey.CODEC, ItemKey::handle);
		registrar.playToClient(WeaponSwing.TYPE, WeaponSwing.CODEC, WeaponSwing::handle);
	}

	public static void sendGoals(ServerPlayer player, Collection<ResearchGoal> goals) {
		PacketDistributor.sendToPlayer(player, new Goals(List.copyOf(goals)));
	}

	public static void sendEntry(ServerPlayer player, UUID researcher, ResearchEntry entry) {
		PacketDistributor.sendToPlayer(player, Entry.of(researcher, entry));
	}

	/** One of the keys for special functions. The server looks for itself what is in the hands and where the player points. */
	public record ItemKey(int key) implements CustomPacketPayload {
		public static final Type<ItemKey> TYPE = new Type<>(AncientWarfareCore.id("item_key"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ItemKey> CODEC = StreamCodec.ofMember((m, buf) -> buf.writeByte(m.key), buf -> new ItemKey(buf.readByte()));

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void handle(IPayloadContext context) {
			if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
				press(player, key);
			}
		}

		public static void press(ServerPlayer player, int key) {
			for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
				net.minecraft.world.item.ItemStack stack = player.getItemInHand(hand);
				if (key >= 1 && key <= KeyItem.KEYS && stack.getItem() instanceof KeyItem item && item.listensTo(stack, key)) {
					item.onKey(player, hand, stack, key);
					return;
				}
			}
		}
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

	/** The entry as it was when it was sent. Packets are written later, in a thread of their own, so nothing that still changes may go into one. */
	public record Entry(UUID researcher, CompoundTag entry) implements CustomPacketPayload {
		public static final Type<Entry> TYPE = new Type<>(AncientWarfareCore.id("entry"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.ofMember(Entry::write, Entry::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeUUID(researcher);
			buf.writeNbt(entry);
		}

		public static Entry of(UUID researcher, ResearchEntry entry) {return new Entry(researcher, entry.save());}

		static Entry read(RegistryFriendlyByteBuf buf) {
			UUID researcher = buf.readUUID();
			CompoundTag entry = buf.readNbt();
			return new Entry(researcher, entry == null ? new CompoundTag() : entry);
		}

		void handle(IPayloadContext context) {
			ClientResearch.setEntry(researcher, ResearchEntry.load(entry));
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
			if (player.containerMenu.containerId == containerId && player.containerMenu instanceof CraftingMenu<?> menu) {
				menu.transferRecipe(player, recipe);
			}
		}
	}
}
