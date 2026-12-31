package net.shadowmage.ancientwarfare.structure.building;

import net.shadowmage.ancientwarfare.structure.worldgen.WorldgenSettings;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.StructureBlock;
import net.minecraft.world.level.block.StructureVoidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.loading.FMLPaths;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.marker.BuildingMarkerBlock;
import net.shadowmage.ancientwarfare.structure.marker.BuildingMarkerBlockEntity;
import net.shadowmage.ancientwarfare.structure.marker.MarkerKind;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** Records a selected area and writes it as a datapack that is ready to share. */
public final class BuildingExporter {
	private static final Pattern PACK_NAME = Pattern.compile("[a-z0-9_-]{1,48}");
	private static final Set<String> RESERVED = Set.of("con", "prn", "aux", "nul", "com1", "com2", "com3", "com4", "lpt1", "lpt2", "lpt3");
	/** Anything that ties data to a person, a world or a place. */
	private static final Pattern PRIVATE = Pattern.compile("(?i).*(owner|uuid|thrower|playername|lastplayer|placer|trusted|lovecause).*");

	public record Request(BlockPos from, BlockPos to, BlockPos entrance, Direction facing, ResourceLocation id, String title, String author, String category,
			String faction, boolean entities, boolean contents, boolean construction, boolean vanillaOnly, boolean overwrite, JsonObject worldgen) {
		public BoundingBox box() {
			return BoundingBox.fromCorners(from, to);
		}
	}

	/** {@code errors} stop an export, {@code warnings} do not. */
	public record Result(List<Component> errors, List<Component> warnings, @Nullable Path pack, int files) {}

	private final ServerLevel level;
	private final Request request;
	private final List<Component> errors = new ArrayList<>();
	private final Map<String, Integer> warnings = new LinkedHashMap<>();
	private final Set<String> mods = new TreeSet<>();

	private BuildingExporter(ServerLevel level, Request request) {
		this.level = level;
		this.request = request;
	}

	public static Path root() {
		return FMLPaths.GAMEDIR.get().resolve("aw_exports").toAbsolutePath().normalize();
	}

	public static Result validate(ServerLevel level, Request request) {
		BuildingExporter exporter = new BuildingExporter(level, request);
		if (exporter.check()) {
			exporter.record();
		}
		return exporter.result(null, 0);
	}

	public static Result export(ServerLevel level, Request request) {
		BuildingExporter exporter = new BuildingExporter(level, request);
		if (!exporter.check()) {
			return exporter.result(null, 0);
		}
		CompoundTag raw = exporter.record();
		if (!exporter.errors.isEmpty()) {
			return exporter.result(null, 0);
		}
		BoundingBox box = request.box();
		BuildingDefinition.Entrance entrance = new BuildingDefinition.Entrance(request.entrance.offset(-box.minX(), -box.minY(), -box.minZ()), request.facing);
		BuildingDefinition definition = new BuildingDefinition(request.id, request.id, null, request.title.isBlank() ? request.id.getPath() : request.title,
				request.author, request.category, request.faction, 0, entrance, List.copyOf(exporter.mods), request.construction, BuildingDefinition.Foundation.NONE,
				List.of(), null, request.worldgen);
		try {
			Path pack = root().resolve(request.id.getNamespace());
			int files = write(pack, definition, raw, !request.vanillaOnly, request.overwrite);
			return exporter.result(pack, files);
		}
		catch (PackWriter.FileExists e) {
			exporter.error("exists", e.getMessage());
		}
		catch (IOException e) {
			net.shadowmage.ancientwarfare.core.AncientWarfareCore.LOG.error("Could not export {}", request.id, e);
			exporter.error("write_failed", String.valueOf(e.getMessage()));
		}
		return exporter.result(null, 0);
	}

	private Result result(@Nullable Path pack, int files) {
		List<Component> list = new ArrayList<>();
		warnings.forEach((text, n) -> {
			String[] parts = text.split("\\|", 2);
			list.add(message(parts[0], n, parts.length > 1 ? parts[1] : ""));
		});
		return new Result(List.copyOf(errors), list, pack, files);
	}

	private static MutableComponent message(String key, Object... args) {
		return Component.translatable("message.ancientwarfarestructure.export." + key, args);
	}

	private void error(String key, Object... args) {
		errors.add(message(key, args));
	}

