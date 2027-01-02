package net.shadowmage.ancientwarfare.core.init;

import net.shadowmage.ancientwarfare.core.menu.BackpackMenu;
import net.shadowmage.ancientwarfare.core.item.BackpackItem;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.shadowmage.ancientwarfare.core.block.EngineeringStationBlock;
import net.shadowmage.ancientwarfare.core.block.ResearchStationBlock;
import net.shadowmage.ancientwarfare.core.blockentity.EngineeringStationBlockEntity;
import net.shadowmage.ancientwarfare.core.blockentity.ResearchStationBlockEntity;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.crafting.UngatedResearchRecipe;
import net.shadowmage.ancientwarfare.core.item.HammerItem;
import net.shadowmage.ancientwarfare.core.item.ManualItem;
import net.shadowmage.ancientwarfare.core.loot.ReplacedItemEntry;
import net.shadowmage.ancientwarfare.core.item.QuillItem;
import net.shadowmage.ancientwarfare.core.item.ResearchBookItem;
import net.shadowmage.ancientwarfare.core.item.ResearchNoteItem;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;
import net.shadowmage.ancientwarfare.core.menu.ResearchStationMenu;

import java.util.LinkedHashMap;
import java.util.Map;

import static net.shadowmage.ancientwarfare.core.AncientWarfareCore.MOD_ID;

