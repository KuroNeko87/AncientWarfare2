package net.shadowmage.ancientwarfare.automation.warehouse;

import net.minecraft.world.level.Level;
import java.util.function.Consumer;
import net.shadowmage.ancientwarfare.core.api.Glance;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.shadowmage.ancientwarfare.automation.site.Store;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Makes one storage of all storage blocks in its area. The blocks hold the things; what is known here can be found out again at any time. Whoever
 * works here carries things between interfaces and storage, a stack for a quarter of the ordinary cost.
 */
public class WarehouseBlockEntity extends WorkSiteBlockEntity implements Stock {
	public enum Sort { QUANTITY, NAME, ID }

	private static final double SHARE = 0.25D;
	private static final int LOOK_EVERY = 40;
	private List<StorageBlockEntity> storages = List.of();
	private List<InterfaceBlockEntity> interfaces = List.of();
	private final Pile sum = new Pile();
	private int sumOf = -1;
	private int version;
	private boolean look = true;
	private boolean nothing;
	@Nullable
	private Job job;
	private int first;
	private Sort sort = Sort.NAME;
	private boolean backwards;

	public WarehouseBlockEntity(BlockPos pos, BlockState state) {
		super(Storages.WAREHOUSE_ENTITY.get(), pos, state);
	}

	// ---- which blocks belong to it

	@Override
	public boolean uses(Store store) {
		return false;
	}

	@Override
	public boolean hasFields() {
		return false;
	}

	@Override
	protected int highest() {
		return 3;
	}

	@Override
	protected int gatherEvery() {
		return 0;
	}

	@Override
	protected boolean isPlant(ItemStack stack) {
		return false;
	}

	@Override
	protected boolean isTool(ItemStack stack) {
		return false;
	}

	@Override
	public WorkType getWorkType() {
		return WorkType.CRAFTING;
	}

	@Nullable
	@Override
	public IItemHandler through(@Nullable Direction side) {
		return null;
	}

	@Override
	protected void areaChanged() {
		lookAgain();
	}

