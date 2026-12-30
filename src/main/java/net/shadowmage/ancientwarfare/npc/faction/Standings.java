package net.shadowmage.ancientwarfare.npc.faction;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What each faction thinks of each player. Only changes are stored, so new starting values in a datapack reach everyone who has none yet. */
public class Standings extends SavedData {
	private final Map<UUID, Map<String, Integer>> players = new HashMap<>();

	public static Standings of(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Standings::new, Standings::read), "ancientwarfare_standings");
	}

	private static Standings read(CompoundTag tag, HolderLookup.Provider registries) {
		Standings out = new Standings();
		CompoundTag list = tag.getCompound("players");
		for (String key : list.getAllKeys()) {
			CompoundTag p = list.getCompound(key);
			Map<String, Integer> values = new HashMap<>();
			p.getAllKeys().forEach(f -> values.put(f, p.getInt(f)));
			out.players.put(UUID.fromString(key), values);
		}
		return out;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		CompoundTag list = new CompoundTag();
		players.forEach((id, values) -> {
			CompoundTag p = new CompoundTag();
			values.forEach(p::putInt);
			list.put(id.toString(), p);
		});
		tag.put("players", list);
		return tag;
	}

	public int get(UUID player, String faction) {
		return players.getOrDefault(player, Map.of()).getOrDefault(faction, Factions.get(faction).startStanding());
	}

	public boolean hostile(UUID player, String faction) {
		return get(player, faction) < 0;
	}

	public void set(UUID player, String faction, int value) {
		players.computeIfAbsent(player, p -> new HashMap<>()).put(faction, value);
		setDirty();
	}

	/** Called for deeds; factions whose opinion is fixed ignore them. */
	public void change(UUID player, String faction, int by) {
		int scaled = (int) Math.round(by * AWNpcConfig.STANDING_FACTOR.get());
		if (scaled != 0 && Factions.get(faction).standingCanChange()) {
			set(player, faction, get(player, faction) + scaled);
		}
	}
}
