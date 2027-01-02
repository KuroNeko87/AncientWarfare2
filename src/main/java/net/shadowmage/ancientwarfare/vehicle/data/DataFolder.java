package net.shadowmage.ancientwarfare.vehicle.data;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiFunction;

/** All files of one kind, data/&lt;namespace&gt;/&lt;folder&gt;/*.json. The server reads them and tells clients, so that both know the same. A broken file is left out and named in the log. */
public final class DataFolder<T> {
	private static final Gson GSON = new Gson();
	public final String folder;
	private final BiFunction<ResourceLocation, JsonObject, T> reader;
	private volatile Map<ResourceLocation, T> all = Map.of();
	/** What clients get. */
	private volatile Map<ResourceLocation, String> source = Map.of();

	DataFolder(String folder, BiFunction<ResourceLocation, JsonObject, T> reader) {
		this.folder = folder;
		this.reader = reader;
	}

	@Nullable
	public T get(@Nullable ResourceLocation id) {
		return id == null ? null : all.get(id);
	}

	/** In the order of their names. */
	public Map<ResourceLocation, T> all() {
		return all;
	}

	public Map<ResourceLocation, String> source() {
		return source;
	}

	public void clear() {
		all = Map.of();
		source = Map.of();
	}

	/** On a client. */
	public void receive(Map<ResourceLocation, String> files) {
		Map<ResourceLocation, JsonElement> parsed = new TreeMap<>();
		files.forEach((id, text) -> parsed.put(id, JsonParser.parseString(text)));
		load(parsed, new ArrayList<>());
	}

	/** Also for tests. */
	public void load(Map<ResourceLocation, JsonElement> files, List<String> errors) {
		Map<ResourceLocation, T> read = new TreeMap<>();
		Map<ResourceLocation, String> texts = new TreeMap<>();
		files.forEach((id, json) -> {
			try {
				read.put(id, reader.apply(id, GsonHelper.convertToJsonObject(json, folder)));
				texts.put(id, GSON.toJson(json));
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		});
		all = Collections.unmodifiableMap(read);
		source = Collections.unmodifiableMap(texts);
	}

	public SimpleJsonResourceReloadListener listener(ICondition.IContext conditions) {
		return new SimpleJsonResourceReloadListener(GSON, folder) {
			@Override
			protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
				List<String> errors = new ArrayList<>();
				Map<ResourceLocation, JsonElement> active = new TreeMap<>();
				files.forEach((id, json) -> {
					try {
						if (DataFiles.active(json, folder, conditions)) {
							active.put(id, json);
						}
					}
					catch (RuntimeException e) {
						errors.add(id + ": " + e.getMessage());
					}
				});
				load(active, errors);
				errors.forEach(e -> AncientWarfareCore.LOG.error("{} {}", folder, e));
				AncientWarfareCore.LOG.info("Loaded {} files of {}", all.size(), folder);
			}
		};
	}
}
