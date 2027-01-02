package net.shadowmage.ancientwarfare.vehicle.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.shadowmage.ancientwarfare.core.replace.DataFiles;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Set;

/**
 * What an item does when a siege engine throws it; the file is called like the item.
 *
 * @param weight in kg @param size of its model @param burning looks like it, and hurts as fire does @param stays sticks in the ground
 * @param scatters instead of itself, so many of these fly @param ignites seconds
 * @param explosion where it hits the ground, and on a creature @param breaks the hardness of blocks it breaks, least and most
 * @param fires how many blocks burn, 21 at most @param lava how many become lava, 5 at most @param alsoUnder fires and lava also where it hits a creature
 * @param vehicles that take it, beside those whose own file names it
 */
public record Ammunition(float weight, float damage, boolean bolt, boolean rocket, ResourceLocation texture, float size, boolean burning, boolean stays, @Nullable Pieces scatters, float nearGround, float nearCreature, int ignites,
		float explosion, float explosionOnCreature, @Nullable Pieces burst, @Nullable float[] breaks, int fires, int lava, boolean alsoUnder, @Nullable ResourceLocation groundSound, @Nullable ResourceLocation creatureSound, List<ResourceLocation> vehicles) {
	/** @param speed blocks a second @param steepness the flattest they fly, in degrees */
	public record Pieces(ResourceLocation into, int count, float speed, float steepness) {}

	/** For something whose file was taken away while it was flying. */
	public static final Ammunition NOTHING = new Ammunition(1, 0, false, false, AncientWarfareVehicle.id("textures/entity/ammo/ammo_stone_shot.png"), 0.15F, false, false, null, 0, 0, 0, 0, 0, null, null, 0, 0, false, null, null, List.of());

	static Ammunition read(ResourceLocation id, JsonObject o) {
		ReplacementRule.unknownKeys(o, Set.of(DataFiles.CONDITIONS, "comment", "weight", "damage", "shape", "texture", "size", "burning", "stays", "scatters", "goes_off_near", "ignites", "explosion", "burst", "breaks", "fires", "lava",
				"also_under_creatures", "sounds", "vehicles"), "ammunition");
		String shape = GsonHelper.getAsString(o, "shape", "ball");
		if (!Set.of("ball", "bolt", "rocket").contains(shape)) {
			throw new JsonParseException("shape is ball, bolt or rocket, not " + shape);
		}
		JsonObject near = Vehicles.part(o, "goes_off_near");
		ReplacementRule.unknownKeys(near, Set.of("ground", "creature"), "goes_off_near");
		JsonObject explosion = Vehicles.part(o, "explosion");
		ReplacementRule.unknownKeys(explosion, Set.of("ground", "creature"), "explosion");
		JsonObject sounds = Vehicles.part(o, "sounds");
		ReplacementRule.unknownKeys(sounds, Set.of("ground", "creature"), "sounds");
		float[] breaks = null;
		if (o.has("breaks")) {
			JsonArray a = GsonHelper.getAsJsonArray(o, "breaks");
			if (a.size() != 2 || a.get(0).getAsFloat() < 0 || a.get(1).getAsFloat() < a.get(0).getAsFloat()) {
				throw new JsonParseException("breaks must be [least, most] hardness");
			}
			breaks = new float[] {a.get(0).getAsFloat(), a.get(1).getAsFloat()};
		}
		return new Ammunition(Vehicles.in(o, "weight", 1, 0.01F, 1000), Vehicles.in(o, "damage", 0, 0, 1.0E6F), !shape.equals("ball"), shape.equals("rocket"), o.has("texture") ? Vehicles.id(o, "texture") : NOTHING.texture,
				Vehicles.in(o, "size", 0.4F, 0.01F, 10), GsonHelper.getAsBoolean(o, "burning", false), GsonHelper.getAsBoolean(o, "stays", false), pieces(o, "scatters"), Vehicles.in(near, "ground", 0, 0, 64),
				Vehicles.in(near, "creature", 0, 0, 64), (int) Vehicles.in(o, "ignites", 0, 0, 600), Vehicles.in(explosion, "ground", 0, 0, 32), Vehicles.in(explosion, "creature", 0, 0, 32), pieces(o, "burst"), breaks,
				(int) Vehicles.in(o, "fires", 0, 0, 21), (int) Vehicles.in(o, "lava", 0, 0, 5), GsonHelper.getAsBoolean(o, "also_under_creatures", false), sounds.has("ground") ? Vehicles.id(sounds, "ground") : null,
				sounds.has("creature") ? Vehicles.id(sounds, "creature") : null, Vehicles.ids(o, "vehicles"));
	}

	@Nullable
	private static Pieces pieces(JsonObject o, String key) {
		if (!o.has(key)) {
			return null;
		}
		JsonObject p = GsonHelper.getAsJsonObject(o, key);
		ReplacementRule.unknownKeys(p, Set.of("into", "count", "speed", "steepness"), "pieces");
		return new Pieces(Vehicles.id(p, "into"), (int) Vehicles.in(p, "count", 1, 1, 256), Vehicles.in(p, "speed", 10, 0, 200), Vehicles.in(p, "steepness", 35, -90, 90));
	}

	/** What really flies. */
	public Ammunition flying() {
		Ammunition piece = scatters == null ? null : Vehicles.AMMUNITION.get(scatters.into);
		return piece == null ? this : piece;
	}
}
