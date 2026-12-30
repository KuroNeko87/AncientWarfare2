package net.shadowmage.ancientwarfare.automation.chunk;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;

import java.util.HashSet;
import java.util.Set;

/** The simple one keeps its chunk and the eight around it, the deluxe one its own and those one has chosen out of 5 x 5. */
public class ChunkLoaderBlockEntity extends BlockEntity implements MenuProvider {
	/** Rows and columns to choose from. */
	public static final int WIDE = 5;
	private static final int OWN = WIDE * WIDE / 2;
	private final KeptChunks kept = new KeptChunks();
	/** Which of the 25, one bit each, from the north-west by rows. */
	private int chosen;

	public ChunkLoaderBlockEntity(BlockPos pos, BlockState state) {
		super(AncientWarfareAutomation.CHUNK_LOADER_ENTITY.get(), pos, state);
	}

	public boolean isDeluxe() {
		return getBlockState().is(AncientWarfareAutomation.DELUXE_LOADER);
	}

	public boolean isKept(int chunk) {
		return chunk == OWN || (chosen >> chunk & 1) == 1;
	}

	/** Its own chunk cannot be switched off. */
	public void turn(int chunk) {
		if (isDeluxe() && chunk >= 0 && chunk < WIDE * WIDE && chunk != OWN) {
			chosen ^= 1 << chunk;
			setChanged();
			keep();
		}
	}

	private Set<ChunkPos> wanted() {
		ChunkPos own = new ChunkPos(worldPosition);
		Set<ChunkPos> all = new HashSet<>();
		for (int i = 0; i < WIDE * WIDE; i++) {
			int x = i % WIDE - WIDE / 2;
			int z = i / WIDE - WIDE / 2;
			if (isDeluxe() ? isKept(i) : Math.abs(x) <= 1 && Math.abs(z) <= 1) {
				all.add(new ChunkPos(own.x + x, own.z + z));
			}
		}
		return all;
	}

	private void keep() {
		if (level instanceof ServerLevel server) {
			kept.keep(server, worldPosition, wanted());
		}
	}

	void tick() {
		if (level.getGameTime() % 20 == 0) {
			keep();
		}
	}

	void letGo() {
		if (level instanceof ServerLevel server) {
			kept.letGo(server, worldPosition);
		}
	}

	public Set<ChunkPos> kept() {
		return kept.held();
	}

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new ChunkLoaderMenu(id, inventory, this);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putInt("chosen", chosen);
		kept.save(tag);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		chosen = tag.getInt("chosen") & (1 << WIDE * WIDE) - 1;
		kept.load(tag);
	}
}
