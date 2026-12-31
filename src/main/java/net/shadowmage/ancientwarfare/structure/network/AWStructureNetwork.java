package net.shadowmage.ancientwarfare.structure.network;

import net.shadowmage.ancientwarfare.structure.worldgen.WorldgenForm;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.chat.ComponentSerialization;
import net.shadowmage.ancientwarfare.structure.init.AWStructureComponents;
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
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.Replacements.Status;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.building.BuildJobs;
import net.shadowmage.ancientwarfare.structure.building.BuildPlan;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingExporter;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.building.PlacementReport;
import net.shadowmage.ancientwarfare.structure.building.Survey;
import net.shadowmage.ancientwarfare.structure.client.StructureClient;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.conquest.Protection;
import net.shadowmage.ancientwarfare.structure.construction.ConstructionSiteBlockEntity;
import net.shadowmage.ancientwarfare.structure.construction.DraftingStationBlock;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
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
	private static final String VERSION = "3";
	/** Vanilla refuses packets above 1 MiB. */
	private static final int MAX_PREVIEW_BYTES = 900_000;
	/** What a plan is drawn on. */
	public static final TagKey<Item> PLAN_PAPER = ItemTags.create(AncientWarfareStructure.id("plan_paper"));
	private static final StreamCodec<RegistryFriendlyByteBuf, List<Component>> LINES = ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list());
	private static final Set<String> TEXTS = Set.of("id", "title", "author", "category", "faction");
	private static final Set<String> FLAGS = Set.of("entities", "contents", "construction", "vanilla", "overwrite");

	private AWStructureNetwork() {}

	public static void register(RegisterPayloadHandlersEvent event) {
		PayloadRegistrar registrar = event.registrar(VERSION);
		registrar.playToServer(ScannerAction.TYPE, ScannerAction.CODEC, ScannerAction::handle);
		registrar.playToServer(BuilderAction.TYPE, BuilderAction.CODEC, BuilderAction::handle);
		registrar.playToServer(MarkerEdit.TYPE, MarkerEdit.CODEC, MarkerEdit::handle);
		registrar.playToClient(Messages.TYPE, Messages.CODEC, Messages::handle);
		registrar.playToClient(BuildingList.TYPE, BuildingList.CODEC, BuildingList::handle);
		registrar.playToClient(Preview.TYPE, Preview.CODEC, Preview::handle);
		registrar.playToServer(DraftAction.TYPE, DraftAction.CODEC, DraftAction::handle);
		registrar.playToServer(SiteAction.TYPE, SiteAction.CODEC, SiteAction::handle);
		registrar.playToClient(SiteState.TYPE, SiteState.CODEC, SiteState::handle);
		registrar.playToClient(Zones.TYPE, Zones.CODEC, Zones::handle);
		registrar.playBidirectional(BlockSettings.TYPE, BlockSettings.CODEC, BlockSettings::handle);
	}

	public static void zones(ServerPlayer player, List<Protection.Zone> zones) {
		send(player, new Zones(zones));
	}

	public record Zones(List<Protection.Zone> zones) implements CustomPacketPayload {
		public static final Type<Zones> TYPE = new Type<>(AncientWarfareStructure.id("zones"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Zones> CODEC = StreamCodec.ofMember(Zones::write, Zones::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {buf.writeCollection(zones, (b, z) -> z.write(b));}

		static Zones read(RegistryFriendlyByteBuf buf) {return new Zones(buf.readList(Protection.Zone::read));}

		void handle(IPayloadContext context) {
			Protection.show(zones);
		}
	}

	/** Recording and placing buildings is for operators in creative mode. */
	public static boolean allowed(Player player) {
		if (player.isCreative() && player.hasPermissions(AWStructureConfig.PERMISSION_LEVEL.get())) {
			return true;
		}
		player.displayClientMessage(Component.translatable("message.ancientwarfarestructure.not_allowed").withStyle(ChatFormatting.RED), true);
		return false;
	}

	static void send(ServerPlayer player, CustomPacketPayload message) {
		PacketDistributor.sendToPlayer(player, message);
	}

	/** The building tools work on these blocks; anything else opens their settings. */
	public static boolean holdsTool(Player player) {
		return player.getMainHandItem().getItem() instanceof StructureScannerItem || player.getMainHandItem().getItem() instanceof StructureBuilderItem;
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

	/** @param resolved null for a building that is too large to be placed at once */
	private record Prepared(BuildingDefinition building, Vec3i size, PlacementReport report, @Nullable BuildingResolver.Resolved resolved, Spot spot) {}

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
			if (BuildingPlacer.large(Buildings.fullSize(player.server, building))) {
				Survey survey = Survey.of(player.serverLevel(), building, spot.entrance());
				return new Prepared(building, survey.size(), survey.report(), null, spot);
			}
			BuildingResolver.Resolved resolved = BuildingPlacer.resolve(player.serverLevel(), building, spot.entrance());
			return new Prepared(building, resolved.size(), resolved.report(), resolved, spot);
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
		send(player, preview(player, p));
		messages(player, summary(p, "message.ancientwarfarestructure.previewing", 200));
	}

	private static Preview preview(ServerPlayer player, Prepared p) {
		return p.resolved != null ? Preview.of(player, p.resolved, p.spot) : new Preview(BuildingPlacer.box(p.building, p.size, p.spot), p.spot.entrance(), new byte[0]);
	}

	/** For plans: the building is known to be readable. */
	public static void showPreview(ServerPlayer player, BuildingDefinition building, Spot spot) throws IOException {
		Vec3i size = Buildings.fullSize(player.server, building);
		BuildingResolver.Resolved resolved = BuildingPlacer.large(size) ? null : BuildingPlacer.resolve(player.serverLevel(), building, spot.entrance());
		send(player, preview(player, new Prepared(building, size, new PlacementReport(), resolved, spot)));
	}

	public static void clearPreview(ServerPlayer player) {
		send(player, Preview.CLEAR);
	}

	private static List<Component> summary(Prepared p, String title, int limit) {
		List<Component> out = new ArrayList<>();
		out.add(Component.translatable(title, p.building.title(), p.size.getX() + "x" + p.size.getY() + "x" + p.size.getZ()));
		String refusal = BuildingResolver.refusal(p.report);
		if (refusal != null) {
			out.add(Component.translatable("message.ancientwarfarestructure.refused." + refusal, p.report.count(Status.UNRESOLVED)).withStyle(ChatFormatting.RED));
		}
		out.addAll(p.report.chat(limit));
		return out;
	}

	public static boolean place(ServerPlayer player, ItemStack stack) {
		Prepared p = prepare(player, stack);
		if (p == null) {
			return false;
		}
		ServerLevel level = player.serverLevel();
		if (BuildingResolver.refusal(p.report) != null) {
			messages(player, summary(p, "message.ancientwarfarestructure.previewing", 200));
			return false;
		}
		if (!BuildingPlacer.fitsWorld(level, p.building, p.size, p.spot)) {
			messages(player, List.of(Component.translatable("message.ancientwarfarestructure.outside_world").withStyle(ChatFormatting.RED)));
			return false;
		}
		// Something will be missing: nobody should find that out afterwards.
		List<Component> missing = p.report.missing();
		String asked = p.building.id() + " " + p.spot + " " + level.dimension().location();
		if (!missing.isEmpty() && !asked.equals(stack.get(AWStructureComponents.ASKED))) {
			stack.set(AWStructureComponents.ASKED, asked);
			missing.add(0, Component.translatable("message.ancientwarfarestructure.confirm_missing").withStyle(ChatFormatting.GOLD));
			messages(player, missing);
			return false;
		}
		stack.remove(AWStructureComponents.ASKED);
		if (p.resolved != null) {
			BuildingPlacer.place(level, p.resolved, p.spot, player.getUUID());
		} else {
			try {
				BuildJobs.of(level).add(level, new BuildPlan(level, p.building, p.spot), player.getUUID());
			}
			catch (IOException e) {
				messages(player, List.of(Component.translatable("message.ancientwarfarestructure.unreadable", p.building.id().toString(), String.valueOf(e.getMessage())).withStyle(ChatFormatting.RED)));
				return false;
			}
		}
		send(player, Preview.CLEAR);
		messages(player, summary(p, p.resolved != null ? "message.ancientwarfarestructure.placed" : "message.ancientwarfarestructure.queued", 12));
		return true;
	}

	public static void undo(ServerPlayer player) {
		messages(player, List.of(BuildingPlacer.takeBack(player.serverLevel(), player.getUUID())));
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

	public record ScannerAction(InteractionHand hand, CompoundTag settings, int action) implements CustomPacketPayload {
		public static final Type<ScannerAction> TYPE = new Type<>(AncientWarfareStructure.id("scanner_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ScannerAction> CODEC = StreamCodec.ofMember(ScannerAction::write, ScannerAction::read);

		public static final int SAVE = 0;
		public static final int VALIDATE = 1;
		public static final int EXPORT = 2;

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeEnum(hand);
			buf.writeNbt(settings);
			buf.writeByte(action);
		}

		static ScannerAction read(RegistryFriendlyByteBuf buf) {
			return new ScannerAction(buf.readEnum(InteractionHand.class), buf.readNbt(), buf.readByte());
		}

		void handle(IPayloadContext context) {
			ServerPlayer player = (ServerPlayer) context.player();
			if (settings == null || !(player.getItemInHand(hand).getItem() instanceof StructureScannerItem) || !allowed(player)) {
				return;
			}
			ItemStack stack = player.getItemInHand(hand);
			CompoundTag clean = new CompoundTag();
			TEXTS.forEach(k -> clean.putString(k, settings.getString(k).substring(0, Math.min(160, settings.getString(k).length()))));
			FLAGS.forEach(k -> clean.putBoolean(k, settings.getBoolean(k)));
			clean.put("worldgen", WorldgenForm.clean(settings.getCompound("worldgen")));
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
		}
	}

	public enum Button {
		LIST, SELECT, ROTATE, MIRROR, NORTH, SOUTH, EAST, WEST, UP, DOWN, PLACE, UNDO, CLEAR
	}

	public record BuilderAction(InteractionHand hand, Button button, String id) implements CustomPacketPayload {
		public static final Type<BuilderAction> TYPE = new Type<>(AncientWarfareStructure.id("builder_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, BuilderAction> CODEC = StreamCodec.ofMember(BuilderAction::write, BuilderAction::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeEnum(hand);
			buf.writeEnum(button);
			buf.writeUtf(id, 256);
		}

		static BuilderAction read(RegistryFriendlyByteBuf buf) {
			return new BuilderAction(buf.readEnum(InteractionHand.class), buf.readEnum(Button.class), buf.readUtf(256));
		}

		void handle(IPayloadContext context) {
			ServerPlayer player = (ServerPlayer) context.player();
			if (player.getItemInHand(hand).getItem() instanceof StructureBuilderItem && allowed(player)) {
				run(player, player.getItemInHand(hand));
			}
		}

		private void run(ServerPlayer player, ItemStack stack) {
			Spot spot = StructureBuilderItem.spot(stack, player.level());
			switch (button) {
				case LIST -> send(player, new BuildingList(Buildings.ids(player.server)));
				case SELECT -> {
					ResourceLocation wanted = ResourceLocation.tryParse(id);
					if (wanted != null && building(player, wanted) != null) {
						stack.set(AWStructureComponents.BUILDING, wanted);
						if (spot != null) {
							preview(player, stack);
						}
					}
				}
				case PLACE -> place(player, stack);
				case UNDO -> undo(player);
				case CLEAR -> {
					StructureBuilderItem.forget(stack);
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

	public enum Draft {
		LIST, SELECT, DRAW
	}

	/** Drafting station: open to everybody, but only for buildings that may be constructed. */
	public record DraftAction(BlockPos pos, Draft action, String id) implements CustomPacketPayload {
		public static final Type<DraftAction> TYPE = new Type<>(AncientWarfareStructure.id("draft_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DraftAction> CODEC = StreamCodec.ofMember(DraftAction::write, DraftAction::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeBlockPos(pos);
			buf.writeEnum(action);
			buf.writeUtf(id, 256);
		}

		static DraftAction read(RegistryFriendlyByteBuf buf) {
			return new DraftAction(buf.readBlockPos(), buf.readEnum(Draft.class), buf.readUtf(256));
		}

		void handle(IPayloadContext context) {
			ServerPlayer player = (ServerPlayer) context.player();
			if (near(player, pos) && player.level().getBlockState(pos).getBlock() instanceof DraftingStationBlock) {
				run(player);
			}
		}

		private void run(ServerPlayer player) {
			if (action == Draft.LIST) {
				send(player, new BuildingList(Buildings.othersFirst(Buildings.all().values().stream().filter(b -> b.constructionEnabled()).map(BuildingDefinition::id).toList())));
				return;
			}
			ResourceLocation wanted = ResourceLocation.tryParse(id);
			BuildingDefinition building = wanted == null ? null : building(player, wanted);
			if (building == null || !building.constructionEnabled()) {
				return;
			}
			if (action == Draft.SELECT) {
				try {
					messages(player, ConstructionSiteBlockEntity.describe(Survey.of(player.serverLevel(), building, pos)));
				}
				catch (IOException | RuntimeException e) {
					messages(player, List.of(Component.translatable("message.ancientwarfarestructure.unreadable", id, String.valueOf(e.getMessage())).withStyle(ChatFormatting.RED)));
				}
				return;
			}
			if (!player.isCreative()) {
				int slot = -1;
				for (int i = 0; i < player.getInventory().getContainerSize() && slot < 0; i++) {
					slot = player.getInventory().getItem(i).is(PLAN_PAPER) ? i : -1;
				}
				if (slot < 0) {
					messages(player, List.of(Component.translatable("message.ancientwarfarestructure.needs_paper").withStyle(ChatFormatting.YELLOW)));
					return;
				}
				player.getInventory().removeItem(slot, 1);
			}
			ItemStack plan = new ItemStack(AWStructureRegistries.CONSTRUCTION_PLAN.get());
			plan.set(AWStructureComponents.BUILDING, building.id());
			ItemHandlerHelper.giveItemToPlayer(player, plan);
			messages(player, List.of(Component.translatable("message.ancientwarfarestructure.drawn", building.title()).withStyle(ChatFormatting.GREEN)));
		}
	}

	private static boolean near(ServerPlayer player, BlockPos pos) {
		return player.level().isLoaded(pos) && player.distanceToSqr(pos.getCenter()) < 64.0D;
	}

	public static void openSite(ServerPlayer player, ConstructionSiteBlockEntity site, boolean first) {
		send(player, new SiteState(first, site.getBlockPos(), site.title(), site.percent(), site.paused(), site.mayManage(player), site.describe()));
	}

	public record SiteAction(BlockPos pos, boolean toggle) implements CustomPacketPayload {
		public static final Type<SiteAction> TYPE = new Type<>(AncientWarfareStructure.id("site_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SiteAction> CODEC = StreamCodec.ofMember(SiteAction::write, SiteAction::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeBlockPos(pos);
			buf.writeBoolean(toggle);
		}

		static SiteAction read(RegistryFriendlyByteBuf buf) {return new SiteAction(buf.readBlockPos(), buf.readBoolean());}

		void handle(IPayloadContext context) {
			ServerPlayer player = (ServerPlayer) context.player();
			if (near(player, pos) && player.level().getBlockEntity(pos) instanceof ConstructionSiteBlockEntity site) {
				if (toggle && site.mayManage(player)) {
					site.setPaused(!site.paused());
				}
				openSite(player, site, false);
			}
		}
	}

	/** @param first opens the screen; later ones only bring it up to date */
	public record SiteState(boolean first, BlockPos pos, Component title, int percent, boolean paused, boolean manage, List<Component> lines) implements CustomPacketPayload {
		public static final Type<SiteState> TYPE = new Type<>(AncientWarfareStructure.id("site_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SiteState> CODEC = StreamCodec.ofMember(SiteState::write, SiteState::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeBoolean(first);
			buf.writeBlockPos(pos);
			ComponentSerialization.STREAM_CODEC.encode(buf, title);
			buf.writeByte(percent);
			buf.writeBoolean(paused);
			buf.writeBoolean(manage);
			LINES.encode(buf, lines);
		}

		static SiteState read(RegistryFriendlyByteBuf buf) {
			return new SiteState(buf.readBoolean(), buf.readBlockPos(), ComponentSerialization.STREAM_CODEC.decode(buf), buf.readByte(), buf.readBoolean(), buf.readBoolean(), LINES.decode(buf));
		}

		void handle(IPayloadContext context) {
			StructureClient.openSite(this);
		}
	}

	public record MarkerEdit(BlockPos pos, MarkerKind kind, String id, String faction, int count) implements CustomPacketPayload {
		public static final Type<MarkerEdit> TYPE = new Type<>(AncientWarfareStructure.id("marker_edit"));
		public static final StreamCodec<RegistryFriendlyByteBuf, MarkerEdit> CODEC = StreamCodec.ofMember(MarkerEdit::write, MarkerEdit::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeBlockPos(pos);
			buf.writeEnum(kind);
			buf.writeUtf(id, 256);
			buf.writeUtf(faction, 64);
			buf.writeVarInt(count);
		}

		static MarkerEdit read(RegistryFriendlyByteBuf buf) {
			return new MarkerEdit(buf.readBlockPos(), buf.readEnum(MarkerKind.class), buf.readUtf(256), buf.readUtf(64), buf.readVarInt());
		}

		void handle(IPayloadContext context) {
			ServerPlayer player = (ServerPlayer) context.player();
			if (player.canUseGameMasterBlocks() && player.distanceToSqr(pos.getCenter()) < 64.0D && player.level().isLoaded(pos)
					&& player.level().getBlockEntity(pos) instanceof BuildingMarkerBlockEntity marker) {
				marker.set(kind, id.trim(), faction.trim(), count);
			}
		}
	}

	public record Messages(List<Component> lines) implements CustomPacketPayload {
		public static final Type<Messages> TYPE = new Type<>(AncientWarfareStructure.id("messages"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Messages> CODEC = StreamCodec.ofMember(Messages::write, Messages::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {LINES.encode(buf, lines);}

		static Messages read(RegistryFriendlyByteBuf buf) {return new Messages(LINES.decode(buf));}

		void handle(IPayloadContext context) {
			StructureClient.messages(lines);
		}
	}

	public record BuildingList(List<ResourceLocation> ids) implements CustomPacketPayload {
		public static final Type<BuildingList> TYPE = new Type<>(AncientWarfareStructure.id("building_list"));
		public static final StreamCodec<RegistryFriendlyByteBuf, BuildingList> CODEC = StreamCodec.ofMember(BuildingList::write, BuildingList::read);

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {buf.writeCollection(ids.subList(0, Math.min(ids.size(), 12_000)), FriendlyByteBuf::writeResourceLocation);}

		static BuildingList read(RegistryFriendlyByteBuf buf) {return new BuildingList(buf.readList(FriendlyByteBuf::readResourceLocation));}

		void handle(IPayloadContext context) {
			StructureClient.setBuildings(ids);
		}
	}

	/** The outline, and unless the building is huge, every block of it as runs of one state in x, z, y order. */
	public record Preview(@Nullable BoundingBox box, BlockPos entrance, byte[] runs) implements CustomPacketPayload {
		public static final Type<Preview> TYPE = new Type<>(AncientWarfareStructure.id("preview"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Preview> CODEC = StreamCodec.ofMember(Preview::write, Preview::read);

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

		@Override
		public Type<? extends CustomPacketPayload> type() {return TYPE;}

		void write(RegistryFriendlyByteBuf buf) {
			buf.writeBoolean(box != null);
			if (box != null) {
				buf.writeBlockPos(new BlockPos(box.minX(), box.minY(), box.minZ()));
				buf.writeBlockPos(new BlockPos(box.maxX(), box.maxY(), box.maxZ()));
				buf.writeBlockPos(entrance);
				buf.writeByteArray(runs);
			}
		}

		static Preview read(RegistryFriendlyByteBuf buf) {
			return buf.readBoolean() ? new Preview(BoundingBox.fromCorners(buf.readBlockPos(), buf.readBlockPos()), buf.readBlockPos(), buf.readByteArray()) : CLEAR;
		}

		void handle(IPayloadContext context) {
			StructureClient.setPreview(this);
		}
	}
}
