package net.shadowmage.ancientwarfare.structure.building;

import net.shadowmage.ancientwarfare.structure.worldgen.WorldGenerator;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.TicketType;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Large buildings placed by operators, a few thousand blocks per tick, one after the other, and taking them back the same way. The queue is saved
 * with the world and goes on after a restart.
 */
public class BuildJobs extends SavedData {
	/** In this order: remember what is there, build, remember what was built. Or: look whether the files are whole, put back, wake the neighbours. */
	private enum Phase { SAVE, BUILD, SEAL, VERIFY, RESTORE, WAKE }

	private static final class Job {
		@Nullable
		private final UUID player;
		/** The plan; empty when something is taken back. */
		private final CompoundTag plan;
		@Nullable
		private final Journal journal;
		private Phase phase;
		private int step;
		private int restored;
		private int kept;
		/** Where a building goes up that came by itself; null for those somebody has ordered. */
		@Nullable
		private BoundingBox wild;
		private boolean town;
		private boolean held;
		/** Asked for while the building was still going up. */
		private boolean takeBack;

		private Job(@Nullable UUID player, CompoundTag plan, @Nullable Journal journal, Phase phase) {
			this.player = player;
			this.plan = plan;
			this.journal = journal;
			this.phase = phase;
		}

		private boolean building() {
			return phase.ordinal() <= Phase.SEAL.ordinal();
		}

		private String title() {
			return journal == null ? plan.getString("building") : journal.title;
		}
	}

	/** Layers remembered below a building, where its sand may trickle to. */
	private static final int BELOW = 4;
	/** Time per tick for files, in nanoseconds. At least one cube is done in any case. */
	private static final long REMEMBERING = 10_000_000L;

	private final List<Job> waiting = new ArrayList<>();
	private final List<Journal> journals = new ArrayList<>();
	/** Creatures of buildings that were taken back while the creatures were not loaded. */
	private final Set<UUID> gone = new HashSet<>();
	@Nullable
	private BuildPlan plan;

	public static BuildJobs of(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(new Factory<>(BuildJobs::new, BuildJobs::read), "ancientwarfare_build_jobs");
	}

