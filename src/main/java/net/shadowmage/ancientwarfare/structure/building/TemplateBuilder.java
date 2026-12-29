package net.shadowmage.ancientwarfare.structure.building;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;

/** Builds, joins and splits structure NBT without touching any registry, so content from missing mods survives. */
public final class TemplateBuilder {
	private final Vec3i size;
	private final Map<CompoundTag, Integer> palette = new LinkedHashMap<>();
	/** By position, so that the same building always gives the same file. */
	private final CompoundTag[] blocks;
	private int count;
	private final ListTag entities = new ListTag();

	public TemplateBuilder(Vec3i size) {
		this.size = size;
		blocks = new CompoundTag[Math.multiplyExact(Math.multiplyExact(size.getX(), size.getY()), size.getZ())];
	}

	private int key(BlockPos pos) {
		if (pos.getX() < 0 || pos.getY() < 0 || pos.getZ() < 0 || pos.getX() >= size.getX() || pos.getY() >= size.getY() || pos.getZ() >= size.getZ()) {
			throw new IllegalArgumentException("block at " + pos.toShortString() + " is outside the size " + size.toShortString());
		}
		return (pos.getY() * size.getZ() + pos.getZ()) * size.getX() + pos.getX();
	}

	public void block(BlockPos pos, CompoundTag state, @Nullable CompoundTag nbt) {
		CompoundTag block = new CompoundTag();
		block.putInt("state", palette.computeIfAbsent(state, s -> palette.size()));
		block.put("pos", Buildings.ints(pos.getX(), pos.getY(), pos.getZ()));
		if (nbt != null && !nbt.isEmpty()) {
			block.put("nbt", nbt);
		}
		int key = key(pos);
		count += blocks[key] == null ? 1 : 0;
		blocks[key] = block;
	}

	public void entity(double x, double y, double z, CompoundTag nbt) {
		CompoundTag entity = new CompoundTag();
		ListTag pos = new ListTag();
		pos.add(DoubleTag.valueOf(x));
		pos.add(DoubleTag.valueOf(y));
		pos.add(DoubleTag.valueOf(z));
		entity.put("pos", pos);
		entity.put("blockPos", Buildings.ints((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)));
		entity.put("nbt", nbt);
		entities.add(entity);
	}

	public void add(CompoundTag raw, BlockPos at) {
		ListTag states = raw.getList("palette", Tag.TAG_COMPOUND);
		for (Tag t : raw.getList("blocks", Tag.TAG_COMPOUND)) {
			CompoundTag b = (CompoundTag) t;
			block(pos(b).offset(at), states.getCompound(b.getInt("state")), b.contains("nbt") ? b.getCompound("nbt") : null);
		}
		for (Tag t : raw.getList("entities", Tag.TAG_COMPOUND)) {
			CompoundTag e = (CompoundTag) t;
			ListTag p = e.getList("pos", Tag.TAG_DOUBLE);
			entity(p.getDouble(0) + at.getX(), p.getDouble(1) + at.getY(), p.getDouble(2) + at.getZ(), e.getCompound("nbt"));
		}
	}

	public static BlockPos pos(CompoundTag block) {
		ListTag p = block.getList("pos", Tag.TAG_INT);
		return new BlockPos(p.getInt(0), p.getInt(1), p.getInt(2));
	}

	public CompoundTag build() {
		CompoundTag out = new CompoundTag();
		out.putInt("DataVersion", SharedConstants.getCurrentVersion().getDataVersion().getVersion());
		out.put("size", Buildings.ints(size.getX(), size.getY(), size.getZ()));
		ListTag states = new ListTag();
		states.addAll(palette.keySet());
		out.put("palette", states);
		ListTag list = new ListTag();
		for (int i = 0, left = count; left > 0; i++) {
			if (blocks[i] != null) {
				list.add(blocks[i]);
				left--;
			}
		}
		out.put("blocks", list);
		out.put("entities", entities);
		return out;
	}

	/** Cuts a building into pieces no longer than {@code tile}, named x_y_z. Empty pieces are kept so that a missing file is always an error. */
	public static Map<String, CompoundTag> split(CompoundTag raw, int tile) {
		Vec3i size = Buildings.size(raw);
		Map<String, TemplateBuilder> parts = new LinkedHashMap<>();
		Map<String, BlockPos> origins = PackWriter.pieces(size, tile);
		origins.forEach((name, corner) -> parts.put(name, new TemplateBuilder(PackWriter.pieceSize(size, corner, tile))));
		ListTag states = raw.getList("palette", Tag.TAG_COMPOUND);
		for (Tag t : raw.getList("blocks", Tag.TAG_COMPOUND)) {
			CompoundTag b = (CompoundTag) t;
			BlockPos p = pos(b);
			String name = p.getX() / tile + "_" + p.getY() / tile + "_" + p.getZ() / tile;
			parts.get(name).block(p.subtract(origins.get(name)), states.getCompound(b.getInt("state")), b.contains("nbt") ? b.getCompound("nbt") : null);
		}
		for (Tag t : raw.getList("entities", Tag.TAG_COMPOUND)) {
			CompoundTag e = (CompoundTag) t;
			ListTag p = e.getList("pos", Tag.TAG_DOUBLE);
			// Paintings may hang just outside the box; they stay with the nearest piece.
			String name = pieceAt(p.getDouble(0), p.getDouble(1), p.getDouble(2), size, tile);
			BlockPos o = origins.get(name);
			parts.get(name).entity(p.getDouble(0) - o.getX(), p.getDouble(1) - o.getY(), p.getDouble(2) - o.getZ(), e.getCompound("nbt"));
		}
		Map<String, CompoundTag> out = new LinkedHashMap<>();
		parts.forEach((name, part) -> out.put(name, part.build()));
		return out;
	}

	public static String pieceAt(double x, double y, double z, Vec3i size, int tile) {
		return piece(x, size.getX(), tile) + "_" + piece(y, size.getY(), tile) + "_" + piece(z, size.getZ(), tile);
	}

	private static int piece(double at, int size, int tile) {
		return Math.max(0, Math.min(size - 1, (int) Math.floor(at))) / tile;
	}
}