	private void warn(String key, String detail) {
		warnings.merge(key + "|" + detail, 1, Integer::sum);
	}

	private boolean check() {
		try {
			WorldgenSettings.parse(request.worldgen, request.faction, 0);
		}
		catch (RuntimeException e) {
			error("worldgen", String.valueOf(e.getMessage()));
		}
		BoundingBox box = request.box();
		long volume = (long) box.getXSpan() * box.getYSpan() * box.getZSpan();
		if (volume > AWStructureConfig.MAX_VOLUME.get()) {
			error("too_big", volume, AWStructureConfig.MAX_VOLUME.get());
		}
		if (request.id.getNamespace().equals("minecraft") || !PACK_NAME.matcher(request.id.getNamespace()).matches() || !safePath(request.id.getPath())
				|| RESERVED.contains(request.id.getNamespace())) {
			error("bad_name", request.id.toString());
		}
		if (box.minY() < level.getMinBuildHeight() || box.maxY() >= level.getMaxBuildHeight()) {
			error("outside_world");
		}
		if (!level.hasChunksAt(new BlockPos(box.minX(), box.minY(), box.minZ()), new BlockPos(box.maxX(), box.maxY(), box.maxZ()))) {
			error("not_loaded");
		}
		if (!box.inflatedBy(1).isInside(request.entrance)) {
			error("entrance_outside");
		}
		return errors.isEmpty();
	}

	static boolean safePath(String path) {
		for (String part : path.split("/", -1)) {
			if (part.isEmpty() || part.startsWith(".") || part.endsWith(".") || part.length() > 64 || RESERVED.contains(part.split("\\.")[0])) {
				return false;
			}
		}
		return path.length() <= 128;
	}

