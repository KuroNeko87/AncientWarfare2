package net.shadowmage.ancientwarfare.core.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.item.ItemData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Chapters of the manual, from assets/&lt;namespace&gt;/aw_manual/&lt;language&gt;/&lt;chapter&gt;.json. A resource pack can replace a file; what another
 * namespace has under the same name is added at the end of the chapter.
 */
public class ManualPages extends SimpleJsonResourceReloadListener {
	public static final String CONTENTS = "table_of_contents";
	private static final String ENGLISH = "en_us";

	public sealed interface Element {}

	public record Text(String text) implements Element {}

	public record Heading(String text, int level) implements Element {}

	public record Chapters(List<Map.Entry<String, String>> chapters) implements Element {}

	public record Image(ResourceLocation texture, int width, int height) implements Element {}

	/** As saved data, since there is no world yet when this is read. */
	public record Items(List<CompoundTag> items) implements Element {
		/** Without those that are not in this game. The chapter about siege engines came before them. */
		public List<ItemStack> stacks(HolderLookup.Provider registries) {
			var ops = registries.createSerializationContext(NbtOps.INSTANCE);
			return items.stream().filter(t -> BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(t.getString("id")))).flatMap(t -> ItemStack.CODEC.parse(ops, t).result().stream()).toList();
		}
	}

	private static Map<String, List<Element>> chapters = Map.of();

	public ManualPages() {
		super(new Gson(), "aw_manual");
	}

	/** In this language, or in English, or empty. */
	public static List<Element> chapter(String language, String name) {
		return chapters.getOrDefault(language + "/" + name, chapters.getOrDefault(ENGLISH + "/" + name, List.of()));
	}

	public static Map<String, List<Element>> all() {
		return chapters;
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		Map<String, List<Element>> read = new TreeMap<>();
		files.entrySet().stream().sorted(Map.Entry.<ResourceLocation, JsonElement>comparingByKey((a, b) -> Boolean.compare(!a.getNamespace().equals(AncientWarfareCore.MOD_ID), !b.getNamespace().equals(AncientWarfareCore.MOD_ID)))
				.thenComparing(Map.Entry.comparingByKey())).forEach(e -> {
			try {
				List<Element> elements = new ArrayList<>();
				for (JsonElement element : GsonHelper.getAsJsonArray(e.getValue().getAsJsonObject(), "content")) {
					elements.add(element(element.getAsJsonObject()));
				}
				read.computeIfAbsent(e.getKey().getPath(), k -> new ArrayList<>()).addAll(elements);
			}
			catch (RuntimeException broken) {
				AncientWarfareCore.LOG.error("Chapter {} of the manual: {}", e.getKey(), broken.getMessage());
			}
		});
		chapters = read;
	}

	private static Element element(JsonObject json) {
		String type = GsonHelper.getAsString(json, "type");
		return switch (type) {
			case "text" -> new Text(GsonHelper.getAsString(json, "text"));
			case "heading" -> new Heading(GsonHelper.getAsString(json, "text"), GsonHelper.getAsInt(json, "level", 2));
			case "image" -> new Image(ResourceLocation.parse(GsonHelper.getAsString(json, "texture")), positive(json, "width"), positive(json, "height"));
			case "chapters" -> {
				List<Map.Entry<String, String>> out = new ArrayList<>();
				for (JsonElement e : GsonHelper.getAsJsonArray(json, "chapters")) {
					out.add(Map.entry(GsonHelper.getAsString(e.getAsJsonObject(), "chapter"), GsonHelper.getAsString(e.getAsJsonObject(), "text")));
				}
				yield new Chapters(out);
			}
			case "items" -> {
				List<CompoundTag> out = new ArrayList<>();
				for (JsonElement e : GsonHelper.getAsJsonArray(json, "items", new JsonArray())) {
					CompoundTag tag = new CompoundTag();
					tag.putString("id", ResourceLocation.parse(GsonHelper.getAsString(e.getAsJsonObject(), "id")).toString());
					tag.putInt("count", 1);
					if (e.getAsJsonObject().has("components")) {
						tag.put("components", ItemData.components(e.getAsJsonObject().get("components")));
					}
					out.add(tag);
				}
				yield new Items(out);
			}
			default -> throw new JsonParseException("unknown type '" + type + "'");
		};
	}

	private static int positive(JsonObject json, String key) {
		int value = GsonHelper.getAsInt(json, key);
		if (value < 1) {
			throw new JsonParseException(key + " must be at least 1");
		}
		return value;
	}
}
