package net.shadowmage.ancientwarfare.automation.warehouse;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.function.Consumer;
import net.shadowmage.ancientwarfare.core.api.Glance;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;

/** Holds things by number. With filters, the warehouse puts only those in, and before all storage without. */
public class StorageBlockEntity extends PartBlockEntity implements Stock, MenuProvider, Glance {
	private final Pile pile = new Pile();
	private int version;

	public StorageBlockEntity(BlockPos pos, BlockState state) {
		super(Storages.STORAGE_ENTITY.get(), pos, state);
	}

	@Override
	public int mostFilters() {
		return 10;
	}

	@Override
	protected void filtersChanged() {
		super.filtersChanged();
		Warehouses.lookAgain(this); // storage with filters comes first
	}

	boolean takes(ItemStack stack) {
		return filters().isEmpty() || filters().stream().anyMatch(f -> f.fits(stack));
	}

	@Override
	public Object2IntMap<ItemStack> all() {
		return Object2IntMaps.unmodifiable(pile.things);
	}

	@Override
	public int stored() {
		return pile.total();
	}

	@Override
	public int most() {
		return ((StorageBlock) getBlockState().getBlock()).most;
	}

	@Override
	public int count(ItemStack like) {
		return pile.things.getInt(like);
	}

	@Override
	public int insert(ItemStack like, int amount, boolean simulate) {
		int taken = like.isEmpty() ? 0 : Math.clamp(amount, 0, Math.max(0, most() - stored()));
		if (!simulate && taken > 0) {
			pile.add(like, taken);
			version++;
			touched();
		}
		return taken;
	}

	@Override
	public int extract(ItemStack like, int amount) {
		int taken = pile.take(like, amount);
		if (taken > 0) {
			version++;
			touched();
		}
		return taken;
	}

	@Override
	public int version() {
		return version;
	}

	/** Everything falls out, once. */
	void spill() {
		var things = List.copyOf(pile.things.object2IntEntrySet().stream().map(e -> Map.entry(e.getKey(), e.getIntValue())).toList());
		pile.clear();
		version++;
		things.forEach(e -> {
			ItemStack stack = e.getKey();
			for (int left = e.getValue(); left > 0; left -= stack.getMaxStackSize()) {
				Block.popResource(level, worldPosition, stack.copyWithCount(Math.min(left, stack.getMaxStackSize())));
			}
		});
	}

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new StockMenu(id, inventory, this, this, null);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.put("things", pile.save(registries));
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		pile.load(tag.getList("things", Tag.TAG_COMPOUND), registries);
		version++;
	}

	@Override
	public void glance(Player who, Consumer<Component> say) {
		if (mayUse(who)) {
			say.accept(Glance.line("stored", stored(), most()));
		}
	}
}
