package net.shadowmage.ancientwarfare.automation.warehouse;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlock;
import net.shadowmage.ancientwarfare.automation.torque.TorqueEnergy;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Warehouse and automatic crafting. */
public final class Storages {
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, AncientWarfareAutomation.MOD_ID);
	private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, AncientWarfareAutomation.MOD_ID);
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, AncientWarfareAutomation.MOD_ID);
	private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, AncientWarfareAutomation.MOD_ID);
	private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, AncientWarfareAutomation.MOD_ID);
	private static final List<Supplier<? extends ItemLike>> ALL = new ArrayList<>();

	/** The control block a stock linker was shown. */
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> LINKED_TO = COMPONENTS.registerComponentType("linked_to", b -> b.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

	public static final DeferredHolder<Block, Block> WAREHOUSE = block("warehouse_control", () -> new WorkSiteBlock(Storages::warehouse, wood()));
	public static final DeferredHolder<Block, Block> SMALL = block("warehouse_storage_small", () -> new StorageBlock(9 * 64, wood()));
	public static final DeferredHolder<Block, Block> MEDIUM = block("warehouse_storage_medium", () -> new StorageBlock(2 * 9 * 64, wood()));
	public static final DeferredHolder<Block, Block> LARGE = block("warehouse_storage_large", () -> new StorageBlock(3 * 9 * 64, wood()));
	public static final DeferredHolder<Block, Block> INTERFACE = block("warehouse_interface", () -> new PartBlock.Interface(stone()));
	public static final DeferredHolder<Block, Block> CRAFTING = block("warehouse_crafting", () -> new WarehouseCraftingBlock(stone()));
	public static final DeferredHolder<Block, Block> VIEWER = block("warehouse_stock_viewer", () -> new StockSignBlock(false, stone().noCollission()));
	public static final DeferredHolder<Block, Block> LINKER = block("warehouse_stock_linker", () -> new StockSignBlock(true, stone().noCollission()), b -> new StockLinkerItem(b, new Item.Properties()));
	public static final DeferredHolder<Block, Block> AUTO_CRAFTING = block("auto_crafting", () -> new WorkSiteBlock(Storages::autoCrafting, wood().noOcclusion()));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WarehouseBlockEntity>> WAREHOUSE_ENTITY = entity("warehouse_control", WarehouseBlockEntity::new, WAREHOUSE);
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StorageBlockEntity>> STORAGE_ENTITY = entity("warehouse_storage", StorageBlockEntity::new, SMALL, MEDIUM, LARGE);
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InterfaceBlockEntity>> INTERFACE_ENTITY = entity("warehouse_interface", InterfaceBlockEntity::new, INTERFACE);
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WarehouseCraftingBlockEntity>> CRAFTING_ENTITY = entity("warehouse_crafting", WarehouseCraftingBlockEntity::new, CRAFTING);
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StockSignBlockEntity>> SIGN_ENTITY = entity("warehouse_stock_sign", StockSignBlockEntity::new, VIEWER, LINKER);
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AutoCraftingBlockEntity>> AUTO_CRAFTING_ENTITY = entity("auto_crafting", AutoCraftingBlockEntity::new, AUTO_CRAFTING);

	public static final DeferredHolder<MenuType<?>, MenuType<StockMenu>> STOCK_MENU = MENUS.register("warehouse", () -> IMenuTypeExtension.create(StockMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<FilterMenu>> FILTER_MENU = MENUS.register("warehouse_filters", () -> IMenuTypeExtension.create(FilterMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<WarehouseCraftingMenu>> CRAFTING_MENU = MENUS.register("warehouse_crafting", () -> IMenuTypeExtension.create(WarehouseCraftingMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<AutoCraftingMenu>> AUTO_CRAFTING_MENU = MENUS.register("auto_crafting", () -> IMenuTypeExtension.create(AutoCraftingMenu::new));

	private Storages() {}

	private static BlockEntityType<WarehouseBlockEntity> warehouse() {
		return WAREHOUSE_ENTITY.get();
	}

	private static BlockEntityType<AutoCraftingBlockEntity> autoCrafting() {
		return AUTO_CRAFTING_ENTITY.get();
	}

	private static DeferredHolder<Block, Block> block(String name, Supplier<Block> made) {
		return block(name, made, b -> new BlockItem(b, new Item.Properties()));
	}

	private static DeferredHolder<Block, Block> block(String name, Supplier<Block> made, Function<Block, Item> item) {
		DeferredHolder<Block, Block> block = BLOCKS.register(name, made);
		ALL.add(ITEMS.register(name, () -> item.apply(block.get())));
		return block;
	}

	@SafeVarargs
	@SuppressWarnings("DataFlowIssue") // no data fixer for this type
	private static <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> entity(String name, BlockEntityType.BlockEntitySupplier<T> made, DeferredHolder<Block, Block>... blocks) {
		return ENTITIES.register(name, () -> BlockEntityType.Builder.of(made, java.util.Arrays.stream(blocks).map(DeferredHolder::get).toArray(Block[]::new)).build(null));
	}

	private static BlockBehaviour.Properties wood() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD);
	}

	private static BlockBehaviour.Properties stone() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F).requiresCorrectToolForDrops().sound(SoundType.STONE);
	}

	public static void register(IEventBus bus) {
		COMPONENTS.register(bus);
		BLOCKS.register(bus);
		ENTITIES.register(bus);
		ITEMS.register(bus);
		MENUS.register(bus);
		bus.addListener((RegisterCapabilitiesEvent event) -> {
			event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, INTERFACE_ENTITY.get(), (door, side) -> door.places);
			event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, AUTO_CRAFTING_ENTITY.get(), (site, side) -> site.through(side));
			event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, WAREHOUSE_ENTITY.get(), TorqueEnergy::of);
			event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, AUTO_CRAFTING_ENTITY.get(), TorqueEnergy::of);
		});
	}

	public static void show(Consumer<ItemLike> output) {
		ALL.forEach(i -> output.accept(i.get()));
	}
}
