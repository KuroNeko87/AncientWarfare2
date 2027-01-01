package net.shadowmage.ancientwarfare.core.research;

import net.minecraft.resources.ResourceLocation;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** What the server told this client. For display only; has no client-only types, so it is safe to load anywhere. */
public final class ClientResearch {
	private static final Map<ResourceLocation, ResearchGoal> GOALS = new LinkedHashMap<>();
	private static final Map<UUID, ResearchEntry> ENTRIES = new HashMap<>();

	/** Who sits before this screen; set on the client only. */
	private static java.util.function.Supplier<UUID> reader = () -> null;

	private ClientResearch() {}

	public static void reader(java.util.function.Supplier<UUID> who) {
		reader = who;
	}

	/** Whether the player of this client has completed it. */
	public static boolean knows(ResourceLocation goal) {
		return entry(reader.get()).completed().contains(goal);
	}

	public static void setGoals(Collection<ResearchGoal> goals) {
		GOALS.clear();
		goals.forEach(g -> GOALS.put(g.id(), g));
	}

	public static void setEntry(UUID researcher, ResearchEntry entry) {
		ENTRIES.put(researcher, entry);
	}

	public static void clear() {
		GOALS.clear();
		ENTRIES.clear();
	}

	public static Map<ResourceLocation, ResearchGoal> goals() {return GOALS;}

	public static ResearchEntry entry(@Nullable UUID researcher) {
		return ENTRIES.getOrDefault(researcher, new ResearchEntry());
	}

	public static boolean isUnlocked(@Nullable UUID researcher, ResourceLocation goal) {
		return !AWCoreConfig.researchEnabled() || entry(researcher).completed().contains(goal);
	}
}
