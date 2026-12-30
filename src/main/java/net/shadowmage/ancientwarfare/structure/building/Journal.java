package net.shadowmage.ancientwarfare.structure.building;

import net.minecraft.nbt.NbtAccounter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * What stood where a large building goes up, and what the building put there, in files of the world. Cut into cubes, so that neither the size of
 * the building nor a restart matters.
 */
final class Journal {
	static final int CUBE = 32;

	/** {@code states} in the order of {@link #each}. */
	private record Cube(List<Snapshot> places) {}

	final UUID id;
	@Nullable
	final UUID player;
	final String title;
	/** Without and with the ground below that was filled up. */
	final BoundingBox box;
	final BoundingBox area;
	final long time;
	/** Creatures the building brought. */
	final List<UUID> creatures = new ArrayList<>();
	/** Items that lay there before the work began. */
	final Set<UUID> items = new HashSet<>();
	/** Sand and the like that the building brought. It may have come to rest where the building itself put nothing. */
	private final Set<Block> falling = new HashSet<>();

	Journal(@Nullable UUID player, String title, BoundingBox box, BoundingBox area) {
		this(UUID.randomUUID(), player, title, box, area, System.currentTimeMillis());
	}

	private Journal(UUID id, @Nullable UUID player, String title, BoundingBox box, BoundingBox area, long time) {
		this.id = id;
		this.player = player;
		this.title = title;
		this.box = box;
		this.area = area;
		this.time = time;
	}

	private static int[] ints(BoundingBox b) {
		return new int[] {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()};
	}

