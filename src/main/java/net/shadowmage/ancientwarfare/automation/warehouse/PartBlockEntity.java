package net.shadowmage.ancientwarfare.automation.warehouse;

import net.shadowmage.ancientwarfare.core.api.Owned;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** A block that belongs to a warehouse while it stands in its area. It has an owner and a list of filters. */
public abstract class PartBlockEntity extends BlockEntity implements Owned {
	private final List<Filter> filters = new ArrayList<>();
	@Nullable
	private Owner owner;
	/** Set by the warehouse when it looks around. */
	@Nullable
	WarehouseBlockEntity home;

	protected PartBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	/** How many filters it can have. */
	public abstract int mostFilters();

	/** What a new filter begins with. */
	protected int firstAmount() {
		return 0;
	}

	/** Whether it may also stand one block beside the area. */
	protected boolean besideIsEnough() {
		return false;
	}

	@Nullable
	public WarehouseBlockEntity warehouse() {
		return home != null && !home.isRemoved() ? home : null;
	}

	/** The warehouse has to look again: things or filters are others now. */
	protected final void touched() {
		setChanged();
		if (warehouse() != null) {
			home.touch();
		}
	}

	public List<Filter> filters() {
		return filters;
	}

	protected void filtersChanged() {
		touched();
	}

	@Nullable
	@Override
	public Owner owner() {
		return owner;
	}

	void setOwner(Owner owner) {
		this.owner = owner;
		setChanged();
		Warehouses.lookAgain(this);
	}

	/** Blocks that came with a building belong to nobody and can be used by everybody. */
	public boolean mayUse(Player player) {
		return owner == null || level instanceof ServerLevel server && Access.mayCommand(server.getServer(), owner, player);
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		Warehouses.lookAgain(this);
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		if (home != null) {
			home.touch();
		}
	}

	protected final void writeFilters(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		filters.forEach(f -> list.add(f.save(registries)));
		tag.put("filterList", list);
	}

	protected final void readFilters(CompoundTag tag, HolderLookup.Provider registries) {
		filters.clear();
		tag.getList("filterList", Tag.TAG_COMPOUND).stream().limit(mostFilters()).forEach(t -> filters.add(Filter.load((CompoundTag) t, registries)));
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		writeFilters(tag, registries);
		Owner.write(tag, owner);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		readFilters(tag, registries);
		owner = Owner.read(tag);
	}
}
