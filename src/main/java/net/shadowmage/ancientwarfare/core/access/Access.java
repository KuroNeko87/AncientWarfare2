package net.shadowmage.ancientwarfare.core.access;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.PlayerTeam;
import net.shadowmage.ancientwarfare.core.compat.ftb.FtbChunks;
import net.shadowmage.ancientwarfare.core.compat.ftb.FtbTeams;
import net.shadowmage.ancientwarfare.core.compat.opac.OpenPac;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * Who belongs with whom, and what an owner's people and machines may do where. Everything is asked at the moment of the action, so that a
 * right ends when the team does. What factions think of a player has no part in this.
 */
public final class Access {
	/** Knows teams. Never asked about a player and himself. */
	public interface Teams {
		Relation between(MinecraftServer server, Owner owner, Owner other) throws Exception;
	}

	public enum Action {
		/** Opening, taking out, putting in. */
		USE,
		/** Placing and breaking. */
		CHANGE,
		/** Hurting a player who stands there. */
		FIGHT_PLAYERS
	}

	/** Knows whose land it is. Land of nobody is allowed, unless the mod says otherwise. */
	public interface Claims {
		Verdict allows(ServerLevel level, BlockPos pos, Owner owner, Action action) throws Exception;
	}

	private static final Map<Integration, Teams> TEAMS = new EnumMap<>(Integration.class);
	private static final Map<Integration, Claims> CLAIMS = new EnumMap<>(Integration.class);
	/** Of other mods and of tests. */
	private static final Map<String, Teams> MORE_TEAMS = new LinkedHashMap<>();
	private static final Map<String, Claims> MORE_CLAIMS = new LinkedHashMap<>();

	private Access() {}

	/** For other mods. A provider under the same name is replaced, null removes it. Call it on the server thread. */
	public static void register(String name, @Nullable Teams teams) {
		if (teams == null) {
			MORE_TEAMS.remove(name);
		} else {
			MORE_TEAMS.put(name, teams);
		}
	}

	public static void register(String name, @Nullable Claims claims) {
		if (claims == null) {
			MORE_CLAIMS.remove(name);
		} else {
			MORE_CLAIMS.put(name, claims);
		}
	}

	// ---- the built-in ones; each class that names another mod is loaded only if that mod is there

	private static Teams teams(Integration which) throws Exception {
		Teams known = TEAMS.get(which);
		if (known == null) {
			known = switch (which) {
				case SCOREBOARD_TEAMS -> Access::scoreboard;
				case FTB_TEAMS -> new FtbTeams();
				case OPEN_PARTIES -> OpenPac.parties();
				default -> throw new IllegalArgumentException(which.key());
			};
			TEAMS.put(which, known);
		}
		return known;
	}

	private static Claims claims(Integration which) throws Exception {
		Claims known = CLAIMS.get(which);
		if (known == null) {
			known = switch (which) {
				case FTB_CHUNKS -> new FtbChunks();
				case OPEN_CLAIMS -> OpenPac.claims();
				default -> throw new IllegalArgumentException(which.key());
			};
			CLAIMS.put(which, known);
		}
		return known;
	}

	private static Relation scoreboard(MinecraftServer server, Owner owner, Owner other) {
		PlayerTeam team = owner.name().isEmpty() ? null : server.getScoreboard().getPlayersTeam(owner.name());
		return team != null && team.getPlayers().contains(other.name()) ? Relation.TEAM : Relation.NONE;
	}

	/** Asks one provider; whatever goes wrong there means that nobody knows. */
	private static <T> T ask(@Nullable Integration which, T unknown, Callable<T> question) {
		try {
			T answer = question.call();
			if (which != null) {
				which.works();
			}
			return answer == null ? unknown : answer;
		}
		catch (Exception | LinkageError e) {
			if (which != null) {
				which.failed(e);
			}
			return unknown;
		}
	}

	// ---- questions

	/** One line for each provider that has a say, for people who wonder why something is refused. */
	public record Answer(String provider, String answer) {}

	/** Also for other mods; name and meaning stay as they are. {@link Relation#UNKNOWN} if somebody who should know could not say: that is no enemy. Server thread only. */
	public static Relation relation(MinecraftServer server, Owner owner, Owner other) {
		return relation(server, owner, other, null);
	}

