package net.shadowmage.ancientwarfare.core.compat.opac;

import net.minecraft.world.level.ChunkPos;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Relation;
import net.shadowmage.ancientwarfare.core.access.Verdict;
import xaero.pac.common.server.api.OpenPACServerAPI;
import xaero.pac.common.server.parties.party.api.IPartyManagerAPI;
import xaero.pac.common.server.parties.party.api.IServerPartyAPI;

/** Open Parties and Claims. It answers for players who are offline too. Only loaded if that mod is there. */
public final class OpenPac {
	private OpenPac() {}

	public static Access.Teams parties() {
		return (server, owner, other) -> {
			IPartyManagerAPI parties = OpenPACServerAPI.get(server).getPartyManager();
			IServerPartyAPI mine = parties.getPartyByMember(owner.id());
			IServerPartyAPI theirs = parties.getPartyByMember(other.id());
			if (mine == null || theirs == null) {
				return Relation.NONE;
			}
			return mine.getId().equals(theirs.getId()) ? Relation.TEAM : mine.isAlly(theirs.getId()) ? Relation.ALLY : Relation.NONE;
		};
	}

	public static Access.Claims claims() {
		return (level, pos, owner, action) -> {
			OpenPACServerAPI api = OpenPACServerAPI.get(level.getServer());
			ChunkPos chunk = new ChunkPos(pos);
			if (action == Access.Action.FIGHT_PLAYERS && api.getServerClaimsManager().get(level.dimension().location(), chunk) == null) {
				return Verdict.ALLOW;
			}
			return Verdict.of(api.getChunkProtection().hasChunkAccess(owner.id(), level.dimension().location(), chunk.x, chunk.z));
		};
	}
}
