package net.shadowmage.ancientwarfare.npc.api;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.faction.Standings;

import java.util.Optional;
import java.util.UUID;

/** For other mods: people of factions. Names and meaning of these methods stay as they are. */
public final class FactionPeople {
	private FactionPeople() {}

	/** The name of the faction, such as "empire". Empty for everybody who is not one of its people. Also known on the client. */
	public static Optional<String> factionOf(Entity entity) {
		return entity instanceof FactionNpc npc && !npc.faction().isEmpty() ? Optional.of(npc.faction()) : Optional.empty();
	}

	/**
	 * Whether that one is an enemy of the player at this moment: his faction's standing with the player is below 0, or he is after the player for a
	 * deed. Also for people who do not fight, such as traders. The player may be offline. False for everybody else. Server thread only; false on the
	 * client, which does not know.
	 */
	public static boolean hostile(Entity entity, UUID player) {
		return entity instanceof FactionNpc npc && npc.level() instanceof ServerLevel level && (npc.hunts(player) || Standings.of(level.getServer()).hostile(player, npc.faction()));
	}
}
