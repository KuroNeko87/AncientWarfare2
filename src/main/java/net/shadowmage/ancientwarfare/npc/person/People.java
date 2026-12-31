package net.shadowmage.ancientwarfare.npc.person;

import java.util.Locale;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.IntArrayTag;
import com.mojang.logging.LogUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Finds hired people by who they are. A person keeps one UUID for life; the entity is only the body of the moment, and there is a new one after
 * packing or revival. This class knows two things: which bodies are loaded (never saved), and for each person who has a body, loaded or not, which one
 * (saved). Level, equipment and everything else stay with the person: in the entity, the contract or the town hall. Rules: docs/hired-people.md.
 */
public final class People extends SavedData {
	private static final Logger LOGGER = LogUtils.getLogger();
	/** Nearly always one each. Two if something copied an entity; then neither pushes the other out. */
	private static final Map<UUID, List<HiredNpc>> LOADED = new HashMap<>();

	private final Map<UUID, UUID> bodies = new HashMap<>();
	/** Why somebody has no body, as far as that is known. */
	private final Map<UUID, Gone> gone = new HashMap<>();

	public enum Gone { PACKED, FALLEN, DEAD }

	public static People of(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(People::new, People::read), "ancientwarfare_people");
	}

	public static People read(CompoundTag tag, HolderLookup.Provider registries) {
		People out = new People();
		CompoundTag list = tag.getCompound("bodies");
		for (String key : list.getAllKeys()) {
			try {
				if (list.hasUUID(key)) {
					out.bodies.put(UUID.fromString(key), list.getUUID(key));
				}
			}
			catch (IllegalArgumentException e) {
				LOGGER.warn("Not a person: {}", key);
			}
		}
		for (Gone why : Gone.values()) {
			for (Tag person : tag.getCompound("gone").getList(why.name().toLowerCase(Locale.ROOT), Tag.TAG_INT_ARRAY)) {
				if (person instanceof IntArrayTag t && t.size() == 4) {
					out.gone.put(NbtUtils.loadUUID(person), why);
				}
			}
		}
		return out;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		CompoundTag list = new CompoundTag();
		bodies.forEach((person, body) -> list.putUUID(person.toString(), body));
		tag.put("bodies", list);
		CompoundTag reasons = new CompoundTag();
		for (Gone why : Gone.values()) {
			ListTag people = new ListTag();
			gone.forEach((person, g) -> {
				if (g == why) {
					people.add(NbtUtils.createUUID(person));
				}
			});
			reasons.put(why.name().toLowerCase(Locale.ROOT), people);
		}
		tag.put("gone", reasons);
		return tag;
	}

	/** The entity this person was last known to live in, loaded or not; null while packed up, fallen or lost. */
	@Nullable
	public UUID body(UUID person) {
		return bodies.get(person);
	}

	// ---- told by the NPC itself

	/** A body is really in the world. Whoever was known before stays known, and nobody is changed or removed here. */
	public static void arrived(HiredNpc npc, ServerLevel level) {
		UUID person = npc.person();
		if (person == null || !npc.isAlive()) {
			return;
		}
		List<HiredNpc> here = LOADED.computeIfAbsent(person, p -> new ArrayList<>(1));
		here.removeIf(HiredNpc::isRemoved);
		if (!here.contains(npc)) {
			here.add(npc);
		}
		if (here.size() > 1) {
			LOGGER.warn("Two bodies for the hired person {}: {} and {}. Both stay. Pack one up and open the contract to make it somebody of its own", person, here.get(0), npc);
		}
		People people = of(level.getServer());
		if (people.bodies.putIfAbsent(person, npc.getUUID()) == null | people.gone.remove(person) != null) {
			people.setDirty();
		}
	}

	/** No longer loaded. */
	public static void left(HiredNpc npc) {
		List<HiredNpc> here = npc.person() == null ? null : LOADED.get(npc.person());
		if (here != null && here.remove(npc) && here.isEmpty()) {
			LOADED.remove(npc.person());
		}
	}

	/** This body is given up for good: packed, dead or taken away. The person is free to come back in another one. */
	public static void gaveUp(HiredNpc npc, ServerLevel level) {
		left(npc);
		if (npc.person() != null) {
			People people = of(level.getServer());
			if (people.bodies.remove(npc.person(), npc.getUUID())) {
				people.setDirty();
			}
		}
	}

	/** What became of somebody who has no body any more. */
	public static void note(ServerLevel level, @Nullable UUID person, Gone why) {
		if (person != null) {
			People people = of(level.getServer());
			if (people.gone.put(person, why) != why) {
				people.setDirty();
			}
		}
	}

	public static void clear() {
		LOADED.clear();
	}

	// ---- questions

	/** The living, loaded body of a person in any dimension. Loads nothing. */
	@Nullable
	public static HiredNpc find(MinecraftServer server, UUID person) {
		HiredNpc found = null;
		for (HiredNpc npc : LOADED.getOrDefault(person, List.of())) {
			if (npc.isAlive() && npc.level() instanceof ServerLevel level && level.getServer() == server && level.getEntity(npc.getUUID()) == npc
					&& (found == null || npc.getUUID().equals(of(server).body(person)))) {
				found = npc;
			}
		}
		return found;
	}

	/** Null if nobody has written it down: a world from before, or somebody who was taken away by a command. */
	@Nullable
	public Gone gone(UUID person) {
		return gone.get(person);
	}

	/** Whether somebody with this identity walks the world already, also in a place that is not loaded. */
	public static boolean hasBody(MinecraftServer server, UUID person) {
		return of(server).body(person) != null || LOADED.getOrDefault(person, List.of()).stream().anyMatch(n -> n.isAlive() && !n.isRemoved());
	}
}
