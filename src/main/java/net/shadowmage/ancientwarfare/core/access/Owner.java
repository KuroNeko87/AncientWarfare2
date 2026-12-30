package net.shadowmage.ancientwarfare.core.access;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.UUID;

/** A player, online or not. The name is only for people to read and for scoreboard teams, which know nothing else. */
public record Owner(UUID id, String name) {
	public static Owner of(Player player) {
		return new Owner(player.getUUID(), player.getGameProfile().getName());
	}

	@Nullable
	public static Owner of(@Nullable UUID id, String name) {
		return id == null ? null : new Owner(id, name);
	}

	@Nullable
	public static Owner read(CompoundTag tag) {
		return tag.hasUUID("owner") ? new Owner(tag.getUUID("owner"), tag.getString("ownerName")) : null;
	}

	public static void write(CompoundTag tag, @Nullable Owner owner) {
		if (owner != null) {
			tag.putUUID("owner", owner.id);
			tag.putString("ownerName", owner.name);
		}
	}
}
