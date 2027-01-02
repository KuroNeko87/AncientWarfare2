package net.shadowmage.ancientwarfare.vehicle.entity;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.vehicle.config.AWVehicleConfig;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Who drives or shoots, and what he may do to blocks. All that vehicles change in the world goes through here. */
public record Shooter(ServerLevel level, @Nullable Entity who, @Nullable Owner owner) {
	/** Hired people act for their owner, those of a faction for the faction, which is somebody no protection knows. */
	public static Shooter of(ServerLevel level, @Nullable Entity who) {
		Owner owner = who instanceof Player player ? Owner.of(player) : who instanceof HiredNpc npc ? npc.owner()
				: who instanceof FactionNpc npc ? new Owner(UUID.nameUUIDFromBytes(("ancientwarfare:faction/" + npc.faction()).getBytes(StandardCharsets.UTF_8)), "faction") : null;
		return new Shooter(level, who, owner);
	}

	public boolean mayChange(BlockPos pos) {
		if (owner == null || who instanceof ServerPlayer player && (player.isSpectator() || !player.getAbilities().mayBuild || !level.mayInteract(player, pos)) || !(who instanceof Player) && !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
			return false;
		}
		return Access.allows(level, pos, owner, Access.Action.CHANGE);
	}

	/** @return whether the block is gone */
	public boolean breakBlock(BlockPos pos, boolean drop) {
		BlockState state = level.getBlockState(pos);
		if (state.isAir() || state.getDestroySpeed(level, pos) < 0 || !state.getFluidState().isEmpty() && state.getFluidState().createLegacyBlock() == state || !mayChange(pos)) {
			return false;
		}
		if (AWVehicleConfig.BREAK_EVENTS.get()) {
			ServerPlayer player = who instanceof ServerPlayer p ? p : FakePlayerFactory.get(level, new GameProfile(owner.id(), owner.name().isEmpty() ? "[Ancient Warfare]" : owner.name()));
			if (CommonHooks.fireBlockBreak(level, GameType.SURVIVAL, player, pos, state).isCanceled()) {
				return false;
			}
		}
		return level.destroyBlock(pos, drop, who);
	}

	/** Fire on all ground with air above it, from here downwards. */
	void ignite(BlockPos top, int depth) {
		for (int i = 0; i < depth && top.getY() - i > level.getMinBuildHeight(); i++) {
			BlockPos above = top.below(i).above();
			if (!level.getBlockState(above.below()).isAir() && level.getBlockState(above).isAir() && mayChange(above)) {
				BlockState fire = BaseFireBlock.getState(level, above);
				if (fire.canSurvive(level, above)) {
					level.setBlockAndUpdate(above, fire);
				}
			}
		}
	}

	void lava(BlockPos top, int depth) {
		for (int i = 0; i < depth && top.getY() - i > level.getMinBuildHeight(); i++) {
			BlockPos pos = top.below(i);
			if (!level.getBlockState(pos).isAir()) {
				if (level.getBlockState(pos.above()).isAir() && mayChange(pos.above())) {
					level.setBlockAndUpdate(pos.above(), Blocks.LAVA.defaultBlockState());
				}
				return;
			}
		}
	}

	/** Hired people hurt players and their people only where fights between players are allowed, whether they aimed at them or not. */
	private boolean forbidden(Entity target) {
		return who instanceof HiredNpc npc && (target instanceof Player || target instanceof HiredNpc) && !npc.isFriend((LivingEntity) target) && !npc.canAttack((LivingEntity) target);
	}

	/** Shots of engineers pass their own people without harm. */
	public boolean spares(Entity target) {
		return forbidden(target) || !AWVehicleConfig.FRIENDLY_FIRE.get() && who instanceof LivingEntity shooter && !(who instanceof Player)
				&& (shooter.isAlliedTo(target) || target instanceof Vehicle v && v.driver() != null && shooter.isAlliedTo(v.driver()));
	}

	/** Explosions hurt everybody, except where players may not fight. */
	boolean explodes(Entity target) {
		return !forbidden(target);
	}
}
