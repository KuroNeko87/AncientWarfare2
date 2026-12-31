package net.shadowmage.ancientwarfare.npc.api;

import net.minecraft.world.entity.Entity;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * For other mods whose creatures serve players without being Minecraft's OwnableEntity. Factions meet them like the player they serve, and what they
 * do counts as his deed; hired people treat them like the hired people of that player. Names and meaning of these methods stay as they are.
 */
public final class OtherPeople {
	private static volatile Map<String, Function<Entity, UUID>> known = Map.of();
	private static final Set<String> COMPLAINED = ConcurrentHashMap.newKeySet();

	private OtherPeople() {}

	/**
	 * A function under the same name is replaced, null removes it. May be called at any time and from any thread, also while mods are loading.
	 *
	 * @param owner the player somebody serves now, or null for everybody the mod knows nothing about. It is asked often and on the server thread, so it
	 *              should be quick. If it throws, the creature belongs to nobody, and the log says so once
	 */
	public static synchronized void register(String name, @Nullable Function<Entity, UUID> owner) {
		Map<String, Function<Entity, UUID>> next = new LinkedHashMap<>(known);
		if (owner == null) {
			next.remove(name);
		} else {
			next.put(name, owner);
		}
		COMPLAINED.remove(name);
		known = java.util.Collections.unmodifiableMap(next);
	}

	/** The player whom a creature of another mod serves, as the first of the registered functions says. Hired people and pets are not asked about here. */
	public static Optional<UUID> ownerOf(Entity entity) {
		for (Map.Entry<String, Function<Entity, UUID>> e : known.entrySet()) {
			try {
				UUID owner = e.getValue().apply(entity);
				if (owner != null) {
					return Optional.of(owner);
				}
			}
			catch (RuntimeException | LinkageError problem) {
				if (COMPLAINED.add(e.getKey())) {
					AncientWarfareCore.LOG.error("{} cannot say whom {} serves. It counts as nobody's, and this is not said again", e.getKey(), entity, problem);
				}
			}
		}
		return Optional.empty();
	}
}