	private static BoundingBox box(int[] b) {
		return new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]);
	}

	CompoundTag save() {
		CompoundTag tag = new CompoundTag();
		tag.putUUID("id", id);
		if (player != null) {
			tag.putUUID("player", player);
		}
		tag.putString("title", title);
		tag.putIntArray("box", ints(box));
		tag.putIntArray("area", ints(area));
		tag.putLong("time", time);
		ListTag list = new ListTag();
		creatures.forEach(c -> list.add(NbtUtils.createUUID(c)));
		tag.put("creatures", list);
		ListTag lying = new ListTag();
		items.forEach(c -> lying.add(NbtUtils.createUUID(c)));
		tag.put("items", lying);
		ListTag sand = new ListTag();
		falling.forEach(b -> sand.add(net.minecraft.nbt.StringTag.valueOf(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString())));
		tag.put("falling", sand);
		return tag;
	}

	static Journal load(CompoundTag tag) {
		Journal out = new Journal(tag.getUUID("id"), tag.hasUUID("player") ? tag.getUUID("player") : null, tag.getString("title"), box(tag.getIntArray("box")), box(tag.getIntArray("area")), tag.getLong("time"));
		tag.getList("creatures", Tag.TAG_INT_ARRAY).forEach(t -> out.creatures.add(NbtUtils.loadUUID(t)));
		tag.getList("falling", Tag.TAG_STRING).forEach(t -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(net.minecraft.resources.ResourceLocation.tryParse(t.getAsString())).ifPresent(out.falling::add));
		tag.getList("items", Tag.TAG_INT_ARRAY).forEach(t -> out.items.add(NbtUtils.loadUUID(t)));
		return out;
	}

	/** Torches and the like that fell off a wall. What a player has thrown away has an owner and does not count. */
	static Stream<Entity> litter(ServerLevel level, BoundingBox area) {
		return level.getEntities((Entity) null, AABB.of(area).inflate(2.0D), e -> e instanceof ItemEntity item && item.getOwner() == null || e instanceof net.minecraft.world.entity.item.FallingBlockEntity).stream();
	}

	/** To be called for every block that is placed. */
	void placed(BlockState state) {
		if (state.getBlock() instanceof net.minecraft.world.level.block.FallingBlock) {
			falling.add(state.getBlock());
		}
	}

	/** To be called before anything is changed. */
	void rememberItems(ServerLevel level) {
		items.clear();
		litter(level, area).forEach(e -> items.add(e.getUUID()));
	}

	/** What has fallen off since. */
	List<Entity> fallen(ServerLevel level) {
		return litter(level, area).filter(e -> !items.contains(e.getUUID())).toList();
	}

	private int steps(int span) {
		return (span + CUBE - 1) / CUBE;
	}

	int cubes() {
		return steps(area.getXSpan()) * steps(area.getYSpan()) * steps(area.getZSpan());
	}

	/** Lower cubes first; in each, lower places first. */
	private Iterable<BlockPos> each(int cube) {
		int xs = steps(area.getXSpan());
		int zs = steps(area.getZSpan());
		int x = area.minX() + cube % xs * CUBE;
		int z = area.minZ() + cube / xs % zs * CUBE;
		int y = area.minY() + cube / (xs * zs) * CUBE;
		List<BlockPos> out = new ArrayList<>(CUBE * CUBE * CUBE);
		for (int j = y; j <= Math.min(area.maxY(), y + CUBE - 1); j++) {
			for (int k = z; k <= Math.min(area.maxZ(), z + CUBE - 1); k++) {
				for (int i = x; i <= Math.min(area.maxX(), x + CUBE - 1); i++) {
					out.add(new BlockPos(i, j, k));
				}
			}
		}
		return out;
	}

	private Path folder(ServerLevel level) {
		return level.getServer().getWorldPath(LevelResource.ROOT).resolve("data").resolve("ancientwarfare_undo").resolve(id.toString());
	}

	private Path file(ServerLevel level, boolean before, int cube) {
		return folder(level).resolve((before ? "before_" : "after_") + cube + ".nbt");
	}

	/** @param before what was there, or what is there now that the building stands */
	void write(ServerLevel level, boolean before, int cube) throws IOException {
		if (before && Files.exists(file(level, true, cube))) {
			return; // written before the server stopped; by now the building may have begun
		}
		ListTag palette = new ListTag();
		Map<BlockState, Integer> known = new HashMap<>();
		List<Integer> states = new ArrayList<>();
		ListTag data = new ListTag();
		for (BlockPos pos : each(cube)) {
			Snapshot s = Snapshot.take(level, pos);
			states.add(known.computeIfAbsent(s.state(), k -> {
				palette.add(NbtUtils.writeBlockState(k));
				return palette.size() - 1;
			}));
			if (s.nbt() != null) {
				CompoundTag t = new CompoundTag();
				t.putInt("at", states.size() - 1);
				t.put("nbt", s.nbt());
				data.add(t);
			}
		}
		CompoundTag tag = new CompoundTag();
		tag.put("palette", palette);
		tag.putIntArray("states", states);
		tag.put("data", data);
		Path file = file(level, before, cube);
		Files.createDirectories(file.getParent());
		Path temp = file.resolveSibling(file.getFileName() + ".tmp");
		NbtIo.writeCompressed(tag, temp);
		Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
	}

	private Cube read(ServerLevel level, boolean before, int cube) throws IOException {
		CompoundTag tag;
		try {
			tag = NbtIo.readCompressed(file(level, before, cube), NbtAccounter.unlimitedHeap());
		}
		catch (RuntimeException e) {
			throw new IOException(e);
		}
		ListTag palette = tag.getList("palette", Tag.TAG_COMPOUND);
		BlockState[] states = new BlockState[palette.size()];
		for (int i = 0; i < states.length; i++) {
			states[i] = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(i));
		}
		List<Snapshot> places = new ArrayList<>();
		for (int s : tag.getIntArray("states")) {
			if (s < 0 || s >= states.length) {
				throw new IOException("damaged");
			}
			places.add(new Snapshot(states[s], null));
		}
		for (Tag t : tag.getList("data", Tag.TAG_COMPOUND)) {
			int at = ((CompoundTag) t).getInt("at");
			if (at < 0 || at >= places.size()) {
				throw new IOException("damaged");
			}
			places.set(at, new Snapshot(places.get(at).state(), ((CompoundTag) t).getCompound("nbt")));
		}
		int wanted = 0;
		for (BlockPos ignored : each(cube)) {
			wanted++;
		}
		if (places.size() != wanted) {
			throw new IOException("damaged");
		}
		return new Cube(places);
	}

	/** Reads both files of a cube, so that nothing is touched if one of them is unusable. */
	void verify(ServerLevel level, int cube) throws IOException {
		read(level, true, cube);
		read(level, false, cube);
	}

	/** @param count restored and kept places are added here */
	void restore(ServerLevel level, int cube, int[] count) throws IOException {
		List<Snapshot> before = read(level, true, cube).places;
		List<Snapshot> after = read(level, false, cube).places;
		int i = 0;
		for (BlockPos pos : each(cube)) {
			Snapshot was = before.get(i);
			Snapshot placed = after.get(i++);
			Snapshot now = was.equals(placed) && falling.isEmpty() ? was : Snapshot.take(level, pos);
			if (was.equals(placed) && !(falling.contains(now.state().getBlock()) && !now.state().is(was.state().getBlock()))) {
				continue; // the building changed nothing here
			}
			if (now.equals(was)) {
				continue; // put back before the server stopped
			}
			if (now.addedSince(placed) && !falling.contains(now.state().getBlock())) {
				if (count[1]++ < 10) {
					AncientWarfareCore.LOG.info("Undo leaves {} at {}: placed {}, now {}", now.state(), pos.toShortString(), placed, now.nbt());
				}
				continue;
			}
			was.putBack(level, pos);
			count[0]++;
		}
	}

	/** Lets water flow and fences connect once everything is back. */
	void wake(ServerLevel level, int cube) throws IOException {
		List<Snapshot> before = read(level, true, cube).places;
		List<Snapshot> after = read(level, false, cube).places;
		int i = 0;
		for (BlockPos pos : each(cube)) {
			if (!before.get(i).equals(after.get(i++))) {
				level.blockUpdated(pos, level.getBlockState(pos).getBlock());
			}
		}
	}

	void delete(ServerLevel level) {
		Path folder = folder(level);
		if (!Files.isDirectory(folder)) {
			return;
		}
		try (Stream<Path> files = Files.list(folder)) {
			for (Path file : files.toList()) {
				Files.deleteIfExists(file);
			}
			Files.deleteIfExists(folder);
		}
		catch (IOException e) {
			AncientWarfareCore.LOG.warn("Could not delete {}", folder, e);
		}
	}
}
