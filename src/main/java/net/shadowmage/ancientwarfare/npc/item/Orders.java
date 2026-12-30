package net.shadowmage.ancientwarfare.npc.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** What is written on an order. An NPC reads it when it needs to know, so that a changed order counts at once. */
public final class Orders {
	public static final int MAX_POINTS = 64;
	public static final int MIN_UPKEEP = 20 * 60;
	public static final int MAX_UPKEEP = 20 * 60 * 60;
	public static final int DEFAULT_UPKEEP = 6000;
	private static final String TAG = "orders";

	private Orders() {}

	private static CompoundTag tag(ItemStack stack) {
		return stack.hasTag() ? stack.getTag().getCompound(TAG) : new CompoundTag();
	}

	private static boolean here(CompoundTag tag, Level level) {
		return tag.getString("dim").equals(level.dimension().location().toString());
	}

	// ---- patrol

	/** Points in the order they are visited. */
	public record Patrol(@Nullable ResourceLocation dimension, List<BlockPos> points) {
		public static Patrol read(ItemStack stack) {
			CompoundTag tag = tag(stack);
			List<BlockPos> points = new ArrayList<>();
			for (Tag t : tag.getList("pointList", Tag.TAG_LONG)) {
				if (points.size() < MAX_POINTS) {
					points.add(BlockPos.of(((LongTag) t).getAsLong()));
				}
			}
			return new Patrol(ResourceLocation.tryParse(tag.getString("dim")), points);
		}

		public void write(ItemStack stack) {
			if (points.isEmpty() || dimension == null) {
				stack.removeTagKey(TAG);
				return;
			}
			CompoundTag tag = new CompoundTag();
			tag.putString("dim", dimension.toString());
			ListTag list = new ListTag();
			points.forEach(p -> list.add(LongTag.valueOf(p.asLong())));
			tag.put("pointList", list);
			stack.getOrCreateTag().put(TAG, tag);
		}

		public boolean in(Level level) {
			return level.dimension().location().equals(dimension) && !points.isEmpty();
		}
	}

	/** Adds a point; one in another dimension begins a new route. @return false if there are too many */
	public static boolean addPoint(ItemStack stack, Level level, BlockPos pos) {
		Patrol old = Patrol.read(stack);
		List<BlockPos> points = old.in(level) ? old.points : new ArrayList<>();
		if (points.size() >= MAX_POINTS) {
			return false;
		}
		points.add(pos.immutable());
		new Patrol(level.dimension().location(), points).write(stack);
		return true;
	}

	// ---- upkeep

	/** @param amount for how many ticks the NPC takes food at a time */
	public record Upkeep(BlockPos pos, ResourceLocation dimension, @Nullable Direction side, int amount) {
		@Nullable
		public static Upkeep read(ItemStack stack) {
			CompoundTag tag = tag(stack);
			ResourceLocation dimension = ResourceLocation.tryParse(tag.getString("dim"));
			if (!tag.contains("upkeepPosition") || dimension == null) {
				return null;
			}
			return new Upkeep(BlockPos.of(tag.getLong("upkeepPosition")), dimension, Direction.byName(tag.getString("side")), Mth.clamp(tag.getInt("upkeepAmount"), MIN_UPKEEP, MAX_UPKEEP));
		}

		public void write(ItemStack stack) {
			CompoundTag tag = new CompoundTag();
			tag.putLong("upkeepPosition", pos.asLong());
			tag.putString("dim", dimension.toString());
			if (side != null) {
				tag.putString("side", side.getName());
			}
			tag.putInt("upkeepAmount", amount);
			stack.getOrCreateTag().put(TAG, tag);
		}

		public boolean in(Level level) {
			return level.dimension().location().equals(dimension);
		}
	}

	public static void clear(ItemStack stack) {
		stack.removeTagKey(TAG);
	}

	/** Places to show in the world while somebody holds the order. */
	public static List<BlockPos> shown(ItemStack stack, Level level) {
		CompoundTag tag = tag(stack);
		if (!here(tag, level)) {
			return List.of();
		}
		return tag.contains("upkeepPosition") ? List.of(BlockPos.of(tag.getLong("upkeepPosition"))) : Patrol.read(stack).points;
	}
}