	private static BuildJobs read(CompoundTag tag, HolderLookup.Provider registries) {
		BuildJobs jobs = new BuildJobs();
		for (Tag t : tag.getList("jobs", Tag.TAG_COMPOUND)) {
			CompoundTag j = (CompoundTag) t;
			Phase phase = Phase.BUILD; // before 3.0.0-alpha.5 there was nothing else
			for (Phase p : Phase.values()) {
				phase = p.name().toLowerCase(Locale.ROOT).equals(j.getString("phase")) ? p : phase;
			}
			Job job = new Job(j.hasUUID("player") ? j.getUUID("player") : null, j.getCompound("plan"), j.contains("journal") ? Journal.load(j.getCompound("journal")) : null, phase);
			job.step = j.getInt("step");
			job.restored = j.getInt("restored");
			job.kept = j.getInt("kept");
			job.takeBack = j.getBoolean("takeBack");
			job.town = j.getBoolean("town");
			int[] b = j.getIntArray("wild");
			job.wild = b.length == 6 ? new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]) : null;
			jobs.waiting.add(job);
		}
		tag.getList("journals", Tag.TAG_COMPOUND).forEach(t -> jobs.journals.add(Journal.load((CompoundTag) t)));
		tag.getList("gone", Tag.TAG_INT_ARRAY).forEach(t -> jobs.gone.add(NbtUtils.loadUUID(t)));
		return jobs;
	}

	/** Asked for each time, because the counters move without telling anyone. */
	@Override
	public boolean isDirty() {
		return super.isDirty() || !waiting.isEmpty();
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		for (Job job : waiting) {
			CompoundTag t = new CompoundTag();
			if (job.player != null) {
				t.putUUID("player", job.player);
			}
			t.put("plan", job == waiting.get(0) && plan != null ? plan.save() : job.plan);
			if (job.journal != null) {
				t.put("journal", job.journal.save());
			}
			t.putString("phase", job.phase.name().toLowerCase(Locale.ROOT));
			t.putInt("step", job.step);
			t.putInt("restored", job.restored);
			t.putInt("kept", job.kept);
			t.putBoolean("takeBack", job.takeBack);
			if (job.town) {
				t.putBoolean("town", true);
			}
			if (job.wild != null) {
				t.putIntArray("wild", new int[] {job.wild.minX(), job.wild.minY(), job.wild.minZ(), job.wild.maxX(), job.wild.maxY(), job.wild.maxZ()});
			}
			list.add(t);
		}
		tag.put("jobs", list);
		ListTag done = new ListTag();
		journals.forEach(j -> done.add(j.save()));
		tag.put("journals", done);
		ListTag lost = new ListTag();
		gone.forEach(g -> lost.add(NbtUtils.createUUID(g)));
		tag.put("gone", lost);
		return tag;
	}

	public void add(ServerLevel level, BuildPlan plan, @Nullable UUID player) {
		boolean remember = AWStructureConfig.LARGE_UNDO.get() > 0;
		BoundingBox box = plan.box();
		BoundingBox area = new BoundingBox(box.minX(), Math.max(level.getMinBuildHeight(), box.minY() - Math.max(BELOW, plan.building.foundation().depth())), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
		int before = plan == null ? 0 : Math.min(1, waiting.size()); // the one that is being worked on stays the first
		while (before < waiting.size() && waiting.get(before).wild == null) {
			before++;
		}
		waiting.add(before, new Job(player, plan.save(), remember ? new Journal(player, plan.building.title(), box, area) : null, remember ? Phase.SAVE : Phase.BUILD));
		setDirty();
	}

	private static final TicketType<ChunkPos> TICKET = TicketType.create("ancientwarfare_building", Comparator.comparingLong(ChunkPos::toLong));

	/** A building that comes by itself. Nobody can take it back, and those that somebody has ordered go first. */
	public void addWild(ServerLevel level, BuildPlan plan) {
		addWild(level, plan, false);
	}

	/** @param town whether it is one of the many of a town, which looks after everything else */
	public void addWild(ServerLevel level, BuildPlan plan, boolean town) {
		Job job = new Job(null, plan.save(), null, Phase.BUILD);
		job.town = town;
		job.wild = plan.box();
		hold(level, job, true);
		waiting.add(job);
		setDirty();
	}

	/** Keeps the land loaded until the building stands. */
	private void hold(ServerLevel level, Job job, boolean on) {
		if (job.wild != null && job.held != on) {
			job.held = on;
			WorldGenerator.chunks(job.wild).forEach(c -> {
				if (on) {
					level.getChunkSource().addRegionTicket(TICKET, c, 0, c);
				} else if (waiting.stream().noneMatch(j -> j != job && j.held && j.wild.minX() >> 4 <= c.x && j.wild.maxX() >> 4 >= c.x && j.wild.minZ() >> 4 <= c.z && j.wild.maxZ() >> 4 >= c.z)) {
					level.getChunkSource().removeRegionTicket(TICKET, c, 0, c); // unless the next one stands in it too
				}
			});
		}
	}

	/** Whether something is still to be built in there. */
	public boolean busy(BoundingBox box) {
		return waiting.stream().anyMatch(j -> j.wild != null && j.wild.intersects(box));
	}

	/** Gives back all chunks, because the server stops. The next start asks for them again. @return which */
	public List<ChunkPos> letGo(ServerLevel level) {
		List<Job> holding = waiting.stream().filter(j -> j.held).toList();
		holding.forEach(j -> hold(level, j, false));
		return holding.stream().flatMap(j -> WorldGenerator.chunks(j.wild).stream()).toList();
	}

	public int wild() {
		return (int) waiting.stream().filter(j -> j.wild != null).count();
	}

	public List<java.util.Map.Entry<String, BoundingBox>> wildBoxes() {
		return waiting.stream().filter(j -> j.wild != null).map(j -> java.util.Map.entry(j.plan.getString("building"), j.wild)).toList();
	}

	/** Whether a building that comes by itself keeps this chunk loaded. */
	public boolean holds(long chunk) {
		int x = ChunkPos.getX(chunk);
		int z = ChunkPos.getZ(chunk);
		return waiting.stream().anyMatch(j -> j.wild != null && x >= j.wild.minX() >> 4 && x <= j.wild.maxX() >> 4 && z >= j.wild.minZ() >> 4 && z <= j.wild.maxZ() >> 4);
	}

	/** For the command: one line per job. */
	public List<Component> describe() {
		if (waiting.isEmpty()) {
			return Collections.singletonList(Component.translatable("commands.ancientwarfarestructure.no_jobs"));
		}
		List<Component> out = new ArrayList<>();
		for (Job job : waiting) {
			int percent = job.phase == Phase.BUILD ? job == waiting.get(0) && plan != null ? plan.percent() : 0 : job.journal == null ? 0 : job.step * 100 / job.journal.cubes();
			out.add(Component.translatable("commands.ancientwarfarestructure.job." + job.phase.name().toLowerCase(Locale.ROOT), job.title(), percent));
		}
		return out;
	}

	/** Stops the first job where it is. What stands, stays, but can still be taken back. Taking back cannot be stopped halfway. */
	public boolean cancel(ServerLevel level) {
		if (waiting.isEmpty() || !waiting.get(0).building()) {
			return false;
		}
		Job job = waiting.get(0);
		if (job.journal != null && job.phase == Phase.BUILD) {
			plan = null;
			job.phase = Phase.SEAL;
			job.step = 0;
		} else if (job.phase != Phase.SEAL) {
			end(level);
			if (job.journal != null) {
				job.journal.delete(level);
			}
		}
		setDirty();
		return true;
	}

	private void end(ServerLevel level) {
		hold(level, waiting.remove(0), false);
		plan = null;
		setDirty();
	}

	// ---- taking back

	/** When this player's newest large building was begun, or 0. */
	long newest(@Nullable UUID player) {
		return java.util.stream.Stream.concat(journals.stream(), waiting.stream().filter(j -> j.building() && j.journal != null && !j.takeBack).map(j -> j.journal))
				.filter(j -> java.util.Objects.equals(j.player, player)).mapToLong(j -> j.time).max().orElse(0L);
	}

	/** Whether something newer stands on this ground, which has to go first. */
	private boolean covered(Journal journal) {
		return journals.stream().anyMatch(j -> j != journal && j.time > journal.time && j.area.intersects(journal.area))
				|| waiting.stream().anyMatch(j -> j.building() && j.journal != null && j.journal != journal && j.journal.time > journal.time && j.journal.area.intersects(journal.area));
	}

	/** Takes back the newest large building of this player. @return what to tell him */
	Component takeBack(ServerLevel level, @Nullable UUID player) {
		long newest = newest(player);
		for (Job job : List.copyOf(waiting)) {
			if (job.building() && job.journal != null && job.journal.time == newest) {
				if (job != waiting.get(0)) {
					waiting.remove(job); // not begun
				} else if (job.phase == Phase.SAVE) {
					cancel(level);
				} else {
					job.takeBack = true;
					cancel(level);
				}
				setDirty();
				return Component.translatable("message.ancientwarfarestructure.undo_started", job.title());
			}
		}
		Journal journal = journals.stream().filter(j -> j.time == newest).max(Comparator.comparingLong(j -> j.time)).orElse(null);
		if (journal == null) {
			return Component.translatable("message.ancientwarfarestructure.nothing_to_undo");
		}
		if (covered(journal) || BuildingPlacer.covered(level, journal.area, journal.time)) {
			return Component.translatable("message.ancientwarfarestructure.undo_covered", journal.title);
		}
		journals.remove(journal);
		waiting.add(new Job(player, new CompoundTag(), journal, Phase.VERIFY));
		setDirty();
		return Component.translatable("message.ancientwarfarestructure.undo_started", journal.title);
	}

	/** Takes a creature away, now or as soon as it is loaded. */
	void dismiss(ServerLevel level, UUID id) {
		Entity entity = level.getEntity(id);
		if (entity != null) {
			entity.discard();
		} else {
			gone.add(id); // dead already, or asleep in a part of the world that is not loaded
			setDirty();
		}
	}

	/** Whether this creature belonged to a building that is gone. */
	public boolean isGone(Entity entity) {
		if (gone.isEmpty() || !gone.remove(entity.getUUID())) {
			return false;
		}
		setDirty();
		return true;
	}

	/** Things keep falling for a moment after the wall behind them is gone. */
	private record Sweep(BoundingBox area, Set<UUID> others, long until) {}

	private final List<Sweep> sweeps = new ArrayList<>();

	/** Clears away what falls off in the next two seconds. @param others what lies there already and is nobody's business */
	void sweep(ServerLevel level, BoundingBox area, Set<UUID> others) {
		sweeps.add(new Sweep(area, Set.copyOf(others), level.getGameTime() + 40));
	}

	// ---- work

	public void tick(ServerLevel level) {
		if (!sweeps.isEmpty()) {
			sweeps.forEach(s -> Journal.litter(level, s.area).filter(e -> !s.others.contains(e.getUUID())).forEach(Entity::discard));
			sweeps.removeIf(s -> s.until <= level.getGameTime());
		}
		if (!gone.isEmpty() && level.getGameTime() % 20 == 0) { // some were loaded all along, only in a part of the world that slept
			gone.removeIf(id -> {
				Entity entity = level.getEntity(id);
				if (entity != null) {
					entity.discard();
				}
				return entity != null;
			});
		}
		long until = System.nanoTime() + REMEMBERING;
		do {
			if (waiting.isEmpty()) {
				return;
			}
			work(level, waiting.get(0));
		} while (!waiting.isEmpty() && waiting.get(0).phase != Phase.BUILD && System.nanoTime() < until);
	}

	private void work(ServerLevel level, Job job) {
		try {
			switch (job.phase) {
				case BUILD -> build(level, job);
				case SAVE, SEAL -> {
					if (job.phase == Phase.SAVE && job.step == 0) {
						job.journal.rememberItems(level);
					}
					job.journal.write(level, job.phase == Phase.SAVE, job.step);
					if (++job.step >= job.journal.cubes()) {
						job.step = 0;
						if (job.phase == Phase.SAVE) {
							job.phase = Phase.BUILD;
						} else {
							seal(level, job);
						}
					}
				}
				case VERIFY, RESTORE, WAKE -> {
					switch (job.phase) {
						case VERIFY -> {
							if (job.step == 0) {
								job.journal.rememberItems(level);
							}
							job.journal.verify(level, job.step);
						}
						case RESTORE -> {
							int[] count = {0, job.kept};
							job.journal.restore(level, job.step, count);
							job.restored += count[0];
							job.kept = count[1];
						}
						default -> job.journal.wake(level, job.step);
					}
					if (++job.step >= job.journal.cubes()) {
						job.step = 0;
						if (job.phase == Phase.WAKE) {
							tookBack(level, job);
						} else {
							job.phase = job.phase == Phase.VERIFY ? Phase.RESTORE : Phase.WAKE;
						}
					}
				}
			}
		}
		catch (IOException | RuntimeException e) {
			AncientWarfareCore.LOG.error("Building {} stopped while it was at {}", job.title(), job.phase, e);
			if (job.phase == Phase.BUILD && job.journal != null) {
				tell(level, job, Component.translatable("message.ancientwarfarestructure.job_failed", job.title(), String.valueOf(e.getMessage())));
				cancel(level); // what stands can be taken back
				return;
			}
			tell(level, job, Component.translatable("message.ancientwarfarestructure." + (job.phase == Phase.VERIFY ? "undo_damaged" : "job_failed"), job.title(), String.valueOf(e.getMessage())));
			end(level);
			if (job.phase == Phase.SAVE) {
				job.journal.delete(level);
			} else if (job.phase == Phase.RESTORE || job.phase == Phase.WAKE) {
				journals.add(job.journal); // for another try
			}
		}
	}

	private void build(ServerLevel level, Job job) throws IOException {
		hold(level, job, true); // also after a restart
		if (plan == null) {
			plan = BuildPlan.load(level, job.plan);
			if (plan == null) {
				throw new IOException("the building " + job.plan.getString("building") + " no longer exists");
			}
		}
		for (int i = 0; i < AWStructureConfig.BLOCKS_PER_TICK.get(); i++) {
			BuildPlan.Cell cell = plan.peek(level);
			if (cell == null) {
				finish(level, job);
				return;
			}
			if (job.journal != null) { // its contents are remembered; if they spilled now, there would be two of them after taking back
				net.minecraft.world.Clearable.tryClear(level.getBlockEntity(cell.pos()));
			}
			BuildPlan.set(level, cell);
			if (job.journal != null) {
				job.journal.placed(cell.state());
			}
			plan.advance();
			if (plan.pieceDone()) {
				List<UUID> creatures = plan.finishPiece(level, true);
				if (job.journal != null) {
					job.journal.creatures.addAll(creatures);
				}
				return; // reading the next piece is work enough for another tick
			}
		}
	}

	private void finish(ServerLevel level, Job job) {
		BuildPlan done = plan;
		if (done.building.foundation().depth() > 0) {
			BuildingPlacer.foundation(level, done.building, done.box());
		}
		StructureRecords.Entry entry = StructureRecords.of(level).add(level, done.building, done.box());
		if (job.town) {
			if (entry.plain(level)) { // a town has hundreds of benches and trees, and its own entry speaks for them
				StructureRecords.of(level).remove(entry);
			}
		} else if (job.wild != null) {
			WorldGenerator.finished(level, done);
		} else {
			tell(level, job, Component.translatable("message.ancientwarfarestructure.job_done", done.building.title()));
			done.report.chat(12).forEach(line -> tell(level, job, line));
		}
		if (job.journal == null) {
			end(level);
			return;
		}
		plan = null;
		job.phase = Phase.SEAL;
		job.step = 0;
		setDirty();
	}

	private void seal(ServerLevel level, Job job) {
		end(level);
		job.journal.fallen(level).forEach(e -> job.journal.creatures.add(e.getUUID()));
		if (job.takeBack) {
			waiting.add(0, new Job(job.player, new CompoundTag(), job.journal, Phase.VERIFY));
			return;
		}
		journals.add(job.journal);
		while (journals.size() > AWStructureConfig.LARGE_UNDO.get()) {
			journals.remove(0).delete(level);
		}
	}

	private void tookBack(ServerLevel level, Job job) {
		job.journal.creatures.forEach(id -> dismiss(level, id));
		sweep(level, job.journal.area, job.journal.items);
		BuildingPlacer.removeGuards(level, job.journal.box);
		StructureRecords records = StructureRecords.of(level);
		records.entries().stream().filter(e -> e.box.equals(job.journal.box)).reduce((a, b) -> b).ifPresent(records::remove);
		job.journal.delete(level);
		end(level);
		tell(level, job, Component.translatable("message.ancientwarfarestructure.undone", job.restored, job.kept));
	}

	private static void tell(ServerLevel level, Job job, Component line) {
		ServerPlayer player = job.player == null ? null : level.getServer().getPlayerList().getPlayer(job.player);
		if (player != null) {
			player.sendSystemMessage(line);
		} else {
			level.getServer().sendSystemMessage(line);
		}
	}
}
