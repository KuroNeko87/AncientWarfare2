package net.shadowmage.ancientwarfare.structure.encounter;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.encounter.Encounter.Entry;
import net.shadowmage.ancientwarfare.structure.encounter.Encounter.Pool;
import net.shadowmage.ancientwarfare.structure.encounter.Encounter.RearmMode;
import net.shadowmage.ancientwarfare.structure.encounter.Encounter.Redstone;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Holds an encounter and how far it has come. It never ticks: {@link SpawnerScheduler} calls {@link #activate} when a player is near and
 * the time has come.
 */
public class AdvancedSpawnerBlockEntity extends BlockEntity {
	/** Retry after this long when a creature is not available, for example an NPC type this version does not have. */
	private static final int UNAVAILABLE_DELAY = 1200;
	/** People of a faction who wait for somebody this close mean to surprise him, if they are enemies. */
	private static final int AMBUSH = 8;

	/** Settings of a 1.12.2 spawner, untouched. Used when no encounter id is set. */
	private CompoundTag legacy = new CompoundTag();
	@Nullable
	private ResourceLocation encounterId;

	/** Left per entry, negative for no limit. Null until first used. */
	@Nullable
	private int[] left;
	private long nextTime = -1;
	private long rearmAt = -1;
	private boolean powered;
	private final List<UUID> alive = new ArrayList<>();

	@Nullable
	private Encounter cached;
	private int cachedGeneration = -1;

	public AdvancedSpawnerBlockEntity(BlockPos pos, BlockState state) {
		super(AWStructureRegistries.ADVANCED_SPAWNER_BE.get(), pos, state);
	}

	/** Null if the encounter file is missing; the spawner then waits. */
	@Nullable
	public Encounter encounter() {
		if (encounterId == null) {
			if (cached == null) {
				cached = Encounter.legacy(legacy);
			}
		} else if (cachedGeneration != Encounters.generation()) {
			Encounter now = Encounters.get(encounterId);
			if (cached != null && now != null && cached.entries().size() != now.entries().size()) {
				left = null; // the file was changed; counts no longer line up
			}
			cached = now;
			cachedGeneration = Encounters.generation();
		}
		return cached;
	}

	@Nullable
	public ResourceLocation encounterId() {
		return encounterId;
	}

	public CompoundTag legacySettings() {
		return legacy;
	}

	/** Starts over with new settings. */
	public void configure(@Nullable ResourceLocation id, CompoundTag settings) {
		encounterId = id;
		legacy = settings;
		cached = null;
		cachedGeneration = -1;
		reset();
		alive.clear();
		changed();
		if (level != null) {
			boolean transparent = settings.getBoolean("transparent");
			if (getBlockState().getValue(AdvancedSpawnerBlock.TRANSPARENT) != transparent) {
				level.setBlock(worldPosition, getBlockState().setValue(AdvancedSpawnerBlock.TRANSPARENT, transparent), Block.UPDATE_ALL);
			}
		}
		if (level instanceof ServerLevel server) {
			SpawnerScheduler.add(server, this);
		}
	}

	/** False for spawners of peaceful creatures only, which do not stand in the way of a claim. */
	public boolean fights() {
		Encounter e = encounter();
		return e != null && e.entries().stream().anyMatch(x -> !EncounterMobs.peaceful(x));
	}

	/** Ready to go again at once, as if it had never been used. */
	public void restart() {
		reset();
		alive.clear();
		setChanged();
	}

	public int remaining() {
		return left == null ? -1 : java.util.Arrays.stream(left).anyMatch(n -> n < 0) ? Integer.MAX_VALUE : java.util.Arrays.stream(left).sum();
	}

	/** For operators, with a link to change it. */
	public List<Component> describe() {
		List<Component> out = new ArrayList<>();
		Encounter e = encounter();
		String at = worldPosition.getX() + " " + worldPosition.getY() + " " + worldPosition.getZ();
		out.add(Component.translatable("message.ancientwarfarestructure.spawner", encounterId == null ? Component.translatable("message.ancientwarfarestructure.spawner.recorded") : Component.literal(encounterId.toString()))
				.append(" ").append(Component.translatable("message.ancientwarfarestructure.change").withStyle(st -> st.withColor(net.minecraft.ChatFormatting.AQUA).withUnderlined(true)
						.withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND, "/aw encounter set " + at + " ")))));
		if (e == null) {
			out.add(Component.translatable("message.ancientwarfarestructure.spawner.missing"));
			return out;
		}
		e.entries().stream().limit(12).forEach(x -> out.add(Component.literal("  " + x.count().min() + (x.count().max() > x.count().min() ? "-" + x.count().max() : "") + " x " + x.entity()
				+ (x.faction().isEmpty() ? "" : " (" + x.faction() + ")") + (x.total() < 0 ? "" : ", " + x.total() + " max"))));
		long now = level.getGameTime();
		out.add(rearmAt > now ? Component.translatable("message.ancientwarfarestructure.spawner.rearms", (rearmAt - now) / 20)
				: Component.translatable("message.ancientwarfarestructure.spawner.range", e.activation().playerRange(), Math.max(0, nextTime - now) / 20));
		return out;
	}

	private void reset() {
		left = null;
		nextTime = -1;
		rearmAt = -1;
	}

	private void changed() {
		setChanged();
		if (level != null && !level.isClientSide) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/** When the chunk takes it in. onLoad comes a tick later here, and until then a new building would seem undefended. */
	@Override
	public void clearRemoved() {
		super.clearRemoved();
		if (level instanceof ServerLevel server) {
			SpawnerScheduler.add(server, this);
		}
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		if (level instanceof ServerLevel server) {
			SpawnerScheduler.remove(server, this);
		}
	}

	public int range() {
		Encounter e = encounter();
		return e == null ? 0 : e.residents() ? Math.max(e.activation().playerRange(), AWStructureConfig.RESIDENTS_RANGE.get()) : e.activation().playerRange();
	}

	/** Where this player wakes it. */
	private double range(ServerPlayer player, Encounter e) {
		int own = e.activation().playerRange();
		boolean ambush = own < AMBUSH && e.entries().stream().anyMatch(entry -> EncounterMobs.hostile(player, entry.faction()));
		return ambush ? own : range();
	}

	/** Cheap check before anything is searched. */
	boolean due(long now) {
		if (rearmAt >= 0 && now < rearmAt) {
			return false;
		}
		return now >= nextTime;
	}

	/** Called on neighbour changes. A pulse spawns at once, whatever the delay says. */
	void redstone(ServerLevel level) {
		boolean now = level.hasNeighborSignal(worldPosition);
		Encounter e = encounter();
		if (e != null && e.activation().redstone() == Redstone.PULSE && now && !powered) {
			activate(level, level.getGameTime());
		}
		if (now != powered) {
			powered = now;
			setChanged();
		}
	}

	/** Runs one attempt. The next one is always scheduled, whether or not anything came. @return creatures spawned */
	public int activate(ServerLevel level, long now) {
		Encounter e = encounter();
		if (e == null) {
			nextTime = now + UNAVAILABLE_DELAY;
			return 0;
		}
		RandomSource random = level.random;
		if (rearmAt >= 0) { // the cooldown is over
			reset();
		}
		if (nextTime < 0 && e.timing().firstDelay() > e.timing().delay().min()) {
			nextTime = now + e.timing().firstDelay();
			return 0;
		}
		nextTime = now + e.timing().delay().roll(random);
		if (left == null) {
			left = e.entries().stream().mapToInt(Entry::total).toArray();
		}
		if (exhausted()) {
			finish(level, e, now);
			return 0;
		}
		int players = players(level, e);
		if (players == 0 || crowded(level, e) || level.getMaxLocalRawBrightness(worldPosition) > e.activation().maxLight()
				|| e.activation().redstone() == Redstone.WHILE_POWERED && !level.hasNeighborSignal(worldPosition)) {
			return 0;
		}
		Wave wave = new Wave(level, e, players, random);
		int spawned = wave.run();
		if (wave.unavailable && spawned == 0) {
			nextTime = now + UNAVAILABLE_DELAY;
		}
		if (spawned > 0) {
			setChanged();
			if (exhausted()) {
				finish(level, e, now);
			}
		}
		return spawned;
	}

	private boolean exhausted() {
		for (int n : left) {
			if (n != 0) {
				return false;
			}
		}
		return true;
	}

	/** Players that count for this encounter: near, playing for real, and not friends of the only faction in it. */
	private int players(ServerLevel level, Encounter e) {
		AABB here = new AABB(worldPosition);
		String faction = e.single() || !e.activation().ignoreFriends() ? "" : onlyFaction(e);
		int n = 0;
		for (ServerPlayer player : level.players()) {
			if (player.isAlive() && player.getBoundingBox().intersects(here.inflate(range(player, e))) && (e.activation().creativeCounts() || !player.isCreative() && !player.isSpectator())
					&& (faction.isEmpty() || EncounterMobs.hostile(player, faction)) && (!e.activation().lineOfSight() || sees(level, player))) {
				n++;
			}
		}
		return n;
	}

	private boolean sees(ServerLevel level, ServerPlayer player) {
		return level.clip(new net.minecraft.world.level.ClipContext(player.getEyePosition(), worldPosition.above().getCenter(), net.minecraft.world.level.ClipContext.Block.VISUAL,
				net.minecraft.world.level.ClipContext.Fluid.NONE, player)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
	}

	public String onlyFaction(Encounter e) {
		List<String> names = e.entries().stream().map(Entry::faction).distinct().toList();
		return names.size() == 1 ? names.get(0) : "";
	}

	private boolean crowded(ServerLevel level, Encounter e) {
		if (e.limits().alive() > 0 && countAlive(level) >= e.limits().alive()) {
			return true;
		}
		return e.limits().nearby() > 0 && level.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(e.limits().nearbyRange())).size() >= e.limits().nearby();
	}

	/** A creature in an unloaded chunk still counts, or players could fill the area by walking away and back. */
	private int countAlive(ServerLevel level) {
		for (Iterator<UUID> it = alive.iterator(); it.hasNext(); ) {
			UUID id = it.next();
			Entity entity = level.getEntity(id);
			if (entity != null && !entity.isAlive() || entity == null && EncounterMobs.died(level, id)) {
				it.remove();
				setChanged();
			}
		}
		return alive.size();
	}

	private void finish(ServerLevel level, Encounter e, long now) {
		RearmMode mode = e.rearm().mode();
		int cooldown = e.rearm().cooldown();
		if (encounterId == null && AWStructureConfig.LEGACY_REARM.get() > 0 && !e.single()) {
			mode = RearmMode.COOLDOWN;
			cooldown = AWStructureConfig.LEGACY_REARM.get();
		}
		EncounterMobs.reward(level, worldPosition, e.reward(), encounterId != null);
		if (mode == RearmMode.COOLDOWN) {
			rearmAt = now + cooldown;
			setChanged();
		} else {
			level.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
	}

	private final class Wave {
		private final ServerLevel level;
		private final Encounter encounter;
		private final int players;
		private final RandomSource random;
		private boolean unavailable;

		private Wave(ServerLevel level, Encounter encounter, int players, RandomSource random) {
			this.level = level;
			this.encounter = encounter;
			this.players = players;
			this.random = random;
		}

		private int run() {
			List<Pool> usable = new ArrayList<>();
			int total = 0;
			int index = 0;
			List<Integer> starts = new ArrayList<>();
			for (Pool pool : encounter.pools()) {
				boolean any = false;
				for (int i = 0; i < pool.entries().size(); i++) {
					any |= left[index + i] != 0;
				}
				if (any && players >= pool.minPlayers() && players <= pool.maxPlayers()
						&& (pool.difficulties().isEmpty() || pool.difficulties().contains(level.getDifficulty().getKey()))) {
					usable.add(pool);
					starts.add(index);
					total += pool.weight();
				}
				index += pool.entries().size();
			}
			if (usable.isEmpty()) {
				return 0;
			}
			int roll = random.nextInt(total);
			int chosen = 0;
			while ((roll -= usable.get(chosen).weight()) >= 0) {
				chosen++;
			}
			Pool pool = usable.get(chosen);
			return encounter.budget() == null ? all(pool, starts.get(chosen)) : buy(pool, starts.get(chosen));
		}

		private int all(Pool pool, int start) {
			int spawned = 0;
			double extra = 1.0D + (players - 1) * (encounter.scaling().countPerPlayer() + AWStructureConfig.COUNT_PER_PLAYER.get());
			for (int i = 0; i < pool.entries().size(); i++) {
				Entry entry = pool.entries().get(i);
				int want = entry.roll(random);
				if (entry.total() != 1) { // a single guard or boss stays single
					want = extra == 1.0D ? want : Mth.floor(want * extra + random.nextDouble());
				}
				for (int n = 0; n < want && left[start + i] != 0 && room(); n++) {
					if (!one(entry, start + i)) {
						break;
					}
					spawned++;
				}
			}
			return spawned;
		}

		private int buy(Pool pool, int start) {
			int points = encounter.budget().points(level.getDifficulty().getKey(), players);
			int spawned = 0;
			for (int tries = 0; tries < 256 && points > 0 && room(); tries++) {
				int total = 0;
				for (int i = 0; i < pool.entries().size(); i++) {
					total += affordable(pool, start, i, points) ? pool.entries().get(i).weight() : 0;
				}
				if (total == 0) {
					break;
				}
				int roll = random.nextInt(total);
				for (int i = 0; i < pool.entries().size(); i++) {
					Entry entry = pool.entries().get(i);
					if (affordable(pool, start, i, points) && (roll -= entry.weight()) < 0) {
						if (one(entry, start + i)) {
							spawned++;
							points -= entry.cost();
						}
						break;
					}
				}
			}
			return spawned;
		}

		private boolean affordable(Pool pool, int start, int i, int points) {
			return left[start + i] != 0 && pool.entries().get(i).cost() <= points;
		}

		private boolean room() {
			return encounter.limits().alive() <= 0 || alive.size() < encounter.limits().alive();
		}

		private boolean one(Entry entry, int index) {
			EncounterMobs.Outcome outcome = EncounterMobs.spawn(level, AdvancedSpawnerBlockEntity.this, encounter, entry, players);
			if (outcome.unavailable()) {
				unavailable = true;
				return false;
			}
			if (outcome.removed()) {
				left[index] = 0; // its replacement rule leaves the place empty
				return false;
			}
			if (outcome.entity() == null) {
				return false; // no room; try again later
			}
			if (left[index] > 0) {
				left[index]--;
			}
			if (encounter.limits().alive() > 0) {
				alive.add(outcome.entity().getUUID());
			}
			return true;
		}
	}

	/** State that puts this spawner back exactly as it is before its only creature came. */
	CompoundTag asGuardPost(HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		saveSettings(tag);
		return tag;
	}

	private void saveSettings(CompoundTag tag) {
		if (encounterId != null) {
			tag.putString("encounter", encounterId.toString());
		}
		if (!legacy.isEmpty()) {
			tag.put("spawnerSettings", legacy.copy());
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		saveSettings(tag);
		if (left != null) {
			tag.putIntArray("left", left);
		}
		tag.putLong("nextTime", nextTime);
		if (rearmAt >= 0) {
			tag.putLong("rearmAt", rearmAt);
		}
		tag.putBoolean("powered", powered);
		if (!alive.isEmpty()) {
			ListTag list = new ListTag();
			alive.forEach(id -> list.add(NbtUtils.createUUID(id)));
			tag.put("alive", list);
		}
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		legacy = tag.getCompound("spawnerSettings").copy();
		encounterId = tag.contains("encounter") ? ResourceLocation.tryParse(tag.getString("encounter")) : null;
		cached = null;
		cachedGeneration = -1;
		left = tag.contains("left", Tag.TAG_INT_ARRAY) ? tag.getIntArray("left") : null;
		nextTime = tag.contains("nextTime") ? tag.getLong("nextTime") : -1;
		rearmAt = tag.contains("rearmAt") ? tag.getLong("rearmAt") : -1;
		powered = tag.getBoolean("powered");
		alive.clear();
		tag.getList("alive", Tag.TAG_INT_ARRAY).forEach(t -> alive.add(NbtUtils.loadUUID(t)));
		Encounter e = encounterId == null ? encounter() : null;
		if (left != null && e != null && left.length != e.entries().size()) {
			AncientWarfareCore.LOG.warn("Spawner at {} had counts that do not fit its settings; starting over", worldPosition.toShortString());
			left = null;
		}
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		saveSettings(tag);
		return tag;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
