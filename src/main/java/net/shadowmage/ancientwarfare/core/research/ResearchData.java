package net.shadowmage.ancientwarfare.core.research;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.network.AWNetwork;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Research of every player in the save, stored with the Overworld and keyed by player UUID. */
public class ResearchData extends SavedData {
	private static final String FILE = "ancientwarfare_research";
	private static final int VERSION = 1;
	private final Map<UUID, ResearchEntry> entries = new HashMap<>();

	public static ResearchData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(ResearchData::new, ResearchData::load), FILE);
	}

	public static ResearchData load(CompoundTag tag, HolderLookup.Provider registries) {
		if (tag.getInt("version") > VERSION) {
			throw new IllegalStateException("Research data was saved by a newer version of Ancient Warfare 2");
		}
		ResearchData data = new ResearchData();
		for (Tag t : tag.getList("researchers", Tag.TAG_COMPOUND)) {
			CompoundTag entry = (CompoundTag) t;
			if (entry.hasUUID("id")) {
				data.entries.put(entry.getUUID("id"), ResearchEntry.load(entry));
			}
		}
		return data;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putInt("version", VERSION);
		ListTag list = new ListTag();
		entries.forEach((id, entry) -> {
			CompoundTag t = entry.save();
			t.putUUID("id", id);
			list.add(t);
		});
		tag.put("researchers", list);
		return tag;
	}

	public ResearchEntry entry(UUID id) {
		return entries.computeIfAbsent(id, k -> new ResearchEntry());
	}

	public void updateName(UUID id, String name) {
		if (!entry(id).name().equals(name)) {
			entry(id).setName(name);
			setDirty();
		}
	}

	/** The single server-side gate for recipes. Unknown researcher means locked. */
	public static boolean isUnlocked(MinecraftServer server, @Nullable UUID researcher, ResourceLocation goal) {
		return !AWCoreConfig.researchEnabled() || researcher != null && get(server).entry(researcher).completed().contains(goal);
	}

	public boolean queue(MinecraftServer server, UUID id, ResourceLocation goal) {
		ResearchEntry entry = entry(id);
		if (entry.available(ResearchGoals.all()).stream().noneMatch(g -> g.id().equals(goal))) {
			return false;
		}
		entry.queue().add(goal);
		changed(server, id);
		return true;
	}

	public boolean unqueue(MinecraftServer server, UUID id, ResourceLocation goal) {
		if (!entry(id).queue().remove(goal)) {
			return false;
		}
		entry(id).pruneQueue(ResearchGoals.all());
		changed(server, id);
		return true;
	}

	public void start(MinecraftServer server, UUID id, ResourceLocation goal) {
		entry(id).queue().remove(goal);
		entry(id).setCurrent(goal, 0);
		changed(server, id);
	}

	/** Progress alone is not broadcast; open Research Benches show it through their menu. */
	public void setProgress(UUID id, int progress) {
		entry(id).setCurrent(entry(id).current(), progress);
		setDirty();
	}

	/** From a note about something he already knows. @return false if he is researching nothing */
	public boolean addProgress(MinecraftServer server, UUID id, int amount) {
		ResourceLocation current = entry(id).current();
		ResearchGoal goal = current == null ? null : ResearchGoals.all().get(current);
		if (goal == null) {
			return false;
		}
		if (entry(id).progress() + amount >= goal.time()) {
			complete(server, id, current);
		} else {
			setProgress(id, entry(id).progress() + amount);
			changed(server, id);
		}
		return true;
	}

	public void abandonCurrent(MinecraftServer server, UUID id) {
		entry(id).setCurrent(null, 0);
		changed(server, id);
	}

	public boolean complete(MinecraftServer server, UUID id, ResourceLocation goal) {
		ResearchEntry entry = entry(id);
		if (!entry.completed().add(goal)) {
			return false;
		}
		entry.queue().remove(goal);
		if (goal.equals(entry.current())) {
			entry.setCurrent(null, 0);
		}
		changed(server, id);
		return true;
	}

	public boolean forget(MinecraftServer server, UUID id, ResourceLocation goal) {
		if (!entry(id).completed().remove(goal)) {
			return false;
		}
		entry(id).pruneQueue(ResearchGoals.all());
		changed(server, id);
		return true;
	}

	public void clear(MinecraftServer server, UUID id) {
		ResearchEntry entry = entry(id);
		entry.completed().clear();
		entry.queue().clear();
		entry.setCurrent(null, 0);
		changed(server, id);
	}

	private void changed(MinecraftServer server, UUID id) {
		setDirty();
		ServerPlayer player = server.getPlayerList().getPlayer(id);
		if (player != null) {
			AWNetwork.sendEntry(player, id, entry(id));
		}
		// Anyone using a bench with this researcher's book needs the update too.
		for (ServerPlayer other : server.getPlayerList().getPlayers()) {
			if (other != player && other.containerMenu instanceof IResearcherMenu menu && id.equals(menu.researcher())) {
				AWNetwork.sendEntry(other, id, entry(id));
			}
		}
	}
}
