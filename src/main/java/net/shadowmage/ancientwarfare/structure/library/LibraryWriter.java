package net.shadowmage.ancientwarfare.structure.library;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.PackWriter;
import net.shadowmage.ancientwarfare.structure.building.PlacementReport;
import net.shadowmage.ancientwarfare.structure.legacy.LegacyConverter;

/** Writes converted buildings as a library. The packs are the folders the old files lay in. */
public final class LibraryWriter {
	/** So that converting the same files twice gives the same bytes. */
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
	/** What the names of folders in the old pack begin with. */
	private static final Map<String, String> CATEGORIES = new java.util.LinkedHashMap<>();

	static {
		CATEGORIES.put("awnation", "nations");
		CATEGORIES.put("awpower", "powers");
		CATEGORIES.put("awtribal", "tribes");
		CATEGORIES.put("awwonders", "wonders");
		CATEGORIES.put("mod", "mod_lairs");
		CATEGORIES.put("monster", "monsters");
		CATEGORIES.put("ocean", "ocean");
		CATEGORIES.put("ruins", "ruins");
		CATEGORIES.put("survival", "survival");
	}

	public record Place(String category, String pack) {}

	private final Path root;
	private final String namespace;
	private final Path pack;
	private final Map<String, Map<String, JsonObject>> buildings = new TreeMap<>();

	public LibraryWriter(Path pack, String namespace) {
		this.pack = pack;
		this.namespace = namespace;
		root = pack.resolve("data").resolve(namespace).resolve("aw_library");
	}

	/** towns/house/Empire becomes the pack town_house_empire of the category towns, normal/AWNationElf the pack awnation_elf of nations. */
	public static Place place(Path file) {
		Path folder = file.getParent();
		String own = folder == null ? "loose" : LegacyConverter.cleanName(folder.getFileName().toString());
		for (int i = 0; folder != null && i + 1 < folder.getNameCount(); i++) {
			if (folder.getName(i).toString().equalsIgnoreCase("towns")) {
				String kind = LegacyConverter.cleanName(folder.getName(i + 1).toString()).replace("town_", "");
				return new Place("towns", i + 2 < folder.getNameCount() ? "town_" + kind + "_" + own.replaceAll("_walls$", "") : "town_" + kind);
			}
		}
		return new Place(CATEGORIES.entrySet().stream().filter(e -> own.startsWith(e.getKey())).map(Map.Entry::getValue).findFirst().orElse("other"), own);
	}

	public void add(Place place, String name, LegacyConverter converter, PlacementReport check) throws IOException {
		Vec3i size = converter.size();
		CompactStructure.Writer out = new CompactStructure.Writer(size);
		boolean tiled = size.getX() > PackWriter.TILE || size.getY() > PackWriter.TILE || size.getZ() > PackWriter.TILE;
		Map<String, BlockPos> pieces = tiled ? PackWriter.pieces(size, PackWriter.TILE) : Map.of("", BlockPos.ZERO);
		for (Map.Entry<String, BlockPos> piece : pieces.entrySet()) {
			CompoundTag raw = converter.piece(piece.getValue(), tiled ? PackWriter.pieceSize(size, piece.getValue(), PackWriter.TILE) : size, piece.getKey(), PackWriter.TILE);
			check.addAll(BuildingResolver.resolve(converter.building, raw, ReplacementContext.NONE).report());
			out.add(raw, piece.getValue());
		}
		Path file = root.resolve(place.category).resolve(place.pack).resolve(name + ".awb");
		Files.createDirectories(file.getParent());
		try (OutputStream to = new BufferedOutputStream(Files.newOutputStream(file))) {
			out.write(to);
		}
		BuildingDefinition b = converter.building;
		JsonObject json = new BuildingDefinition(b.id(), b.id(), new BuildingDefinition.Tiles(size, PackWriter.TILE), b.title(), b.author(), place.category, b.faction(), b.tier(), b.entrance(), b.requiredMods(),
				b.constructionEnabled(), b.foundation(), b.palettes(), b.lootTable(), b.worldgen()).toJson();
		json.remove("template"); // it is the id
		if (json.has("worldgen")) {
			JsonObject worldgen = json.getAsJsonObject("worldgen");
			worldgen.remove("comment");
			worldgen.entrySet().removeIf(e -> e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isBoolean() && !e.getValue().getAsBoolean()); // the usual
		}
		buildings.computeIfAbsent(place.category + "/" + place.pack, k -> new TreeMap<>()).put(name, json);
	}

	public void finish() throws IOException {
		StringBuilder list = new StringBuilder();
		for (Map.Entry<String, Map<String, JsonObject>> e : buildings.entrySet()) {
			StringBuilder text = new StringBuilder("{\"buildings\": {\n");
			int n = 0;
			for (Map.Entry<String, JsonObject> b : e.getValue().entrySet()) {
				text.append(GSON.toJson(b.getKey())).append(": ").append(GSON.toJson(b.getValue())).append(++n < e.getValue().size() ? ",\n" : "\n");
			}
			PackWriter.text(root.resolve(e.getKey() + ".json"), text.append("}}\n").toString());
			list.append(e.getKey()).append(' ').append(n).append('\n');
		}
		PackWriter.text(root.resolve("packs.txt"), list.toString());
		PackWriter.meta(pack, "Buildings: " + namespace);
	}
}