	private static Relation relation(MinecraftServer server, Owner owner, Owner other, @Nullable List<Answer> log) {
		Relation best = owner.id().equals(other.id()) ? Relation.SAME : null;
		boolean unknown = false;
		for (Integration which : new Integration[] {Integration.SCOREBOARD_TEAMS, Integration.FTB_TEAMS, Integration.OPEN_PARTIES}) {
			if (best == Relation.SAME && log == null) {
				return best;
			}
			if (which.state() == Integration.State.ACTIVE || which.state() == Integration.State.FAILED) {
				Relation r = ask(which, Relation.UNKNOWN, () -> teams(which).between(server, owner, other));
				unknown |= r == Relation.UNKNOWN;
				best = closer(best, r);
				note(log, which.key(), r);
			}
		}
		for (Map.Entry<String, Teams> e : MORE_TEAMS.entrySet()) {
			Relation r = ask(null, Relation.UNKNOWN, () -> e.getValue().between(server, owner, other));
			unknown |= r == Relation.UNKNOWN;
			best = closer(best, r);
			note(log, e.getKey(), r);
		}
		return best == null || best == Relation.NONE ? unknown ? Relation.UNKNOWN : Relation.NONE : best;
	}

	@Nullable
	private static Relation closer(@Nullable Relation a, Relation b) {
		return b == Relation.UNKNOWN ? a : a == null || b.ordinal() < a.ordinal() ? b : a;
	}

	private static void note(@Nullable List<Answer> log, String provider, Enum<?> answer) {
		if (log != null) {
			log.add(new Answer(provider, answer.name()));
		}
	}

	/** The owner and the owner's team. */
	public static boolean mayCommand(MinecraftServer server, @Nullable Owner owner, Player player) {
		return owner != null && relation(server, owner, Owner.of(player)).mayCommand();
	}

	/**
	 * Whether people or machines of this owner may do that there. Everybody who protects land has to agree; whoever cannot answer, or was switched
	 * off although the mod protects land, does not agree. Nobody's people touch nothing. Also for other mods; name and meaning stay as they are.
	 */
	public static boolean allows(ServerLevel level, BlockPos pos, @Nullable Owner owner, Action action) {
		return allows(level, pos, owner, action, null);
	}

	private static boolean allows(ServerLevel level, BlockPos pos, @Nullable Owner owner, Action action, @Nullable List<Answer> log) {
		if (owner == null || !level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) {
			return false;
		}
		boolean all = action == Action.FIGHT_PLAYERS ? level.getServer().isPvpAllowed() : true;
		if (action != Action.FIGHT_PLAYERS) {
			// Spawn protection. It needs a player, so whoever is not there counts as one without special rights.
			boolean spawn = level.getServer().isUnderSpawnProtection(level, pos, net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level));
			Player online = level.getServer().getPlayerList().getPlayer(owner.id());
			if (spawn && (online == null || level.getServer().isUnderSpawnProtection(level, pos, online))) {
				all = false;
				note(log, "spawn_protection", Verdict.DENY);
			}
		}
		for (Integration which : new Integration[] {Integration.FTB_CHUNKS, Integration.OPEN_CLAIMS}) {
			if (!which.installed()) {
				continue;
			}
			Verdict v = which.state() == Integration.State.OFF ? Verdict.UNKNOWN : ask(which, Verdict.UNKNOWN, () -> claims(which).allows(level, pos, owner, action));
			all &= v == Verdict.ALLOW;
			note(log, which.key(), v);
		}
		for (Map.Entry<String, Claims> e : MORE_CLAIMS.entrySet()) {
			Verdict v = ask(null, Verdict.UNKNOWN, () -> e.getValue().allows(level, pos, owner, action));
			all &= v == Verdict.ALLOW;
			note(log, e.getKey(), v);
		}
		return all;
	}

	/** What each provider says; the last line is what comes out of it. */
	public static List<Answer> explain(MinecraftServer server, Owner owner, Owner other) {
		List<Answer> log = new ArrayList<>();
		Relation r = relation(server, owner, other, log);
		log.add(new Answer("", r.name()));
		return log;
	}

	public static List<Answer> explain(ServerLevel level, BlockPos pos, Owner owner, Action action) {
		List<Answer> log = new ArrayList<>();
		boolean allowed = allows(level, pos, owner, action, log);
		log.add(new Answer("", Verdict.of(allowed).name()));
		return log;
	}
}
