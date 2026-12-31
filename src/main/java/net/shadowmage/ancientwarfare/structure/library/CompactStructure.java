package net.shadowmage.ancientwarfare.structure.library;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.VarInt;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;

/**
 * A structure in about a twentieth of the space Minecraft's own format takes, for libraries of many buildings. It says the same: a number for each
 * place into a list of block states, the data of blocks that have some, and the creatures. The file is not compressed itself, because the jar or
 * zip it lies in is. Files end in .awb.
 */
public final class CompactStructure {
	private static final int MAGIC = 0x41574231; // AWB1
	private static final int MOST = 64_000_000;
	private final Vec3i size;
	private final int version;
	private final List<CompoundTag> palette;
	/** By y, z and x. 0: the file says nothing about this place; otherwise one more than the place in the palette. */
	private final short[] blocks;
	private final Map<Integer, CompoundTag> data;
	private final List<CompoundTag> entities;

	private CompactStructure(Vec3i size, int version, List<CompoundTag> palette, short[] blocks, Map<Integer, CompoundTag> data, List<CompoundTag> entities) {
		this.size = size;
		this.version = version;
		this.palette = palette;
		this.blocks = blocks;
		this.data = data;
		this.entities = entities;
	}

	public Vec3i size() {
		return size;
	}

	private static int volume(Vec3i size) throws IOException {
		long v = (long) size.getX() * size.getY() * size.getZ();
		if (size.getX() < 1 || size.getY() < 1 || size.getZ() < 1 || v > MOST) {
			throw new IOException("impossible size " + size.toShortString());
		}
		return (int) v;
	}

	private static int key(Vec3i size, int x, int y, int z) {
		return (y * size.getZ() + z) * size.getX() + x;
	}

	/** Collects the pieces of a building. */
	public static final class Writer {
		private final Vec3i size;
		private final Map<CompoundTag, Integer> palette = new LinkedHashMap<>();
		private final short[] blocks;
		private final Map<Integer, CompoundTag> data = new TreeMap<>();
		private final List<CompoundTag> entities = new ArrayList<>();

		public Writer(Vec3i size) throws IOException {
			this.size = size;
			blocks = new short[volume(size)];
		}

		/** @param raw in Minecraft's format and of its present version */
		public void add(CompoundTag raw, BlockPos at) throws IOException {
			ListTag states = raw.getList("palette", Tag.TAG_COMPOUND);
			int[] now = new int[states.size()];
			for (Tag t : raw.getList("blocks", Tag.TAG_COMPOUND)) {
				CompoundTag b = (CompoundTag) t;
				int s = b.getInt("state");
				if (now[s] == 0) {
					now[s] = palette.computeIfAbsent(states.getCompound(s), x -> palette.size() + 1);
					if (now[s] > 0xFFFF) {
						throw new IOException("more than 65535 different blocks");
					}
				}
				BlockPos p = TemplateBuilder.pos(b).offset(at);
				int key = key(size, p.getX(), p.getY(), p.getZ());
				blocks[key] = (short) now[s];
				if (b.contains("nbt")) {
					data.put(key, b.getCompound("nbt"));
				}
			}
			for (Tag t : raw.getList("entities", Tag.TAG_COMPOUND)) {
				CompoundTag e = ((CompoundTag) t).copy();
				ListTag p = e.getList("pos", Tag.TAG_DOUBLE);
				ListTag moved = new ListTag();
				for (int i = 0; i < 3; i++) {
					moved.add(net.minecraft.nbt.DoubleTag.valueOf(p.getDouble(i) + new int[] {at.getX(), at.getY(), at.getZ()}[i]));
				}
				e.put("pos", moved);
				e.remove("blockPos");
				entities.add(e);
			}
		}

		public void write(OutputStream to) throws IOException {
			DataOutputStream out = new DataOutputStream(to);
			out.writeInt(MAGIC);
			out.writeInt(SharedConstants.getCurrentVersion().getDataVersion().getVersion());
			for (int n : new int[] {size.getX(), size.getY(), size.getZ()}) {
				number(out, n);
			}
			tags(out, new ArrayList<>(palette.keySet()));
			// Rows of the same block as pairs of length and block.
			for (int i = 0; i < blocks.length;) {
				int from = i;
				while (i < blocks.length && blocks[i] == blocks[from]) {
					i++;
				}
				number(out, i - from);
				number(out, blocks[from] & 0xFFFF);
			}
			Map<CompoundTag, Integer> different = new LinkedHashMap<>(); // a hundred equal chests are written once
			data.values().forEach(d -> different.putIfAbsent(d, different.size()));
			tags(out, new ArrayList<>(different.keySet()));
			number(out, data.size());
			int last = 0;
			for (Map.Entry<Integer, CompoundTag> e : data.entrySet()) {
				number(out, e.getKey() - last);
				number(out, different.get(e.getValue()));
				last = e.getKey();
			}
			tags(out, entities);
			out.flush();
		}
	}

