package net.shadowmage.ancientwarfare.structure.block;

import net.minecraft.world.ItemInteractionResult;
import net.shadowmage.ancientwarfare.core.block.Clicks;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.LevelReader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.shadowmage.ancientwarfare.structure.entity.SeatEntity;

import javax.annotation.Nullable;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static net.shadowmage.ancientwarfare.structure.block.DecorProperties.*;

/** Furniture and decoration of the old buildings. One class for all of them; {@link Spec} says how each one differs. */
public class DecorBlock extends Block {
	/** Vanilla asks for the properties before the constructor can store them. */
	private static final ThreadLocal<Spec> CREATING = new ThreadLocal<>();

	public static final class Spec {
		private final Property<?>[] properties;
		private Layout layout = Layout.SINGLE;
		private Function<BlockState, VoxelShape> shape = s -> Shapes.block();
		private boolean solid = true;
		private double seat;
		private boolean fire;
		private boolean facesAway;
		private boolean needsFloor;

		private Spec(Property<?>... properties) {
			this.properties = properties;
		}

		public static Spec of(Property<?>... properties) {
			return new Spec(properties);
		}

		public Spec layout(Layout value) {
			layout = value;
			return this;
		}

		public Spec shape(Function<BlockState, VoxelShape> value) {
			shape = value;
			return this;
		}

		public Spec box(double x0, double y0, double z0, double x1, double y1, double z1) {
			VoxelShape box = Block.box(x0, y0, z0, x1, y1, z1);
			return shape(s -> box);
		}

		/** Given for a block facing north and turned for the rest. */
		public Spec turning(VoxelShape north) {
			Map<Direction, VoxelShape> turned = DecorShapes.turned(north);
			return shape(s -> turned.get(s.getValue(BlockStateProperties.HORIZONTAL_FACING)));
		}

		public Spec passable() {
			solid = false;
			return this;
		}

		/** Players can sit this high above the ground. */
		public Spec seat(double height) {
			seat = height;
			return this;
		}

		/** Can be lit with flint and steel or a torch and put out with water. */
		public Spec fire() {
			fire = true;
			needsFloor = true;
			return this;
		}

		public Spec facesAway() {
			facesAway = true;
			return this;
		}
	}

	protected final Spec spec;
	private final Map<BlockState, VoxelShape> shapes = new IdentityHashMap<>();

	public DecorBlock(Properties properties, Spec spec) {
		super(prepare(properties, spec));
		this.spec = spec;
		BlockState state = stateDefinition.any();
		for (BooleanProperty p : List.of(VISIBLE, BOTTOM_PART, LEG_NORTHEAST, LEG_NORTHWEST, LEG_SOUTHEAST, LEG_SOUTHWEST)) {
			state = state.hasProperty(p) ? state.setValue(p, true) : state;
		}
		for (BooleanProperty p : List.of(BlockStateProperties.LIT, DOUBLE, ON_FIRE, UPRIGHT, OPEN)) {
			state = state.hasProperty(p) ? state.setValue(p, false) : state;
		}
		registerDefaultState(state);
		stateDefinition.getPossibleStates().forEach(s -> shapes.put(s, spec.shape.apply(s)));
	}

