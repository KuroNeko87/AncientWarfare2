package net.shadowmage.ancientwarfare.structure.building;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

/** Writes one building into a pack folder, piece by piece, so that even the largest never has to be in memory at once. */
public final class PackWriter {
	/** Vanilla structure blocks and jigsaw pieces go up to this size. Anything larger is cut. */
	public static final int TILE = 48;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private final Path pack;
	private final ResourceLocation id;
	private final Vec3i size;
	private final boolean withDefinition;
	private int files;

	public static final class FileExists extends IOException {
		private FileExists(String file) {
			super(file);
		}
	}

	/** Checks first: if any file is in the way and {@code overwrite} is false, nothing is written at all. */
	public PackWriter(Path pack, ResourceLocation id, Vec3i size, boolean withDefinition, boolean overwrite) throws IOException {
		this.pack = pack.toAbsolutePath().normalize();
		this.id = id;
		this.size = size;
		this.withDefinition = withDefinition;
		if (!this.pack.startsWith(BuildingExporter.root()) || !BuildingExporter.safePath(id.getPath())) {
			throw new IOException("outside the export folder");
		}
		if (!overwrite) {
			for (String piece : pieces().keySet()) {
				absent(structure(piece));
			}
			if (withDefinition) {
				absent(definition());
			}
		}
	}

	private static void absent(Path file) throws FileExists {
		if (Files.exists(file)) {
			throw new FileExists(BuildingExporter.root().relativize(file).toString().replace('\\', '/'));
		}
	}

	public boolean tiled() {
		return size.getX() > TILE || size.getY() > TILE || size.getZ() > TILE;
	}

	/** Name and corner of every piece. An uncut building is one piece without a name. */
	public Map<String, BlockPos> pieces() {
		return tiled() ? pieces(size, TILE) : Map.of("", BlockPos.ZERO);
	}

	static Map<String, BlockPos> pieces(Vec3i size, int tile) {
		Map<String, BlockPos> out = new LinkedHashMap<>();
		for (int x = 0; x < size.getX(); x += tile) {
			for (int y = 0; y < size.getY(); y += tile) {
				for (int z = 0; z < size.getZ(); z += tile) {
					out.put(x / tile + "_" + y / tile + "_" + z / tile, new BlockPos(x, y, z));
				}
			}
		}
		return out;
	}

	public static Vec3i pieceSize(Vec3i size, BlockPos corner, int tile) {
		return new Vec3i(Math.min(tile, size.getX() - corner.getX()), Math.min(tile, size.getY() - corner.getY()), Math.min(tile, size.getZ() - corner.getZ()));
	}

	private Path structure(String piece) {
		Path structures = pack.resolve("data").resolve(id.getNamespace()).resolve("structures");
		return piece.isEmpty() ? structures.resolve(id.getPath() + ".nbt") : structures.resolve(id.getPath()).resolve(piece + ".nbt");
	}

	private Path definition() {
		return pack.resolve("data").resolve(id.getNamespace()).resolve("aw_buildings").resolve(id.getPath() + ".json");
	}

	public void piece(String name, CompoundTag nbt) throws IOException {
		Path file = structure(name);
		Files.createDirectories(file.getParent());
		Path temp = file.resolveSibling(file.getFileName() + ".tmp");
		NbtIo.writeCompressed(nbt, temp.toFile());
		Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
		files++;
	}

	/** @return number of files written for this building */
	public int finish(BuildingDefinition building) throws IOException {
		if (withDefinition) {
			BuildingDefinition.Tiles tiles = tiled() ? new BuildingDefinition.Tiles(size, TILE) : null;
			text(definition(), GSON.toJson(new BuildingDefinition(id, id, tiles, building.title(), building.author(), building.category(), building.faction(),
					building.tier(), building.entrance(), building.requiredMods(), building.constructionEnabled(), building.foundation(), building.palettes(),
					building.lootTable(), building.worldgen()).toJson()) + "\n");
			files++;
		}
		meta(pack, "Buildings: " + id.getNamespace());
		return files;
	}

	/** Makes the folder a datapack, unless it is one already. */
	public static void meta(Path pack, String description) throws IOException {
		Path meta = pack.resolve("pack.mcmeta");
		if (!Files.exists(meta)) {
			JsonObject inner = new JsonObject();
			inner.addProperty("pack_format", SharedConstants.getCurrentVersion().getPackVersion(PackType.SERVER_DATA));
			inner.addProperty("description", description);
			JsonObject outer = new JsonObject();
			outer.add("pack", inner);
			text(meta, GSON.toJson(outer) + "\n");
		}
	}

	public static void text(Path file, String text) throws IOException {
		Files.createDirectories(file.getParent());
		Path temp = file.resolveSibling(file.getFileName() + ".tmp");
		Files.writeString(temp, text, StandardCharsets.UTF_8);
		Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
	}
}