/** All Core content. IDs match 1.12.2 and must stay stable. */
public final class AWCoreRegistries {
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, MOD_ID);
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, MOD_ID);
	private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, MOD_ID);
	private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, MOD_ID);
	private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(BuiltInRegistries.RECIPE_TYPE, MOD_ID);
	private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, MOD_ID);
	private static final DeferredRegister<LootPoolEntryType> LOOT_ENTRIES = DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, MOD_ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

	public static final DeferredHolder<Block, Block> ENGINEERING_STATION = BLOCKS.register("engineering_station", () -> new EngineeringStationBlock(bench()));
	public static final DeferredHolder<Block, Block> RESEARCH_STATION = BLOCKS.register("research_station", () -> new ResearchStationBlock(bench()));

	public static final DeferredHolder<Item, Item> ENGINEERING_STATION_ITEM = ITEMS.register("engineering_station", () -> new BlockItem(ENGINEERING_STATION.get(), new Item.Properties()));
	public static final DeferredHolder<Item, Item> RESEARCH_STATION_ITEM = ITEMS.register("research_station", () -> new BlockItem(RESEARCH_STATION.get(), new Item.Properties()));
	public static final DeferredHolder<Item, Item> RESEARCH_BOOK = ITEMS.register("research_book", () -> new ResearchBookItem(new Item.Properties().stacksTo(1)));
	public static final DeferredHolder<Item, Item> MANUAL = ITEMS.register("manual", () -> new ManualItem(new Item.Properties().stacksTo(1)));
	public static final DeferredHolder<Item, Item> INFO_TOOL = ITEMS.register("info_tool", () -> new net.shadowmage.ancientwarfare.core.item.InfoToolItem(new Item.Properties().stacksTo(1)));
	public static final DeferredHolder<Item, Item> RESEARCH_NOTE = ITEMS.register("research_note", () -> new ResearchNoteItem(new Item.Properties()));
	/** Parts of machines; one item with damage values in 1.12.2. */
	public static final java.util.List<DeferredHolder<Item, Item>> PARTS = java.util.stream.Stream.of("gear", "bearings", "shaft").flatMap(p -> java.util.stream.Stream.of("wooden", "iron", "steel").map(m -> m + "_" + p))
			.map(n -> ITEMS.register(n, () -> new Item(new Item.Properties()))).toList();
	public static final DeferredHolder<Item, Item> STEEL_INGOT = ITEMS.register("steel_ingot", () -> new Item(new Item.Properties()));
	/** One item with damage values in 1.12.2, nine places more for each. */
	public static final java.util.List<DeferredHolder<Item, Item>> BACKPACKS = java.util.stream.IntStream.range(0, 4).mapToObj(i -> ITEMS.register("backpack_" + i, () -> (Item) new BackpackItem(9 * (i + 1), new Item.Properties()))).toList();
	public static final Map<String, DeferredHolder<Item, Item>> HAMMERS = new LinkedHashMap<>();
	public static final Map<String, DeferredHolder<Item, Item>> QUILLS = new LinkedHashMap<>();

	static {
		Map<String, Tier> tiers = new LinkedHashMap<>();
		tiers.put("wooden", Tiers.WOOD);
		tiers.put("stone", Tiers.STONE);
		tiers.put("iron", Tiers.IRON);
		tiers.put("gold", Tiers.GOLD);
		tiers.put("diamond", Tiers.DIAMOND);
		tiers.forEach((name, tier) -> HAMMERS.put(name, ITEMS.register(name + "_hammer", () -> new HammerItem(tier, new Item.Properties()))));
		tiers.forEach((name, tier) -> QUILLS.put(name, ITEMS.register(name + "_quill", () -> new QuillItem(tier, new Item.Properties()))));
	}

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EngineeringStationBlockEntity>> ENGINEERING_STATION_BE = BLOCK_ENTITIES.register("engineering_station",
			() -> BlockEntityType.Builder.of(EngineeringStationBlockEntity::new, ENGINEERING_STATION.get()).build(null));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ResearchStationBlockEntity>> RESEARCH_STATION_BE = BLOCK_ENTITIES.register("research_station",
			() -> BlockEntityType.Builder.of(ResearchStationBlockEntity::new, RESEARCH_STATION.get()).build(null));

	public static final DeferredHolder<MenuType<?>, MenuType<EngineeringStationMenu>> ENGINEERING_STATION_MENU = MENUS.register("engineering_station",
			() -> IMenuTypeExtension.create((id, inventory, buf) -> new EngineeringStationMenu(id, inventory, buf)));
	public static final DeferredHolder<MenuType<?>, MenuType<ResearchStationMenu>> RESEARCH_STATION_MENU = MENUS.register("research_station",
			() -> IMenuTypeExtension.create((id, inventory, buf) -> new ResearchStationMenu(id, inventory, buf)));

	public static final DeferredHolder<MenuType<?>, MenuType<BackpackMenu>> BACKPACK_MENU = MENUS.register("backpack", () -> IMenuTypeExtension.create((id, inventory, buf) -> new BackpackMenu(id, inventory, buf)));

	public static final DeferredHolder<MenuType<?>, MenuType<net.shadowmage.ancientwarfare.core.menu.InfoMenu>> INFO_MENU = MENUS.register("info_tool", () -> new MenuType<>(net.shadowmage.ancientwarfare.core.menu.InfoMenu::new, net.minecraft.world.flag.FeatureFlags.VANILLA_SET));

	public static final DeferredHolder<RecipeType<?>, RecipeType<ResearchRecipe>> RESEARCH_CRAFTING = RECIPE_TYPES.register("research_crafting",
			() -> RecipeType.simple(ResourceLocation.fromNamespaceAndPath(MOD_ID, "research_crafting")));
	public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<?>> RESEARCH_SHAPED = SERIALIZERS.register("research_shaped", () -> new ResearchRecipe.Serializer<>(RecipeSerializer.SHAPED_RECIPE));
	public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<?>> RESEARCH_SHAPELESS = SERIALIZERS.register("research_shapeless", () -> new ResearchRecipe.Serializer<>(RecipeSerializer.SHAPELESS_RECIPE));
	public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<?>> RESEARCH_COUNTED = SERIALIZERS.register("research_counted", () -> new ResearchRecipe.Serializer<>(new net.shadowmage.ancientwarfare.core.crafting.CountedRecipe.Serializer()));
	public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<?>> UNGATED_RESEARCH = SERIALIZERS.register("ungated_research", () -> new SimpleCraftingRecipeSerializer<>(UngatedResearchRecipe::new));

	public static final DeferredHolder<LootPoolEntryType, LootPoolEntryType> REPLACED_ITEM_ENTRY = LOOT_ENTRIES.register("item", () -> new LootPoolEntryType(ReplacedItemEntry.CODEC));

	public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("core", () -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.ancientwarfare.core"))
			.icon(() -> new ItemStack(RESEARCH_BOOK.get()))
			.displayItems((parameters, output) -> ITEMS.getEntries().forEach(i -> {
				if (i.get() == RESEARCH_NOTE.get()) {
					ResearchNoteItem.all().forEach(output::accept);
				} else {
					output.accept(i.get());
				}
			}))
			.build());

	private AWCoreRegistries() {}

	private static BlockBehaviour.Properties bench() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava();
	}

	public static void register(IEventBus bus) {
		ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(MOD_ID, "backpack"), ResourceLocation.fromNamespaceAndPath(MOD_ID, "backpack_0"));
		AWComponents.COMPONENTS.register(bus);
		BLOCKS.register(bus);
		ITEMS.register(bus);
		BLOCK_ENTITIES.register(bus);
		MENUS.register(bus);
		RECIPE_TYPES.register(bus);
		SERIALIZERS.register(bus);
		LOOT_ENTRIES.register(bus);
		TABS.register(bus);
		bus.addListener((RegisterCapabilitiesEvent event) -> BACKPACKS.forEach(b -> event.registerItem(Capabilities.ItemHandler.ITEM, (stack, nothing) -> BackpackItem.handler(stack), b.get())));
		bus.addListener((RegisterCapabilitiesEvent event) -> event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, RESEARCH_STATION_BE.get(), (be, side) -> be.resources));
	}
}
