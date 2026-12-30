package net.shadowmage.ancientwarfare.structure.conquest;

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

	private final List<Entry> entries = new ArrayList<>();

	public static StructureRecords of(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(new Factory<>(StructureRecords::new, StructureRecords::read), FILE);
	}

	private static StructureRecords read(CompoundTag tag, HolderLookup.Provider registries) {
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
				records.entries.add(entry);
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
			list.add(e);
		}
		tag.put("structures", list);
		return tag;
	}

	public List<Entry> entries() {
		return Collections.unmodifiableList(entries);
	}

	/** To be called when the building stands. */
	public Entry add(ServerLevel level, ResourceLocation building, BoundingBox box, String faction) {
		Entry entry = new Entry(building, box, faction);
		entries.add(entry);
		entry.survey(level, true);
		setDirty();
		return entry;
	}

	public void remove(Entry entry) {
		entries.remove(entry);
		setDirty();
	}

	/** The smallest building around a position, so a tower inside a town wins over the town. */
	@Nullable
	public Entry at(BlockPos pos) {
		Entry best = null;
		for (Entry e : entries) {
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
