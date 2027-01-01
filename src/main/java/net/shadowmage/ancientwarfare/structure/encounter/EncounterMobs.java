package net.shadowmage.ancientwarfare.structure.encounter;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.Holder;
import net.shadowmage.ancientwarfare.core.item.ItemData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.structure.AncientWarfareStructure;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.encounter.Encounter.Entry;
import net.shadowmage.ancientwarfare.structure.encounter.Encounter.Gear;
import net.shadowmage.ancientwarfare.structure.encounter.Encounter.Rank;
import net.shadowmage.ancientwarfare.structure.encounter.Encounter.Reward;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;

/** Creates encounter creatures and follows them: despawning, death, boss bars. */
@EventBusSubscriber(modid = AncientWarfareStructure.MOD_ID)
public final class EncounterMobs {
	/** On every creature from a spawner: {rank, faction, post?}. */
	public static final String TAG = "aw_encounter";
	private static final Set<String> NEVER_FROM_TAG = Set.of("id", "UUID", "person", "Pos", "Motion", "Passengers", "Dimension", "TileX", "TileY", "TileZ", "Leash");
	/** Deaths remembered so that a spawner with a limit knows about creatures that died while it was unloaded. */
	private static final int REMEMBERED_DEATHS = 4096;
	private static final Set<UUID> DEAD = new LinkedHashSet<>();
	private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
	private static BiPredicate<ServerPlayer, String> hostility = (player, faction) -> true;

	record Outcome(@Nullable Entity entity, boolean unavailable, boolean removed) {}

	/** A creature that belongs to a faction. It joins before the recorded settings are laid over it. */
	public interface Member {
		void join(String faction);
	}

	private EncounterMobs() {}

	/** The NPC module answers this once factions exist. */
	public static void setHostility(BiPredicate<ServerPlayer, String> test) {
		hostility = test;
	}

	static boolean hostile(ServerPlayer player, String faction) {
		return hostility.test(player, faction);
	}

	static boolean died(ServerLevel level, UUID id) {
		return DEAD.contains(id);
	}

	public static void clear() {
		DEAD.clear();
		BARS.values().forEach(ServerBossEvent::removeAllPlayers);
		BARS.clear();
	}

