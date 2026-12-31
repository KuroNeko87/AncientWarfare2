package net.shadowmage.ancientwarfare.automation;

import net.shadowmage.ancientwarfare.automation.compat.create.CreateCompat;
import net.neoforged.fml.ModList;
import net.shadowmage.ancientwarfare.automation.mail.Mailboxes;
import net.shadowmage.ancientwarfare.automation.warehouse.Storages;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.automation.torque.TorqueEnergy;
import net.shadowmage.ancientwarfare.automation.torque.Machines;
import net.shadowmage.ancientwarfare.automation.chunk.KeptChunks;
import net.shadowmage.ancientwarfare.automation.chunk.ChunkLoaderMenu;
import net.shadowmage.ancientwarfare.automation.chunk.ChunkLoaderBlockEntity;
import net.shadowmage.ancientwarfare.automation.chunk.ChunkLoaderBlock;
import net.shadowmage.ancientwarfare.automation.mine.QuarryBlockEntity;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.minecraft.world.flag.FeatureFlags;
import java.util.stream.Stream;
import net.shadowmage.ancientwarfare.automation.farm.FishFarmBlockEntity;
import net.shadowmage.ancientwarfare.automation.farm.AnimalFarmBlockEntity;
import net.neoforged.bus.api.EventPriority;
import java.util.List;
import net.shadowmage.ancientwarfare.automation.farm.FruitFarmBlockEntity;
import net.shadowmage.ancientwarfare.automation.farm.TreeFarmBlockEntity;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.automation.farm.CropFarmBlockEntity;
import net.shadowmage.ancientwarfare.automation.farm.Farming;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgradeItem;
import net.shadowmage.ancientwarfare.automation.network.AWAutomationNetwork;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlock;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteMenu;

