package net.shadowmage.ancientwarfare.automation;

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
	/** Blocks that crop farms may plant besides what grows in stages. */
	public static final TagKey<Item> PLANTS = TagKey.create(Registries.ITEM, id("plants"));

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<SiteUpgrade>> SITE_UPGRADE = COMPONENTS.registerComponentType("site_upgrade",
			b -> b.persistent(StringRepresentable.fromEnum(SiteUpgrade::values)).networkSynchronized(ByteBufCodecs.idMapper(i -> SiteUpgrade.values()[i], SiteUpgrade::ordinal)));

	public static final DeferredHolder<Block, Block> CROP_FARM = BLOCKS.register("crop_farm", () -> new WorkSiteBlock(AncientWarfareAutomation::cropFarm, wooden()));
	@SuppressWarnings("DataFlowIssue") // no data fixer for this type
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CropFarmBlockEntity>> CROP_FARM_ENTITY = BLOCK_ENTITIES.register("crop_farm", () -> BlockEntityType.Builder.of(CropFarmBlockEntity::new, CROP_FARM.get()).build(null));

	public static final DeferredHolder<Item, Item> UPGRADE = ITEMS.register("worksite_upgrade", () -> new SiteUpgradeItem(new Item.Properties()));
	public static final DeferredHolder<MenuType<?>, MenuType<WorkSiteMenu>> SITE_MENU = MENUS.register("work_site", () -> IMenuTypeExtension.create(WorkSiteMenu::new));

	static {
		ITEMS.register("crop_farm", () -> new BlockItem(CROP_FARM.get(), new Item.Properties()));
		TABS.register("automation", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.ancientwarfareautomation")).icon(() -> new ItemStack(CROP_FARM.get())).displayItems((parameters, output) -> {
			output.accept(CROP_FARM.get());
			for (SiteUpgrade u : new SiteUpgrade[] {SiteUpgrade.SIZE_MEDIUM, SiteUpgrade.SIZE_LARGE, SiteUpgrade.ENCHANTED_TOOLS_1, SiteUpgrade.ENCHANTED_TOOLS_2, SiteUpgrade.TOOL_QUALITY_1, SiteUpgrade.TOOL_QUALITY_2, SiteUpgrade.TOOL_QUALITY_3}) {
				output.accept(SiteUpgradeItem.of(u));
			}
		}).build());
	}

	private static BlockEntityType<CropFarmBlockEntity> cropFarm() {
		return CROP_FARM_ENTITY.get();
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
		bus.addListener(AWAutomationNetwork::register);
		bus.addListener((RegisterCapabilitiesEvent event) -> event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CROP_FARM_ENTITY.get(), (site, side) -> site.through(side)));
		NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(new Farming(event.getConditionContext())));
		NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> Farming.clear());
		container.registerConfig(ModConfig.Type.SERVER, AWAutomationConfig.SERVER, "ancientwarfare-automation-server.toml");
		container.registerConfig(ModConfig.Type.CLIENT, AWAutomationConfig.CLIENT, "ancientwarfare-automation-client.toml");
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
