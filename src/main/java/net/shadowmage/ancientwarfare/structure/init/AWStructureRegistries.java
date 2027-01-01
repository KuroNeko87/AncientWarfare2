package net.shadowmage.ancientwarfare.structure.init;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.shadowmage.ancientwarfare.npc.item.CoinItem;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.block.*;
import net.shadowmage.ancientwarfare.structure.block.DecorBlock.Spec;
import net.shadowmage.ancientwarfare.structure.construction.ConstructionPlanItem;
import net.shadowmage.ancientwarfare.structure.construction.ConstructionSiteBlock;
import net.shadowmage.ancientwarfare.structure.construction.ConstructionSiteBlockEntity;
import net.shadowmage.ancientwarfare.structure.construction.DraftingStationBlock;
import net.shadowmage.ancientwarfare.structure.block.SoundBlock;
import net.shadowmage.ancientwarfare.structure.block.SoundBlockEntity;
import net.shadowmage.ancientwarfare.structure.gate.GateEntity;
import net.shadowmage.ancientwarfare.structure.gate.GateItem;
import net.shadowmage.ancientwarfare.structure.gate.GateProxyBlock;
import net.shadowmage.ancientwarfare.structure.gate.GateProxyBlockEntity;
import net.shadowmage.ancientwarfare.structure.gate.GateType;
import net.shadowmage.ancientwarfare.structure.encounter.AdvancedSpawnerBlock;
import net.shadowmage.ancientwarfare.structure.encounter.AdvancedSpawnerBlockEntity;
import net.shadowmage.ancientwarfare.structure.entity.SeatEntity;
import net.shadowmage.ancientwarfare.structure.loot.*;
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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.item.StructureBuilderItem;
import net.shadowmage.ancientwarfare.structure.item.StructureScannerItem;
import net.shadowmage.ancientwarfare.structure.marker.BuildingMarkerBlock;
import net.shadowmage.ancientwarfare.structure.marker.BuildingMarkerBlockEntity;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import static net.shadowmage.ancientwarfare.structure.AncientWarfareStructure.MOD_ID;
import static net.shadowmage.ancientwarfare.structure.block.DecorProperties.*;

