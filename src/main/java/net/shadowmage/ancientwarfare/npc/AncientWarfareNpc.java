package net.shadowmage.ancientwarfare.npc;

import net.shadowmage.ancientwarfare.npc.item.InstrumentItem;
import net.minecraft.sounds.SoundEvents;
import net.shadowmage.ancientwarfare.npc.menu.OrderMenu;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.shadowmage.ancientwarfare.npc.item.NpcComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import com.mojang.serialization.MapCodec;
import net.shadowmage.ancientwarfare.npc.trade.MoneyInLoot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.shadowmage.ancientwarfare.npc.config.AWNpcClientConfig;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.Npc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.faction.Standings;
import net.shadowmage.ancientwarfare.npc.item.ClubItem;
import net.shadowmage.ancientwarfare.npc.item.CoinItem;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.npc.item.LongWeaponItem;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;
import net.shadowmage.ancientwarfare.npc.item.OrderItem;
import net.shadowmage.ancientwarfare.npc.menu.NpcMenu;
import net.shadowmage.ancientwarfare.npc.network.AWNpcNetwork;
import net.shadowmage.ancientwarfare.npc.town.TownHallBlock;
import net.shadowmage.ancientwarfare.npc.town.TownHallBlockEntity;
import net.shadowmage.ancientwarfare.npc.town.TownHallMenu;
import net.shadowmage.ancientwarfare.npc.trade.TradeMenu;
import net.shadowmage.ancientwarfare.structure.encounter.EncounterMobs;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** The people of the factions, their weapons and their money. Ids as in 1.12.2. */
@Mod(AncientWarfareNpc.MOD_ID)
public class AncientWarfareNpc {
	public static final String MOD_ID = "ancientwarfarenpc";
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, MOD_ID);
	private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, MOD_ID);
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, MOD_ID);
	private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, MOD_ID);
	private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, MOD_ID);
	private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, MOD_ID);
	private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS = DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MOD_ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
	/** Each has the sounds &lt;name&gt;_attack, _hurt and _death, as far as they exist. */
	private static final List<String> VOICES = List.of("barbarian", "brigand", "coven_dryad", "coven_familiar", "coven_puppet", "coven_satyr", "coven_scarecrow", "coven_witch", "ent", "gargoyle", "giant", "gnome",
			"gremlin", "hobbit", "human", "human_female", "ishtari_anubite", "ishtari_mummy", "ishtari_pharoah", "klown", "kobold", "lizardman", "malice", "monster", "norska", "orc", "orc_uruk", "pirate", "vampire",
			"vampire_boss", "vampire_bride", "zombie");

	/** What 1.12.2 has no recording of. Barbarians die with the human voice there; the other two hit without a voice. */
	private static final java.util.Set<String> NOT_RECORDED = java.util.Set.of("barbarian_death", "coven_dryad_attack", "coven_satyr_attack");

	public static final Map<NpcRole, DeferredHolder<EntityType<?>, EntityType<FactionNpc>>> PEOPLE = new EnumMap<>(NpcRole.class);
	public static final Map<HiredKind, DeferredHolder<EntityType<?>, EntityType<HiredNpc>>> HIRED = new EnumMap<>(HiredKind.class);
	public static final DeferredHolder<Item, Item> CONTRACT = ITEMS.register("npc_spawner", () -> new NpcContractItem(new Item.Properties().stacksTo(16)));
	public static final DeferredHolder<Item, Item> COMBAT_ORDER = ITEMS.register("combat_order", () -> new OrderItem(OrderItem.Kind.PATROL, new Item.Properties()));
	public static final DeferredHolder<Item, Item> UPKEEP_ORDER = ITEMS.register("upkeep_order", () -> new OrderItem(OrderItem.Kind.UPKEEP, new Item.Properties()));
	public static final DeferredHolder<Item, Item> ROUTING_ORDER = ITEMS.register("routing_order", () -> new OrderItem(OrderItem.Kind.ROUTE, new Item.Properties()));
	public static final DeferredHolder<Item, Item> TRADE_ORDER = ITEMS.register("trade_order", () -> new OrderItem(OrderItem.Kind.TRADE, new Item.Properties()));
	public static final DeferredHolder<Item, Item> WORK_ORDER = ITEMS.register("work_order", () -> new OrderItem(OrderItem.Kind.WORK, new Item.Properties()));
	/** One item with damage values in 1.12.2. */
	public static final Map<String, DeferredHolder<Item, Item>> INSTRUMENTS = new java.util.LinkedHashMap<>();
	public static final DeferredHolder<Block, Block> TOWN_HALL = BLOCKS.register("town_hall", () -> new TownHallBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F, 6.0F).sound(SoundType.WOOD).noOcclusion()));
	@SuppressWarnings("DataFlowIssue") // no data fixer for this type
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TownHallBlockEntity>> TOWN_HALL_ENTITY = BLOCK_ENTITIES.register("town_hall", () -> BlockEntityType.Builder.of(TownHallBlockEntity::new, TOWN_HALL.get()).build(null));
	public static final DeferredHolder<Item, Item> FOOD_BUNDLE = ITEMS.register("food_bundle", () -> new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(15).saturationModifier(1.0F).build())));
	public static final DeferredHolder<Item, Item> COIN = ITEMS.register("coin", () -> new CoinItem(new Item.Properties()));

	public static final DeferredHolder<MenuType<?>, MenuType<TradeMenu>> TRADE_MENU = MENUS.register("trade", () -> IMenuTypeExtension.create(TradeMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<NpcMenu>> NPC_MENU = MENUS.register("npc", () -> IMenuTypeExtension.create(NpcMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<OrderMenu>> ORDER_MENU = MENUS.register("order", () -> IMenuTypeExtension.create(OrderMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<TownHallMenu>> TOWN_HALL_MENU = MENUS.register("town_hall", () -> IMenuTypeExtension.create(TownHallMenu::new));

	static {
		for (NpcRole role : NpcRole.values()) {
			String id = "faction." + role.key();
			DeferredHolder<EntityType<?>, EntityType<FactionNpc>> type = ENTITIES.register(id, () -> EntityType.Builder.<FactionNpc>of((t, level) -> new FactionNpc(t, level, role), MobCategory.MISC)
					.sized(0.6F, 1.8F).clientTrackingRange(8).build(id));
			PEOPLE.put(role, type);
			ITEMS.register(id.replace('.', '_') + "_spawn_egg", () -> new DeferredSpawnEggItem(type, 0x8F7A5A, 0x3A4E7A + role.ordinal() * 0x101008, new Item.Properties()));
		}
		for (HiredKind kind : HiredKind.values()) {
			HIRED.put(kind, ENTITIES.register("aw_npc_" + kind.key(), () -> EntityType.Builder.<HiredNpc>of((t, level) -> new HiredNpc(t, level, kind), MobCategory.MISC).sized(0.6F, 1.8F).clientTrackingRange(8).build("aw_npc_" + kind.key())));
		}
		Map<String, net.minecraft.core.Holder<SoundEvent>> notes = new java.util.LinkedHashMap<>();
		notes.put("lute", SoundEvents.NOTE_BLOCK_BASS);
		notes.put("flute", SoundEvents.NOTE_BLOCK_FLUTE);
		notes.put("harp", SoundEvents.NOTE_BLOCK_HARP);
		notes.put("drum", SoundEvents.NOTE_BLOCK_BASEDRUM);
		notes.forEach((name, note) -> INSTRUMENTS.put(name, ITEMS.register("bard_instrument_" + name, () -> new InstrumentItem(note, new Item.Properties()))));
		ITEMS.addAlias(id("bard_instrument"), id("bard_instrument_lute")); // in old buildings and trades
		ITEMS.register("town_hall", () -> new BlockItem(TOWN_HALL.get(), new Item.Properties()));
		Map<String, Tier> tiers = new java.util.LinkedHashMap<>();
		tiers.put("wooden", Tiers.WOOD);
		tiers.put("stone", Tiers.STONE);
		tiers.put("iron", Tiers.IRON);
		tiers.put("golden", Tiers.GOLD);
		tiers.put("diamond", Tiers.DIAMOND);
		tiers.forEach((name, tier) -> {
			weapon(name + "_spear", tier, 2.0D, -3.0D, 4.2D);
			weapon(name + "_halberd", tier, 3.0D, -3.2D, 4.5D);
			weapon(name + "_lance", tier, 2.5D, -3.2D, 5.5D);
			weapon(name + "_cleaver", tier, 3.5D, -2.8D, 3.0D);
			ITEMS.register((name.equals("golden") ? "gold" : name) + "_command_baton", () -> new CommandBatonItem(tier, new Item.Properties()));
		});
		weapon("obsidian_spear", Tiers.DIAMOND, 2.0D, -3.0D, 4.2D);
		ITEMS.register("ice_spear", () -> new LongWeaponItem(Tiers.DIAMOND, 2.0D, -3.0D, 4.2D, target -> {
			target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50));
			target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 150));
		}, new Item.Properties()));
		ITEMS.register("giant_club", () -> new ClubItem(Tiers.DIAMOND, 3.5D, -3.6D, 4.2D, new Item.Properties()));
		weapon("macuahuitl", Tiers.IRON, 3.0D, -2.4D, 3.0D);
		weapon("sickle", Tiers.IRON, 0.0D, -2.3D, 3.0D);
		weapon("pitchfork", Tiers.IRON, 0.0D, -2.3D, 3.0D);
		weapon("scythe", Tiers.IRON, 0.0D, -2.3D, 3.0D);
		ITEMS.register("death_scythe", () -> new LongWeaponItem(Tiers.DIAMOND, 0.0D, -2.3D, 3.0D, target -> target.addEffect(new MobEffectInstance(MobEffects.WITHER, 100)), new Item.Properties()));
		Map.of("wooden_shield", 336, "stone_shield", 506, "iron_shield", 759, "gold_shield", 64, "diamond_shield", 1138, "shield_witchbane_1", 759, "shield_witchbane_2", 759, "shield_buffloka", 336,
				"shield_tribal_1", 336, "shield_tribal_2", 336).forEach(AncientWarfareNpc::shield);
		for (int i = 1; i <= 6; i++) {
			shield("shield_round_" + i, 336);
		}
		for (String voice : VOICES) {
			for (String what : List.of("attack", "hurt", "death")) {
				String name = voice + "_" + what;
				if (!NOT_RECORDED.contains(name)) {
					SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id(name)));
				}
			}
		}
		TABS.register("npcs", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.ancientwarfarenpc")).icon(() -> new ItemStack(BuiltInRegistries.ITEM.get(id("iron_halberd"))))
				.displayItems((parameters, output) -> items().sorted(java.util.Comparator.comparing(i -> !(i instanceof SwordItem))).forEach(i -> {
					if (i == COIN.get()) {
						Arrays.stream(CoinItem.Metal.values()).forEach(m -> output.accept(CoinItem.of(m, 1)));
					} else if (i == CONTRACT.get()) {
						Arrays.stream(HiredKind.values()).forEach(k -> output.accept(NpcContractItem.of(k)));
					} else {
						output.accept(i);
					}
				})).build());
	}

	/** The sound a voice makes when it does something ("attack", "hurt", "death"), or `otherwise`. */
	public static SoundEvent voice(String voice, String what, SoundEvent otherwise) {
		String name = voice.equals("barbarian") && what.equals("death") ? "human_death" : voice + "_" + what;
		SoundEvent sound = voice.isEmpty() ? null : BuiltInRegistries.SOUND_EVENT.get(id(name));
		return sound == null ? otherwise : sound;
	}

	public AncientWarfareNpc(IEventBus bus, ModContainer container) {
		NpcComponents.register(bus);
		BLOCKS.register(bus);
		BLOCK_ENTITIES.register(bus);
		ITEMS.register(bus);
		ENTITIES.register(bus);
		SOUNDS.register(bus);
		MENUS.register(bus);
		bus.addListener(AWNpcNetwork::register);
		LOOT_MODIFIERS.register("money", () -> MoneyInLoot.CODEC);
		LOOT_MODIFIERS.register(bus);
		TABS.register(bus);
		bus.addListener((RegisterCapabilitiesEvent event) -> event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TOWN_HALL_ENTITY.get(), (hall, side) -> hall.stores));
		bus.addListener((EntityAttributeCreationEvent event) -> {
			PEOPLE.values().forEach(type -> event.put(type.get(), Npc.attributes().build()));
			HIRED.forEach((kind, type) -> event.put(type.get(), Npc.attributes().add(Attributes.MAX_HEALTH, kind.health).add(Attributes.MOVEMENT_SPEED, 0.325D).add(Attributes.FOLLOW_RANGE, 48.0D).build()));
		});
		container.registerConfig(ModConfig.Type.SERVER, AWNpcConfig.SPEC, "ancientwarfare-npc-server.toml");
		container.registerConfig(ModConfig.Type.CLIENT, AWNpcClientConfig.SPEC, "ancientwarfare-npc-client.toml");
		// Whoever strikes one of them also meets those who have not come out yet.
		EncounterMobs.setHostility((player, faction) -> Standings.of(player.server).hostile(player.getUUID(), faction) || !player.level().getEntitiesOfClass(FactionNpc.class,
				player.getBoundingBox().inflate(AWNpcConfig.ALARM_RANGE.get()), npc -> npc.isAlive() && npc.faction().equals(faction) && npc.hunts(player)).isEmpty());
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	public static Stream<Item> items() {
		return ITEMS.getEntries().stream().map(DeferredHolder::get);
	}

	private static void weapon(String name, Tier tier, double damage, double speed, double reach) {
		ITEMS.register(name, () -> new LongWeaponItem(tier, damage, speed, reach, null, new Item.Properties()));
	}

	private static void shield(String name, int durability) {
		ITEMS.register(name, () -> new ShieldItem(new Item.Properties().durability(durability)) {
			@Override
			public String getDescriptionId(ItemStack stack) {
				return getDescriptionId(); // the vanilla shield looks for a banner colour here
			}
		});
	}
}
