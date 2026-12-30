package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Integration;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.access.Relation;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;
import xaero.pac.common.parties.party.member.PartyMemberRank;
import xaero.pac.common.server.api.OpenPACServerAPI;
import xaero.pac.common.server.parties.party.api.IServerPartyAPI;

import java.util.UUID;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.player;

/** Teams and claims of the real mods, where they are installed; without them these tests only check that everything is reported as absent. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class AccessGameTests {
	private static final String EMPTY = "gametest/wide";

	/** What a mod lets players do. */
	private interface Land {
		void team(ServerPlayer owner, ServerPlayer mate) throws Exception;

		void ally(ServerPlayer owner, ServerPlayer ally, boolean on) throws Exception;

		void claim(ServerPlayer owner, ChunkPos chunk) throws Exception;

		/** Gives the land back. */
		void release(net.minecraft.server.level.ServerLevel level, Owner owner, ChunkPos chunk) throws Exception;
	}

	private static final class Ftb implements Land {
		private static void run(ServerPlayer player, String command) {
			player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(0), command);
		}

		@Override
		public void team(ServerPlayer owner, ServerPlayer mate) {
			run(owner, "ftbteams party create " + owner.getScoreboardName());
			run(owner, "ftbteams party invite " + mate.getScoreboardName());
			run(mate, "ftbteams party join " + owner.getScoreboardName());
		}

		@Override
		public void ally(ServerPlayer owner, ServerPlayer ally, boolean on) {
			run(owner, "ftbteams party allies " + (on ? "add " : "remove ") + ally.getScoreboardName());
		}

		@Override
		public void claim(ServerPlayer owner, ChunkPos chunk) throws ReflectiveOperationException {
			Object api = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI").getMethod("api").invoke(null);
			Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI$API").getMethod("claimAsPlayer", ServerPlayer.class, ResourceKey.class, ChunkPos.class, boolean.class).invoke(api, owner, owner.level().dimension(), chunk, false);
		}

		@Override
		public void release(net.minecraft.server.level.ServerLevel level, Owner owner, ChunkPos chunk) {
			level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withPermission(4), "ftbchunks admin unclaim_everything");
		}
	}

	/** Loaded only if the mod is there. */
	private static final class OpenPac implements Land {
		private static IServerPartyAPI party(ServerPlayer owner) {
			var parties = OpenPACServerAPI.get(owner.server).getPartyManager();
			return parties.partyExistsForOwner(owner.getUUID()) ? parties.getPartyByOwner(owner.getUUID()) : parties.createPartyForOwner(owner);
		}

		@Override
		public void team(ServerPlayer owner, ServerPlayer mate) {
			party(owner).addMember(mate.getUUID(), PartyMemberRank.MEMBER, mate.getScoreboardName());
		}

		@Override
		public void ally(ServerPlayer owner, ServerPlayer ally, boolean on) {
			UUID theirs = party(ally).getId();
			if (on) {
				party(owner).addAllyParty(theirs);
			} else {
				party(owner).removeAllyParty(theirs);
			}
		}

		@Override
		public void claim(ServerPlayer owner, ChunkPos chunk) {
			OpenPACServerAPI.get(owner.server).getServerClaimsManager().claim(owner.level().dimension().location(), owner.getUUID(), -1, chunk.x, chunk.z, false);
		}

		@Override
		public void release(net.minecraft.server.level.ServerLevel level, Owner owner, ChunkPos chunk) {
			OpenPACServerAPI.get(level.getServer()).getServerClaimsManager().unclaim(level.dimension().location(), chunk.x, chunk.z);
		}
	}

	private static Land land(boolean ftb) {
		return ftb ? new Ftb() : new OpenPac();
	}

	private static boolean absent(GameTestHelper h, Integration... all) {
		for (Integration i : all) {
			if (!ModList.get().isLoaded(i.mod)) {
				check(i.state() == Integration.State.ABSENT && !i.active(), i + " is " + i.state() + " without its mod");
				h.succeed();
				return true;
			}
		}
		return false;
	}

	@GameTest(template = EMPTY, batch = "ftbTeamsAndClaims", timeoutTicks = 200)
	public static void ftbTeamsAndClaims(GameTestHelper h) throws Exception {
		if (!absent(h, Integration.FTB_TEAMS, Integration.FTB_CHUNKS)) {
			peopleAndLand(h, true, Integration.FTB_TEAMS, Integration.FTB_CHUNKS);
		}
	}

	@GameTest(template = EMPTY, batch = "openPartiesAndClaims", timeoutTicks = 200)
	public static void openPartiesAndClaims(GameTestHelper h) throws Exception {
		if (!absent(h, Integration.OPEN_PARTIES, Integration.OPEN_CLAIMS)) {
			peopleAndLand(h, false, Integration.OPEN_PARTIES, Integration.OPEN_CLAIMS);
		}
	}

	private static void mode(Integration i, Integration.Mode mode) {
		Settings.set(AWCoreConfig.INTEGRATIONS.get(i), mode);
	}

	private static HiredNpc worker(GameTestHelper h, Owner owner, BlockPos feet, BlockPos chest) {
		HiredNpc npc = NpcContractItem.hire(h.getLevel(), NpcContractItem.of(HiredKind.WORKER), feet, owner);
		check(npc != null, "no room at " + feet.toShortString());
		npc.obey(CommandBatonItem.Mode.SET_UPKEEP, chest, null);
		return npc;
	}

	/** The border of the claim runs through the middle of the test, between two chests side by side. */
	private static void peopleAndLand(GameTestHelper h, boolean ftb, Integration teams, Integration claims) throws Exception {
		Land land = land(ftb);
		ServerPlayer owner = player(h, new BlockPos(3, 1, 4));
		ServerPlayer mate = player(h, new BlockPos(5, 1, 4));
		ServerPlayer ally = player(h, new BlockPos(5, 1, 5));
		ServerPlayer stranger = player(h, new BlockPos(5, 1, 6));
		var server = owner.server;
		Owner boss = Owner.of(owner);
		check(teams.state() == Integration.State.ACTIVE && claims.state() == Integration.State.ACTIVE, teams.state() + " and " + claims.state());
		check(Access.relation(server, boss, Owner.of(mate)) == Relation.NONE, "a team before there is one");
		land.team(owner, mate);
		check(Access.relation(server, boss, Owner.of(mate)) == Relation.TEAM && Access.relation(server, Owner.of(mate), boss) == Relation.TEAM, "team members are " + Access.explain(server, boss, Owner.of(mate)));
		land.ally(owner, ally, true);
		check(Access.relation(server, boss, Owner.of(ally)) == Relation.ALLY, "an ally is " + Access.explain(server, boss, Owner.of(ally)));

		// A chunk border inside the test area, or next to it: x is where the claimed chunk begins.
		BlockPos origin = h.absolutePos(new BlockPos(0, 1, 0));
		int x = (origin.getX() + 15 >> 4) << 4;
		BlockPos inside = new BlockPos(x, origin.getY(), origin.getZ() + 4);
		BlockPos outside = inside.west();
		BlockPos.betweenClosed(outside.offset(-2, -1, -1), inside.offset(2, -1, 3)).forEach(p -> h.getLevel().setBlockAndUpdate(p, Blocks.STONE.defaultBlockState())); // may lie beside the floor of the test
		BlockPos.betweenClosed(outside.offset(-2, 0, -1), inside.offset(2, 2, 3)).forEach(p -> h.getLevel().setBlockAndUpdate(p, Blocks.AIR.defaultBlockState())); // the wall around the test
		land.claim(owner, new ChunkPos(inside));
		for (BlockPos pos : new BlockPos[] {inside, outside}) {
			h.getLevel().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
			((ChestBlockEntity) h.getLevel().getBlockEntity(pos)).setItem(0, new ItemStack(Items.BREAD, 9));
		}
		for (Access.Action action : new Access.Action[] {Access.Action.USE, Access.Action.CHANGE}) {
			check(Access.allows(h.getLevel(), inside, boss, action), "the owner may not " + action + ": " + Access.explain(h.getLevel(), inside, boss, action));
			check(Access.allows(h.getLevel(), inside, Owner.of(mate), action), "a member may not " + action + ": " + Access.explain(h.getLevel(), inside, Owner.of(mate), action));
			check(!Access.allows(h.getLevel(), inside, Owner.of(stranger), action), "a stranger may " + action);
			check(Access.allows(h.getLevel(), outside, Owner.of(stranger), action), "a stranger may not " + action + " on nobody's land: " + Access.explain(h.getLevel(), outside, Owner.of(stranger), action));
		}
		mode(claims, Integration.Mode.OFF);
		check(claims.state() == Integration.State.OFF && !Access.allows(h.getLevel(), inside, Owner.of(stranger), Access.Action.USE) && !Access.allows(h.getLevel(), outside, boss, Access.Action.CHANGE), "A7: switching off opens the land");
		mode(claims, Integration.Mode.AUTO);
		mode(teams, Integration.Mode.OFF);
		check(Access.relation(server, boss, Owner.of(mate)) == Relation.NONE, "a team although switched off");
		mode(teams, Integration.Mode.AUTO);

		// Everybody goes home; only their people stay.
		land.ally(owner, ally, false);
		check(Access.relation(server, boss, Owner.of(ally)) == Relation.NONE, "A4: the former ally is " + Access.explain(server, boss, Owner.of(ally)));
		for (ServerPlayer p : new ServerPlayer[] {owner, mate, ally, stranger}) {
			server.getPlayerList().remove(p);
		}
		check(Access.relation(server, boss, Owner.of(mate)) == Relation.TEAM, "the team ends when nobody is here");
		HiredNpc own = worker(h, boss, inside.south(), inside);
		HiredNpc foreign = worker(h, Owner.of(stranger), outside.south(), inside);
		HiredNpc border = worker(h, Owner.of(stranger), outside.south(2), outside);
		h.runAtTickTime(100, () -> {
			String why = " [" + own.position() + ", food at " + own.larder() + ", " + Access.explain(h.getLevel(), inside, boss, Access.Action.USE) + "]";
			own.discard();
			foreign.discard();
			border.discard();
			try {
				land.release(h.getLevel(), boss, new ChunkPos(inside));
			}
			catch (Exception e) {
				throw new IllegalStateException(e);
			}
			check(own.food() > 0, "A5: the people of an absent owner may not eat at home" + why);
			check(border.food() > 0, "nobody's bread was refused");
			check(foreign.food() == 0, "A6: bread was taken across the border");
			h.succeed();
		});
	}
}
