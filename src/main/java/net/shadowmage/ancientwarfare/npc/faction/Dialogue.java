package net.shadowmage.ancientwarfare.npc.faction;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;

/** What people of factions say, from data/&lt;namespace&gt;/aw_dialogue. Several files about one faction add up. */
public class Dialogue extends SimpleJsonResourceReloadListener {
	public record Lines(List<Component> friendly, List<Component> hostile) {
		private Lines() {
			this(new ArrayList<>(), new ArrayList<>());
		}
	}

	private static volatile Map<String, Lines> all = Map.of();
	private final ICondition.IContext conditions;

	public Dialogue(ICondition.IContext conditions) {
		super(new Gson(), "aw_dialogue");
		this.conditions = conditions;
	}

	public static void clear() {
		all = Map.of();
	}

	/** Everybody begins with a sentence of his own and goes on through the others. Null: nothing to say. @param turn how often he has spoken */
	@Nullable
	public static Component line(String faction, boolean hostile, UUID speaker, int turn) {
		Lines lines = all.get(faction);
		List<Component> choice = lines == null ? List.of() : hostile ? lines.hostile : lines.friendly;
		return choice.isEmpty() ? null : choice.get(Math.floorMod(speaker.hashCode() + (long) turn, choice.size()));
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		List<String> errors = new ArrayList<>();
		all = parse(files, conditions, errors);
		errors.forEach(e -> AncientWarfareCore.LOG.error("Dialogue {}", e));
		AncientWarfareCore.LOG.info("Loaded dialogue of {} factions", all.size());
	}

	public static Map<String, Lines> parse(Map<ResourceLocation, JsonElement> files, ICondition.IContext conditions, List<String> errors) {
		Map<String, Lines> loaded = new HashMap<>();
		new TreeMap<>(files).forEach((id, json) -> {
			try {
				if (DataFiles.active(json, "dialogue", conditions)) {
					JsonObject o = json.getAsJsonObject();
					ReplacementRule.unknownKeys(o, Set.of(DataFiles.CONDITIONS, "comment", "faction", "friendly", "hostile"), "dialogue");
					List<Component> friendly = lines(o, "friendly");
					List<Component> hostile = lines(o, "hostile");
					Lines all = loaded.computeIfAbsent(GsonHelper.getAsString(o, "faction"), k -> new Lines());
					all.friendly.addAll(friendly);
					all.hostile.addAll(hostile);
				}
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		});
		return loaded;
	}

	private static List<Component> lines(JsonObject o, String key) {
		List<Component> out = new ArrayList<>();
		for (JsonElement e : GsonHelper.getAsJsonArray(o, key, new JsonArray())) {
			out.add(ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, e).getOrThrow(JsonParseException::new));
		}
		return out;
	}
}
