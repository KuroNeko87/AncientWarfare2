package net.shadowmage.ancientwarfare.structure.building;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Large buildings placed by operators, a few thousand blocks per tick, one after the other. The queue is saved with the world and goes on after a restart. */
public class BuildJobs extends SavedData {
	private record Job(@Nullable UUID player, CompoundTag tag) {}

	private final List<Job> waiting = new ArrayList<>();
	@Nullable
	private BuildPlan plan;

	public static BuildJobs of(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(BuildJobs::read, BuildJobs::new, "ancientwarfare_build_jobs");
	}

	private static BuildJobs read(CompoundTag tag) {
		BuildJobs jobs = new BuildJobs();
		tag.getList("jobs", Tag.TAG_COMPOUND).forEach(t -> jobs.waiting.add(new Job(((CompoundTag) t).hasUUID("player") ? ((CompoundTag) t).getUUID("player") : null, ((CompoundTag) t).getCompound("plan"))));
		return jobs;
	}

	/** Asked for each time, because the counters move without telling anyone. */
	@Override
	public boolean isDirty() {
		return super.isDirty() || plan != null;
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		ListTag list = new ListTag();
		for (int i = 0; i < waiting.size(); i++) {
			CompoundTag t = new CompoundTag();
			if (waiting.get(i).player != null) {
				t.putUUID("player", waiting.get(i).player);
			}
			t.put("plan", i == 0 && plan != null ? plan.save() : waiting.get(i).tag);
			list.add(t);
		}
		tag.put("jobs", list);
		return tag;
	}

	public void add(BuildPlan plan, @Nullable UUID player) {
		waiting.add(new Job(player, plan.save()));
		setDirty();
	}

	/** For the command: one line per job. */
	public List<Component> describe() {
		if (waiting.isEmpty()) {
			return Collections.singletonList(Component.translatable("commands.ancientwarfarestructure.no_jobs"));
		}
		List<Component> out = new ArrayList<>();
		for (int i = 0; i < waiting.size(); i++) {
			out.add(Component.literal(waiting.get(i).tag.getString("building") + ": " + (i == 0 && plan != null ? plan.percent() : 0) + " %"));
		}
		return out;
	}

	/** Stops the first job where it is. What stands, stays. */
	public boolean cancel() {
		if (waiting.isEmpty()) {
			return false;
		}
		waiting.remove(0);
		plan = null;
		setDirty();
		return true;
	}

	public void tick(ServerLevel level) {
		if (waiting.isEmpty()) {
			return;
		}
		Job job = waiting.get(0);
		try {
			if (plan == null) {
				plan = BuildPlan.load(level, job.tag);
				if (plan == null) {
					throw new IOException("the building " + job.tag.getString("building") + " no longer exists");
				}
			}
			for (int i = 0; i < AWStructureConfig.BLOCKS_PER_TICK.get(); i++) {
				BuildPlan.Cell cell = plan.peek(level);
				if (cell == null) {
					finish(level, job);
					return;
				}
				BuildPlan.set(level, cell);
				plan.advance();
				if (plan.pieceDone()) {
					plan.finishPiece(level, true);
					return; // reading the next piece is work enough for another tick
				}
			}
		}
		catch (IOException | RuntimeException e) {
			AncientWarfareCore.LOG.error("Building {} stopped", job.tag.getString("building"), e);
			tell(level, job, Component.translatable("message.ancientwarfarestructure.job_failed", job.tag.getString("building"), String.valueOf(e.getMessage())));
			cancel();
		}
	}

	private void finish(ServerLevel level, Job job) {
		BuildPlan done = plan;
		cancel();
		if (done.building.foundation().depth() > 0) {
			BuildingPlacer.foundation(level, done.building, done.box());
		}
		StructureRecords.of(level).add(level, done.building.id(), done.box(), done.building.faction());
		tell(level, job, Component.translatable("message.ancientwarfarestructure.job_done", done.building.title()));
		done.report.chat(12).forEach(line -> tell(level, job, line));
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
