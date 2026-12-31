package net.shadowmage.ancientwarfare.structure.conquest;

import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.util.GsonHelper;
import java.util.LinkedHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.structure.block.FlagBlock;
import net.shadowmage.ancientwarfare.structure.block.FlagBlockEntity;
import net.shadowmage.ancientwarfare.structure.loot.LootContainer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Buildings this mod has placed in a dimension: where, whose, and whether someone has claimed them. */
public class StructureRecords extends SavedData {
	private static final String FILE = "ancientwarfare_structures";

	public static final class Entry {
		public final ResourceLocation building;
		public final BoundingBox box;
		public final String faction;
		@Nullable
		private UUID owner;
		private String ownerName = "";
		/** The flag that guards it, if it has one. */
		@Nullable
		private BlockPos flag;
		private final Set<BlockPos> containers = new HashSet<>();
		/** Buildings from before 3.0.0-alpha.4 are looked over when someone comes near. */
		private boolean surveyed;
		/** Whether monsters keep away; null in worlds from before alpha 13 until somebody asks. */
		@Nullable
		private Boolean quiet;
		/** Nobody defends it any more, although nobody has claimed it. */
		private boolean beaten;
		private long nextLook;

		private Entry(ResourceLocation building, BoundingBox box, String faction) {
			this.building = building;
			this.box = box;
			this.faction = faction;
		}

		@Nullable
		public UUID owner() {
			return owner;
		}

		public String ownerName() {
			return ownerName;
		}

		public boolean claimed() {
			return owner != null;
		}

		/** Whether the building still defends itself against this player. One without a flag never does. */
		public boolean keepsOut(ServerLevel level, Player player) {
			survey(level, false);
			return flag != null && !Access.mayCommand(level.getServer(), Owner.of(owner, ownerName), player);
		}

		private boolean keepsMonstersOut(ServerLevel level) {
			if (quiet == null) {
				BuildingDefinition definition = Buildings.all().get(building);
				quiet = definition != null && noMonsters(definition);
				of(level).setDirty();
			}
			if (!quiet || beaten || claimed()) {
				return false;
			}
			survey(level, false);
			if (flag == null && level.getGameTime() >= nextLook) { // with a flag it is over when somebody claims it
				nextLook = level.getGameTime() + 200;
				if (Conquest.defence(level, box).beaten()) {
					beaten = true;
					of(level).setDirty();
				}
			}
			return !beaten;
		}

		/** Whether there is nothing in it to be taken or defended. */
		public boolean plain(ServerLevel level) {
			survey(level, false);
			return flag == null && containers.isEmpty();
		}

		/** Containers that came with the building. */
		public Set<BlockPos> containers(ServerLevel level) {
			survey(level, false);
			return containers;
		}

