package net.shadowmage.ancientwarfare.npc.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** What a routing order says: where a courier goes, one after the other, and what is done there. */
public record Route(@Nullable ResourceLocation dimension, List<Point> points) {
	public static final int MOST_POINTS = 64;
	public static final int MOST_THINGS = 12;
	public static final Route BLANK = new Route(null, List.of());
	public static final Codec<Route> CODEC = RecordCodecBuilder.create(i -> i.group(ResourceLocation.CODEC.optionalFieldOf("dimension").forGetter(r -> Optional.ofNullable(r.dimension)),
			Point.CODEC.sizeLimitedListOf(MOST_POINTS).optionalFieldOf("points", List.of()).forGetter(Route::points)).apply(i, (d, points) -> new Route(d.orElse(null), points)));

	/** How much is moved. */
	public enum Measure { UP_TO, ALL, ALL_BUT, SHARE, EXACT, AT_LEAST }

	/** In the order of 1.12.2. */
	public enum Way implements StringRepresentable {
		FILL_TARGET_TO(true, Measure.UP_TO), FILL_COURIER_TO(false, Measure.UP_TO), DEPOSIT_ALL_OF(true, Measure.ALL), WITHDRAW_ALL_OF(false, Measure.ALL), DEPOSIT_ALL_EXCEPT(true, Measure.ALL_BUT),
		WITHDRAW_ALL_EXCEPT(false, Measure.ALL_BUT), DEPOSIT_RATIO(true, Measure.SHARE), WITHDRAW_RATIO(false, Measure.SHARE), DEPOSIT_EXACT(true, Measure.EXACT), WITHDRAW_EXACT(false, Measure.EXACT),
		FILL_MINIMUM(true, Measure.AT_LEAST), TAKE_MINIMUM(false, Measure.AT_LEAST);

		/** From the courier to the block, or the other way round. */
		public final boolean gives;
		public final Measure measure;

		Way(boolean gives, Measure measure) {
			this.gives = gives;
			this.measure = measure;
		}

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public record Point(BlockPos pos, Direction side, Way way, boolean anyWear, boolean anyData, List<Wanted> things) {
		static final Codec<Point> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("pos").forGetter(Point::pos), Direction.CODEC.fieldOf("side").forGetter(Point::side),
				StringRepresentable.fromEnum(Way::values).optionalFieldOf("way", Way.FILL_TARGET_TO).forGetter(Point::way), Codec.BOOL.optionalFieldOf("any_wear", false).forGetter(Point::anyWear),
				Codec.BOOL.optionalFieldOf("any_data", false).forGetter(Point::anyData), Wanted.CODEC.sizeLimitedListOf(MOST_THINGS).optionalFieldOf("things", List.of()).forGetter(Point::things)).apply(i, Point::new));

		public Point {
			things = List.copyOf(things);
		}

		public Point with(Direction side) {
			return new Point(pos, side, way, anyWear, anyData, things);
		}

		public Point with(Way way) {
			return new Point(pos, side, way, anyWear, anyData, things);
		}

		public Point with(List<Wanted> things) {
			return new Point(pos, side, way, anyWear, anyData, things);
		}

		public Point any(boolean wear, boolean data) {
			return new Point(pos, side, way, wear, data, things);
		}
	}

	public Route {
		points = List.copyOf(points);
	}

	/** Null if that is no routing order. */
	@Nullable
	public static Route read(ItemStack stack) {
		return stack.getItem() instanceof OrderItem order && order.kind == OrderItem.Kind.ROUTE ? stack.getOrDefault(NpcComponents.ROUTE, BLANK) : null;
	}

	public boolean in(Level level) {
		return level.dimension().location().equals(dimension) && !points.isEmpty();
	}

	/** One in another dimension begins a new route. @return null if there are too many */
	@Nullable
	public Route plus(Level level, BlockPos pos, Direction side) {
		List<Point> all = new ArrayList<>(in(level) ? points : List.of());
		if (all.size() >= MOST_POINTS) {
			return null;
		}
		all.add(new Point(pos.immutable(), side, Way.FILL_TARGET_TO, false, false, List.of()));
		return new Route(level.dimension().location(), all);
	}
}
