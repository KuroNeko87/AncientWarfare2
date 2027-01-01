package net.shadowmage.ancientwarfare.core.compat.ftb;

import net.shadowmage.ancientwarfare.core.compat.Reflect;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.access.Verdict;

import java.util.UUID;

/**
 * FTB Chunks 2001.x. Its own check lets everything through that is not a player who is online, so the rules of the claim are read here and
 * applied to the owner: public, allies or members only. An operator's bypass is for that operator, not for the people he owns.
 */
public final class FtbChunks implements Access.Claims {
	private static final String API = "dev.ftb.mods.ftbchunks.api.";
	private static final String CONFIG = "dev.ftb.mods.ftbchunks.FTBChunksWorldConfig";
	private static final TagKey<Block> MAY_CHANGE = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("ftbchunks", "edit_whitelist"));
	private static final TagKey<Block> MAY_USE = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("ftbchunks", "interact_whitelist"));

	private static Object setting(String name) throws ReflectiveOperationException {
		return Reflect.call(Reflect.field(CONFIG, name), "dev.ftb.mods.ftblibrary.snbt.config.BaseValue", "get");
	}

	@Override
	public Verdict allows(ServerLevel level, BlockPos pos, Owner owner, Access.Action action) throws ReflectiveOperationException {
		if ((boolean) setting("DISABLE_PROTECTION")) {
			return Verdict.ALLOW;
		}
		Object api = Reflect.call(null, API + "FTBChunksAPI", "api");
		if (!(boolean) Reflect.call(api, API + "FTBChunksAPI$API", "isManagerLoaded")) {
			return Verdict.UNKNOWN;
		}
		Object manager = Reflect.call(api, API + "FTBChunksAPI$API", "getManager");
		Class<?> position = Reflect.type("dev.ftb.mods.ftblibrary.math.ChunkDimPos");
		Object chunk = Reflect.call(manager, API + "ClaimedChunkManager", "getChunk", position, position.getConstructor(Level.class, BlockPos.class).newInstance(level, pos));
		boolean fight = action == Access.Action.FIGHT_PLAYERS;
		if (chunk == null) {
			boolean closed = (boolean) setting("NO_WILDERNESS") || (boolean) Reflect.call(null, "dev.ftb.mods.ftbchunks.util.DimensionFilter", "isNoWildernessDimension", ResourceKey.class, level.dimension());
			return Verdict.of(fight || !closed);
		}
		Object claim = Reflect.call(chunk, API + "ClaimedChunk", "getTeamData");
		if (fight) {
			return Verdict.of((boolean) Reflect.call(claim, API + "ChunkTeamData", "allowPVP"));
		}
		if (level.getBlockState(pos).is(action == Access.Action.USE ? MAY_USE : MAY_CHANGE)) {
			return Verdict.ALLOW;
		}
		Object team = Reflect.call(claim, API + "ChunkTeamData", "getTeam");
		Object mode = Reflect.call(team, "dev.ftb.mods.ftbteams.api.Team", "getProperty", Reflect.type("dev.ftb.mods.ftbteams.api.property.TeamProperty"),
				Reflect.field(API + "FTBChunksProperties", action == Access.Action.USE ? "BLOCK_INTERACT_MODE" : "BLOCK_EDIT_MODE"));
		return switch (((Enum<?>) mode).name()) {
			case "PUBLIC" -> Verdict.ALLOW;
			case "ALLIES" -> Verdict.of((boolean) Reflect.call(claim, API + "ChunkTeamData", "isAlly", UUID.class, owner.id()));
			case "PRIVATE" -> Verdict.of((boolean) Reflect.call(claim, API + "ChunkTeamData", "isTeamMember", UUID.class, owner.id()));
			default -> Verdict.UNKNOWN;
		};
	}
}
