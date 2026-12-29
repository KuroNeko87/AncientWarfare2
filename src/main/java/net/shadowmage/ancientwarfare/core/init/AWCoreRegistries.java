package net.shadowmage.ancientwarfare.core.init;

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
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.shadowmage.ancientwarfare.core.block.EngineeringStationBlock;
import net.shadowmage.ancientwarfare.core.block.ResearchStationBlock;
import net.shadowmage.ancientwarfare.core.blockentity.EngineeringStationBlockEntity;
import net.shadowmage.ancientwarfare.core.blockentity.ResearchStationBlockEntity;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.crafting.UngatedResearchRecipe;
import net.shadowmage.ancientwarfare.core.item.HammerItem;
import net.shadowmage.ancientwarfare.core.loot.ReplacedItemEntry;
import net.shadowmage.ancientwarfare.core.item.QuillItem;
import net.shadowmage.ancientwarfare.core.item.ResearchBookItem;
import net.shadowmage.ancientwarfare.core.menu.EngineeringStationMenu;
import net.shadowmage.ancientwarfare.core.menu.ResearchStationMenu;

import java.util.LinkedHashMap;
import java.util.Map;

import static net.shadowmage.ancientwarfare.core.AncientWarfareCore.MOD_ID;

/** All Core content. IDs match 1.12.2 and must stay stable. */
public final class AWCoreRegistries {
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
	private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MOD_ID);
	private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MOD_ID);
	private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, MOD_ID);
	private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, MOD_ID);
	private static final DeferredRegister<LootPoolEntryType> LOOT_ENTRIES = DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, MOD_ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

	public static final RegistryObject<Block> ENGINEERING_STATION = BLOCKS.register("engineering_station", () -> new EngineeringStationBlock(bench()));
	public static final RegistryObject<Block> RESEARCH_STATION = BLOCKS.register("research_station", () -> new ResearchStationBlock(bench()));

	public static final RegistryObject<Item> ENGINEERING_STATION_ITEM = ITEMS.register("engineering_station", () -> new BlockItem(ENGINEERING_STATION.get(), new Item.Properties()));
	public static final RegistryObject<Item> RESEARCH_STATION_ITEM = ITEMS.register("research_station", () -> new BlockItem(RESEARCH_STATION.get(), new Item.Properties()));
	public static final RegistryObject<Item> RESEARCH_BOOK = ITEMS.register("research_book", () -> new ResearchBookItem(new Item.Properties().stacksTo(1)));
	public static final RegistryObject<Item> STEEL_INGOT = ITEMS.register("steel_ingot", () -> new Item(new Item.Properties()));
	public static final Map<String, RegistryObject<Item>> HAMMERS = new LinkedHashMap<>();
	public static final Map<String, RegistryObject<Item>> QUILLS = new LinkedHashMap<>();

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

	public static final RegistryObject<BlockEntityType<EngineeringStationBlockEntity>> ENGINEERING_STATION_BE = BLOCK_ENTITIES.register("engineering_station",
			() -> BlockEntityType.Builder.of(EngineeringStationBlockEntity::new, ENGINEERING_STATION.get()).build(null));
	public static final RegistryObject<BlockEntityType<ResearchStationBlockEntity>> RESEARCH_STATION_BE = BLOCK_ENTITIES.register("research_station",
			() -> BlockEntityType.Builder.of(ResearchStationBlockEntity::new, RESEARCH_STATION.get()).build(null));

	public static final RegistryObject<MenuType<EngineeringStationMenu>> ENGINEERING_STATION_MENU = MENUS.register("engineering_station",
			() -> IForgeMenuType.create((id, inventory, buf) -> new EngineeringStationMenu(id, inventory, buf)));
	public static final RegistryObject<MenuType<ResearchStationMenu>> RESEARCH_STATION_MENU = MENUS.register("research_station",
			() -> IForgeMenuType.create((id, inventory, buf) -> new ResearchStationMenu(id, inventory, buf)));

	public static final RegistryObject<RecipeType<ResearchRecipe>> RESEARCH_CRAFTING = RECIPE_TYPES.register("research_crafting",
			() -> RecipeType.simple(new net.minecraft.resources.ResourceLocation(MOD_ID, "research_crafting")));
	public static final RegistryObject<RecipeSerializer<?>> RESEARCH_SHAPED = SERIALIZERS.register("research_shaped", () -> new ResearchRecipe.Serializer(RecipeSerializer.SHAPED_RECIPE));
	public static final RegistryObject<RecipeSerializer<?>> RESEARCH_SHAPELESS = SERIALIZERS.register("research_shapeless", () -> new ResearchRecipe.Serializer(RecipeSerializer.SHAPELESS_RECIPE));
	public static final RegistryObject<RecipeSerializer<?>> UNGATED_RESEARCH = SERIALIZERS.register("ungated_research", () -> new SimpleCraftingRecipeSerializer<>(UngatedResearchRecipe::new));

	public static final RegistryObject<LootPoolEntryType> REPLACED_ITEM_ENTRY = LOOT_ENTRIES.register("item", () -> new LootPoolEntryType(new ReplacedItemEntry.Serializer()));

	public static final RegistryObject<CreativeModeTab> TAB = TABS.register("core", () -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.ancientwarfare.core"))
			.icon(() -> new ItemStack(RESEARCH_BOOK.get()))
			.displayItems((parameters, output) -> ITEMS.getEntries().forEach(i -> output.accept(i.get())))
			.build());

	private AWCoreRegistries() {}

	private static BlockBehaviour.Properties bench() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava();
	}

	public static void register(IEventBus bus) {
		BLOCKS.register(bus);
		ITEMS.register(bus);
		BLOCK_ENTITIES.register(bus);
		MENUS.register(bus);
		RECIPE_TYPES.register(bus);
		SERIALIZERS.register(bus);
		LOOT_ENTRIES.register(bus);
		TABS.register(bus);
	}
}
