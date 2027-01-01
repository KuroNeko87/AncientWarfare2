package net.shadowmage.ancientwarfare.core.compat.ftb;

import net.shadowmage.ancientwarfare.core.compat.Reflect;
import net.minecraft.server.MinecraftServer;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.access.Relation;

import java.util.Optional;
import java.util.UUID;

/**
 * FTB Teams 2001.x. Through its API, but by name: the maven it is published on is not needed to build this mod then. Works for players who are
 * offline. A team that the owner of an NPC has made an ally counts, not the other way round.
 */
public final class FtbTeams implements Access.Teams {
	@Override
	public Relation between(MinecraftServer server, Owner owner, Owner other) throws ReflectiveOperationException {
		Object api = Reflect.call(null, "dev.ftb.mods.ftbteams.api.FTBTeamsAPI", "api");
		if (!(boolean) Reflect.call(api, "dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API", "isManagerLoaded")) {
			return Relation.UNKNOWN;
		}
		Object manager = Reflect.call(api, "dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API", "getManager");
		Optional<?> team = (Optional<?>) Reflect.call(manager, "dev.ftb.mods.ftbteams.api.TeamManager", "getTeamForPlayerID", UUID.class, owner.id());
		if (team.isEmpty()) {
			return Relation.NONE; // was never here while the mod was
		}
		Object rank = Reflect.call(team.get(), "dev.ftb.mods.ftbteams.api.Team", "getRankForPlayer", UUID.class, other.id());
		return switch (((Enum<?>) rank).name()) {
			case "MEMBER", "OFFICER", "OWNER" -> Relation.TEAM;
			case "ALLY" -> Relation.ALLY;
			case "NONE", "INVITED", "ENEMY" -> Relation.NONE;
			default -> Relation.UNKNOWN;
		};
	}
}
