package net.shadowmage.ancientwarfare.automation.warehouse;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.automation.network.AWAutomationNetwork;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteMenu;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What a warehouse or one storage block holds. The client gets a number for each kind of thing and names that number when it wants some, so it
 * can neither ask for what is not there nor say what a thing is.
 */
public class StockMenu extends FilteredMenu {
	public static final int BUTTON_SORT = 0, BUTTON_ORDER = 1, BUTTON_AREA = 2;
	private static final int AT_ONCE = 100;

	/** @param count 0: none left */
	public record Entry(int number, ItemStack stack, int count) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM = StreamCodec.composite(ByteBufCodecs.VAR_INT, Entry::number, ItemStack.STREAM_CODEC, Entry::stack, ByteBufCodecs.VAR_INT, Entry::count, Entry::new);
	}

	@Nullable
	private final Stock stock;
	private final BlockEntity block;
	/** Null for a single storage block. */
	@Nullable
	public final WarehouseBlockEntity site;
	/** Known to the client, by number. */
	private final Map<Integer, Entry> known = new TreeMap<>();
	private final Map<ItemStack, Integer> numbers = new Object2ObjectOpenCustomHashMap<>(ItemStackLinkedSet.TYPE_AND_TAG);
	private int seen;
	private boolean first = true;
	private int stored;
	private int most;
	private int energy;
	/** Client: goes up when the list has changed. */
	private int changes;
	private WarehouseBlockEntity.Sort sort = WarehouseBlockEntity.Sort.NAME;
	private boolean backwards;

	public StockMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, inventory.player.level().getBlockEntity(buf.readBlockPos()));
	}

	private StockMenu(int id, Inventory inventory, BlockEntity be) {
		this(id, inventory, (Stock) be, be instanceof StorageBlockEntity s ? s : null, be instanceof WarehouseBlockEntity w ? w : null);
	}

	StockMenu(int id, Inventory inventory, Stock stock, @Nullable StorageBlockEntity storage, @Nullable WarehouseBlockEntity site) {
		super(Storages.STOCK_MENU.get(), id, inventory, storage);
		this.stock = stock;
		this.block = (BlockEntity) stock;
		this.site = site;
		playerSlots(inventory, 156);
	}

	// ---- what the client sees

	public Iterable<Entry> entries() {
		return known.values();
	}

	public int stored() {
		return stored;
	}

	public int most() {
		return most;
	}

	public int energy() {
		return energy;
	}

	public int changes() {
		return changes;
	}

	public WarehouseBlockEntity.Sort sort() {
		return sort;
	}

	public boolean backwards() {
		return backwards;
	}

	public void show(AWAutomationNetwork.StockChange change) {
		stored = change.stored();
		most = change.most();
		energy = change.energy();
		sort = WarehouseBlockEntity.Sort.values()[Math.floorMod(change.sort() >> 1, WarehouseBlockEntity.Sort.values().length)];
		backwards = (change.sort() & 1) != 0;
		for (Entry e : change.entries()) {
			if (e.count() > 0) {
				known.put(e.number(), e);
			} else {
				known.remove(e.number());
			}
		}
		changes++;
	}

	private int sorting() {
		return site == null ? 2 * WarehouseBlockEntity.Sort.NAME.ordinal() : 2 * site.sort().ordinal() + (site.backwards() ? 1 : 0);
	}

	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		if (!(player instanceof ServerPlayer to) || !stillValid(player)) {
			return;
		}
		int nowStored = stock.stored();
		int nowMost = stock.most();
		int nowEnergy = site == null ? 0 : (int) site.energy();
		boolean numbersChanged = first || nowStored != stored || nowMost != most || nowEnergy != energy || sorting() != 2 * sort.ordinal() + (backwards ? 1 : 0);
		List<Entry> changed = new ArrayList<>();
		if (first || stock.version() != seen) {
			seen = stock.version();
			Object2IntMap<ItemStack> now = stock.all();
			for (Object2IntMap.Entry<ItemStack> e : now.object2IntEntrySet()) {
				int number = numbers.computeIfAbsent(e.getKey(), k -> numbers.size());
				Entry old = known.get(number);
				if (old == null || old.count() != e.getIntValue()) {
					changed.add(new Entry(number, e.getKey(), e.getIntValue()));
				}
			}
			for (Entry old : known.values()) {
				if (!now.containsKey(old.stack())) {
					changed.add(new Entry(old.number(), old.stack(), 0));
				}
			}
		}
		if (numbersChanged || !changed.isEmpty()) {
			first = false;
			for (int i = 0; i == 0 || i < changed.size(); i += AT_ONCE) {
				var part = new AWAutomationNetwork.StockChange(containerId, nowStored, nowMost, nowEnergy, sorting(), List.copyOf(changed.subList(Math.min(i, changed.size()), Math.min(i + AT_ONCE, changed.size()))));
				show(part);
				PacketDistributor.sendToPlayer(to, part);
			}
		}
	}

	// ---- what players do

	/**
	 * As in 1.12.2: with something on the cursor, that goes in. Otherwise a stack comes out, or half of one with the right button; with shift the
	 * stack goes to the inventory, and with shift and the right button one more comes to the cursor.
	 *
	 * @param number of a kind of thing, or -1 beside all of them
	 */
	public void click(int number, boolean shift, boolean right) {
		if (!stillValid(player)) {
			return;
		}
		ItemStack carried = getCarried();
		if (!shift && !carried.isEmpty()) {
			carried.shrink(stock.insert(carried, carried.getCount(), false));
			setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
			return;
		}
		Entry wanted = known.get(number);
		if (wanted == null) {
			return;
		}
		ItemStack like = wanted.stack();
		boolean same = ItemStack.isSameItemSameComponents(carried, like);
		if (shift && right) {
			if (carried.isEmpty() || same && carried.getCount() < carried.getMaxStackSize()) {
				int taken = stock.extract(like, 1);
				if (taken > 0) {
					setCarried(like.copyWithCount(carried.getCount() + taken));
				}
			}
			return;
		}
		int many = Math.min(like.getMaxStackSize(), stock.count(like));
		many = right ? (many + 1) / 2 : many;
		int taken = stock.extract(like, many);
		if (taken <= 0) {
			return;
		}
		ItemStack got = like.copyWithCount(taken);
		if (shift) {
			player.getInventory().add(got);
			if (!got.isEmpty()) {
				got.shrink(stock.insert(got, got.getCount(), false));
			}
			if (!got.isEmpty()) {
				player.drop(got, false);
			}
		} else {
			setCarried(got);
		}
	}

	@Override
	public boolean clickMenuButton(Player player, int button) {
		if (site == null || !stillValid(player)) {
			return false;
		}
		switch (button) {
			case BUTTON_SORT -> site.sort(WarehouseBlockEntity.Sort.values()[(site.sort().ordinal() + 1) % WarehouseBlockEntity.Sort.values().length], site.backwards());
			case BUTTON_ORDER -> site.sort(site.sort(), !site.backwards());
			case BUTTON_AREA -> player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new WorkSiteMenu(id, inventory, site), site.getDisplayName()), site.getBlockPos());
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!player.level().isClientSide && slot.hasItem() && stillValid(player)) {
			ItemStack stack = slot.getItem().copy();
			stack.shrink(stock.insert(stack, stack.getCount(), false));
			slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
		}
		return ItemStack.EMPTY; // once is enough
	}

	@Override
	protected BlockEntity block() {
		return block;
	}

	@Override
	protected boolean mayUse(Player player) {
		return site != null ? site.mayUse(player) : part.mayUse(player);
	}
}
