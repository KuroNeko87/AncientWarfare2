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

/**
 * What a trade order says: where a trader of a player goes, what he sells for what, and where he leaves what he earned and gets new goods.
 *
 * @param mark what the next click on a block writes down
 */
public record Shop(@Nullable ResourceLocation dimension, List<Stop> stops, Store bring, Store fetch, List<Deal> deals, Mark mark) {
	public static final int MOST_STOPS = 64;
	public static final int MOST_DEALS = 48;
	public static final int MOST_MOVES = 32;
	public static final int SIDE = 9;
	public static final int LONGEST_STAY = 20 * 60 * 60;

	public enum Mark implements StringRepresentable {
		STOP, BRING, FETCH;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** @param eat go for food from here, and then for goods */
	public record Stop(BlockPos pos, int ticks, boolean eat) {
		static final Codec<Stop> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("pos").forGetter(Stop::pos), Codec.intRange(0, LONGEST_STAY).optionalFieldOf("ticks", 1200).forGetter(Stop::ticks),
				Codec.BOOL.optionalFieldOf("eat", false).forGetter(Stop::eat)).apply(i, Stop::new));

		public Stop {
			ticks = Math.max(0, Math.min(LONGEST_STAY, ticks));
		}
	}

	/** How much of a thing is moved between backpack and store. */
	public enum Much implements StringRepresentable {
		ALL,
		/** Brought: so many at most. Fetched: until he has so many. */
		NUMBER,
		/** Only brought: all above that number. */
		EXCESS;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public record Move(Wanted thing, Much much) {
		static final Codec<Move> CODEC = RecordCodecBuilder.create(i -> i.group(Wanted.CODEC.fieldOf("thing").forGetter(Move::thing), StringRepresentable.fromEnum(Much::values).optionalFieldOf("much", Much.ALL).forGetter(Move::much)).apply(i, Move::new));
	}

	public record Store(@Nullable BlockPos pos, Direction side, List<Move> moves) {
		static final Codec<Store> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.optionalFieldOf("pos").forGetter(s -> Optional.ofNullable(s.pos)), Direction.CODEC.optionalFieldOf("side", Direction.UP).forGetter(Store::side),
				Move.CODEC.sizeLimitedListOf(MOST_MOVES).optionalFieldOf("moves", List.of()).forGetter(Store::moves)).apply(i, (pos, side, moves) -> new Store(pos.orElse(null), side, moves)));
		public static final Store NONE = new Store(null, Direction.UP, List.of());

		public Store {
			moves = List.copyOf(moves);
		}

		public Store at(@Nullable BlockPos pos, Direction side) {
			return new Store(pos, side, moves);
		}

		public Store with(List<Move> moves) {
			return new Store(pos, side, moves);
		}
	}

	public record Deal(List<Wanted> price, List<Wanted> goods) {
		static final Codec<Deal> CODEC = RecordCodecBuilder.create(i -> i.group(Wanted.CODEC.sizeLimitedListOf(SIDE).optionalFieldOf("price", List.of()).forGetter(Deal::price),
				Wanted.CODEC.sizeLimitedListOf(SIDE).optionalFieldOf("goods", List.of()).forGetter(Deal::goods)).apply(i, Deal::new));

		public Deal {
			price = List.copyOf(price);
			goods = List.copyOf(goods);
		}

		/** Something for something, and all of it exists. */
		public boolean open() {
			return !price.isEmpty() && !goods.isEmpty() && price.stream().noneMatch(Wanted::lost) && goods.stream().noneMatch(Wanted::lost);
		}
	}

	public static final Shop BLANK = new Shop(null, List.of(), Store.NONE, Store.NONE, List.of(), Mark.STOP);
	public static final Codec<Shop> CODEC = RecordCodecBuilder.create(i -> i.group(ResourceLocation.CODEC.optionalFieldOf("dimension").forGetter(s -> Optional.ofNullable(s.dimension)),
			Stop.CODEC.sizeLimitedListOf(MOST_STOPS).optionalFieldOf("stops", List.of()).forGetter(Shop::stops), Store.CODEC.optionalFieldOf("bring", Store.NONE).forGetter(Shop::bring),
			Store.CODEC.optionalFieldOf("fetch", Store.NONE).forGetter(Shop::fetch), Deal.CODEC.sizeLimitedListOf(MOST_DEALS).optionalFieldOf("deals", List.of()).forGetter(Shop::deals),
			StringRepresentable.fromEnum(Mark::values).optionalFieldOf("mark", Mark.STOP).forGetter(Shop::mark)).apply(i, (d, stops, bring, fetch, deals, mark) -> new Shop(d.orElse(null), stops, bring, fetch, deals, mark)));

	public Shop {
		stops = List.copyOf(stops);
		deals = List.copyOf(deals);
	}

	/** Null if that is no trade order. */
	@Nullable
	public static Shop read(ItemStack stack) {
		return stack.getItem() instanceof OrderItem order && order.kind == OrderItem.Kind.TRADE ? stack.getOrDefault(NpcComponents.SHOP, BLANK) : null;
	}

	public boolean in(Level level) {
		return level.dimension().location().equals(dimension) && !stops.isEmpty();
	}

	public Shop withStops(List<Stop> stops) {
		return new Shop(dimension, stops, bring, fetch, deals, mark);
	}

	public Shop withBring(Store bring) {
		return new Shop(dimension, stops, bring, fetch, deals, mark);
	}

	public Shop withFetch(Store fetch) {
		return new Shop(dimension, stops, bring, fetch, deals, mark);
	}

	public Shop withDeals(List<Deal> deals) {
		return new Shop(dimension, stops, bring, fetch, deals, mark);
	}

	public Shop with(Mark mark) {
		return new Shop(dimension, stops, bring, fetch, deals, mark);
	}

	/** Writes down a block. In another dimension all places are given up, but not what is sold. @return null if there are too many stops */
	@Nullable
	public Shop plus(Level level, BlockPos pos, Direction side) {
		ResourceLocation here = level.dimension().location();
		Shop s = here.equals(dimension) ? this : new Shop(here, List.of(), bring.at(null, Direction.UP), fetch.at(null, Direction.UP), deals, mark);
		BlockPos at = pos.immutable();
		return switch (mark) {
			case BRING -> s.withBring(s.bring.at(at, side)).with(Mark.STOP);
			case FETCH -> s.withFetch(s.fetch.at(at, side)).with(Mark.STOP);
			case STOP -> {
				List<Stop> all = new ArrayList<>(s.stops);
				all.add(new Stop(at, 1200, false));
				yield all.size() > MOST_STOPS ? null : s.withStops(all);
			}
		};
	}
}