	private CompoundTag record() {
		BoundingBox box = request.box();
		TemplateBuilder out = new TemplateBuilder(new Vec3i(box.getXSpan(), box.getYSpan(), box.getZSpan()));
		int solid = 0;
		for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
			BlockState state = level.getBlockState(p);
			if (state.getBlock() instanceof StructureVoidBlock) {
				continue; // means "leave whatever is there"
			}
			BlockPos relative = p.offset(-box.minX(), -box.minY(), -box.minZ());
			BlockEntity be = level.getBlockEntity(p);
			solid += state.isAir() ? 0 : 1;
			if (be instanceof BuildingMarkerBlockEntity marker) {
				marker(out, relative, state, marker);
				continue;
			}
			if (state.getBlock() instanceof GameMasterBlock && !(state.getBlock() instanceof JigsawBlock)) {
				if (!(state.getBlock() instanceof StructureBlock && state.getValue(StructureBlock.MODE) == StructureMode.DATA)) {
					warn("command_block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
					out.block(relative, NbtUtils.writeBlockState(Blocks.AIR.defaultBlockState()), null);
					continue;
				}
			}
			if (AWStructureConfig.lists(AWStructureConfig.SCANNER_SKIPPED, BuiltInRegistries.BLOCK.getKey(state.getBlock()))) {
				warn("skipped", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
				out.block(relative, NbtUtils.writeBlockState(Blocks.AIR.defaultBlockState()), null);
				continue;
			}
			if (state.is(Blocks.MOVING_PISTON)) {
				warn("moving", "");
				out.block(relative, NbtUtils.writeBlockState(Blocks.AIR.defaultBlockState()), null);
				continue;
			}
			mod(BuiltInRegistries.BLOCK.getKey(state.getBlock()), "block");
			CompoundTag nbt = null;
			if (be != null) {
				if (be.onlyOpCanSetNbt() && !(state.getBlock() instanceof JigsawBlock) && !(state.getBlock() instanceof StructureBlock)) {
					warn("command_block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
				} else {
					nbt = clean(be.saveWithId(level.registryAccess()), BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
				}
			}
			out.block(relative, NbtUtils.writeBlockState(state), nbt);
		}
		if (solid == 0) {
			error("empty");
		}
		if (request.entities) {
			for (Entity entity : level.getEntities((Entity) null, AABB.of(box), e -> !(e instanceof Player))) {
				ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
				CompoundTag nbt = new CompoundTag();
				if (entity instanceof ItemEntity || entity instanceof Projectile || entity.isVehicle() && entity.hasExactlyOnePlayerPassenger() || !entity.save(nbt)) {
					warn("entity_left_out", type.toString());
					continue;
				}
				mod(type, "entity");
				List.of("Pos", "Motion", "PortalCooldown", "FallDistance", "Air", "Fire", "HurtTime", "DeathTime", "Brain", "Leash").forEach(nbt::remove);
				BuildPlan.withoutIdentity(nbt);
				out.entity(entity.getX() - box.minX(), entity.getY() - box.minY(), entity.getZ() - box.minZ(), clean(nbt, type.toString()));
			}
		}
		return out.build();
	}

	private void marker(TemplateBuilder out, BlockPos at, BlockState state, BuildingMarkerBlockEntity marker) {
		if (marker.id().isEmpty()) {
			warn("empty_marker", "");
			out.block(at, NbtUtils.writeBlockState(Blocks.AIR.defaultBlockState()), null);
			return;
		}
		if (request.vanillaOnly) {
			CompoundTag nbt = new CompoundTag();
			nbt.putString("id", "minecraft:structure_block");
			nbt.putString("mode", "DATA");
			nbt.putString("metadata", "aw:" + marker.kind().getSerializedName() + " " + marker.id());
			out.block(at, NbtUtils.writeBlockState(Blocks.STRUCTURE_BLOCK.defaultBlockState().setValue(StructureBlock.MODE, StructureMode.DATA)), nbt);
			warn("marker_as_data", marker.id());
			return;
		}
		mods.add("ancientwarfarestructure");
		if (marker.kind() == MarkerKind.ENTITY || marker.kind() == MarkerKind.GUARD) {
			ResourceLocation id = ResourceLocation.tryParse(marker.id());
			if (id != null) {
				mod(id, "entity");
			}
		}
		CompoundTag nbt = marker.saveWithId(level.registryAccess());
		nbt.putBoolean("armed", true);
		out.block(at, NbtUtils.writeBlockState(state.setValue(BuildingMarkerBlock.KIND, marker.kind())), nbt);
	}

	private void mod(ResourceLocation id, String type) {
		if (id.getNamespace().equals("minecraft")) {
			return;
		}
		mods.add(id.getNamespace());
		if (request.vanillaOnly && errors.size() < 12) {
			Component error = message("not_vanilla", type, id.toString());
			if (!errors.contains(error)) {
				errors.add(error);
			}
		}
	}

	/** Removes owners and other personal data, and the items unless the builder asked for them. */
	private CompoundTag clean(CompoundTag tag, String where) {
		boolean owned = hasPrivate(tag);
		boolean locked = !tag.getString("Lock").isEmpty();
		if ((!request.contents || owned || locked) && !tag.getList("Items", Tag.TAG_COMPOUND).isEmpty()) {
			tag.remove("Items");
			warn(owned || locked ? "private_contents" : "contents", where);
		}
		tag.remove("Lock");
		strip(tag);
		return tag;
	}

	private static boolean hasPrivate(CompoundTag tag) {
		return tag.getAllKeys().stream().anyMatch(k -> PRIVATE.matcher(k).matches() && !k.equals("UUID")
				|| !k.equals("Items") && tag.get(k) instanceof CompoundTag child && hasPrivate(child));
	}

	static void strip(CompoundTag tag) {
		for (String key : List.copyOf(tag.getAllKeys())) {
			if (PRIVATE.matcher(key).matches() || key.equals("Command") || key.equals("LastOutput")) {
				tag.remove(key);
			} else if (tag.get(key) instanceof CompoundTag child) {
				strip(child);
			} else if (tag.get(key) instanceof ListTag list && list.getElementType() == Tag.TAG_COMPOUND) {
				list.forEach(t -> strip((CompoundTag) t));
			}
		}
	}

	/** @return number of files written */
	public static int write(Path pack, BuildingDefinition definition, CompoundTag raw, boolean withDefinition, boolean overwrite) throws IOException {
		PackWriter writer = new PackWriter(pack, definition.id(), Buildings.size(raw), withDefinition, overwrite);
		if (writer.tiled()) {
			for (Map.Entry<String, CompoundTag> piece : TemplateBuilder.split(raw, PackWriter.TILE).entrySet()) {
				writer.piece(piece.getKey(), piece.getValue());
			}
		} else {
			writer.piece("", raw);
		}
		return writer.finish(definition);
	}
}
