package net.shadowmage.ancientwarfare.structure.conquest;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
	}

	private final List<Entry> entries = new ArrayList<>();

	public static StructureRecords of(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(StructureRecords::read, StructureRecords::new, FILE);
	}

	private static StructureRecords read(CompoundTag tag) {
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
				records.entries.add(entry);
			}
		}
		return records;
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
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
			list.add(e);
		}
		tag.put("structures", list);
		return tag;
	}

	public List<Entry> entries() {
		return Collections.unmodifiableList(entries);
	}

	public Entry add(ResourceLocation building, BoundingBox box, String faction) {
		Entry entry = new Entry(building, box, faction);
		entries.add(entry);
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

	private static long volume(BoundingBox b) {
		return (long) b.getXSpan() * b.getYSpan() * b.getZSpan();
	}

	void claim(Entry entry, UUID owner, String name) {
		entry.owner = owner;
		entry.ownerName = name;
		setDirty();
	}
}
