package net.shadowmage.ancientwarfare.npc.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;

import javax.annotation.Nullable;
import java.util.Locale;
import java.util.UUID;

/** What a player told an NPC to do right now. Written orders are {@link net.shadowmage.ancientwarfare.npc.item.Orders}. */
public record NpcCommand(Type type, @Nullable BlockPos pos, @Nullable UUID entity) {
	public enum Type {
		/** Go there and do not mind enemies on the way. */
		MOVE,
		/** Go there and fight whoever is in the way. */
		ATTACK_AREA,
		/** Stay near somebody, or mount an animal. */
		GUARD
	}

	CompoundTag save() {
		CompoundTag tag = new CompoundTag();
		tag.putString("type", type.name().toLowerCase(Locale.ROOT));
		if (pos != null) {
			tag.put("pos", NbtUtils.writeBlockPos(pos));
		}
		if (entity != null) {
			tag.putUUID("entity", entity);
		}
		return tag;
	}

	@Nullable
	static NpcCommand read(CompoundTag tag) {
		for (Type type : Type.values()) {
			if (type.name().equalsIgnoreCase(tag.getString("type"))) {
				BlockPos pos = tag.contains("pos") ? NbtUtils.readBlockPos(tag.getCompound("pos")) : null;
				UUID entity = tag.hasUUID("entity") ? tag.getUUID("entity") : null;
				return (type == Type.GUARD ? entity : pos) == null ? null : new NpcCommand(type, pos, entity);
			}
		}
		return null;
	}
}