/** Work sites. Ids as in 1.12.2. */
@Mod(AncientWarfareAutomation.MOD_ID)
public class AncientWarfareAutomation {
	public static final String MOD_ID = "ancientwarfareautomation";
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, MOD_ID);
	private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, MOD_ID);
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, MOD_ID);
	private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, MOD_ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
	private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);

	/** Fruit that stems of other mods bring forth. */
	public static final TagKey<Block> GOURDS = TagKey.create(Registries.BLOCK, id("gourds"));
	/** Trees that would give nothing if they were taken apart block by block. */
	public static final TagKey<Block> NOT_FELLED = TagKey.create(Registries.BLOCK, id("not_felled"));
	/** Blocks that crop farms may plant besides what grows in stages. */
	public static final TagKey<Item> PLANTS = TagKey.create(Registries.ITEM, id("plants"));
	/** What tree farms may plant besides saplings and mushrooms. */
	public static final TagKey<Item> SAPLINGS = TagKey.create(Registries.ITEM, id("saplings"));

	/** What animal farms may feed besides what the game's own cows, sheep, chickens and pigs eat. */
	public static final TagKey<Item> ANIMAL_FOOD = TagKey.create(Registries.ITEM, id("animal_food"));

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<SiteUpgrade>> SITE_UPGRADE = COMPONENTS.registerComponentType("site_upgrade",
			b -> b.persistent(StringRepresentable.fromEnum(SiteUpgrade::values)).networkSynchronized(ByteBufCodecs.idMapper(i -> SiteUpgrade.values()[i], SiteUpgrade::ordinal)));

	public static final DeferredHolder<Block, Block> CROP_FARM = BLOCKS.register("crop_farm", () -> new WorkSiteBlock(AncientWarfareAutomation::cropFarm, wooden()));
	@SuppressWarnings("DataFlowIssue") // no data fixer for this type
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CropFarmBlockEntity>> CROP_FARM_ENTITY = BLOCK_ENTITIES.register("crop_farm", () -> BlockEntityType.Builder.of(CropFarmBlockEntity::new, CROP_FARM.get()).build(null));

	public static final DeferredHolder<Block, Block> TREE_FARM = BLOCKS.register("tree_farm", () -> new WorkSiteBlock(AncientWarfareAutomation::treeFarm, wooden()));
	@SuppressWarnings("DataFlowIssue")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TreeFarmBlockEntity>> TREE_FARM_ENTITY = BLOCK_ENTITIES.register("tree_farm", () -> BlockEntityType.Builder.of(TreeFarmBlockEntity::new, TREE_FARM.get()).build(null));
	public static final DeferredHolder<Block, Block> FRUIT_FARM = BLOCKS.register("fruit_farm", () -> new WorkSiteBlock(AncientWarfareAutomation::fruitFarm, wooden()));
	@SuppressWarnings("DataFlowIssue")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FruitFarmBlockEntity>> FRUIT_FARM_ENTITY = BLOCK_ENTITIES.register("fruit_farm", () -> BlockEntityType.Builder.of(FruitFarmBlockEntity::new, FRUIT_FARM.get()).build(null));

	public static final DeferredHolder<Block, Block> ANIMAL_FARM = BLOCKS.register("animal_farm", () -> new WorkSiteBlock(AncientWarfareAutomation::animalFarm, wooden()));
	@SuppressWarnings("DataFlowIssue")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnimalFarmBlockEntity>> ANIMAL_FARM_ENTITY = BLOCK_ENTITIES.register("animal_farm", () -> BlockEntityType.Builder.of(AnimalFarmBlockEntity::new, ANIMAL_FARM.get()).build(null));
	public static final DeferredHolder<Block, Block> FISH_FARM = BLOCKS.register("fish_farm", () -> new WorkSiteBlock(AncientWarfareAutomation::fishFarm, wooden()));
	@SuppressWarnings("DataFlowIssue")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FishFarmBlockEntity>> FISH_FARM_ENTITY = BLOCK_ENTITIES.register("fish_farm", () -> BlockEntityType.Builder.of(FishFarmBlockEntity::new, FISH_FARM.get()).build(null));

	public static final DeferredHolder<Block, Block> QUARRY = BLOCKS.register("quarry", () -> new WorkSiteBlock(AncientWarfareAutomation::quarry, wooden()));
	@SuppressWarnings("DataFlowIssue")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<QuarryBlockEntity>> QUARRY_ENTITY = BLOCK_ENTITIES.register("quarry", () -> BlockEntityType.Builder.of(QuarryBlockEntity::new, QUARRY.get()).build(null));
	private static final List<DeferredHolder<Block, Block>> SITES = List.of(CROP_FARM, TREE_FARM, FRUIT_FARM, ANIMAL_FARM, FISH_FARM, QUARRY);

	public static final DeferredHolder<Block, Block> SIMPLE_LOADER = BLOCKS.register("chunk_loader_simple", () -> new ChunkLoaderBlock(stone()));
	public static final DeferredHolder<Block, Block> DELUXE_LOADER = BLOCKS.register("chunk_loader_deluxe", () -> new ChunkLoaderBlock(stone()));
	@SuppressWarnings("DataFlowIssue")
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChunkLoaderBlockEntity>> CHUNK_LOADER_ENTITY = BLOCK_ENTITIES.register("chunk_loader", () -> BlockEntityType.Builder.of(ChunkLoaderBlockEntity::new, SIMPLE_LOADER.get(), DELUXE_LOADER.get()).build(null));
	public static final DeferredHolder<MenuType<?>, MenuType<ChunkLoaderMenu>> LOADER_MENU = MENUS.register("chunk_loader", () -> new MenuType<>(ChunkLoaderMenu::new, FeatureFlags.DEFAULT_FLAGS));

	public static final boolean CREATE = ModList.get().isLoaded("create");

	public static final DeferredHolder<Item, Item> UPGRADE = ITEMS.register("worksite_upgrade", () -> new SiteUpgradeItem(new Item.Properties()));
	public static final DeferredHolder<MenuType<?>, MenuType<WorkSiteMenu>> SITE_MENU = MENUS.register("work_site", () -> IMenuTypeExtension.create(WorkSiteMenu::new));

	static {
		for (DeferredHolder<Block, Block> site : Stream.concat(SITES.stream(), Stream.of(SIMPLE_LOADER, DELUXE_LOADER)).toList()) {
			ITEMS.register(site.getId().getPath(), () -> new BlockItem(site.get(), new Item.Properties()));
		}
		TABS.register("automation", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.ancientwarfareautomation")).icon(() -> new ItemStack(CROP_FARM.get())).displayItems((parameters, output) -> {
			SITES.forEach(site -> output.accept(site.get()));
			output.accept(SIMPLE_LOADER.get());
			output.accept(DELUXE_LOADER.get());
			Storages.show(output::accept);
			Mailboxes.show(output::accept);
			Machines.show(output::accept);
			if (CREATE) {
				CreateCompat.show(output::accept);
			}
			for (SiteUpgrade u : SiteUpgrade.values()) {
				output.accept(SiteUpgradeItem.of(u));
			}
		}).build());
	}

	private static BlockEntityType<TreeFarmBlockEntity> treeFarm() {
		return TREE_FARM_ENTITY.get();
	}

	private static BlockEntityType<FruitFarmBlockEntity> fruitFarm() {
		return FRUIT_FARM_ENTITY.get();
	}

	private static BlockEntityType<AnimalFarmBlockEntity> animalFarm() {
		return ANIMAL_FARM_ENTITY.get();
	}

	private static BlockEntityType<FishFarmBlockEntity> fishFarm() {
		return FISH_FARM_ENTITY.get();
	}

	private static BlockEntityType<QuarryBlockEntity> quarry() {
		return QUARRY_ENTITY.get();
	}

	private static BlockEntityType<CropFarmBlockEntity> cropFarm() {
		return CROP_FARM_ENTITY.get();
	}

	private static BlockBehaviour.Properties stone() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F).requiresCorrectToolForDrops().sound(SoundType.STONE);
	}

	private static BlockBehaviour.Properties wooden() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD);
	}

	public AncientWarfareAutomation(IEventBus bus, ModContainer container) {
		COMPONENTS.register(bus);
		BLOCKS.register(bus);
		BLOCK_ENTITIES.register(bus);
		ITEMS.register(bus);
		MENUS.register(bus);
		TABS.register(bus);
		Machines.register(bus);
		Storages.register(bus);
		Mailboxes.register(bus);
		if (CREATE) {
			CreateCompat.register(bus);
		}
		bus.addListener(AWAutomationNetwork::register);
		bus.addListener((RegisterTicketControllersEvent event) -> event.register(KeptChunks.CONTROLLER));
		bus.addListener((RegisterCapabilitiesEvent event) -> List.of(CROP_FARM_ENTITY, TREE_FARM_ENTITY, FRUIT_FARM_ENTITY, ANIMAL_FARM_ENTITY, FISH_FARM_ENTITY, QUARRY_ENTITY).forEach(type -> {
			event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type.get(), (site, side) -> site.through(side));
			event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, type.get(), TorqueEnergy::of);
		}));
		bus.addListener((RegisterCapabilitiesEvent event) -> event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, AWCoreRegistries.RESEARCH_STATION_BE.get(), TorqueEnergy::of));
		NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(new Farming(event.getConditionContext())));
		NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, AnimalFarmBlockEntity::drops);
		NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> Farming.clear());
		container.registerConfig(ModConfig.Type.SERVER, AWAutomationConfig.SERVER, "ancientwarfare-automation-server.toml");
		container.registerConfig(ModConfig.Type.CLIENT, AWAutomationConfig.CLIENT, "ancientwarfare-automation-client.toml");
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
