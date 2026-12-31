package net.shadowmage.ancientwarfare.npc.item;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;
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

	// ---- work

	/** Which place comes next. */
	public enum Turn implements StringRepresentable {
		/** The first in the list that needs somebody. */
		NEED,
		/** The next one, when there is nothing to do here. */
		ROUTE,
		/** The next one after the time that is written beside each. */
		TIMED;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** @param ticks how long to stay, if the order goes by time */
	public record Place(BlockPos pos, int ticks) {
		static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("pos").forGetter(Place::pos), Codec.intRange(0, MAX_STAY).optionalFieldOf("ticks", DEFAULT_STAY).forGetter(Place::ticks)).apply(i, Place::new));
	}

	public static final int MAX_PLACES = 8;
	public static final int DEFAULT_STAY = 1200;
	public static final int MAX_STAY = 20 * 60 * 60;

	/** @param night works at night and sleeps by day */
	public record Work(@Nullable ResourceLocation dimension, List<Place> places, Turn turn, boolean night) {
		static final Codec<Work> CODEC = RecordCodecBuilder.create(i -> i.group(ResourceLocation.CODEC.optionalFieldOf("dimension").forGetter(w -> Optional.ofNullable(w.dimension)),
				Place.CODEC.sizeLimitedListOf(MAX_PLACES).optionalFieldOf("places", List.of()).forGetter(Work::places), StringRepresentable.fromEnum(Turn::values).optionalFieldOf("turn", Turn.ROUTE).forGetter(Work::turn),
				Codec.BOOL.optionalFieldOf("night", false).forGetter(Work::night)).apply(i, (dimension, places, turn, night) -> new Work(dimension.orElse(null), places, turn, night)));
		private static final Work BLANK = new Work(null, List.of(), Turn.ROUTE, false);

		public Work {
			places = List.copyOf(places);
		}

		/** Null if that is no work order. */
		@Nullable
		public static Work read(ItemStack stack) {
			return stack.getItem() instanceof OrderItem order && order.kind == OrderItem.Kind.WORK ? stack.getOrDefault(NpcComponents.WORK, BLANK) : null;
		}

		public void write(ItemStack stack) {
			stack.set(NpcComponents.WORK, this);
		}

		public boolean in(Level level) {
			return level.dimension().location().equals(dimension) && !places.isEmpty();
		}

		public Work with(List<Place> places) {
			return new Work(dimension, places, turn, night);
		}
	}

	/** Adds a place; one in another dimension begins a new list. @return false if there are too many */
	public static boolean addPlace(ItemStack stack, Level level, BlockPos pos) {
		Work old = Work.read(stack);
		List<Place> places = new ArrayList<>(old.in(level) ? old.places : List.of());
		if (places.size() >= MAX_PLACES) {
			return false;
		}
		places.add(new Place(pos.immutable(), DEFAULT_STAY));
		new Work(level.dimension().location(), places, old.turn, old.night).write(stack);
		return true;
	}

	public static void clear(ItemStack stack) {
		stack.remove(NpcComponents.WORK);
		stack.remove(NpcComponents.ROUTE);
		stack.remove(NpcComponents.SHOP);
		stack.remove(NpcComponents.PATROL);
		stack.remove(NpcComponents.UPKEEP);
	}

	/** Places to show in the world while somebody holds the order. */
	public static List<BlockPos> shown(ItemStack stack, Level level) {
		Upkeep upkeep = Upkeep.read(stack);
		if (upkeep != null) {
			return upkeep.in(level) ? List.of(upkeep.pos) : List.of();
		}
		Route route = Route.read(stack);
		if (route != null) {
			return route.in(level) ? route.points().stream().map(Route.Point::pos).toList() : List.of();
		}
		Shop shop = Shop.read(stack);
		if (shop != null) {
			return shop.in(level) ? shop.stops().stream().map(Shop.Stop::pos).toList() : List.of();
		}
		Work work = Work.read(stack);
		if (work != null) {
			return work.in(level) ? work.places.stream().map(Place::pos).toList() : List.of();
		}
		Patrol patrol = Patrol.read(stack);
		return patrol.in(level) ? patrol.points : List.of();
	}
}
