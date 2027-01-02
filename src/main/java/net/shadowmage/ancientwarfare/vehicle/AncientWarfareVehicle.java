package net.shadowmage.ancientwarfare.vehicle;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.shadowmage.ancientwarfare.npc.entity.Npc;
import net.shadowmage.ancientwarfare.vehicle.config.AWVehicleConfig;
import net.shadowmage.ancientwarfare.vehicle.data.DataFolder;
import net.shadowmage.ancientwarfare.vehicle.data.VehicleData;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.entity.Missile;
import net.shadowmage.ancientwarfare.vehicle.entity.SiegeDuty;
import net.shadowmage.ancientwarfare.vehicle.entity.Vehicle;
import net.shadowmage.ancientwarfare.vehicle.item.PartItem;
import net.shadowmage.ancientwarfare.vehicle.item.VehicleItem;
import net.shadowmage.ancientwarfare.vehicle.menu.VehicleMenu;
import net.shadowmage.ancientwarfare.vehicle.network.AWVehicleNetwork;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Siege engines, carts and boats. Ids as in 1.12.2. */
@Mod(AncientWarfareVehicle.MOD_ID)
public class AncientWarfareVehicle {
	public static final String MOD_ID = "ancientwarfarevehicle";
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, MOD_ID);
	private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, MOD_ID);
	private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, MOD_ID);
	private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, MOD_ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
	private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);

	/** What vehicles roll flat, besides flowers and crops. */
	public static final TagKey<Block> TRAMPLED = TagKey.create(Registries.BLOCK, id("trampled"));

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<VehicleData>> DATA = COMPONENTS.registerComponentType("vehicle", b -> b.persistent(VehicleData.CODEC).networkSynchronized(VehicleData.STREAM_CODEC));

	public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> VEHICLE = ENTITIES.register("vehicle", () -> EntityType.Builder.<Vehicle>of(Vehicle::new, MobCategory.MISC).sized(2.0F, 2.0F)
			.clientTrackingRange(8).updateInterval(1).setShouldReceiveVelocityUpdates(false).build("vehicle"));
	public static final DeferredHolder<EntityType<?>, EntityType<Missile>> MISSILE = ENTITIES.register("missile", () -> EntityType.Builder.<Missile>of(Missile::new, MobCategory.MISC).sized(0.4F, 0.4F)
			.clientTrackingRange(8).updateInterval(20).build("missile"));
	public static final ResourceKey<DamageType> SHOT = ResourceKey.create(Registries.DAMAGE_TYPE, id("missile"));
	public static final ResourceKey<DamageType> BURNING = ResourceKey.create(Registries.DAMAGE_TYPE, id("burning_missile"));
	public static final ResourceKey<DamageType> EXPLODING = ResourceKey.create(Registries.DAMAGE_TYPE, id("explosive_missile"));
	public static final ResourceKey<DamageType> BATTERING = ResourceKey.create(Registries.DAMAGE_TYPE, id("battering_ram"));
	public static final DeferredHolder<MenuType<?>, MenuType<VehicleMenu>> VEHICLE_MENU = MENUS.register("vehicle", () -> IMenuTypeExtension.create(VehicleMenu::new));

	public static final DeferredHolder<Item, Item> SPAWNER = ITEMS.register("spawner", () -> new VehicleItem(new Item.Properties().stacksTo(1)));
	private static final List<DeferredHolder<Item, Item>> PARTS = new ArrayList<>();

	static {
		for (String part : List.of("rough_wood", "treated_wood", "ironshod_wood", "iron_core_wood", "rough_iron", "fine_iron", "tempered_iron", "minor_alloy", "major_alloy", "mobility_unit", "turret_components", "torsion_unit", "counter_weight_unit",
				"powder_case", "equipment_bay", "flame_charge", "explosive_charge", "rocket_charge", "cluster_charge", "napalm_charge", "clay_casing", "iron_casing")) {
			part(part);
		}
		for (String upgrade : List.of("aim", "pitch_down", "pitch_up", "pitch_extension", "power", "reload", "speed")) {
			part("vehicle_upgrade_" + (upgrade.equals("pitch_extension") ? "turret_pitch" : upgrade));
		}
		for (String armor : List.of("stone", "obsidian", "iron")) {
			part("armor_" + armor);
		}
		for (String shot : List.of("stone", "flame", "pebble", "cluster", "explosive", "napalm")) {
			for (int weight : new int[] {10, 15, 30, 45}) {
				part("ammo_" + shot + "_shot_" + weight);
				if (shot.equals("explosive")) {
					part("ammo_explosive_shot_" + weight + "_big");
				}
			}
		}
		for (String shot : List.of("iron", "canister", "grape")) {
			for (int weight : new int[] {5, 10, 15, 25}) {
				part("ammo_" + shot + "_shot_" + weight);
			}
		}
		for (String other : List.of("arrow", "ballista_bolt", "ballista_bolt_flame", "ballista_bolt_explosive", "ballista_bolt_iron", "hwacha_rocket", "hwacha_rocket_flame", "hwacha_rocket_explosive", "hwacha_rocket_airburst", "ball_shot", "iron_ball_shot")) {
			part("ammo_" + other);
		}
		for (String sound : List.of("ballista_bolt_hit_entity", "ballista_bolt_hit_ground", "ballista_launch", "ballista_reload", "battering_ram_hit_iron", "battering_ram_hit_stone", "battering_ram_hit_wood", "battering_ram_launch", "catapult_launch",
				"catapult_reload", "giant_trebuchet_launch", "trebuchet_launch", "trebuchet_reload", "vehicle_moving")) {
			SOUNDS.register(sound, () -> SoundEvent.createVariableRangeEvent(id(sound)));
		}
		TABS.register("vehicles", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.ancientwarfarevehicle")).icon(() -> stack(new VehicleData(id("catapult_stand"), 1, Optional.empty()))).displayItems((parameters, output) -> {
			Vehicles.KINDS.all().forEach((id, kind) -> {
				for (int level = 0; level < kind.levels(); level++) {
					output.accept(stack(new VehicleData(id, level, Optional.empty())));
				}
			});
			PARTS.forEach(part -> output.accept(part.get()));
		}).build());
	}

	private static void part(String name) {
		PARTS.add(ITEMS.register(name, () -> new PartItem(new Item.Properties())));
	}

	public AncientWarfareVehicle(IEventBus bus, ModContainer container) {
		COMPONENTS.register(bus);
		ITEMS.register(bus);
		ENTITIES.register(bus);
		MENUS.register(bus);
		SOUNDS.register(bus);
		TABS.register(bus);
		bus.addListener(AWVehicleNetwork::register);
		Npc.SIEGE_DUTIES.add(SiegeDuty::new);
		NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> Vehicles.FOLDERS.forEach(f -> event.addListener(f.listener(event.getConditionContext()))));
		NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> event.getRelevantPlayers().forEach(AWVehicleNetwork::sendData));
		NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> Vehicles.FOLDERS.forEach(DataFolder::clear));
		container.registerConfig(ModConfig.Type.SERVER, AWVehicleConfig.SERVER, "ancientwarfare-vehicle-server.toml");
		container.registerConfig(ModConfig.Type.CLIENT, AWVehicleConfig.CLIENT, "ancientwarfare-vehicle-client.toml");
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	public static ItemStack stack(VehicleData data) {
		ItemStack stack = new ItemStack(SPAWNER.get());
		stack.set(DATA.get(), data);
		return stack;
	}

	public static SoundEvent sound(String name) {
		return BuiltInRegistries.SOUND_EVENT.getOptional(id(name)).orElseThrow();
	}

	/** One from a datapack that brings no translation is called after its file. */
	public static Component name(ResourceLocation kind) {
		return named("vehicle", kind.getNamespace(), kind.getPath(), "");
	}

	public static Component material(ResourceLocation material, int level) {
		return named("vehicle_material", material.getNamespace(), material.getPath(), "." + level);
	}

	private static Component named(String what, String namespace, String path, String more) {
		StringBuilder plain = new StringBuilder();
		for (String word : path.substring(path.lastIndexOf('/') + 1).split("_")) {
			plain.append(plain.isEmpty() ? "" : " ").append(word.isEmpty() ? "" : word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1));
		}
		return Component.translatableWithFallback(what + "." + namespace + "." + path.replace('/', '.') + more, plain + more.replace('.', ' '));
	}
}