	/** Not in onLoad, which comes a tick later. */
	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (!level.isClientSide) {
			Warehouses.add(this);
		}
	}

	@Override
	public void onChunkUnloaded() {
		super.onChunkUnloaded();
		Warehouses.remove(this);
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		Warehouses.remove(this);
	}

	void lookAgain() {
		look = true;
		touch();
	}

	/** Contents or filters have changed. */
	void touch() {
		version++;
		nothing = false;
		job = null;
	}

	/** In the area or right beside it. */
	boolean isNear(BlockPos p) {
		return inside(p, 1);
	}

	private boolean inside(BlockPos p, int more) {
		return min() != null && p.getX() >= min().getX() - more && p.getX() <= max().getX() + more && p.getZ() >= min().getZ() - more && p.getZ() <= max().getZ() + more && p.getY() >= min().getY() && p.getY() <= max().getY();
	}

	/** Whether somebody's block may take part. Otherwise a warehouse beside a stranger's would empty it. */
	boolean serves(@Nullable Owner other) {
		return owner() != null && (other == null || level instanceof ServerLevel server && Access.relation(server.getServer(), owner(), other).mayCommand());
	}

	boolean reaches(PartBlockEntity part) {
		return inside(part.getBlockPos(), part.besideIsEnough() ? 1 : 0) && serves(part.owner());
	}

	private void lookAround() {
		look = false;
		List<StorageBlockEntity> stores = new ArrayList<>();
		List<InterfaceBlockEntity> doors = new ArrayList<>();
		if (min() != null && level instanceof ServerLevel server) {
			for (int x = min().getX() - 1 >> 4; x <= max().getX() + 1 >> 4; x++) {
				for (int z = min().getZ() - 1 >> 4; z <= max().getZ() + 1 >> 4; z++) {
					LevelChunk chunk = server.getChunkSource().getChunkNow(x, z);
					for (BlockEntity be : chunk == null ? List.<BlockEntity>of() : List.copyOf(chunk.getBlockEntities().values())) {
						if (be instanceof PartBlockEntity part && !part.isRemoved() && isNear(part.getBlockPos())) {
							if (Warehouses.of(part) == this) {
								part.home = this;
								if (part instanceof StorageBlockEntity s) {
									stores.add(s);
								} else if (part instanceof InterfaceBlockEntity i) {
									doors.add(i);
								}
							} else if (part.home == this) {
								part.home = null;
							}
						}
					}
				}
			}
		}
		stores.sort(Comparator.comparing((StorageBlockEntity s) -> s.filters().isEmpty()).thenComparing(BlockEntity::getBlockPos)); // those with filters first
		doors.sort(Comparator.comparing(BlockEntity::getBlockPos));
		if (!stores.equals(storages) || !doors.equals(interfaces)) {
			storages = stores;
			interfaces = doors;
			touch();
		}
	}

	private List<StorageBlockEntity> storages() {
		if (look) {
			lookAround();
		}
		if (storages.stream().anyMatch(BlockEntity::isRemoved)) {
			storages = storages.stream().filter(s -> !s.isRemoved()).toList();
			touch();
		}
		return storages;
	}

	private List<InterfaceBlockEntity> interfaces() {
		if (look) {
			lookAround();
		}
		return interfaces;
	}

	@Override
	protected void watch(ServerLevel level) {
		if ((level.getGameTime() + getBlockPos().asLong()) % LOOK_EVERY == 0) {
			look = true; // chunks come and go, and so do teams
		}
	}

	// ---- all of it as one

	@Override
	public Object2IntMap<ItemStack> all() {
		List<StorageBlockEntity> from = storages();
		if (sumOf != version) {
			sumOf = version;
			sum.clear();
			from.forEach(s -> s.all().object2IntEntrySet().forEach(e -> sum.add(e.getKey(), e.getIntValue())));
		}
		return Object2IntMaps.unmodifiable(sum.things);
	}

	@Override
	public int count(ItemStack like) {
		int n = 0;
		for (StorageBlockEntity s : storages()) {
			n += s.count(like);
		}
		return n;
	}

	@Override
	public int stored() {
		return storages().stream().mapToInt(StorageBlockEntity::stored).sum();
	}

	@Override
	public int most() {
		return storages().stream().mapToInt(StorageBlockEntity::most).sum();
	}

	@Override
	public int insert(ItemStack like, int amount, boolean simulate) {
		int done = 0;
		for (StorageBlockEntity s : List.copyOf(storages())) {
			if (done < amount && s.takes(like)) {
				done += s.insert(like, amount - done, simulate);
			}
		}
		return done;
	}

	@Override
	public int extract(ItemStack like, int amount) {
		int done = 0;
		for (StorageBlockEntity s : List.copyOf(storages())) {
			if (done < amount) {
				done += s.extract(like, amount - done);
			}
		}
		return done;
	}

	@Override
	public int version() {
		storages();
		return version;
	}

	// ---- the work

	@Nullable
	@Override
	protected Job next() {
		List<InterfaceBlockEntity> doors = interfaces();
		if (nothing || job != null || doors.isEmpty()) {
			return job;
		}
		for (int i = 0; i < doors.size() && job == null; i++) {
			int n = (first + i) % doors.size();
			InterfaceBlockEntity door = doors.get(n);
			if (!door.isRemoved() && (bringIn(door, true) || bringOut(door, true))) {
				job = new Job(SHARE, level -> {
					first = n + 1; // so that one interface does not keep all the others waiting
					boolean done = !door.isRemoved() && (bringIn(door, false) || bringOut(door, false));
					touch();
					return done;
				});
			}
		}
		nothing = job == null;
		return job;
	}

	/** One stack that does not belong there, into the storage. */
	private boolean bringIn(InterfaceBlockEntity door, boolean simulate) {
		for (int i = 0; i < door.places.getSlots(); i++) {
			ItemStack stack = door.places.getStackInSlot(i);
			int many = stack.isEmpty() ? 0 : Math.min(stack.getCount(), door.count(stack) - door.wanted(stack));
			if (many > 0 && insert(stack, many, true) > 0) {
				if (!simulate) {
					ItemStack like = stack.copy();
					door.places.extractItem(i, insert(like, many, false), false);
				}
				return true;
			}
		}
		return false;
	}

	/** Up to one stack that is missing there. */
	private boolean bringOut(InterfaceBlockEntity door, boolean simulate) {
		for (Filter f : door.filters()) {
			int missing = f.item().isEmpty() ? 0 : Math.min(f.item().getMaxStackSize(), door.wanted(f.item()) - door.count(f.item()));
			int many = missing <= 0 ? 0 : Math.min(missing, count(f.item()));
			if (many > 0) {
				many -= ItemHandlerHelper.insertItemStacked(door.places, f.item().copyWithCount(many), true).getCount();
				if (many > 0) {
					if (!simulate) {
						ItemHandlerHelper.insertItemStacked(door.places, f.item().copyWithCount(extract(f.item(), many)), false);
					}
					return true;
				}
			}
		}
		return false;
	}

	// ---- window

	public Sort sort() {
		return sort;
	}

	public boolean backwards() {
		return backwards;
	}

	void sort(Sort by, boolean backwards) {
		sort = by;
		this.backwards = backwards;
		setChanged();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new StockMenu(id, inventory, this, null, this);
	}

	@Override
	protected void writeOwn(CompoundTag tag) {
		tag.putByte("sortType", (byte) sort.ordinal());
		tag.putBoolean("backwards", backwards);
	}

	@Override
	protected void readOwn(CompoundTag tag) {
		sort = Sort.values()[Math.floorMod(tag.getByte("sortType"), Sort.values().length)];
		backwards = tag.getBoolean("backwards");
	}

	@Override
	public void glance(Player who, Consumer<Component> say) {
		super.glance(who, say);
		if (mayUse(who)) {
			say.accept(Glance.line("stored", stored(), most()));
		}
	}
}