/** Building tools. The scanner and builder keep their 1.12.2 ids; the marker is new. */
public final class AWStructureRegistries {
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, MOD_ID);
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, MOD_ID);
	private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, MOD_ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

	private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, MOD_ID);
	private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, MOD_ID);

	public static final DeferredHolder<SoundEvent, SoundEvent> PROTECTION_FLAG_CLAIM = sound("protection_flag_claim");
	public static final DeferredHolder<SoundEvent, SoundEvent> COFFIN_OPENS = sound("coffin_opens");
	public static final DeferredHolder<SoundEvent, SoundEvent> STONE_COFFIN_OPENS = sound("stone_coffin_opens");
	public static final DeferredHolder<SoundEvent, SoundEvent> SANDSTONE_SARCOPHAGUS_OPENS = sound("sandstone_sarcophagus_opens");
	public static final DeferredHolder<SoundEvent, SoundEvent> PRISMARINE_COFFIN_OPENS = sound("prismarine_coffin_opens");
	public static final DeferredHolder<SoundEvent, SoundEvent> DEMONIC_COFFIN_OPENS = sound("demonic_coffin_opens");
	public static final DeferredHolder<SoundEvent, SoundEvent> URN_BREAK = sound("urn_break");
	public static final DeferredHolder<SoundEvent, SoundEvent> COIN_STACK_BREAK = sound("coin_stack_break");
	public static final DeferredHolder<SoundEvent, SoundEvent> COIN_STACK_INTERACT = sound("coin_stack_interact");
	public static final DeferredHolder<SoundEvent, SoundEvent> WOODEN_GATE = sound("wooden_gate");
	public static final DeferredHolder<SoundEvent, SoundEvent> WOODEN_GATE_BREAK = sound("wooden_gate_break");
	public static final DeferredHolder<SoundEvent, SoundEvent> IRON_GATE = sound("iron_gate");
	public static final DeferredHolder<SoundEvent, SoundEvent> IRON_GATE_BREAK = sound("iron_gate_break");
	private static final SoundType URN_SOUNDS = new DeferredSoundType(1.0F, 1.0F, URN_BREAK, () -> SoundEvents.STONE_STEP, () -> SoundEvents.STONE_PLACE, () -> SoundEvents.STONE_HIT, () -> SoundEvents.STONE_FALL);
	private static final SoundType COIN_SOUNDS = new DeferredSoundType(1.0F, 1.0F, COIN_STACK_BREAK, COIN_STACK_INTERACT, COIN_STACK_INTERACT, COIN_STACK_INTERACT, COIN_STACK_INTERACT);

	private static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
	private static final BooleanProperty LIT = BlockStateProperties.LIT;
	private static final IntegerProperty ROTATION = BlockStateProperties.ROTATION_16;
	private static final IntegerProperty GRAVESTONE_KIND = DecorProperties.GRAVESTONE;
	private static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	private static final ToIntFunction<BlockState> LIGHT = s -> s.getValue(BlockStateProperties.LIT) ? 15 : 0;

	public static final DeferredHolder<Block, Block> BUILDING_MARKER = BLOCKS.register("building_marker", () -> new BuildingMarkerBlock(
			BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().noCollission().lightLevel(s -> 7)));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BuildingMarkerBlockEntity>> BUILDING_MARKER_BE = BLOCK_ENTITIES.register("building_marker",
			() -> BlockEntityType.Builder.of(BuildingMarkerBlockEntity::new, BUILDING_MARKER.get()).build(null));

	public static final DeferredHolder<Item, Item> STRUCTURE_SCANNER = ITEMS.register("structure_scanner", () -> new StructureScannerItem(tool()));
	public static final DeferredHolder<Item, Item> STRUCTURE_BUILDER = ITEMS.register("structure_builder", () -> new StructureBuilderItem(tool()));
	public static final DeferredHolder<Item, Item> CONSTRUCTION_TOOL = ITEMS.register("construction_tool", () -> new net.shadowmage.ancientwarfare.structure.item.ConstructionToolItem(tool()));
	public static final DeferredHolder<Item, Item> CONSTRUCTION_TOOL_LAKES = ITEMS.register("construction_tool_lakes", () -> new net.shadowmage.ancientwarfare.structure.item.LakeToolItem(tool()));
	public static final DeferredHolder<Item, Item> BLOCK_INFO_CLICKER = ITEMS.register("block_info_clicker", () -> new net.shadowmage.ancientwarfare.structure.item.BlockInfoItem(tool()));
	public static final DeferredHolder<Item, Item> BUILDING_MARKER_ITEM = ITEMS.register("building_marker",
			() -> new GameMasterBlockItem(BUILDING_MARKER.get(), new Item.Properties().rarity(Rarity.EPIC)));

	public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("structures", () -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.ancientwarfarestructure"))
			.icon(() -> new ItemStack(STRUCTURE_SCANNER.get()))
			.withTabsBefore(AncientWarfareCore.id("core"))
			.displayItems((parameters, output) -> ITEMS.getEntries().forEach(i -> looks(i.get()).forEach(output::accept)))
			.build());

	// ---- encounters and loot

	public static final DeferredHolder<Block, Block> ADVANCED_SPAWNER = BLOCKS.register("advanced_spawner", () -> new AdvancedSpawnerBlock(
			props(MapColor.STONE, SoundType.STONE, 2.0F).noLootTable()));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AdvancedSpawnerBlockEntity>> ADVANCED_SPAWNER_BE = BLOCK_ENTITIES.register("advanced_spawner_tile",
			() -> BlockEntityType.Builder.of(AdvancedSpawnerBlockEntity::new, ADVANCED_SPAWNER.get()).build(null));
	public static final DeferredHolder<Item, Item> ADVANCED_SPAWNER_ITEM = ITEMS.register("advanced_spawner",
			() -> new GameMasterBlockItem(ADVANCED_SPAWNER.get(), new Item.Properties().rarity(Rarity.EPIC)));

	public static final DeferredHolder<Block, Block> ADVANCED_LOOT_CHEST = decor("advanced_loot_chest", () -> new AdvancedLootChestBlock(props(MapColor.WOOD, SoundType.WOOD, 2.5F)));
	public static final DeferredHolder<Block, Block> LOOT_BASKET = decor("loot_basket", () -> new LootBasketBlock(props(MapColor.COLOR_YELLOW, SoundType.GRASS, 2.0F),
			Spec.of(FACING, DOUBLE, VISIBLE).shape(s -> s.getValue(FACING).getAxis() == Direction.Axis.X ? Block.box(1, 0, 0, 15, 12, 16) : Block.box(0, 0, 1, 16, 12, 15))));
	public static final DeferredHolder<Block, Block> URN = decor("urn", () -> new LootDropBlock(props(MapColor.TERRACOTTA_ORANGE, URN_SOUNDS, 0.4F), Spec.of().box(2, 0, 2, 14, 15, 14)));
	public static final DeferredHolder<Block, Block> GRAVESTONE = decor("gravestone", () -> new LootDropBlock(props(MapColor.STONE, SoundType.STONE, 4.0F),
			Spec.of(FACING, GRAVESTONE_KIND).turning(Block.box(0, 0, 6, 16, 19, 10))));
	public static final DeferredHolder<Block, Block> WOODEN_COFFIN = decor("wooden_coffin", () -> new LootDropBlock(props(MapColor.WOOD, SoundType.WOOD, 2.0F),
			Spec.of(WOOD, COFFIN_DIRECTION, UPRIGHT, COFFIN_PART).layout(Layout.WOODEN_COFFIN).shape(DecorShapes::coffin)));
	public static final DeferredHolder<Block, Block> STONE_COFFIN = decor("stone_coffin", () -> new LootDropBlock(props(MapColor.STONE, SoundType.STONE, 2.0F),
			Spec.of(STONE, FACING, STONE_COFFIN_PART).layout(Layout.STONE_COFFIN).box(0, 0, 0, 16, 14, 16)));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AdvancedLootChestBlockEntity>> LOOT_CHEST_BE = BLOCK_ENTITIES.register("advanced_loot_chest_tile",
			() -> BlockEntityType.Builder.of(AdvancedLootChestBlockEntity::new, ADVANCED_LOOT_CHEST.get()).build(null));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LootBasketBlockEntity>> LOOT_BASKET_BE = BLOCK_ENTITIES.register("loot_basket",
			() -> BlockEntityType.Builder.of(LootBasketBlockEntity::new, LOOT_BASKET.get()).build(null));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LootDropBlockEntity>> LOOT_DROP_BE = BLOCK_ENTITIES.register("urn_tile",
			() -> BlockEntityType.Builder.of(LootDropBlockEntity::new, URN.get(), GRAVESTONE.get(), WOODEN_COFFIN.get(), STONE_COFFIN.get()).build(null));

	// ---- furniture, ids and states as in 1.12.2

	public static final DeferredHolder<Block, Block> TABLE = wood("table", Spec.of(WOOD, LEG_NORTHEAST, LEG_NORTHWEST, LEG_SOUTHEAST, LEG_SOUTHWEST).shape(DecorShapes::table));
	public static final DeferredHolder<Block, Block> CHAIR = wood("chair", Spec.of(WOOD, FACING, VISIBLE).layout(Layout.TALL).shape(DecorShapes.CHAIR).seat(0.47D));
	public static final DeferredHolder<Block, Block> BENCH = wood("bench", Spec.of(WOOD, AXIS, LEGS).shape(DecorShapes::bench).seat(0.35D));
	public static final DeferredHolder<Block, Block> STOOL = wood("stool", Spec.of(WOOD).box(3, 0, 3, 13, 9, 13).seat(0.35D));
	public static final DeferredHolder<Block, Block> SCISSOR_SEAT = wood("scissor_seat", Spec.of(FACING).turning(DecorShapes.SCISSOR_SEAT).seat(0.27D));
	public static final DeferredHolder<Block, Block> TRIBAL_STOOL = wood("tribal_stool", Spec.of(FACING).turning(Block.box(0, 0, 1, 16, 10, 15)).seat(0.4D));
	public static final DeferredHolder<Block, Block> TRIBAL_CHAIR = wood("tribal_chair", Spec.of(FACING, VISIBLE).layout(Layout.TALL).shape(DecorShapes.TRIBAL_CHAIR).seat(0.35D));
	public static final DeferredHolder<Block, Block> WOODEN_THRONE = wood("wooden_throne", Spec.of(FACING, VISIBLE).layout(Layout.TALL).shape(DecorShapes.WOODEN_THRONE).seat(0.5D));
	public static final DeferredHolder<Block, Block> GOLDEN_THRONE = decor("golden_throne", () -> new DecorBlock(props(MapColor.GOLD, SoundType.METAL, 2.0F),
			Spec.of(FACING, PART).layout(Layout.THRONE).shape(DecorShapes.GOLDEN_THRONE).seat(0.5D)));
	public static final DeferredHolder<Block, Block> GOLDEN_IDOL = decor("golden_idol", () -> new DecorBlock(props(MapColor.GOLD, SoundType.METAL, 2.0F),
			Spec.of(FACING, BOTTOM_PART).layout(Layout.IDOL).facesAway()));
	public static final DeferredHolder<Block, Block> WOODEN_POST = wood("wooden_post", Spec.of(FACING, PART, VISIBLE).layout(Layout.POST)
			.shape(DecorShapes.post(Shapes.or(Block.box(0, 0, 0, 16, 2, 16), Block.box(6, 2, 6, 10, 16, 10)), Block.box(6, 0, 6, 10, 16, 10),
					Shapes.or(Block.box(6, 0, 6, 10, 16, 10), Block.box(6, 4, 0, 10, 14, 6)))));
	public static final DeferredHolder<Block, Block> IRON_CAGE = decor("iron_cage", () -> new DecorBlock(props(MapColor.METAL, SoundType.METAL, 2.0F), Spec.of(FACING, PART, VISIBLE).layout(Layout.POST)
			.shape(DecorShapes.post(Block.box(0, 0, 0, 16, 16, 16), Shapes.block(), Shapes.or(Block.box(0, 0, 0, 16, 8, 16), Block.box(6, 10, 0, 10, 14, 16))))));
	public static final DeferredHolder<Block, Block> GIBBET = wood("gibbet", Spec.of(FACING, PART, VISIBLE).layout(Layout.POST)
			.shape(DecorShapes.post(Block.box(2, 0, 0, 14, 2, 16), Block.box(5.5, 0, 5.5, 10.5, 16, 10.5), Shapes.or(Block.box(7, 0, 7, 9, 10, 9), Block.box(6, 10, 0, 10, 14, 16)))));
	public static final DeferredHolder<Block, Block> STAKE = decor("stake", () -> new StakeBlock(props(MapColor.WOOD, SoundType.WOOD, 2.0F).lightLevel(s -> s.getValue(ON_FIRE) ? 15 : 0),
			Spec.of(FACING, PART, VISIBLE, ON_FIRE).layout(Layout.STAKE).shape(DecorShapes::stake)));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StakeBlockEntity>> STAKE_BE = BLOCK_ENTITIES.register("stake_tile", () -> BlockEntityType.Builder.of(StakeBlockEntity::new, STAKE.get()).build(null));
	public static final DeferredHolder<Block, Block> STATUE = decor("statue", () -> new StatueBlock(props(MapColor.STONE, SoundType.STONE, 2.0F), Spec.of(FACING).passable()));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StatueBlockEntity>> STATUE_BE = BLOCK_ENTITIES.register("statue_tile", () -> BlockEntityType.Builder.of(StatueBlockEntity::new, STATUE.get()).build(null));
	public static final DeferredHolder<Block, Block> STRETCHING_RACK = wood("stretching_rack", Spec.of(FACING, RACK_PART, VISIBLE).layout(Layout.RACK).box(0, 0, 0, 16, 16, 16));
	public static final DeferredHolder<Block, Block> TOTEM_BLOCK = decor("totem_part", () -> new DecorBlock(props(MapColor.WOOD, SoundType.WOOD, 2.0F),
			Spec.of(FACING, VISIBLE, TOTEM_PART).layout(Layout.TOTEM).shape(DecorShapes::totem).facesAway()));
	public static final DeferredHolder<Block, Block> FIRE_PIT = decor("fire_pit", () -> new DecorBlock(props(MapColor.STONE, SoundType.STONE, 2.0F).lightLevel(LIGHT), Spec.of(PIT, LIT).box(0, 0, 0, 16, 4, 16).passable().fire()));
	public static final DeferredHolder<Block, Block> BRAZIER_FLAME = decor("brazier_flame", () -> new DecorBlock(props(MapColor.METAL, SoundType.METAL, 2.0F).lightLevel(LIGHT), Spec.of(LIT).box(0, 0, 0, 16, 9, 16).fire()));
	public static final DeferredHolder<Block, Block> BRAZIER_EMBER = decor("brazier_ember", () -> new DecorBlock(props(MapColor.METAL, SoundType.METAL, 2.0F).lightLevel(LIGHT), Spec.of(LIT).box(0, 0, 0, 16, 14, 16).fire()));
	public static final DeferredHolder<Block, Block> ALTAR_LECTERN = wood("altar_lectern", Spec.of(FACING).turning(Block.box(0, 0, 0, 16, 9, 14)));
	public static final DeferredHolder<Block, Block> ALTAR_SUN = decor("altar_sun", () -> new DecorBlock(props(MapColor.GOLD, SoundType.METAL, 2.0F).lightLevel(s -> 12), Spec.of(FACING).turning(Block.box(1, 0, 5, 15, 16, 11))));
	public static final DeferredHolder<Block, Block> ALTAR_CANDLE = decor("altar_candle", () -> new ColoredBlock(props(MapColor.SAND, SoundType.CANDLE, 0.5F).lightLevel(s -> 12), Spec.of().box(6, 0, 6, 10, 10, 10).passable(), true));
	public static final DeferredHolder<Block, Block> ALTAR_LONG_CLOTH = decor("altar_long_cloth", () -> new ColoredBlock(props(MapColor.WOOD, SoundType.WOOD, 2.0F), Spec.of(), false));
	public static final DeferredHolder<Block, Block> ALTAR_SHORT_CLOTH = decor("altar_short_cloth", () -> new ColoredBlock(props(MapColor.WOOD, SoundType.WOOD, 2.0F), Spec.of(), false));
	public static final DeferredHolder<Block, Block> DRAFTING_STATION = decor("drafting_station", () -> new DraftingStationBlock(props(MapColor.WOOD, SoundType.WOOD, 2.0F), Spec.of(FACING)));
	/** The old names, so that worlds and guides still fit. */
	public static final DeferredHolder<Block, Block> CONSTRUCTION_SITE = BLOCKS.register("structure_builder_ticked", () -> new ConstructionSiteBlock(
			BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(2.0F).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
	public static final DeferredHolder<Item, Item> CONSTRUCTION_PLAN = ITEMS.register("structure_builder_ticked", () -> new ConstructionPlanItem(CONSTRUCTION_SITE.get(), new Item.Properties().stacksTo(1)));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ConstructionSiteBlockEntity>> CONSTRUCTION_SITE_BE = BLOCK_ENTITIES.register("structure_builder_ticked_tile",
			() -> BlockEntityType.Builder.of(ConstructionSiteBlockEntity::new, CONSTRUCTION_SITE.get()).build(null));
	public static final DeferredHolder<Block, Block> DECORATIVE_FLAG = decor("decorative_flag", () -> new FlagBlock(props(MapColor.WOOD, SoundType.WOOD, 2.0F), Spec.of(ROTATION).box(4, 0, 4, 12, 16, 12).passable(), false));
	public static final DeferredHolder<Block, Block> PROTECTION_FLAG = decor("protection_flag", () -> new FlagBlock(props(MapColor.WOOD, SoundType.WOOD, 2.0F).explosionResistance(3600000.0F).lightLevel(s -> 13),
			Spec.of(ROTATION).box(4, 0, 4, 12, 16, 12).passable(), true));
	public static final List<DeferredHolder<Block, Block>> TOTEM_CUBES = List.of("orc_totem_1", "orc_totem_2", "orc_totem_2_lit", "goblin_totem_1", "goblin_totem_2", "goblin_totem_2_lit").stream()
			.map(n -> decor(n, () -> new DecorBlock(props(MapColor.STONE, SoundType.STONE, 2.0F).lightLevel(s -> n.endsWith("lit") ? 14 : 0), Spec.of(FACING)))).toList();
	public static final Map<CoinItem.Metal, DeferredHolder<Block, Block>> COIN_STACKS = java.util.Arrays.stream(CoinItem.Metal.values()).collect(java.util.stream.Collectors.toMap(m -> m,
			m -> decor("coin_stack_" + m.getSerializedName(), () -> new CoinStackBlock(props(MapColor.GOLD, COIN_SOUNDS, 0.3F), m))));

	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ColoredBlockEntity>> COLORED_BE = BLOCK_ENTITIES.register("colored_tile",
			() -> BlockEntityType.Builder.of(ColoredBlockEntity::new, ALTAR_CANDLE.get(), ALTAR_LONG_CLOTH.get(), ALTAR_SHORT_CLOTH.get()).build(null));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FlagBlockEntity>> FLAG_BE = BLOCK_ENTITIES.register("decorative_flag_tile",
			() -> BlockEntityType.Builder.of(FlagBlockEntity::new, DECORATIVE_FLAG.get(), PROTECTION_FLAG.get()).build(null));
	public static final DeferredHolder<EntityType<?>, EntityType<SeatEntity>> SEAT = ENTITIES.register("seat",
			() -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC).sized(0.01F, 0.01F).noSave().noSummon().fireImmune().clientTrackingRange(8).build("seat"));

	// ---- gates and sounds

	public static final DeferredHolder<Block, Block> GATE_PROXY = BLOCKS.register("gate_proxy", () -> new GateProxyBlock(BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(-1.0F, 3600000.0F).noLootTable()
			.noOcclusion().isValidSpawn((s, l, p, t) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false).dynamicShape()
			.pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GateProxyBlockEntity>> GATE_PROXY_BE = BLOCK_ENTITIES.register("gate_proxy_tile", () -> BlockEntityType.Builder.of(GateProxyBlockEntity::new, GATE_PROXY.get()).build(null));
	public static final DeferredHolder<EntityType<?>, EntityType<GateEntity>> GATE = ENTITIES.register("aw_gate", () -> EntityType.Builder.<GateEntity>of(GateEntity::new, net.minecraft.world.entity.MobCategory.MISC).sized(1, 1)
			.clientTrackingRange(16).updateInterval(20).setShouldReceiveVelocityUpdates(false).fireImmune().build("aw_gate"));
	public static final Map<GateType, DeferredHolder<Item, Item>> GATE_ITEMS = java.util.Arrays.stream(GateType.values()).collect(java.util.stream.Collectors.toMap(t -> t,
			t -> ITEMS.register("gate_" + t.key(), () -> new GateItem(t, new Item.Properties().stacksTo(1)))));
	public static final DeferredHolder<Block, Block> SOUND_BLOCK = BLOCKS.register("sound_block", () -> new SoundBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(2.0F, 6.0F)));
	public static final DeferredHolder<Item, Item> SOUND_BLOCK_ITEM = ITEMS.register("sound_block", () -> new BlockItem(SOUND_BLOCK.get(), new Item.Properties()));
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SoundBlockEntity>> SOUND_BLOCK_BE = BLOCK_ENTITIES.register("sound_block_tile", () -> BlockEntityType.Builder.of(SoundBlockEntity::new, SOUND_BLOCK.get()).build(null));

	private AWStructureRegistries() {}

	private static BlockBehaviour.Properties props(MapColor color, SoundType sound, float strength) {
		return BlockBehaviour.Properties.of().mapColor(color).sound(sound).strength(strength).noOcclusion().isValidSpawn((s, l, p, t) -> false).isSuffocating((s, l, p) -> false)
				.isViewBlocking((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK);
	}

	private static DeferredHolder<Block, Block> decor(String name, Supplier<Block> block) {
		DeferredHolder<Block, Block> made = BLOCKS.register(name, block);
		ITEMS.register(name, () -> Set.of("decorative_flag", "protection_flag", "wooden_coffin", "stone_coffin").contains(name)
				? new ModelledItem(made.get(), new Item.Properties()) : new DecorItem(made.get(), new Item.Properties()));
		return made;
	}

	private static DeferredHolder<Block, Block> wood(String name, Spec spec) {
		return decor(name, () -> new DecorBlock(props(MapColor.WOOD, SoundType.WOOD, 2.0F), spec));
	}

	private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
		return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(AncientWarfareStructure.id(name)));
	}

	private static List<ItemStack> looks(Item item) {
		if (item instanceof BlockItem b && b.getBlock() instanceof FlagBlock flag) {
			return FlagBlock.FACTIONS.stream().map(f -> FlagBlock.of(flag, f)).toList();
		}
		return item instanceof DecorItem decor ? decor.looks() : List.of(new ItemStack(item));
	}

	private static Item.Properties tool() {
		return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC);
	}

	public static void register(IEventBus bus) {
		AWStructureComponents.COMPONENTS.register(bus);
		BLOCKS.register(bus);
		ITEMS.register(bus);
		BLOCK_ENTITIES.register(bus);
		ENTITIES.register(bus);
		SOUNDS.register(bus);
		TABS.register(bus);
	}
}
