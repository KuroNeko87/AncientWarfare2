package net.shadowmage.ancientwarfare.structure.building;

import net.shadowmage.ancientwarfare.structure.library.Libraries;
import net.shadowmage.ancientwarfare.structure.library.CompactStructure;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.datafix.fixes.References;
import com.mojang.serialization.Dynamic;
import net.shadowmage.ancientwarfare.structure.legacy.OldItems;
import net.minecraft.nbt.NbtAccounter;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;

/** All building definitions, and raw access to structure NBT. Raw, because vanilla turns unknown blocks into air while loading. */
public class Buildings extends SimpleJsonResourceReloadListener {
	private static final FileToIdConverter FILES = new FileToIdConverter("structure", ".nbt");
	private static volatile Map<ResourceLocation, BuildingDefinition> definitions = Map.of();

	private final ICondition.IContext conditions;

	public Buildings(ICondition.IContext conditions) {
		super(new Gson(), "aw_buildings");
		this.conditions = conditions;
	}

	public static Map<ResourceLocation, BuildingDefinition> all() {
		return definitions;
	}

	public static void clear() {
		definitions = Map.of();
		Libraries.clear();
	}

	/** The files of datapacks, and the packs of libraries that are switched on. */
	@Override
	protected Map<ResourceLocation, JsonElement> prepare(ResourceManager manager, ProfilerFiller profiler) {
		Map<ResourceLocation, JsonElement> files = super.prepare(manager, profiler);
		Libraries.load(manager, files);
		return files;
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		List<String> errors = new ArrayList<>();
		Map<ResourceLocation, BuildingDefinition> loaded = parse(files, conditions, errors);
		errors.forEach(e -> AncientWarfareCore.LOG.error("Building {}", e));
		if (!errors.isEmpty() && !definitions.isEmpty()) {
			AncientWarfareCore.LOG.error("Kept the previous {} buildings because of the errors above", definitions.size());
			return;
		}
		definitions = loaded;
		AncientWarfareCore.LOG.info("Loaded {} buildings", loaded.size());
	}

