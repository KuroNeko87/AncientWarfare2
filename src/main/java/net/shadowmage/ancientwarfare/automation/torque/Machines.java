package net.shadowmage.ancientwarfare.automation.torque;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Everything that makes, moves and stores torque. What was one block with damage values in 1.12.2 is one block for each kind: torque_shaft_light. */
public final class Machines {
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, AncientWarfareAutomation.MOD_ID);
	private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, AncientWarfareAutomation.MOD_ID);
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, AncientWarfareAutomation.MOD_ID);
	private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, AncientWarfareAutomation.MOD_ID);
	private static final List<DeferredHolder<Block, ? extends Block>> ALL = new ArrayList<>();

	public static final Map<TorqueTier, DeferredHolder<Block, Block>> SHAFTS = tiers("torque_shaft", t -> new ShaftBlock(t, stone()));
	public static final Map<TorqueTier, DeferredHolder<Block, Block>> JUNCTIONS = tiers("torque_junction", t -> new SidedBlock(t, false, stone()));
	public static final Map<TorqueTier, DeferredHolder<Block, Block>> DISTRIBUTORS = tiers("torque_distributor", t -> new SidedBlock(t, true, stone()));
	public static final Map<TorqueTier, DeferredHolder<Block, Block>> CONTROLLERS = tiers("flywheel_controller", t -> new TorqueBlock(t, FlywheelControllerBlockEntity::new, false, stone()));
	public static final Map<TorqueTier, DeferredHolder<Block, Block>> FLYWHEELS = tiers("flywheel_storage", t -> new FlywheelBlock(t, stone()));
	public static final DeferredHolder<Block, Block> HAND_CRANK = block("hand_cranked_generator", () -> new TorqueBlock(TorqueTier.LIGHT, HandCrankBlockEntity::new, false, stone()));
	public static final DeferredHolder<Block, Block> WINDMILL = block("windmill_generator", () -> new TorqueBlock(TorqueTier.LIGHT, WindmillBlockEntity::new, true, stone()));
	public static final DeferredHolder<Block, Block> SAIL = block("windmill_blade", () -> new SailBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava()));
	public static final DeferredHolder<Block, Block> WATER_WHEEL = block("waterwheel_generator", () -> new TorqueBlock(TorqueTier.LIGHT, WaterWheelBlockEntity::new, true, stone()));
	public static final DeferredHolder<Block, Block> STIRLING = block("stirling_generator", () -> new TorqueBlock(TorqueTier.MEDIUM, StirlingBlockEntity::new, false, stone()));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShaftBlockEntity>> SHAFT_ENTITY = entity("torque_shaft", ShaftBlockEntity::new, SHAFTS.values());
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SidedBlockEntity>> SIDED_ENTITY = ENTITIES.register("torque_transport", () -> type(SidedBlockEntity::new, java.util.stream.Stream.concat(JUNCTIONS.values().stream(), DISTRIBUTORS.values().stream()).toList()));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FlywheelControllerBlockEntity>> CONTROLLER_ENTITY = entity("flywheel_controller", FlywheelControllerBlockEntity::new, CONTROLLERS.values());
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FlywheelBlockEntity>> FLYWHEEL_ENTITY = entity("flywheel_storage", FlywheelBlockEntity::new, FLYWHEELS.values());
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HandCrankBlockEntity>> HAND_CRANK_ENTITY = entity("hand_cranked_generator", HandCrankBlockEntity::new, List.of(HAND_CRANK));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WindmillBlockEntity>> WINDMILL_ENTITY = entity("windmill_generator", WindmillBlockEntity::new, List.of(WINDMILL));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SailBlockEntity>> SAIL_ENTITY = entity("windmill_blade", SailBlockEntity::new, List.of(SAIL));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaterWheelBlockEntity>> WATER_WHEEL_ENTITY = entity("waterwheel_generator", WaterWheelBlockEntity::new, List.of(WATER_WHEEL));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StirlingBlockEntity>> STIRLING_ENTITY = entity("stirling_generator", StirlingBlockEntity::new, List.of(STIRLING));
	public static final DeferredHolder<MenuType<?>, MenuType<StirlingMenu>> STIRLING_MENU = MENUS.register("stirling_generator", () -> new MenuType<>(StirlingMenu::new, FeatureFlags.DEFAULT_FLAGS));

	private Machines() {}

	private static DeferredHolder<Block, Block> block(String name, Supplier<Block> made) {
		DeferredHolder<Block, Block> block = BLOCKS.register(name, made);
		ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
		ALL.add(block);
		return block;
	}

	private static Map<TorqueTier, DeferredHolder<Block, Block>> tiers(String name, Function<TorqueTier, Block> made) {
		Map<TorqueTier, DeferredHolder<Block, Block>> all = new EnumMap<>(TorqueTier.class);
		for (TorqueTier t : TorqueTier.values()) {
			all.put(t, block(name + "_" + t.key(), () -> made.apply(t)));
		}
		return all;
	}

	private static <T extends net.minecraft.world.level.block.entity.BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> entity(String name, BlockEntityType.BlockEntitySupplier<T> made, java.util.Collection<DeferredHolder<Block, Block>> blocks) {
		return ENTITIES.register(name, () -> type(made, blocks));
	}

	@SuppressWarnings("DataFlowIssue") // no data fixer for this type
	private static <T extends net.minecraft.world.level.block.entity.BlockEntity> BlockEntityType<T> type(BlockEntityType.BlockEntitySupplier<T> made, java.util.Collection<DeferredHolder<Block, Block>> blocks) {
		return BlockEntityType.Builder.of(made, blocks.stream().map(DeferredHolder::get).toArray(Block[]::new)).build(null);
	}

	private static BlockBehaviour.Properties stone() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).noOcclusion();
	}

	public static void register(IEventBus bus) {
		BLOCKS.register(bus);
		ENTITIES.register(bus);
		ITEMS.register(bus);
		MENUS.register(bus);
		bus.addListener((RegisterCapabilitiesEvent event) -> {
			List.of(SHAFT_ENTITY, SIDED_ENTITY, CONTROLLER_ENTITY, HAND_CRANK_ENTITY, WINDMILL_ENTITY, WATER_WHEEL_ENTITY, STIRLING_ENTITY)
					.forEach(type -> event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, type.get(), TorqueEnergy::of));
			event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, STIRLING_ENTITY.get(), (engine, side) -> engine.fuel);
		});
	}

	public static void show(Consumer<ItemLike> output) {
		ALL.forEach(b -> output.accept(b.get()));
	}
}
