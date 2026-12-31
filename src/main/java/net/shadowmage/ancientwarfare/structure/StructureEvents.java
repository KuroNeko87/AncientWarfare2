package net.shadowmage.ancientwarfare.structure;

import net.shadowmage.ancientwarfare.structure.worldgen.BiomeBlocks;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.core.BlockPos;
import java.util.Set;
import net.shadowmage.ancientwarfare.structure.command.WorldgenCommand;
import net.shadowmage.ancientwarfare.structure.town.TownTypes;
import net.shadowmage.ancientwarfare.structure.town.Towns;
import net.shadowmage.ancientwarfare.structure.worldgen.WorldGenerator;
import net.shadowmage.ancientwarfare.structure.worldgen.TerritoryTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.shadowmage.ancientwarfare.structure.building.BuildJobs;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.command.EncounterCommand;
import net.shadowmage.ancientwarfare.structure.command.StructureCommand;
import net.shadowmage.ancientwarfare.structure.encounter.EncounterMobs;
import net.shadowmage.ancientwarfare.structure.encounter.Encounters;
import net.shadowmage.ancientwarfare.structure.encounter.SpawnerScheduler;
import net.shadowmage.ancientwarfare.structure.loot.LootPlans;

import java.util.Map;

@EventBusSubscriber(modid = AncientWarfareStructure.MOD_ID)
public final class StructureEvents {
	private static final Map<String, String> ADDED_LOOT = Map.of("chests/abandoned_mineshaft", "abandoned_mineshaft", "chests/desert_pyramid", "desert_pyramid", "chests/igloo_chest", "igloo_chest",
			"chests/jungle_temple", "jungle_temple", "chests/simple_dungeon", "simple_dungeon", "chests/stronghold_corridor", "stronghold_corridor",
			"chests/village/village_weaponsmith", "village_blacksmith");

	private static final Set<MobSpawnType> FROM_NOWHERE = Set.of(MobSpawnType.NATURAL, MobSpawnType.CHUNK_GENERATION, MobSpawnType.PATROL, MobSpawnType.REINFORCEMENT, MobSpawnType.JOCKEY);

	private StructureEvents() {}

	@SubscribeEvent
	public static void addReloadListeners(AddReloadListenerEvent event) {
		event.addListener(new Buildings(event.getConditionContext()));
		event.addListener(new Encounters(event.getConditionContext()));
		event.addListener(new TerritoryTypes(event.getConditionContext()));
		event.addListener(new TownTypes(event.getConditionContext()));
		event.addListener(new BiomeBlocks(event.getConditionContext()));
		event.addListener(new LootPlans(event.getConditionContext()));
	}

	/**
	 * Some dungeon chests of the game also hold Ancient Warfare items, as before. What is added stands in
	 * data/ancientwarfare/loot_table/chests/inject, where a datapack can empty or change it.
	 */
	@SubscribeEvent
	public static void addToVanillaLoot(LootTableLoadEvent event) {
		if (event.getName().getNamespace().equals("minecraft") && ADDED_LOOT.containsKey(event.getName().getPath())) {
			event.getTable().addPool(LootPool.lootPool().name("ancientwarfare").add(NestedLootTable.lootTableReference(
					ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("ancientwarfare", "chests/inject/" + ADDED_LOOT.get(event.getName().getPath()))))).build());
		}
	}

	@SubscribeEvent
	public static void registerCommands(RegisterCommandsEvent event) {
		StructureCommand.register(event.getDispatcher());
		EncounterCommand.register(event.getDispatcher());
		WorldgenCommand.register(event.getDispatcher());
	}

	/** Creatures of a building that was taken back while they were not loaded. */
	@SubscribeEvent
	public static void creatureLoaded(EntityJoinLevelEvent event) {
		if (!event.loadedFromDisk() && !event.getLevel().isClientSide()) {
			BuildingPlacer.arrives(event.getEntity());
		}
		if (event.loadedFromDisk() && event.getLevel() instanceof ServerLevel level && level.getServer().isSameThread() && BuildJobs.of(level).isGone(event.getEntity())) {
			event.setCanceled(true);
		}
	}

	/** Not in the building, not on its roof, until it is taken. What its own spawners make comes nevertheless. */
	@SubscribeEvent
	public static void monsterComes(FinalizeSpawnEvent event) {
		if (event.getEntity() instanceof Enemy && FROM_NOWHERE.contains(event.getSpawnType()) && event.getLevel() instanceof ServerLevel level
				&& StructureRecords.of(level).keepsMonstersOut(level, BlockPos.containing(event.getX(), event.getY(), event.getZ()))) {
			event.setSpawnCancelled(true);
		}
	}

	@SubscribeEvent
	public static void serverStopped(ServerStoppedEvent event) {
		Buildings.clear();
		BuildingPlacer.clearUndo();
		Encounters.clear();
		LootPlans.clear();
		TownTypes.clear();
		BiomeBlocks.clear();
		SpawnerScheduler.clear();
		EncounterMobs.clear();
	}

	@SubscribeEvent
	public static void levelTick(LevelTickEvent.Post event) {
		if (event.getLevel() instanceof ServerLevel level) {
			SpawnerScheduler.tick(level);
			WorldGenerator.tick(level);
			Towns.of(level).tick(level);
			BuildJobs.of(level).tick(level);
			if (level.getGameTime() % 10 == 0) {
				EncounterMobs.tickBars(level);
			}
		}
	}
}
