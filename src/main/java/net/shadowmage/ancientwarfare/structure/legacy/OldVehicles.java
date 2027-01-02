package net.shadowmage.ancientwarfare.structure.legacy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;

import java.util.List;

/** Siege engines as buildings of 1.12.2 recorded them. Kind, material, health, aim, what they hold and who sits on them are taken over; the rest was the state of a moment. */
public final class OldVehicles {
	public static final String ID = "ancientwarfarevehicle:vehicle";
	/** By their number. */
	private static final List<String> KINDS = List.of("catapult_stand", "catapult_stand_turret", "catapult_mobile", "catapult_mobile_turret", "ballista_stand", "ballista_stand_turret", "ballista_mobile", "ballista_mobile_turret", "battering_ram",
			"cannon_stand", "cannon_stand_turret", "cannon_mobile", "hwacha", "trebuchet_stand", "trebuchet_stand_turret", "trebuchet_mobile", "trebuchet_giant", "chest_cart", "boat_ballista", "boat_catapult", "boat_transport");
	private static final String[][] BAYS = {{"ammoInventory", "ammunition"}, {"upgradeInventory", "upgrade"}, {"armorInventory", "armor"}, {"storageInventory", "storage"}};

	private OldVehicles() {}

	public static boolean is(CompoundTag nbt) {
		return nbt.getString("id").equals(ID) && nbt.contains("vehType", Tag.TAG_ANY_NUMERIC);
	}

	/** @param nbt with items in the form of today, as {@link LegacyConverter} leaves them */
	public static CompoundTag convert(CompoundTag nbt) {
		CompoundTag out = new CompoundTag();
		out.putString("id", ID);
		int number = nbt.getInt("vehType");
		out.putString("kind", "ancientwarfarevehicle:" + (number >= 0 && number < KINDS.size() ? KINDS.get(number) : "unknown"));
		out.putInt("level", nbt.getInt("matLvl"));
		if (nbt.getFloat("health") > 0) {
			out.putFloat("health", nbt.getFloat("health"));
		}
		// It counted yaw the other way round, from north.
		float yaw = nbt.getList("Rotation", Tag.TAG_FLOAT).getFloat(0);
		ListTag rotation = new ListTag();
		rotation.add(FloatTag.valueOf(Mth.wrapDegrees(180 - yaw)));
		rotation.add(FloatTag.valueOf(0));
		out.put("Rotation", rotation);
		CompoundTag weapon = new CompoundTag();
		weapon.putFloat("pitch", nbt.getFloat("tp"));
		weapon.putFloat("power", nbt.getFloat("lc"));
		weapon.putString("selected", nbt.getCompound("ammo").getString("currentAmmoType"));
		out.put("weapon", weapon);
		for (String[] bay : BAYS) {
			CompoundTag old = nbt.getCompound("inventory").getCompound(bay[0]);
			if (!old.getList("Items", Tag.TAG_COMPOUND).isEmpty()) {
				out.put(bay[1], old.copy());
			}
		}
		ListTag riders = new ListTag();
		nbt.getList("Passengers", Tag.TAG_COMPOUND).forEach(t -> {
			CompoundTag rider = new CompoundTag();
			rider.putString("id", ((CompoundTag) t).getString("id"));
			if (((CompoundTag) t).contains("factionName")) {
				rider.putString("factionName", ((CompoundTag) t).getString("factionName"));
			}
			riders.add(rider);
		});
		if (!riders.isEmpty()) {
			out.put("Passengers", riders);
		}
		return out;
	}
}
