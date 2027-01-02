package net.shadowmage.ancientwarfare.vehicle.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * How vehicles look: assets/&lt;namespace&gt;/vehicle_looks.json names a model and a picture for each material, assets/&lt;namespace&gt;/vehicle_models/ has the
 * boxes. Resource packs can change both and add to them.
 */
public final class VehicleLooks {
	/** @param parts all parts of the model by name, however deep */
	public record Look(int number, ModelPart root, Map<String, ModelPart> parts, List<ResourceLocation> textures, float scale) {
		public ResourceLocation texture(int level) {
			return textures.get(Math.clamp(level, 0, textures.size() - 1));
		}

		void turn(String part, float x) {
			ModelPart p = parts.get(part);
			if (p != null) {
				p.xRot = x * Mth.DEG_TO_RAD;
			}
		}

		void turnAside(String part, float y) {
			ModelPart p = parts.get(part);
			if (p != null) {
				p.yRot = y * Mth.DEG_TO_RAD;
			}
		}
	}

	private static Map<ResourceLocation, Look> looks = Map.of();

	private VehicleLooks() {}

	@Nullable
	public static Look get(ResourceLocation id) {
		return looks.get(id);
	}

	public static int count() {
		return looks.size();
	}

	static void load(ResourceManager manager) {
		Map<ResourceLocation, Look> read = new LinkedHashMap<>();
		List<String> namespaces = new ArrayList<>(manager.getNamespaces());
		namespaces.remove(AncientWarfareVehicle.MOD_ID);
		namespaces.addFirst(AncientWarfareVehicle.MOD_ID); // its numbers are those of the icons
		for (String namespace : namespaces) {
			for (Resource file : manager.getResourceStack(ResourceLocation.fromNamespaceAndPath(namespace, "vehicle_looks.json"))) {
				try (Reader in = file.openAsReader()) {
					for (var e : GsonHelper.parse(in).entrySet()) {
						ResourceLocation id = ResourceLocation.fromNamespaceAndPath(namespace, e.getKey());
						try {
							read.put(id, look(manager, read.containsKey(id) ? read.get(id).number : read.size(), GsonHelper.convertToJsonObject(e.getValue(), "look")));
						}
						catch (RuntimeException | IOException x) {
							AncientWarfareCore.LOG.error("Look of vehicle {} in {}: {}", id, file.sourcePackId(), x.toString());
						}
					}
				}
				catch (RuntimeException | IOException x) {
					AncientWarfareCore.LOG.error("vehicle_looks.json of {} in {}: {}", namespace, file.sourcePackId(), x.toString());
				}
			}
		}
		looks = read;
	}

	private static Look look(ResourceManager manager, int number, JsonObject o) throws IOException {
		List<ResourceLocation> textures = new ArrayList<>();
		GsonHelper.getAsJsonArray(o, "textures").forEach(t -> textures.add(ResourceLocation.parse(t.getAsString())));
		if (textures.isEmpty()) {
			throw new IllegalArgumentException("no textures");
		}
		Map<String, ModelPart> parts = new HashMap<>();
		ModelPart root = model(manager, ResourceLocation.parse(GsonHelper.getAsString(o, "model")), parts);
		return new Look(number, root, parts, List.copyOf(textures), GsonHelper.getAsFloat(o, "scale", 1));
	}

	private static void collect(ModelPart part, JsonObject parts, Map<String, ModelPart> into) {
		parts.entrySet().forEach(e -> {
			ModelPart child = part.getChild(e.getKey());
			into.put(e.getKey(), child);
			collect(child, GsonHelper.getAsJsonObject(e.getValue().getAsJsonObject(), "children", new JsonObject()), into);
		});
	}

	static ModelPart model(ResourceManager manager, ResourceLocation id, Map<String, ModelPart> names) throws IOException {
		try (Reader in = manager.getResourceOrThrow(id.withPath(p -> "vehicle_models/" + p + ".json")).openAsReader()) {
			JsonObject o = GsonHelper.parse(in);
			JsonArray size = GsonHelper.getAsJsonArray(o, "texture");
			MeshDefinition mesh = new MeshDefinition();
			parts(mesh.getRoot(), GsonHelper.getAsJsonObject(o, "parts"));
			ModelPart root = LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt()).bakeRoot();
			collect(root, GsonHelper.getAsJsonObject(o, "parts"), names);
			return root;
		}
	}

	private static void parts(PartDefinition to, JsonObject parts) {
		parts.entrySet().forEach(e -> {
			JsonObject o = GsonHelper.convertToJsonObject(e.getValue(), e.getKey());
			float[] uv = numbers(o, "uv", 2);
			float[] pivot = numbers(o, "pivot", 3);
			float[] turned = numbers(o, "turned", 3);
			CubeListBuilder cubes = CubeListBuilder.create();
			if (o.has("box")) {
				float[] b = numbers(o, "box", 6);
				cubes.texOffs((int) uv[0], (int) uv[1]).addBox(b[0], b[1], b[2], b[3], b[4], b[5]);
			}
			PartDefinition part = to.addOrReplaceChild(e.getKey(), cubes, PartPose.offsetAndRotation(pivot[0], pivot[1], pivot[2], turned[0] * Mth.DEG_TO_RAD, turned[1] * Mth.DEG_TO_RAD, turned[2] * Mth.DEG_TO_RAD));
			if (o.has("children")) {
				parts(part, GsonHelper.getAsJsonObject(o, "children"));
			}
		});
	}

	private static float[] numbers(JsonObject o, String key, int count) {
		float[] out = new float[count];
		if (o.has(key)) {
			JsonArray a = GsonHelper.getAsJsonArray(o, key);
			if (a.size() != count) {
				throw new IllegalArgumentException(key + " needs " + count + " numbers");
			}
			for (int i = 0; i < count; i++) {
				out[i] = a.get(i).getAsFloat();
			}
		}
		return out;
	}
}
