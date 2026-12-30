package net.shadowmage.ancientwarfare.npc.item;

import java.util.Optional;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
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

	private Orders() {}

	private static final Patrol NO_PATROL = new Patrol(null, List.of());

	// ---- patrol

	/** Points in the order they are visited. */
	public record Patrol(@Nullable ResourceLocation dimension, List<BlockPos> points) {
		static final Codec<Patrol> CODEC = RecordCodecBuilder.create(i -> i.group(ResourceLocation.CODEC.fieldOf("dimension").forGetter(Patrol::dimension),
				BlockPos.CODEC.sizeLimitedListOf(MAX_POINTS).fieldOf("points").forGetter(Patrol::points)).apply(i, Patrol::new));

		public Patrol {
			points = List.copyOf(points);
		}

		public static Patrol read(ItemStack stack) {
			return stack.getOrDefault(NpcComponents.PATROL, NO_PATROL);
		}

		public void write(ItemStack stack) {
			if (points.isEmpty() || dimension == null) {
				stack.remove(NpcComponents.PATROL);
				return;
			}
			stack.set(NpcComponents.PATROL, this);
		}

		public boolean in(Level level) {
			return level.dimension().location().equals(dimension) && !points.isEmpty();
		}
	}

	/** Adds a point; one in another dimension begins a new route. @return false if there are too many */
	public static boolean addPoint(ItemStack stack, Level level, BlockPos pos) {
		Patrol old = Patrol.read(stack);
		List<BlockPos> points = new ArrayList<>(old.in(level) ? old.points : List.of());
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
		static final Codec<Upkeep> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("pos").forGetter(Upkeep::pos), ResourceLocation.CODEC.fieldOf("dimension").forGetter(Upkeep::dimension),
				Direction.CODEC.optionalFieldOf("side").forGetter(u -> Optional.ofNullable(u.side)), Codec.INT.optionalFieldOf("amount", DEFAULT_UPKEEP).forGetter(Upkeep::amount))
				.apply(i, (pos, dimension, side, amount) -> new Upkeep(pos, dimension, side.orElse(null), amount)));

		public Upkeep {
			amount = Mth.clamp(amount, MIN_UPKEEP, MAX_UPKEEP);
		}

		@Nullable
		public static Upkeep read(ItemStack stack) {
			return stack.get(NpcComponents.UPKEEP);
		}

		public void write(ItemStack stack) {
			stack.set(NpcComponents.UPKEEP, this);
		}

		public boolean in(Level level) {
			return level.dimension().location().equals(dimension);
		}
	}

	public static void clear(ItemStack stack) {
		stack.remove(NpcComponents.PATROL);
		stack.remove(NpcComponents.UPKEEP);
	}

	/** Places to show in the world while somebody holds the order. */
	public static List<BlockPos> shown(ItemStack stack, Level level) {
		Upkeep upkeep = Upkeep.read(stack);
		if (upkeep != null) {
			return upkeep.in(level) ? List.of(upkeep.pos) : List.of();
		}
		Patrol patrol = Patrol.read(stack);
		return patrol.in(level) ? patrol.points : List.of();
	}
}
