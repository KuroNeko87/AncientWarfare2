package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Same names and values as in 1.12.2, so that old templates fit without translation. */
public final class DecorProperties {
	public enum Wood implements Named { OAK, SPRUCE, BIRCH, JUNGLE, ACACIA, DARK_OAK }

	public enum Pit implements Named { DEFAULT, LOG, SQUARE }

	public enum Part implements Named { BOTTOM, TOP }

	public enum RackPart implements Named { SOUTH, NORTH }

	public enum Legs implements Named { NONE, BOTH, LEFT, RIGHT }

	public enum Stone implements Named { STONE, SANDSTONE, PRISMARINE, DEMONIC }

	/** In the order of the numbers stored in old templates. */
	public enum Totem implements Named {
		BASE, MID, MID_ALT, TOP, WINGS, IRMINSUL_BASE, IRMINSUL_MID, IRMINSUL_TOP, IRMINSUL_SIDE, ELEPHANT_LEFT, ELEPHANT_RIGHT, ELEPHANT_BODY,
		XOLTEC_IDOL_BODY_LEFT, XOLTEC_IDOL_BODY_RIGHT, XOLTEC_IDOL_HEAD_LEFT, XOLTEC_IDOL_HEAD_RIGHT;

		boolean sold() {
			return this != ELEPHANT_LEFT && this != ELEPHANT_RIGHT && this != XOLTEC_IDOL_BODY_RIGHT && this != XOLTEC_IDOL_HEAD_LEFT && this != XOLTEC_IDOL_HEAD_RIGHT;
		}
	}

	/** Upright coffins can stand in eight directions. */
	public enum Coffin implements Named {
		NORTH, NORTH_EAST, EAST, SOUTH_EAST, SOUTH, SOUTH_WEST, WEST, NORTH_WEST;

		public int angle() {
			return ordinal() * 45;
		}

		Direction facing() {
			return ordinal() % 2 == 0 ? Direction.from2DDataValue(ordinal() / 2 + 2) : Direction.NORTH;
		}

		Coffin turn(int eighths) {
			return values()[Math.floorMod(ordinal() + eighths, 8)];
		}

		static Coffin of(Direction direction) {
			return values()[Math.floorMod(direction.get2DDataValue() + 2, 4) * 2];
		}
	}

	interface Named extends StringRepresentable {
		String name();

		@Override
		default String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** Coins: 8 to 64 in steps of 8. */
	private static final class SizeProperty extends Property<Integer> {
		private SizeProperty() {
			super("size", Integer.class);
		}

		@Override
		public Collection<Integer> getPossibleValues() {
			return List.of(8, 16, 24, 32, 40, 48, 56, 64);
		}

		@Override
		public String getName(Integer value) {
			return value.toString();
		}

		@Override
		public Optional<Integer> getValue(String name) {
			return getPossibleValues().stream().filter(v -> v.toString().equals(name)).findFirst();
		}
	}

	public static final EnumProperty<Wood> WOOD = EnumProperty.create("variant", Wood.class);
	public static final EnumProperty<Pit> PIT = EnumProperty.create("variant", Pit.class);
	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
	public static final EnumProperty<RackPart> RACK_PART = EnumProperty.create("part", RackPart.class);
	public static final EnumProperty<Legs> LEGS = EnumProperty.create("legs", Legs.class);
	public static final EnumProperty<Stone> STONE = EnumProperty.create("variant", Stone.class);
	public static final EnumProperty<Totem> TOTEM_PART = EnumProperty.create("variant", Totem.class);
	public static final EnumProperty<Coffin> COFFIN_DIRECTION = EnumProperty.create("direction", Coffin.class);
	public static final IntegerProperty GRAVESTONE = IntegerProperty.create("variant", 1, 8);
	public static final IntegerProperty COFFIN_PART = IntegerProperty.create("piece", 0, 2);
	public static final IntegerProperty STONE_COFFIN_PART = IntegerProperty.create("piece", 0, 7);
	public static final BooleanProperty UPRIGHT = BooleanProperty.create("upright");
	public static final BooleanProperty OPEN = BooleanProperty.create("open");
	public static final BooleanProperty VISIBLE = BooleanProperty.create("visible");
	public static final BooleanProperty DOUBLE = BooleanProperty.create("double");
	public static final BooleanProperty BOTTOM_PART = BooleanProperty.create("bottom_part");
	public static final BooleanProperty ON_FIRE = BooleanProperty.create("on_fire");
	public static final BooleanProperty LEG_NORTHEAST = BooleanProperty.create("leg_northeast");
	public static final BooleanProperty LEG_NORTHWEST = BooleanProperty.create("leg_northwest");
	public static final BooleanProperty LEG_SOUTHEAST = BooleanProperty.create("leg_southeast");
	public static final BooleanProperty LEG_SOUTHWEST = BooleanProperty.create("leg_southwest");
	public static final Property<Integer> SIZE = new SizeProperty();

	private DecorProperties() {}
}