	public static Map<ResourceLocation, BuildingDefinition> parse(Map<ResourceLocation, JsonElement> files, ICondition.IContext conditions, List<String> errors) {
		Map<ResourceLocation, BuildingDefinition> loaded = new TreeMap<>();
		files.forEach((id, json) -> {
			try {
				if (DataFiles.active(json, "building", conditions)) {
					loaded.put(id, BuildingDefinition.fromJson(id, json.getAsJsonObject()));
				}
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		});
		return Collections.unmodifiableMap(loaded);
	}

	/** What somebody has added stands before the many buildings of the mod. */
	public static List<ResourceLocation> othersFirst(java.util.Collection<ResourceLocation> ids) {
		return ids.stream().sorted(java.util.Comparator.comparing((ResourceLocation id) -> id.getNamespace().equals("ancientwarfare")).thenComparing(id -> id)).toList();
	}

	/** Buildings first, then every plain structure in any datapack. */
	public static List<ResourceLocation> ids(MinecraftServer server) {
		TreeSet<ResourceLocation> plain = new TreeSet<>();
		FILES.listMatchingResources(server.getResourceManager()).keySet().forEach(f -> plain.add(FILES.fileToId(f)));
		for (BuildingDefinition building : definitions.values()) {
			plain.remove(building.template());
			if (building.tiles() != null) {
				String prefix = building.template().getPath() + "/";
				plain.removeIf(id -> id.getNamespace().equals(building.template().getNamespace()) && id.getPath().startsWith(prefix));
			}
		}
		plain.removeAll(definitions.keySet());
		List<ResourceLocation> out = new ArrayList<>(othersFirst(definitions.keySet()));
		out.addAll(plain);
		return out;
	}

	/** A definition, or a bare one when only the structure file exists. */
	public static Optional<BuildingDefinition> find(MinecraftServer server, ResourceLocation id) {
		BuildingDefinition definition = definitions.get(id);
		if (definition != null) {
			return Optional.of(definition);
		}
		Optional<BuildingDefinition> off = Libraries.find(server.getResourceManager(), id);
		if (off.isPresent()) {
			return off;
		}
		return server.getResourceManager().getResource(FILES.idToFile(id)).isPresent() || Files.isRegularFile(generated(server, id))
				? Optional.of(BuildingDefinition.bare(id)) : Optional.empty();
	}

	private static Path generated(MinecraftServer server, ResourceLocation id) {
		return server.getWorldPath(LevelResource.GENERATED_DIR).resolve(id.getNamespace()).resolve("structures").resolve(id.getPath() + ".nbt");
	}

	/** Structure NBT in the current data version with a single palette. Tiled buildings are joined. */
	public static CompoundTag readRaw(MinecraftServer server, BuildingDefinition building) throws IOException {
		CompactStructure compact = compact(server, building);
		if (building.tiles() == null) {
			return compact == null ? readFile(server, building.template()) : upgrade(server, compact.whole());
		}
		Vec3i size = building.tiles().size();
		long volume = (long) size.getX() * size.getY() * size.getZ();
		if (volume > AWStructureConfig.MAX_VOLUME.get()) { // before reading hundreds of pieces into memory
			throw new IOException(volume + " blocks is over the limit max_volume = " + AWStructureConfig.MAX_VOLUME.get());
		}
		if (compact != null) {
			return upgrade(server, compact.whole());
		}
		int step = building.tiles().tile();
		TemplateBuilder joined = new TemplateBuilder(size);
		for (int x = 0; x < size.getX(); x += step) {
			for (int y = 0; y < size.getY(); y += step) {
				for (int z = 0; z < size.getZ(); z += step) {
					joined.add(readFile(server, building.template().withSuffix("/" + x / step + "_" + y / step + "_" + z / step)), new BlockPos(x, y, z));
				}
			}
		}
		return joined.build();
	}

	/** One file of a building and where it goes. {@code raw} is null when only the place was asked for. */
	public record Piece(@javax.annotation.Nullable CompoundTag raw, BlockPos at) {}

	private static int steps(int length, int step) {
		return (length + step - 1) / step;
	}

	public static int pieceCount(BuildingDefinition building) {
		if (building.tiles() == null) {
			return 1;
		}
		Vec3i size = building.tiles().size();
		int step = building.tiles().tile();
		return steps(size.getX(), step) * steps(size.getY(), step) * steps(size.getZ(), step);
	}

	/** Lower pieces first. */
	public static Piece pieceAt(BuildingDefinition building, int index) {
		if (building.tiles() == null) {
			return new Piece(null, BlockPos.ZERO);
		}
		Vec3i size = building.tiles().size();
		int step = building.tiles().tile();
		int xs = steps(size.getX(), step);
		int zs = steps(size.getZ(), step);
		return new Piece(null, new BlockPos(index % xs * step, index / (xs * zs) * step, index / xs % zs * step));
	}

	public static Piece piece(MinecraftServer server, BuildingDefinition building, int index) throws IOException {
		BlockPos at = pieceAt(building, index).at;
		CompactStructure compact = compact(server, building);
		if (compact != null) {
			int tile = building.tiles() == null ? Integer.MAX_VALUE : building.tiles().tile();
			return new Piece(upgrade(server, compact.piece(at, PackWriter.pieceSize(compact.size(), at, tile), tile)), at);
		}
		if (building.tiles() == null) {
			return new Piece(readFile(server, building.template()), at);
		}
		int step = building.tiles().tile();
		return new Piece(readFile(server, building.template().withSuffix("/" + at.getX() / step + "_" + at.getY() / step + "_" + at.getZ() / step)), at);
	}

	/** From a library, unless a datapack has ordinary structure files under the same name. */
	@javax.annotation.Nullable
	private static CompactStructure compact(MinecraftServer server, BuildingDefinition building) throws IOException {
		ResourceManager files = server.getResourceManager();
		return files.getResource(FILES.idToFile(building.tiles() == null ? building.template() : building.template().withSuffix("/0_0_0"))).isPresent() ? null : Libraries.structure(files, building.template());
	}

	public static Vec3i fullSize(MinecraftServer server, BuildingDefinition building) throws IOException {
		CompactStructure compact = building.tiles() == null ? compact(server, building) : null;
		return compact != null ? compact.size() : building.tiles() == null ? size(readFile(server, building.template())) : building.tiles().size();
	}

	private static CompoundTag readFile(MinecraftServer server, ResourceLocation id) throws IOException {
		Optional<Resource> resource = server.getResourceManager().getResource(FILES.idToFile(id));
		CompoundTag tag;
		if (resource.isPresent()) {
			try (InputStream in = resource.get().open()) {
				tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
			}
		} else {
			Path file = generated(server, id);
			if (!Files.isRegularFile(file)) {
				throw new IOException("structure file " + id + " does not exist");
			}
			tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
		}
		return upgrade(server, tag);
	}

	static CompoundTag upgrade(MinecraftServer server, CompoundTag tag) {
		int version = tag.contains("DataVersion", Tag.TAG_ANY_NUMERIC) ? tag.getInt("DataVersion") : 500;
		int current = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
		if (version < current) {
			tag = DataFixTypes.STRUCTURE.updateToCurrentVersion(server.getFixerUpper(), tag, version);
			tag.putInt("DataVersion", current);
			OldItems.settle(tag, item -> (CompoundTag) server.getFixerUpper().update(References.ITEM_STACK, new Dynamic<Tag>(NbtOps.INSTANCE, item), version, current).getValue());
		}
		if (tag.contains("palettes", Tag.TAG_LIST)) { // shipwrecks and similar carry several looks; the first one is used
			ListTag palettes = tag.getList("palettes", Tag.TAG_LIST);
			tag.put("palette", palettes.getList(0).copy());
			tag.remove("palettes");
		}
		return tag;
	}

	public static Vec3i size(CompoundTag raw) {
		ListTag size = raw.getList("size", Tag.TAG_INT);
		return new Vec3i(size.getInt(0), size.getInt(1), size.getInt(2));
	}

	static ListTag ints(int... values) {
		ListTag list = new ListTag();
		for (int v : values) {
			list.add(IntTag.valueOf(v));
		}
		return list;
	}
}