		/** @param fresh just built, so everything in it is part of it; otherwise only what clearly holds loot */
		void survey(ServerLevel level, boolean fresh) {
			if (surveyed) {
				return;
			}
			for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
				for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
					if (!level.hasChunk(x, z)) {
						return;
					}
				}
			}
			surveyed = true;
			StructureRecords records = of(level);
			for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
				for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
					for (BlockEntity be : List.copyOf(level.getChunk(x, z).getBlockEntities().values())) {
						BlockPos pos = be.getBlockPos();
						if (records.at(pos) != this) {
							continue;
						}
						if (be instanceof FlagBlockEntity && be.getBlockState().getBlock() instanceof FlagBlock f && f.protects()) {
							flag = pos;
						} else if (be instanceof LootContainer || be instanceof Container && (fresh || be.saveWithoutMetadata(level.registryAccess()).contains("LootTable"))) {
							containers.add(pos);
						}
					}
				}
			}
			records.setDirty();
		}
	}

	private static boolean noMonsters(BuildingDefinition building) {
		return GsonHelper.getAsBoolean(building.worldgen(), "prevent_hostile_spawns", false);
	}

	private final List<Entry> entries = new ArrayList<>();
	private final Long2ObjectMap<List<Entry>> byChunk = new Long2ObjectOpenHashMap<>();

	private void put(Entry entry) {
		entries.add(entry);
		BoundingBox b = entry.box;
		ChunkPos.rangeClosed(new ChunkPos(b.minX() >> 4, b.minZ() >> 4), new ChunkPos(b.maxX() >> 4, b.maxZ() >> 4)).forEach(c -> byChunk.computeIfAbsent(c.toLong(), k -> new ArrayList<>(1)).add(entry));
	}

	private List<Entry> inChunk(int x, int z) {
		return byChunk.getOrDefault(ChunkPos.asLong(x >> 4, z >> 4), List.of());
	}

	/** Buildings no farther away than this. */
	public List<Entry> around(BlockPos pos, int blocks) {
		Set<Entry> out = new LinkedHashSet<>();
		for (int x = pos.getX() - blocks >> 4; x <= pos.getX() + blocks >> 4; x++) {
			for (int z = pos.getZ() - blocks >> 4; z <= pos.getZ() + blocks >> 4; z++) {
				byChunk.getOrDefault(ChunkPos.asLong(x, z), List.of()).stream().filter(e -> e.box.inflatedBy(blocks).isInside(pos)).forEach(out::add);
			}
		}
		return List.copyOf(out);
	}

	/** Whether a building here lets no monsters come from nowhere. */
	public boolean keepsMonstersOut(ServerLevel level, BlockPos pos) {
		return inChunk(pos.getX(), pos.getZ()).stream().anyMatch(e -> e.box.isInside(pos) && e.keepsMonstersOut(level));
	}

	public static StructureRecords of(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(new Factory<>(StructureRecords::new, StructureRecords::read), FILE);
	}

	public static StructureRecords read(CompoundTag tag, HolderLookup.Provider registries) {
		StructureRecords records = new StructureRecords();
		for (Tag t : tag.getList("structures", Tag.TAG_COMPOUND)) {
			CompoundTag e = (CompoundTag) t;
			int[] b = e.getIntArray("box");
			ResourceLocation id = ResourceLocation.tryParse(e.getString("building"));
			if (b.length == 6 && id != null) {
				Entry entry = new Entry(id, new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]), e.getString("faction"));
				if (e.hasUUID("owner")) {
					entry.owner = e.getUUID("owner");
					entry.ownerName = e.getString("ownerName");
				}
				if (e.contains("containers")) {
					entry.surveyed = true;
					for (long at : e.getLongArray("containers")) {
						entry.containers.add(BlockPos.of(at));
					}
					entry.flag = e.contains("flag") ? BlockPos.of(e.getLong("flag")) : null;
				}
				entry.quiet = e.contains("quiet") ? e.getBoolean("quiet") : null;
				entry.beaten = e.getBoolean("beaten");
				records.put(entry);
			}
		}
		return records;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		for (Entry entry : entries) {
			CompoundTag e = new CompoundTag();
			BoundingBox b = entry.box;
			e.putString("building", entry.building.toString());
			e.putIntArray("box", new int[] {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()});
			e.putString("faction", entry.faction);
			if (entry.owner != null) {
				e.putUUID("owner", entry.owner);
				e.putString("ownerName", entry.ownerName);
			}
			if (entry.surveyed) {
				e.putLongArray("containers", entry.containers.stream().mapToLong(BlockPos::asLong).sorted().toArray());
				if (entry.flag != null) {
					e.putLong("flag", entry.flag.asLong());
				}
			}
			if (entry.quiet != null) {
				e.putBoolean("quiet", entry.quiet);
			}
			if (entry.beaten) {
				e.putBoolean("beaten", true);
			}
			list.add(e);
		}
		tag.put("structures", list);
		return tag;
	}

	public List<Entry> entries() {
		return Collections.unmodifiableList(entries);
	}

	/** To be called when the building stands. */
	public Entry add(ServerLevel level, BuildingDefinition building, BoundingBox box) {
		Entry entry = new Entry(building.id(), box, building.faction());
		entry.quiet = noMonsters(building);
		put(entry);
		entry.survey(level, true);
		setDirty();
		return entry;
	}

	/** A whole town, before its first building. What is taken and defended in it are its buildings. */
	public Entry addTown(ResourceLocation type, String faction, boolean noMonsters, BoundingBox box) {
		Entry entry = new Entry(type, box, faction);
		entry.quiet = noMonsters;
		entry.surveyed = true;
		put(entry);
		setDirty();
		return entry;
	}

	public void remove(Entry entry) {
		entries.remove(entry);
		byChunk.values().forEach(l -> l.remove(entry));
		setDirty();
	}

	/** The smallest building around a position, so a tower inside a town wins over the town. */
	@Nullable
	public Entry at(BlockPos pos) {
		Entry best = null;
		for (Entry e : inChunk(pos.getX(), pos.getZ())) {
			if (e.box.isInside(pos) && (best == null || volume(e.box) < volume(best.box))) {
				best = e;
			}
		}
		return best;
	}

	/** Something is gone from this place. */
	void forget(BlockPos pos) {
		Entry entry = at(pos);
		if (entry != null && (entry.containers.remove(pos) | pos.equals(entry.flag))) {
			if (pos.equals(entry.flag)) {
				entry.flag = null;
			}
			setDirty();
		}
	}

	static long volume(BoundingBox b) {
		return (long) b.getXSpan() * b.getYSpan() * b.getZSpan();
	}

	void claim(Entry entry, UUID owner, String name) {
		entry.owner = owner;
		entry.ownerName = name;
		setDirty();
	}
}
