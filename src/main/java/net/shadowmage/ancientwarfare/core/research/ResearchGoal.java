package net.shadowmage.ancientwarfare.core.research;

import net.minecraft.network.RegistryFriendlyByteBuf;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

import java.util.ArrayList;
import java.util.List;

public record ResearchGoal(ResourceLocation id, int time, List<ResourceLocation> dependencies, List<CountedIngredient> resources) {
	public static ResearchGoal fromJson(ResourceLocation id, JsonObject json) {
		int time = GsonHelper.getAsInt(json, "time");
		if (time < 1) {
			throw new JsonSyntaxException("time must be at least 1 tick, found " + time);
		}
		List<ResourceLocation> dependencies = new ArrayList<>();
		for (JsonElement e : GsonHelper.getAsJsonArray(json, "dependencies", new com.google.gson.JsonArray())) {
			dependencies.add(ResourceLocation.parse(GsonHelper.convertToString(e, "dependency")));
		}
		List<CountedIngredient> resources = new ArrayList<>();
		for (JsonElement e : GsonHelper.getAsJsonArray(json, "resources", new com.google.gson.JsonArray())) {
			resources.add(CountedIngredient.fromJson(GsonHelper.convertToJsonObject(e, "resource")));
		}
		return new ResearchGoal(id, time, List.copyOf(dependencies), List.copyOf(resources));
	}

	public static ResearchGoal read(RegistryFriendlyByteBuf buf) {
		return new ResearchGoal(buf.readResourceLocation(), buf.readVarInt(), buf.readList(FriendlyByteBuf::readResourceLocation), buf.readList(b -> CountedIngredient.read(buf)));
	}

	public void write(RegistryFriendlyByteBuf buf) {
		buf.writeResourceLocation(id);
		buf.writeVarInt(time);
		buf.writeCollection(dependencies, FriendlyByteBuf::writeResourceLocation);
		buf.writeCollection(resources, (b, r) -> r.write(buf));
	}

	public static MutableComponent name(ResourceLocation id) {
		return Component.translatable(id.toLanguageKey("research"));
	}
}