	static Outcome spawn(ServerLevel level, AdvancedSpawnerBlockEntity spawner, Encounter encounter, Entry entry, int players) {
		BlockPos pos = spawner.getBlockPos();
		ReplacementContext context = ReplacementContext.of(level, pos, null, "", entry.faction(), 0);
		Replacements.Resolution r = Replacements.resolve(ReplacementType.ENTITY, entry.entity(), Map.of(), context, pos);
		if (r.status() == Replacements.Status.REMOVED) {
			return new Outcome(null, false, true);
		}
		EntityType<?> type = r.empty() || AWStructureConfig.lists(AWStructureConfig.EXCLUDED_ENTITIES, r.id()) ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(r.id()).orElse(null);
		Entity entity = type == null ? null : type.create(level);
		if (entity == null) {
			return new Outcome(null, true, false);
		}
		if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL && !type.getCategory().isFriendly() && entity instanceof net.minecraft.world.entity.monster.Enemy) {
			return new Outcome(null, true, false); // it would vanish at once and use up the encounter
		}
		boolean same = r.id().equals(entry.entity());
		if (!place(level, entity, pos.above(encounter.yOffset()), encounter.spawnRange())) {
			return new Outcome(null, false, false);
		}
		boolean single = encounter.single();
		String faction = faction(r, entry.faction());
		if (entity instanceof Member member && !faction.isEmpty()) {
			member.join(faction);
		}
		if (entity instanceof Mob mob) {
			EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), single ? MobSpawnType.STRUCTURE : MobSpawnType.SPAWNER, null);
		}
		if (same) {
			apply(entity, entry.nbt());
		} else if (entry.nbt().contains("CustomName")) {
			CompoundTag name = new CompoundTag();
			name.put("CustomName", entry.nbt().get("CustomName").copy());
			apply(entity, name);
		}
		if (entity instanceof LivingEntity living) {
			equip(living, entry);
			strengthen(living, encounter, entry, players);
		}
		if (!entry.name().isEmpty()) {
			entity.setCustomName(Component.translatable(entry.name()));
		}
		Map<EquipmentSlot, ItemStack> gear = new java.util.EnumMap<>(EquipmentSlot.class);
		if (entity instanceof LivingEntity living) {
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				gear.put(slot, living.getItemBySlot(slot).copy());
			}
		}
		CompoundTag mark = new CompoundTag();
		mark.putString("rank", entry.rank().name());
		mark.putString("faction", entry.faction());
		mark.put("spawner", NbtUtils.writeBlockPos(pos));
		mark.putInt("resistance", resistance(entry.rank()));
		if (peaceful(entry)) {
			mark.putBoolean("peaceful", true);
		}
		if (!entry.spells().isEmpty()) {
			net.minecraft.nbt.ListTag spells = new net.minecraft.nbt.ListTag();
			entry.spells().forEach(s -> {
				CompoundTag t = new CompoundTag();
				t.putString("id", s.id().toString());
				t.putInt("level", s.level());
				t.putInt("cooldown", s.cooldown());
				spells.add(t);
			});
			mark.put("spells", spells);
		}
		if (entry.bossBar()) {
			mark.putBoolean("bar", true);
		}
		if (entry.rank() == Rank.BOSS && entity instanceof Mob mob) {
			mob.setPersistenceRequired();
		} else if (single && !(entity instanceof Member)) { // faction NPCs never despawn
			mark.put("post", spawner.asGuardPost(level.registryAccess()));
			mark.putBoolean("transparent", spawner.getBlockState().getValue(AdvancedSpawnerBlock.TRANSPARENT));
		}
		entity.getPersistentData().put(TAG, mark);
		if (!level.addFreshEntity(entity)) {
			return new Outcome(null, false, false);
		}
		if (entity instanceof LivingEntity living && (!entry.equipment().isEmpty() || same && entry.nbt().contains("HandItems"))) {
			equip(living, entry); // some mods hand out weapons of their own when a creature enters the world
			gear.forEach((slot, stack) -> {
				if (!entry.equipment().containsKey(slot)) {
					living.setItemSlot(slot, stack);
				}
			});
		}
		if (entity instanceof Mob mob) {
			mob.spawnAnim();
		}
		return new Outcome(entity, false, false);
	}

	/** NPCs that never fight. Everything else counts as a defender if it is an enemy or belongs to a faction. */
	static boolean peaceful(Entry entry) {
		String path = entry.entity().getPath();
		if (path.startsWith("faction.")) {
			return path.contains("civilian") || path.contains("trader") || path.contains("bard");
		}
		EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(entry.entity()).orElse(null);
		return type != null && type.getCategory().isFriendly();
	}

	/**
	 * A creature jumping out of a container.
	 *
	 * @return whether it came, or null if this creature is not available
	 */
	@Nullable
	public static Boolean trap(ServerLevel level, net.minecraft.resources.ResourceLocation id, CompoundTag nbt, BlockPos pos) {
		Replacements.Resolution r = Replacements.resolve(ReplacementType.ENTITY, id, Map.of(), ReplacementContext.of(level, pos, null, "", nbt.getString("factionName"), 0), pos);
		if (r.status() == Replacements.Status.REMOVED) {
			return false;
		}
		Entity entity = r.empty() || AWStructureConfig.lists(AWStructureConfig.EXCLUDED_ENTITIES, r.id()) ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(r.id()).map(t -> t.create(level)).orElse(null);
		if (entity == null) {
			return null;
		}
		entity.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
		String faction = faction(r, nbt.getString("factionName"));
		if (entity instanceof Member member && !faction.isEmpty()) {
			member.join(faction);
		}
		if (entity instanceof Mob mob) {
			EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.TRIGGERED, null);
		}
		if (r.id().equals(id)) {
			apply(entity, nbt);
		}
		return level.addFreshEntity(entity);
	}

	/** A rule may say whom the one who stands in belongs to. */
	private static String faction(Replacements.Resolution r, String recorded) {
		return r.option() == null || r.option().faction().isEmpty() ? recorded : r.option().faction();
	}

	private static int resistance(Rank rank) {
		return switch (rank) {
			case BOSS -> AWStructureConfig.BOSS_RESISTANCE.get();
			case ELITE -> AWStructureConfig.ELITE_RESISTANCE.get();
			case NORMAL -> AWStructureConfig.NORMAL_RESISTANCE.get();
		};
	}

	/** The old search: random columns, lowest free spot first. Range 0 means exactly here, free or not. */
	private static boolean place(ServerLevel level, Entity entity, BlockPos at, int range) {
		for (int tries = 0; tries < range + 5; tries++) {
			int x = at.getX() + (range == 0 ? 0 : level.random.nextInt(range * 2 + 1) - range);
			int z = at.getZ() + (range == 0 ? 0 : level.random.nextInt(range * 2 + 1) - range);
			for (int y = at.getY() - range; y <= at.getY() + range; y++) {
				entity.moveTo(x + 0.5D, y, z + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
				if (range == 0 || level.noCollision(entity) && level.isUnobstructed(entity)) {
					return true;
				}
			}
		}
		return false;
	}

	/** Lays the recorded data over the creature's own, key by key, as 1.12.2 did. */
	private static void apply(Entity entity, CompoundTag custom) {
		if (custom.isEmpty()) {
			return;
		}
		CompoundTag data = entity.saveWithoutId(new CompoundTag());
		boolean usualGear = entity instanceof Member && !custom.getBoolean("hasCustomEquipment"); // then what it carried when it was recorded means nothing
		for (String key : custom.getAllKeys()) {
			if (!NEVER_FROM_TAG.contains(key) && !(usualGear && (key.endsWith("Items") || key.endsWith("DropChances")))) {
				data.put(key, custom.get(key).copy());
			}
		}
		UUID id = entity.getUUID();
		entity.load(data);
		entity.setUUID(id);
	}

	private static void equip(LivingEntity living, Entry entry) {
		for (Map.Entry<EquipmentSlot, Gear> e : entry.equipment().entrySet()) {
			Replacements.Resolution r = Replacements.resolve(ReplacementType.ITEM, e.getValue().item(), ReplacementContext.NONE);
			if (r.empty()) {
				continue;
			}
			ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(r.id()));
			if (e.getValue().components() != null && r.id().equals(e.getValue().item())) {
				ItemData.apply(stack, e.getValue().components(), living.registryAccess());
			}
			living.setItemSlot(e.getKey(), stack);
			if (living instanceof Mob mob) {
				mob.setDropChance(e.getKey(), e.getValue().dropChance());
			}
		}
	}

	private static void strengthen(LivingEntity living, Encounter encounter, Entry entry, int players) {
		entry.attributes().forEach((id, value) -> {
			Holder<Attribute> attribute = BuiltInRegistries.ATTRIBUTE.getHolder(id).orElse(null);
			AttributeInstance instance = attribute == null ? null : living.getAttribute(attribute);
			if (instance != null) {
				instance.setBaseValue(value);
			}
		});
		int more = players - 1;
		String difficulty = living.level().getDifficulty().getKey();
		double health = (1.0D + more * (encounter.scaling().healthPerPlayer() + AWStructureConfig.HEALTH_PER_PLAYER.get())) * AWStructureConfig.healthFactor(difficulty);
		double damage = (1.0D + more * encounter.scaling().damagePerPlayer()) * AWStructureConfig.damageFactor(difficulty);
		scale(living, Attributes.MAX_HEALTH, health);
		scale(living, Attributes.ATTACK_DAMAGE, damage);
		if (health != 1.0D || entry.attributes().containsKey(ResourceLocation.parse("generic.max_health"))) {
			living.setHealth(living.getMaxHealth());
		}
	}

	private static void scale(LivingEntity living, Holder<Attribute> attribute, double factor) {
		AttributeInstance instance = factor == 1.0D ? null : living.getAttribute(attribute);
		if (instance != null) {
			instance.setBaseValue(instance.getBaseValue() * factor);
		}
	}

	/** Old spawners gave their experience only when broken, so {@code finished} is true just for encounter files. */
	static void reward(ServerLevel level, BlockPos pos, Reward reward, boolean finished) {
		if (!finished) {
			return;
		}
		if (reward.experience() > 0) {
			ExperienceOrb.award(level, pos.getCenter(), reward.experience());
		}
		if (reward.lootTable() != null) {
			LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, pos.getCenter()).create(LootContextParamSets.CHEST);
			level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, reward.lootTable())).getRandomItems(params)
					.forEach(s -> Containers.dropItemStack(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, s));
		}
	}

	public static CompoundTag mark(Entity entity) {
		return entity.getPersistentData().getCompound(TAG);
	}

	/** Takes a creature away without bringing its spawner back. */
	public static void remove(Entity entity) {
		entity.getPersistentData().remove(TAG);
		entity.discard();
	}

	@SubscribeEvent
	public static void joined(EntityJoinLevelEvent event) {
		CompoundTag mark = event.getLevel().isClientSide() ? new CompoundTag() : mark(event.getEntity());
		if (mark.getBoolean("bar") && event.getEntity() instanceof LivingEntity living) {
			BARS.computeIfAbsent(living.getUUID(), id -> new ServerBossEvent(living.getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS));
		}
		if (!mark.getList("spells", net.minecraft.nbt.Tag.TAG_COMPOUND).isEmpty() && event.getEntity() instanceof Mob mob) {
			SpellCasting.equip(mob, mark.getList("spells", net.minecraft.nbt.Tag.TAG_COMPOUND));
		}
	}

	/** A guard that despawned because everyone left gets its post back. Death, unloading and commands do not count. */
	@SubscribeEvent
	public static void left(EntityLeaveLevelEvent event) {
		if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof LivingEntity living)) {
			return;
		}
		ServerBossEvent bar = BARS.remove(living.getUUID());
		if (bar != null) {
			bar.removeAllPlayers();
		}
		CompoundTag mark = mark(living);
		if (!mark.contains("post") || living.getRemovalReason() != Entity.RemovalReason.DISCARDED || !living.isAlive() && living.getHealth() <= 0.0F || living.getHealth() <= 0.0F
				|| !(living instanceof Mob mob) || mob.getNoActionTime() < 600 || mob.requiresCustomPersistence() || mob.isPersistenceRequired()) {
			return;
		}
		BlockPos pos = NbtUtils.readBlockPos(mark, "spawner").orElse(living.blockPosition());
		level.getServer().execute(() -> {
			if (level.isLoaded(pos) && level.getBlockState(pos).canBeReplaced()) {
				BlockState state = AWStructureRegistries.ADVANCED_SPAWNER.get().defaultBlockState().setValue(AdvancedSpawnerBlock.TRANSPARENT, mark.getBoolean("transparent"));
				level.setBlock(pos, state, Block.UPDATE_ALL);
				if (level.getBlockEntity(pos) instanceof AdvancedSpawnerBlockEntity spawner) {
					spawner.loadCustomOnly(mark.getCompound("post"), level.registryAccess());
					spawner.setChanged();
					SpawnerScheduler.add(level, spawner);
				}
			}
		});
	}

	@SubscribeEvent
	public static void died(LivingDeathEvent event) {
		if (!event.getEntity().level().isClientSide && event.getEntity().getPersistentData().contains(TAG)) {
			DEAD.add(event.getEntity().getUUID());
			if (DEAD.size() > REMEMBERED_DEATHS) {
				DEAD.remove(DEAD.iterator().next());
			}
		}
	}

	public static void tickBars(ServerLevel level) {
		BARS.forEach((id, bar) -> {
			if (level.getEntity(id) instanceof LivingEntity boss) {
				bar.setName(boss.getDisplayName());
				bar.setProgress(Math.max(0.0F, Math.min(1.0F, boss.getHealth() / boss.getMaxHealth())));
				for (ServerPlayer player : level.players()) {
					if (player.distanceToSqr(boss) < 48 * 48) {
						bar.addPlayer(player);
					} else {
						bar.removePlayer(player);
					}
				}
			}
		});
	}
}
