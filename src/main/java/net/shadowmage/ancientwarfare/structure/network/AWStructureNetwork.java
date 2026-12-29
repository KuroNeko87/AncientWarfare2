package net.shadowmage.ancientwarfare.structure.network;

import io.netty.buffer.Unpooled;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.Replacements.Status;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingExporter;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.client.StructureClient;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.item.StructureBuilderItem;
import net.shadowmage.ancientwarfare.structure.item.StructureScannerItem;
import net.shadowmage.ancientwarfare.structure.marker.BuildingMarkerBlockEntity;
import net.shadowmage.ancientwarfare.structure.marker.MarkerKind;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/** Building tool packets. Every request is checked again on the server; clients only send ids, names and button presses. */
public final class AWStructureNetwork {
	private static final String VERSION = "1";
	/** Vanilla refuses packets above 1 MiB. */
	private static final int MAX_PREVIEW_BYTES = 900_000;
	private static final Set<String> TEXTS = Set.of("id", "title", "author", "category", "faction");
	private static final Set<String> FLAGS = Set.of("entities", "contents", "construction", "vanilla", "overwrite");
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(AncientWarfareStructure.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);

	private AWStructureNetwork() {}

	public static void register() {
		CHANNEL.registerMessage(0, ScannerAction.class, ScannerAction::write, ScannerAction::read, ScannerAction::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(1, BuilderAction.class, BuilderAction::write, BuilderAction::read, BuilderAction::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(2, MarkerEdit.class, MarkerEdit::write, MarkerEdit::read, MarkerEdit::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(3, Messages.class, Messages::write, Messages::read, Messages::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(4, BuildingList.class, BuildingList::write, BuildingList::read, BuildingList::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
		CHANNEL.registerMessage(5, Preview.class, Preview::write, Preview::read, Preview::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	/** Recording and placing buildings is for operators in creative mode. */
	public static boolean allowed(Player player) {
		if (player.isCreative() && player.hasPermissions(AWStructureConfig.PERMISSION_LEVEL.get())) {
			return true;
		}
		player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.not_allowed").withStyle(ChatFormatting.RED), true);
		return false;
	}

	private static void send(ServerPlayer player, Object message) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
	}

	public static void messages(ServerPlayer player, List<Component> lines) {
		send(player, new Messages(lines));
	}

	@Nullable
	public static BuildingDefinition building(ServerPlayer player, ResourceLocation id) {
		Optional<BuildingDefinition> building = Buildings.find(player.server, id);
		if (building.isEmpty()) {
			messages(player, List.of(Component.translatable("message.ancientwarfarestructure.unknown", id.toString()).withStyle(ChatFormatting.RED)));
		}
		return building.orElse(null);
	}

	private record Prepared(BuildingResolver.Resolved resolved, Spot spot) {}

	@Nullable
	private static Prepared prepare(ServerPlayer player, ItemStack stack) {
		ResourceLocation id = StructureBuilderItem.selected(stack);
		Spot spot = StructureBuilderItem.spot(stack, player.level());
		BuildingDefinition building = id == null || spot == null ? null : building(player, id);
		if (building == null) {
			if (id != null && spot == null) {
				messages(player, List.of(Component.translatable("message.ancientwarfarestructure.no_spot").withStyle(ChatFormatting.YELLOW)));
			}
			return null;
		}
		try {
			BuildingResolver.Resolved resolved = BuildingPlacer.resolve(player.serverLevel(), building, spot.entrance());
			long volume = (long) resolved.size().getX() * resolved.size().getY() * resolved.size().getZ();
			if (volume > AWStructureConfig.MAX_VOLUME.get()) {
				messages(player, List.of(Component.translatable("message.ancientwarfarestructure.export.too_big", volume, AWStructureConfig.MAX_VOLUME.get()).withStyle(ChatFormatting.RED)));
				return null;
			}
			return new Prepared(resolved, spot);
		}
		catch (IOException | RuntimeException e) {
			AncientWarfareCore.LOG.error("Could not read building {}", id, e);
			messages(player, List.of(Component.translatable("message.ancientwarfarestructure.unreadable", id.toString(), String.valueOf(e.getMessage())).withStyle(ChatFormatting.RED)));
			return null;
		}
	}

	public static void preview(ServerPlayer player, ItemStack stack) {
		Prepared p = prepare(player, stack);
		if (p == null) {
			send(player, Preview.CLEAR);
			return;
		}
		send(player, Preview.of(player, p.resolved, p.spot));
		messages(player, summary(p.resolved, "message.ancientwarfarestructure.previewing"));
	}

	private static List<Component> summary(BuildingResolver.Resolved resolved, String title) {
		List<Component> out = new ArrayList<>();
		out.add(Component.translatable(title, resolved.building().title(), resolved.size().getX() + "x" + resolved.size().getY() + "x" + resolved.size().getZ()));
		String refusal = resolved.refusal();
		if (refusal != null) {
			out.add(Component.translatable("message.ancientwarfarestructure.refused." + refusal, resolved.report().count(Status.UNRESOLVED)).withStyle(ChatFormatting.RED));
		}
		out.addAll(resolved.report().chat(12));
		return out;
	}

	public static boolean place(ServerPlayer player, ItemStack stack) {
		Prepared p = prepare(player, stack);
		if (p == null) {
			return false;
		}
		if (p.resolved.refusal() != null) {
			messages(player, summary(p.resolved, "message.ancientwarfarestructure.previewing"));
			return false;
		}
		if (!BuildingPlacer.fitsWorld(player.serverLevel(), p.resolved, p.spot)) {
			messages(player, List.of(Component.translatable("message.ancientwarfarestructure.outside_world").withStyle(ChatFormatting.RED)));
			return false;
		}
		BuildingPlacer.place(player.serverLevel(), p.resolved, p.spot, player.getUUID());
		send(player, Preview.CLEAR);
		messages(player, summary(p.resolved, "message.ancientwarfarestructure.placed"));
		return true;
	}

	public static void undo(ServerPlayer player) {
		int[] result = BuildingPlacer.undo(player.serverLevel(), player.getUUID());
		messages(player, List.of(result == null ? Component.translatable("message.ancientwarfarestructure.nothing_to_undo").withStyle(ChatFormatting.YELLOW)
				: Component.translatable("message.ancientwarfarestructure.undone", result[0], result[1])));
	}

	public static List<Component> describe(BuildingExporter.Result result, boolean exported) {
		List<Component> out = new ArrayList<>();
		result.errors().forEach(e -> out.add(e.copy().withStyle(ChatFormatting.RED)));
		result.warnings().forEach(w -> out.add(w.copy().withStyle(ChatFormatting.YELLOW)));
		if (result.pack() != null) {
			out.add(0, Component.translatable("message.ancientwarfarestructure.export.done", result.files(),
					BuildingExporter.root().getFileName() + "/" + result.pack().getFileName()).withStyle(ChatFormatting.GREEN));
		} else if (!exported && result.errors().isEmpty()) {
			out.add(0, Component.translatable("message.ancientwarfarestructure.export.valid").withStyle(ChatFormatting.GREEN));
		}
		return out;
	}

	public record ScannerAction(InteractionHand hand, CompoundTag settings, int action) {
		public static final int SAVE = 0;
		public static final int VALIDATE = 1;
		public static final int EXPORT = 2;

		void write(FriendlyByteBuf buf) {
			buf.writeEnum(hand);
			buf.writeNbt(settings);
			buf.writeByte(action);
		}

		static ScannerAction read(FriendlyByteBuf buf) {
			return new ScannerAction(buf.readEnum(InteractionHand.class), buf.readNbt(), buf.readByte());
		}

		void handle(Supplier<NetworkEvent.Context> context) {
			ServerPlayer player = context.get().getSender();
			context.get().enqueueWork(() -> {
				if (player == null || settings == null || !(player.getItemInHand(hand).getItem() instanceof StructureScannerItem) || !allowed(player)) {
					return;
				}
				ItemStack stack = player.getItemInHand(hand);
				CompoundTag clean = new CompoundTag();
				TEXTS.forEach(k -> clean.putString(k, settings.getString(k).substring(0, Math.min(160, settings.getString(k).length()))));
				FLAGS.forEach(k -> clean.putBoolean(k, settings.getBoolean(k)));
				StructureScannerItem.saveSettings(stack, clean);
				if (action == SAVE) {
					return;
				}
				BuildingExporter.Request request = StructureScannerItem.request(stack);
				if (request == null || !StructureScannerItem.inDimension(stack, player.level())) {
					messages(player, List.of(Component.translatable("message.ancientwarfarestructure.export.bad_name", clean.getString("id")).withStyle(ChatFormatting.RED)));
					return;
				}
				boolean export = action == EXPORT;
				messages(player, describe(export ? BuildingExporter.export(player.serverLevel(), request) : BuildingExporter.validate(player.serverLevel(), request), export));
			});
			context.get().setPacketHandled(true);
		}
	}

	public enum Button {
		LIST, SELECT, ROTATE, MIRROR, NORTH, SOUTH, EAST, WEST, UP, DOWN, PLACE, UNDO, CLEAR
	}

	public record BuilderAction(InteractionHand hand, Button button, String id) {
		void write(FriendlyByteBuf buf) {
			buf.writeEnum(hand);
			buf.writeEnum(button);
			buf.writeUtf(id, 256);
		}

		static BuilderAction read(FriendlyByteBuf buf) {
			return new BuilderAction(buf.readEnum(InteractionHand.class), buf.readEnum(Button.class), buf.readUtf(256));
		}

		void handle(Supplier<NetworkEvent.Context> context) {
			ServerPlayer player = context.get().getSender();
			context.get().enqueueWork(() -> {
				if (player != null && player.getItemInHand(hand).getItem() instanceof StructureBuilderItem && allowed(player)) {
					run(player, player.getItemInHand(hand));
				}
			});
			context.get().setPacketHandled(true);
		}

		private void run(ServerPlayer player, ItemStack stack) {
			Spot spot = StructureBuilderItem.spot(stack, player.level());
			switch (button) {
				case LIST -> send(player, new BuildingList(Buildings.ids(player.server)));
				case SELECT -> {
					ResourceLocation wanted = ResourceLocation.tryParse(id);
					if (wanted != null && building(player, wanted) != null) {
						stack.getOrCreateTag().putString("building", wanted.toString());
						if (spot != null) {
							preview(player, stack);
						}
					}
				}
				case PLACE -> place(player, stack);
				case UNDO -> undo(player);
				case CLEAR -> {
					stack.removeTagKey("at");
					send(player, Preview.CLEAR);
				}
				default -> {
					if (spot == null) {
						messages(player, List.of(Component.translatable("message.ancientwarfarestructure.no_spot").withStyle(ChatFormatting.YELLOW)));
						return;
					}
					Direction move = Direction.byName(button.name());
					Spot next = button == Button.ROTATE ? new Spot(spot.entrance(), spot.rotation().getRotated(Rotation.CLOCKWISE_90), spot.mirror())
							: button == Button.MIRROR ? new Spot(spot.entrance(), spot.rotation(), spot.mirror() == Mirror.NONE ? Mirror.FRONT_BACK : Mirror.NONE)
							: new Spot(spot.entrance().relative(move), spot.rotation(), spot.mirror());
					StructureBuilderItem.save(stack, player.level(), next);
					preview(player, stack);
				}
			}
		}
	}

	public record MarkerEdit(BlockPos pos, MarkerKind kind, String id, String faction, int count) {
		void write(FriendlyByteBuf buf) {
			buf.writeBlockPos(pos);
			buf.writeEnum(kind);
			buf.writeUtf(id, 256);
			buf.writeUtf(faction, 64);
			buf.writeVarInt(count);
		}

		static MarkerEdit read(FriendlyByteBuf buf) {
			return new MarkerEdit(buf.readBlockPos(), buf.readEnum(MarkerKind.class), buf.readUtf(256), buf.readUtf(64), buf.readVarInt());
		}

		void handle(Supplier<NetworkEvent.Context> context) {
			ServerPlayer player = context.get().getSender();
			context.get().enqueueWork(() -> {
				if (player != null && player.canUseGameMasterBlocks() && player.distanceToSqr(pos.getCenter()) < 64.0D && player.level().isLoaded(pos)
						&& player.level().getBlockEntity(pos) instanceof BuildingMarkerBlockEntity marker) {
					marker.set(kind, id.trim(), faction.trim(), count);
				}
			});
			context.get().setPacketHandled(true);
		}
	}

	public record Messages(List<Component> lines) {
		void write(FriendlyByteBuf buf) {buf.writeCollection(lines, FriendlyByteBuf::writeComponent);}

		static Messages read(FriendlyByteBuf buf) {return new Messages(buf.readList(FriendlyByteBuf::readComponent));}

		void handle(Supplier<NetworkEvent.Context> context) {
			context.get().enqueueWork(() -> StructureClient.messages(lines));
			context.get().setPacketHandled(true);
		}
	}

	public record BuildingList(List<ResourceLocation> ids) {
		void write(FriendlyByteBuf buf) {buf.writeCollection(ids.subList(0, Math.min(ids.size(), 12_000)), FriendlyByteBuf::writeResourceLocation);}

		static BuildingList read(FriendlyByteBuf buf) {return new BuildingList(buf.readList(FriendlyByteBuf::readResourceLocation));}

		void handle(Supplier<NetworkEvent.Context> context) {
			context.get().enqueueWork(() -> StructureClient.setBuildings(ids));
			context.get().setPacketHandled(true);
		}
	}

	/** The outline, and unless the building is huge, every block of it as runs of one state in x, z, y order. */
	public record Preview(@Nullable BoundingBox box, BlockPos entrance, byte[] runs) {
		static final Preview CLEAR = new Preview(null, BlockPos.ZERO, new byte[0]);

		static Preview of(ServerPlayer player, BuildingResolver.Resolved resolved, Spot spot) {
			Vec3i size = resolved.size();
			BoundingBox box = BuildingPlacer.box(resolved.building(), size, spot);
			BlockPos origin = BuildingPlacer.origin(resolved.building(), size, spot);
			StructurePlaceSettings settings = BuildingPlacer.settings(spot);
			CompoundTag nbt = resolved.nbt();
			ListTag palette = nbt.getList("palette", Tag.TAG_COMPOUND);
			int[] states = new int[palette.size()];
			for (int i = 0; i < states.length; i++) {
				@SuppressWarnings("deprecation") BlockState state = NbtUtils.readBlockState(player.level().holderLookup(Registries.BLOCK), palette.getCompound(i))
						.mirror(spot.mirror()).rotate(spot.rotation());
				states[i] = state.isAir() ? 0 : Block.getId(state);
			}
			int[] cells = new int[box.getXSpan() * box.getYSpan() * box.getZSpan()];
			for (Tag t : nbt.getList("blocks", Tag.TAG_COMPOUND)) {
				CompoundTag b = (CompoundTag) t;
				ListTag p = b.getList("pos", Tag.TAG_INT);
				BlockPos at = StructureTemplate.calculateRelativePosition(settings, new BlockPos(p.getInt(0), p.getInt(1), p.getInt(2))).offset(origin);
				cells[((at.getY() - box.minY()) * box.getZSpan() + at.getZ() - box.minZ()) * box.getXSpan() + at.getX() - box.minX()] = states[b.getInt("state")];
			}
			FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
			for (int i = 0; i < cells.length && buf.writerIndex() < MAX_PREVIEW_BYTES; ) {
				int end = i;
				while (end < cells.length && cells[end] == cells[i]) {
					end++;
				}
				buf.writeVarInt(cells[i]);
				buf.writeVarInt(end - i);
				i = end;
			}
			byte[] runs = new byte[buf.writerIndex() < MAX_PREVIEW_BYTES ? buf.writerIndex() : 0];
			buf.readBytes(runs);
			buf.release();
			return new Preview(box, spot.entrance(), runs);
		}

		void write(FriendlyByteBuf buf) {
			buf.writeBoolean(box != null);
			if (box != null) {
				buf.writeBlockPos(new BlockPos(box.minX(), box.minY(), box.minZ()));
				buf.writeBlockPos(new BlockPos(box.maxX(), box.maxY(), box.maxZ()));
				buf.writeBlockPos(entrance);
				buf.writeByteArray(runs);
			}
		}

		static Preview read(FriendlyByteBuf buf) {
			return buf.readBoolean() ? new Preview(BoundingBox.fromCorners(buf.readBlockPos(), buf.readBlockPos()), buf.readBlockPos(), buf.readByteArray()) : CLEAR;
		}

		void handle(Supplier<NetworkEvent.Context> context) {
			context.get().enqueueWork(() -> StructureClient.setPreview(this));
			context.get().setPacketHandled(true);
		}
	}
}