	private static Properties prepare(Properties properties, Spec spec) {
		CREATING.set(spec);
		return properties;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CREATING.get().properties);
	}

	public Layout layout() {
		return spec.layout;
	}

	// ---- shape and look

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes.get(state);
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return spec.solid ? shapes.get(state) : Shapes.empty();
	}

	@Override
	public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return true;
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return state.hasProperty(VISIBLE) && !state.getValue(VISIBLE) || state.hasProperty(BOTTOM_PART) && !state.getValue(BOTTOM_PART) ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	// ---- placing, connecting and removing

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = defaultBlockState();
		Direction look = context.getHorizontalDirection();
		if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
			state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, spec.facesAway ? look : look.getOpposite());
		}
		if (state.hasProperty(BlockStateProperties.ROTATION_16)) {
			state = state.setValue(BlockStateProperties.ROTATION_16, net.minecraft.world.level.block.state.properties.RotationSegment.convertToSegment(context.getRotation() + 180.0F));
		}
		if (state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)) {
			state = state.setValue(BlockStateProperties.HORIZONTAL_AXIS, look.getClockWise().getAxis());
		}
		if (spec.needsFloor && !canSupportCenter(context.getLevel(), context.getClickedPos().below(), Direction.UP)) {
			return null; // only when placed by hand; many old chimneys have a fire above a hopper
		}
		BlockState kind = fromItem(state, context.getItemInHand());
		return room(context, kind) ? connect(kind, context.getLevel(), context.getClickedPos()) : null;
	}

	/** The look chosen by the item; {@code state} without one. */
	public static BlockState fromItem(BlockState state, ItemStack stack) {
		for (Map.Entry<String, String> look : stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).properties().entrySet()) {
			Property<?> property = state.getBlock().getStateDefinition().getProperty(look.getKey());
			state = property == null ? state : with(state, property, look.getValue());
		}
		return state;
	}

	private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
		return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
	}

	protected boolean room(BlockPlaceContext context, BlockState state) {
		Level level = context.getLevel();
		return spec.layout.parts(state).keySet().stream().map(context.getClickedPos()::offset)
				.allMatch(p -> !level.isOutsideBuildHeight(p) && level.getWorldBorder().isWithinBounds(p) && level.getBlockState(p).canBeReplaced(context));
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		spec.layout.parts(state).forEach((offset, part) -> level.setBlock(pos.offset(offset), part, Block.UPDATE_ALL));
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
		if (spec.layout != Layout.SINGLE && !now.is(this) && !level.isClientSide) {
			BlockPos main = spec.layout.isMain(state) && !isPartOfAnother(level, pos, state) ? pos : spec.layout.main(level, pos, state);
			if (main != null) {
				BlockState mainState = main.equals(pos) ? state : level.getBlockState(main);
				super.onRemove(state, level, pos, now, moved);
				spec.layout.parts(mainState).forEach((offset, part) -> clear(level, main.offset(offset), part));
				if (!main.equals(pos)) {
					clear(level, main, mainState);
				}
				return;
			}
		}
		super.onRemove(state, level, pos, now, moved);
	}

	/** Wings of a totem look the same whether they were placed alone or with the head. */
	private boolean isPartOfAnother(Level level, BlockPos pos, BlockState state) {
		BlockPos main = spec.layout.main(level, pos, state);
		return main != null && !main.equals(pos);
	}

	private static void clear(Level level, BlockPos pos, BlockState expected) {
		if (level.getBlockState(pos).equals(expected)) {
			level.removeBlock(pos, false);
		}
	}

	@Override
	public BlockState updateShape(BlockState state, Direction direction, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
		return direction.getAxis().isHorizontal() ? connect(state, level, pos) : state;
	}

	/** Tables share legs and benches share supports with their neighbours. */
	private BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
		if (state.hasProperty(LEG_NORTHEAST)) {
			boolean north = level.getBlockState(pos.north()).is(this);
			boolean south = level.getBlockState(pos.south()).is(this);
			boolean west = level.getBlockState(pos.west()).is(this);
			boolean east = level.getBlockState(pos.east()).is(this);
			return state.setValue(LEG_NORTHEAST, !north && !east).setValue(LEG_SOUTHEAST, !south && !east).setValue(LEG_SOUTHWEST, !south && !west).setValue(LEG_NORTHWEST, !north && !west);
		}
		if (state.hasProperty(LEGS)) {
			Direction.Axis axis = state.getValue(BlockStateProperties.HORIZONTAL_AXIS);
			boolean first = bench(level, pos.relative(axis == Direction.Axis.X ? Direction.WEST : Direction.SOUTH), axis);
			boolean second = bench(level, pos.relative(axis == Direction.Axis.X ? Direction.EAST : Direction.NORTH), axis);
			return state.setValue(LEGS, first && second ? Legs.NONE : first ? Legs.LEFT : second ? Legs.RIGHT : Legs.BOTH);
		}
		return state;
	}

	private boolean bench(BlockGetter level, BlockPos pos, Direction.Axis axis) {
		BlockState other = level.getBlockState(pos);
		return other.is(this) && other.getValue(BlockStateProperties.HORIZONTAL_AXIS) == axis;
	}

	@Override
	public BlockState rotate(BlockState state, Rotation rotation) {
		if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
			return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
		}
		if (state.hasProperty(COFFIN_DIRECTION)) {
			return state.setValue(COFFIN_DIRECTION, state.getValue(COFFIN_DIRECTION).turn(rotation.ordinal() * 2));
		}
		if (state.hasProperty(BlockStateProperties.ROTATION_16)) {
			return state.setValue(BlockStateProperties.ROTATION_16, rotation.rotate(state.getValue(BlockStateProperties.ROTATION_16), 16));
		}
		if (state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS) && (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90)) {
			return state.cycle(BlockStateProperties.HORIZONTAL_AXIS);
		}
		return state;
	}

	@Override
	public BlockState mirror(BlockState state, Mirror mirror) {
		if (mirror == Mirror.NONE) {
			return state;
		}
		if (state.hasProperty(TOTEM_PART)) { // the two sides of a totem change places
			Totem part = state.getValue(TOTEM_PART);
			if (part == Totem.WINGS || part == Totem.IRMINSUL_SIDE) { // these point away from the middle, across the direction their model faces
				state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
			}
			state = state.setValue(TOTEM_PART, switch (part) {
				case ELEPHANT_LEFT -> Totem.ELEPHANT_RIGHT;
				case ELEPHANT_RIGHT -> Totem.ELEPHANT_LEFT;
				case XOLTEC_IDOL_BODY_LEFT -> Totem.XOLTEC_IDOL_BODY_RIGHT;
				case XOLTEC_IDOL_BODY_RIGHT -> Totem.XOLTEC_IDOL_BODY_LEFT;
				case XOLTEC_IDOL_HEAD_LEFT -> Totem.XOLTEC_IDOL_HEAD_RIGHT;
				case XOLTEC_IDOL_HEAD_RIGHT -> Totem.XOLTEC_IDOL_HEAD_LEFT;
				default -> part;
			});
		}
		if (state.hasProperty(STONE_COFFIN_PART)) { // the two long halves change places, so the first piece is now on the other side
			state = state.setValue(STONE_COFFIN_PART, state.getValue(STONE_COFFIN_PART) ^ 4);
		}
		if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
			return state.setValue(BlockStateProperties.HORIZONTAL_FACING, mirror.mirror(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
		}
		if (state.hasProperty(COFFIN_DIRECTION)) {
			int eighths = state.getValue(COFFIN_DIRECTION).ordinal();
			return state.setValue(COFFIN_DIRECTION, Coffin.values()[Math.floorMod((mirror == Mirror.LEFT_RIGHT ? 4 : 0) - eighths, 8)]);
		}
		if (state.hasProperty(BlockStateProperties.ROTATION_16)) {
			return state.setValue(BlockStateProperties.ROTATION_16, mirror.mirror(state.getValue(BlockStateProperties.ROTATION_16), 16));
		}
		return state;
	}

	// ---- use

	@Override
	public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return Clicks.withItem(use(state, level, pos, player, hand, hit));
	}

	/** A click with either hand. */
	protected InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (spec.fire) {
			return light(state, level, pos, player, hand);
		}
		if (spec.seat > 0 && !player.isSecondaryUseActive()) {
			BlockPos main = spec.layout.main(level, pos, state);
			if (main == null || !SeatEntity.free(level, main)) {
				return InteractionResult.PASS;
			}
			if (level instanceof ServerLevel server) {
				BlockState seat = level.getBlockState(main);
				SeatEntity.sit(server, main, spec.seat, seat.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? seat.getValue(BlockStateProperties.HORIZONTAL_FACING) : null, player);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		return InteractionResult.PASS;
	}

	private InteractionResult light(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		boolean lit = state.getValue(BlockStateProperties.LIT);
		if (!player.mayBuild()) {
			return InteractionResult.PASS;
		}
		if (!lit && (stack.is(ItemTags.CREEPER_IGNITERS) || stack.is(Items.TORCH))) {
			if (stack.isDamageableItem()) {
				stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
			}
			level.playSound(player, pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1.0F, 1.0F);
		} else if (lit && stack.is(Items.WATER_BUCKET)) {
			if (!player.getAbilities().instabuild) {
				player.setItemInHand(hand, new ItemStack(Items.BUCKET));
			}
			level.playSound(player, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.0F);
		} else {
			return InteractionResult.PASS;
		}
		level.setBlock(pos, state.setValue(BlockStateProperties.LIT, !lit), Block.UPDATE_ALL);
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!spec.fire || !state.getValue(BlockStateProperties.LIT)) {
			return;
		}
		if (random.nextInt(10) == 0) {
			level.playLocalSound(pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, random.nextFloat(), random.nextFloat() * 0.7F + 0.3F, false);
		}
		for (int i = 0; i < 3; i++) {
			double x = pos.getX() + 0.25D + random.nextDouble() * 0.5D;
			double y = pos.getY() + 0.5D + random.nextDouble() * 0.5D;
			double z = pos.getZ() + 0.25D + random.nextDouble() * 0.5D;
			level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0D, 0.0D, 0.0D);
		}
	}

	@Override
	public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
		ItemStack stack = new ItemStack(this);
		BlockPos main = spec.layout.main(level, pos, state);
		BlockState shown = main == null ? state : level.getBlockState(main);
		Property<?> kind = DecorItem.kind(this);
		return kind == null || !shown.is(this) ? stack : DecorItem.of(this, value(shown, kind));
	}

	static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
		return property.getName(state.getValue(property));
	}
}
