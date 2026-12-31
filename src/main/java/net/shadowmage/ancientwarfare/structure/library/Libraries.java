package net.shadowmage.ancientwarfare.structure.library;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.lang.ref.SoftReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;

/**
 * Many buildings in few files. data/&lt;namespace&gt;/aw_library/&lt;category&gt;/&lt;pack&gt;.json describes the buildings of one pack; their blocks lie
 * beside it in &lt;pack&gt;/&lt;name&gt;.awb and are read when one is built. Category and pack are known from the path, so what is switched off is
 * never opened. The id of a building is &lt;namespace&gt;:&lt;pack&gt;/&lt;name&gt; and does not depend on its category.
 */
public final class Libraries {
	private static final String FOLDER = "aw_library";

	/** @param buildings how many were loaded; -1 if the pack is switched off */
	public record Pack(ResourceLocation id, String category, String source, int buildings) {
		public boolean on() {
			return buildings >= 0;
		}
	}

	private static volatile Map<ResourceLocation, Pack> packs = Map.of();
	/** The building read last, because large ones are built piece by piece. */
	private static SoftReference<Map.Entry<ResourceLocation, CompactStructure>> last = new SoftReference<>(null);

	private Libraries() {}

	public static Map<ResourceLocation, Pack> packs() {
		return packs;
	}

	public static void clear() {
		packs = Map.of();
		last = new SoftReference<>(null);
	}

	/** Adds the buildings of all packs that are switched on, unless a datapack has a file of its own for one. */
	public static void load(ResourceManager manager, Map<ResourceLocation, JsonElement> buildings) {
		Map<ResourceLocation, Pack> found = new TreeMap<>();
		manager.listResources(FOLDER, id -> id.getPath().endsWith(".json")).forEach((file, resource) -> {
			String[] path = file.getPath().split("/");
			if (path.length != 3) {
				AncientWarfareCore.LOG.error("Library {} must lie in {}/<category>/<pack>.json", file, FOLDER);
				return;
			}
			ResourceLocation id = file.withPath(path[2].substring(0, path[2].length() - 5));
			if (found.containsKey(id)) {
				AncientWarfareCore.LOG.error("The pack {} is in the categories {} and {}; only the first counts", id, found.get(id).category, path[1]);
				return;
			}
			if (!LibraryConfig.on(id, path[1])) {
				found.put(id, new Pack(id, path[1], resource.sourcePackId(), -1));
				return;
			}
			int n = 0;
			try (Reader reader = resource.openAsReader()) {
				JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
				ReplacementRule.unknownKeys(json, Set.of(DataFiles.CONDITIONS, "comment", "buildings"), "library");
				JsonArray conditions = GsonHelper.getAsJsonArray(json, DataFiles.CONDITIONS, new JsonArray());
				for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(json, "buildings").entrySet()) {
					ResourceLocation building = id.withSuffix("/" + e.getKey());
					if (!conditions.isEmpty()) { // are checked with those of the buildings, when the mods and tags are known
						JsonObject one = e.getValue().getAsJsonObject();
						JsonArray all = conditions.deepCopy();
						all.addAll(GsonHelper.getAsJsonArray(one, DataFiles.CONDITIONS, new JsonArray()));
						one.add(DataFiles.CONDITIONS, all);
					}
					buildings.putIfAbsent(building, e.getValue());
					n++;
				}
			}
			catch (IOException | RuntimeException e) {
				AncientWarfareCore.LOG.error("Library {}: {}", file, e.getMessage());
			}
			found.put(id, new Pack(id, path[1], resource.sourcePackId(), n));
		});
		buildings.keySet().removeIf(LibraryConfig::excluded);
		packs = found;
	}

	private static Optional<Pack> pack(ResourceLocation building) {
		int slash = building.getPath().indexOf('/');
		return slash < 0 ? Optional.empty() : Optional.ofNullable(packs.get(building.withPath(building.getPath().substring(0, slash))));
	}

	/** What the pack says about one building, also if the pack is switched off: something may have begun to build it before. */
	public static Optional<BuildingDefinition> find(ResourceManager manager, ResourceLocation building) {
		return pack(building).flatMap(p -> manager.getResource(p.id.withPath(FOLDER + "/" + p.category + "/" + p.id.getPath() + ".json"))).flatMap(r -> {
			try (Reader reader = r.openAsReader()) {
				JsonElement one = GsonHelper.getAsJsonObject(JsonParser.parseReader(reader).getAsJsonObject(), "buildings").get(building.getPath().substring(building.getPath().indexOf('/') + 1));
				return one == null ? Optional.empty() : Optional.of(BuildingDefinition.fromJson(building, one.getAsJsonObject()));
			}
			catch (IOException | RuntimeException e) {
				AncientWarfareCore.LOG.error("Building {}: {}", building, e.getMessage());
				return Optional.empty();
			}
		});
	}

	/** The blocks of a building, or null if no library has it. */
	@Nullable
	public static CompactStructure structure(ResourceManager manager, ResourceLocation building) throws IOException {
		Pack p = pack(building).orElse(null);
		if (p == null) {
			return null;
		}
		synchronized (Libraries.class) {
			Map.Entry<ResourceLocation, CompactStructure> known = last.get();
			if (known != null && known.getKey().equals(building)) {
				return known.getValue();
			}
			Optional<Resource> file = manager.getResource(building.withPath(FOLDER + "/" + p.category + "/" + building.getPath() + ".awb"));
			if (file.isEmpty()) {
				return null;
			}
			try (InputStream in = file.get().open()) {
				CompactStructure read = CompactStructure.read(in);
				last = new SoftReference<>(Map.entry(building, read));
				return read;
			}
		}
	}

	/** Categories in order, with their packs. */
	public static Map<String, List<Pack>> byCategory() {
		Map<String, List<Pack>> out = new TreeMap<>();
		packs.values().forEach(p -> out.computeIfAbsent(p.category, k -> new ArrayList<>()).add(p));
		return out;
	}
}
