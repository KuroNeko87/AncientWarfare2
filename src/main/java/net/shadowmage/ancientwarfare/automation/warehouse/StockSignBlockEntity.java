package net.shadowmage.ancientwarfare.automation.warehouse;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** A sign that tells how many of something a warehouse has: the viewer of the one it stands at, the linker of any one, with a redstone signal. */
public class StockSignBlockEntity extends PartBlockEntity implements MenuProvider {
	private static final int EVERY = 10;
	/** Only for the linker. */
	@Nullable
	private BlockPos linked;

	public StockSignBlockEntity(BlockPos pos, BlockState state) {
		super(Storages.SIGN_ENTITY.get(), pos, state);
	}

	public boolean isLinker() {
		return getBlockState().getBlock() instanceof StockSignBlock sign && sign.linker;
	}

	@Override
	public int mostFilters() {
		return 4;
	}

	@Override
	protected boolean besideIsEnough() {
		return true;
	}

	public void link(BlockPos to) {
		linked = to;
		setChanged();
	}

	@Nullable
	public BlockPos linked() {
		return linked;
	}

	/** The linker counts only while there is energy in the warehouse, as in 1.12.2, and keeps the last numbers otherwise and while it is not loaded. */
	void tick(ServerLevel level) {
		if ((level.getGameTime() + worldPosition.asLong()) % EVERY != 0) {
			return;
		}
		WarehouseBlockEntity from = warehouse();
		if (isLinker()) {
			if (linked == null || !level.isLoaded(linked)) {
				return;
			}
			from = level.getBlockEntity(linked) instanceof WarehouseBlockEntity w && w.serves(owner()) ? w : null;
			if (from != null && !(from.energy() > 0.0D)) {
				return;
			}
		}
		boolean changed = false;
		for (int i = 0; i < filters().size(); i++) {
			Filter now = filters().get(i).counted(from == null || filters().get(i).item().isEmpty() ? 0 : from.count(filters().get(i).item()));
			changed |= now != filters().get(i);
			filters().set(i, now);
		}
		if (changed) {
			show();
		}
		boolean lit = isLinker() && filters().stream().anyMatch(Filter::isTrue);
		if (isLinker() && getBlockState().getValue(StockSignBlock.LIT) != lit) {
			level.setBlock(worldPosition, getBlockState().setValue(StockSignBlock.LIT, lit), Block.UPDATE_ALL);
			level.updateNeighborsAt(worldPosition.relative(getBlockState().getValue(StockSignBlock.FACING).getOpposite()), getBlockState().getBlock());
		}
	}

	@Override
	protected void filtersChanged() {
		show();
	}

	private void show() {
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new FilterMenu(id, inventory, this);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		if (linked != null) {
			tag.put("warehouse", NbtUtils.writeBlockPos(linked));
		}
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		linked = NbtUtils.readBlockPos(tag, "warehouse").orElse(null);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = super.getUpdateTag(registries);
		writeFilters(tag, registries);
		return tag;
	}

	@Nullable
	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
