package net.shadowmage.ancientwarfare.automation.chunk;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/** The chunks that one block keeps loaded. NeoForge remembers them over a restart; the block remembers them too, to let go of those it no longer needs. */
public final class KeptChunks {
	public static final TicketController CONTROLLER = new TicketController(AncientWarfareAutomation.id("chunks"));
	private final Set<ChunkPos> held = new HashSet<>();
	/** After loading, nothing is taken for granted: the block may have come from a building or a copied world. */
	private boolean sure;

	/** From now on these and no others. */
	public void keep(ServerLevel level, BlockPos owner, Set<ChunkPos> wanted) {
		Set<ChunkPos> now = AWAutomationConfig.KEEP_CHUNKS.get() ? wanted : Set.of();
		if (sure && held.equals(now)) {
			return;
		}
		for (ChunkPos c : now) {
			if (!sure || !held.contains(c)) {
				CONTROLLER.forceChunk(level, owner, c.x, c.z, true, true);
			}
		}
		for (ChunkPos c : held) {
			if (!now.contains(c)) {
				CONTROLLER.forceChunk(level, owner, c.x, c.z, false, true);
			}
		}
		held.clear();
		held.addAll(now);
		sure = true;
		level.getChunkAt(owner).setUnsaved(true);
	}

	/** The block is gone. */
	public void letGo(ServerLevel level, BlockPos owner) {
		held.forEach(c -> CONTROLLER.forceChunk(level, owner, c.x, c.z, false, true));
		held.clear();
	}

	public Set<ChunkPos> held() {
		return Set.copyOf(held);
	}

	public void save(CompoundTag tag) {
		if (!held.isEmpty()) {
			tag.putLongArray("keptChunks", held.stream().mapToLong(ChunkPos::toLong).toArray());
		}
	}

	public void load(CompoundTag tag) {
		held.clear();
		held.addAll(Arrays.stream(tag.getLongArray("keptChunks")).mapToObj(ChunkPos::new).collect(Collectors.toSet()));
		sure = false;
	}
}
