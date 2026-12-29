package net.shadowmage.ancientwarfare.structure.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.GameMasterBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.item.StructureBuilderItem;
import net.shadowmage.ancientwarfare.structure.item.StructureScannerItem;
import net.shadowmage.ancientwarfare.structure.marker.BuildingMarkerBlock;
import net.shadowmage.ancientwarfare.structure.marker.BuildingMarkerBlockEntity;

import static net.shadowmage.ancientwarfare.structure.AncientWarfareStructure.MOD_ID;

/** Building tools. The scanner and builder keep their 1.12.2 ids; the marker is new. */
public final class AWStructureRegistries {
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
	private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MOD_ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

	public static final RegistryObject<Block> BUILDING_MARKER = BLOCKS.register("building_marker", () -> new BuildingMarkerBlock(
			BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().noCollission().lightLevel(s -> 7)));
	public static final RegistryObject<BlockEntityType<BuildingMarkerBlockEntity>> BUILDING_MARKER_BE = BLOCK_ENTITIES.register("building_marker",
			() -> BlockEntityType.Builder.of(BuildingMarkerBlockEntity::new, BUILDING_MARKER.get()).build(null));

	public static final RegistryObject<Item> STRUCTURE_SCANNER = ITEMS.register("structure_scanner", () -> new StructureScannerItem(tool()));
	public static final RegistryObject<Item> STRUCTURE_BUILDER = ITEMS.register("structure_builder", () -> new StructureBuilderItem(tool()));
	public static final RegistryObject<Item> BUILDING_MARKER_ITEM = ITEMS.register("building_marker",
			() -> new GameMasterBlockItem(BUILDING_MARKER.get(), new Item.Properties().rarity(Rarity.EPIC)));

	public static final RegistryObject<CreativeModeTab> TAB = TABS.register("structures", () -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.ancientwarfarestructure"))
			.icon(() -> new ItemStack(STRUCTURE_SCANNER.get()))
			.withTabsBefore(AncientWarfareCore.id("core"))
			.displayItems((parameters, output) -> ITEMS.getEntries().forEach(i -> output.accept(i.get())))
			.build());

	private AWStructureRegistries() {}

	private static Item.Properties tool() {
		return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC);
	}

	public static void register(IEventBus bus) {
		BLOCKS.register(bus);
		ITEMS.register(bus);
		BLOCK_ENTITIES.register(bus);
		TABS.register(bus);
	}
}