	private static void number(DataOutputStream out, int n) throws IOException {
		while ((n & ~0x7F) != 0) {
			out.writeByte(n & 0x7F | 0x80);
			n >>>= 7;
		}
		out.writeByte(n);
	}

	private static int number(DataInputStream in) throws IOException {
		int n = 0;
		for (int i = 0; i < 5; i++) {
			byte b = in.readByte();
			n |= (b & 0x7F) << 7 * i;
			if (!VarInt.hasContinuationBit(b)) {
				return n;
			}
		}
		throw new IOException("a number that does not end");
	}

	private static void tags(DataOutputStream out, List<CompoundTag> tags) throws IOException {
		number(out, tags.size());
		for (CompoundTag t : tags) {
			NbtIo.write(t, out);
		}
	}

	private static List<CompoundTag> tags(DataInputStream in) throws IOException {
		int n = number(in);
		List<CompoundTag> out = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			try {
				out.add(NbtIo.read(in, NbtAccounter.unlimitedHeap()));
			}
			catch (RuntimeException e) { // how Minecraft reports a file that ends too soon
				throw new IOException("damaged data", e);
			}
		}
		return out;
	}

	public static CompactStructure read(InputStream from) throws IOException {
		DataInputStream in = new DataInputStream(new BufferedInputStream(from, 1 << 16));
		if (in.readInt() != MAGIC) {
			throw new IOException("not a compact structure, or one of a newer version of Ancient Warfare");
		}
		int version = in.readInt();
		Vec3i size = new Vec3i(number(in), number(in), number(in));
		short[] blocks = new short[volume(size)];
		List<CompoundTag> palette = tags(in);
		for (int i = 0; i < blocks.length;) {
			int run = number(in);
			int state = number(in);
			if (run < 1 || run > blocks.length - i || state < 0 || state > palette.size()) {
				throw new IOException("damaged at block " + i);
			}
			java.util.Arrays.fill(blocks, i, i + run, (short) state);
			i += run;
		}
		List<CompoundTag> different = tags(in);
		int n = number(in);
		Map<Integer, CompoundTag> data = new HashMap<>();
		for (int i = 0, key = 0; i < n; i++) {
			key += number(in);
			int which = number(in);
			if (key < 0 || key >= blocks.length || which < 0 || which >= different.size()) {
				throw new IOException("damaged at the data of block " + key);
			}
			data.put(key, different.get(which));
		}
		return new CompactStructure(size, version, palette, blocks, data, tags(in));
	}

	/** A part of it in Minecraft's format, as if it had been cut into pieces of {@code tile}. */
	public CompoundTag piece(BlockPos corner, Vec3i part, int tile) {
		TemplateBuilder out = new TemplateBuilder(part);
		List<CompoundTag> states = palette.stream().map(CompoundTag::copy).toList(); // whoever gets the piece may change it
		for (int y = 0; y < part.getY(); y++) {
			for (int z = 0; z < part.getZ(); z++) {
				for (int x = 0; x < part.getX(); x++) {
					int key = key(size, corner.getX() + x, corner.getY() + y, corner.getZ() + z);
					int state = blocks[key] & 0xFFFF;
					if (state != 0) {
						CompoundTag d = data.get(key);
						out.block(new BlockPos(x, y, z), states.get(state - 1), d == null ? null : d.copy());
					}
				}
			}
		}
		String name = corner.getX() / tile + "_" + corner.getY() / tile + "_" + corner.getZ() / tile;
		for (CompoundTag e : entities) {
			ListTag p = e.getList("pos", Tag.TAG_DOUBLE);
			if (TemplateBuilder.pieceAt(p.getDouble(0), p.getDouble(1), p.getDouble(2), size, tile).equals(name)) {
				out.entity(p.getDouble(0) - corner.getX(), p.getDouble(1) - corner.getY(), p.getDouble(2) - corner.getZ(), e.getCompound("nbt").copy());
			}
		}
		CompoundTag raw = out.build();
		raw.putInt("DataVersion", version);
		return raw;
	}

	public CompoundTag whole() {
		return piece(BlockPos.ZERO, size, Math.max(size.getX(), Math.max(size.getY(), size.getZ())));
	}
}
