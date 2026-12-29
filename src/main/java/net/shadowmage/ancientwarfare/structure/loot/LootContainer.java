package net.shadowmage.ancientwarfare.structure.loot;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/** A block entity with {@link LootSettings}. */
public interface LootContainer {
	LootSettings loot();

	private BlockEntity self() {
		return (BlockEntity) this;
	}

	/** Lets everything out that has not been found yet, as when an urn breaks. */
	default void spill(@Nullable ServerPlayer player) {
		BlockEntity be = self();
		if (!(be.getLevel() instanceof ServerLevel level) || loot().tag().isEmpty() || BuildingPlacer.takingBack()) {
			return;
		}
		BlockPos pos = be.getBlockPos();
		loot().trap(level, pos, player);
		UUID who = loot().perPlayer() && player != null ? player.getUUID() : null;
		drop(level, pos, loot().take(level, pos, player, who));
		loot().message(player);
		be.setChanged();
	}

	static void drop(ServerLevel level, BlockPos pos, List<ItemStack> items) {
		items.forEach(s -> Containers.dropItemStack(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, s));
	}

	/** Whoever stands nearest is taken for the one who opened or broke it. */
	@Nullable
	static ServerPlayer nearest(ServerLevel level, BlockPos pos) {
		Player player = level.getNearestPlayer(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 100.0D, false);
		return player instanceof ServerPlayer found ? found : null;
	}

	/** Operators in creative mode see what is inside instead of setting it off. @return true if that is what happened */
	default boolean inspect(Player player) {
		if (!player.canUseGameMasterBlocks() || !player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty()) {
			return false;
		}
		if (player instanceof ServerPlayer) {
			BlockPos p = self().getBlockPos();
			player.sendSystemMessage(Component.translatable("message.ancientwarfarestructure.loot", loot().describe(), "/aw loot set " + p.getX() + " " + p.getY() + " " + p.getZ()));
		}
		return true;
	}
}
