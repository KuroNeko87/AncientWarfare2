package net.shadowmage.ancientwarfare.automation.warehouse;

import net.shadowmage.ancientwarfare.core.crafting.CountedRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.site.Store;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;
import net.shadowmage.ancientwarfare.core.crafting.RecipeChoice;
import net.shadowmage.ancientwarfare.core.item.ResearchBookItem;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Makes the same thing again and again: the grid shows how, the 18 places hold what it is made from. The book in it says whose research counts. */
public class AutoCraftingBlockEntity extends WorkSiteBlockEntity {
	/** The pattern. These things are not used up, except by being taken away. */
	public final ItemStackHandler matrix = own(9);
	public final ItemStackHandler resources = own(18);
	public final ItemStackHandler products = own(9);
	public final ItemStackHandler book = new ItemStackHandler(1) {
		@Override
		public boolean isItemValid(int slot, ItemStack stack) {
			return ResearchBookItem.researcher(stack) != null;
		}

		@Override
		protected void onContentsChanged(int slot) {
			changed();
		}
	};
	/** What pipes see: nothing can be put in, everything can be taken. */
	private final IItemHandler outlet = new net.neoforged.neoforge.items.wrapper.RangedWrapper(products, 0, 9) {
		@Override
		public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
			return stack;
		}

		@Override
		public boolean isItemValid(int slot, ItemStack stack) {
			return false;
		}
	};
	private int revision;
	/** The recipe somebody chose where several fit the pattern. */
	@Nullable
	private ResourceLocation chosen;
	/** The revision at which there was nothing to do, so that recipes are not looked for all the time. */
	private int idleAt = -1;
	private long idleSince;

	public AutoCraftingBlockEntity(BlockPos pos, BlockState state) {
		super(Storages.AUTO_CRAFTING_ENTITY.get(), pos, state);
	}

	private ItemStackHandler own(int size) {
		return new ItemStackHandler(size) {
			@Override
			protected void onContentsChanged(int slot) {
				changed();
			}
		};
	}

	private void changed() {
		revision++;
		setChanged();
	}

	public int revision() {
		return revision;
	}

	@Override
	public WorkType getWorkType() {
		return WorkType.CRAFTING;
	}

	@Override
	public boolean uses(Store store) {
		return false;
	}

	@Override
	public boolean hasFields() {
		return false;
	}

	/** It needs no room beside itself. */
	@Override
	public boolean hasArea() {
		return false;
	}

	@Override
	protected void areaChanged() {}

	@Override
	protected boolean isPlant(ItemStack stack) {
		return false;
	}

	@Override
	protected boolean isTool(ItemStack stack) {
		return false;
	}

	@Override
	protected Set<SiteUpgrade> possibleUpgrades() {
		return EnumSet.of(SiteUpgrade.ENCHANTED_TOOLS_1, SiteUpgrade.ENCHANTED_TOOLS_2, SiteUpgrade.TOOL_QUALITY_1, SiteUpgrade.TOOL_QUALITY_2, SiteUpgrade.TOOL_QUALITY_3);
	}

	@Nullable
	@Override
	public IItemHandler through(@Nullable Direction side) {
		return side == null ? null : side == Direction.DOWN ? outlet : resources;
	}

	// ---- crafting

	private record Plan(ItemStackHandler resources, ItemStackHandler products) {}

	@Nullable
	public Recipe<CraftingInput> recipe() {
		return level instanceof ServerLevel server ? RecipeChoice.find(server, input(), ResearchBookItem.researcher(book.getStackInSlot(0)), chosen) : null;
	}

	private CraftingInput input() {
		return CraftingInput.of(3, 3, java.util.stream.IntStream.range(0, 9).mapToObj(matrix::getStackInSlot).toList());
	}

	int choices() {
		return level instanceof ServerLevel server ? RecipeChoice.all(server, input(), ResearchBookItem.researcher(book.getStackInSlot(0))).size() : 0;
	}

	boolean turn(int by) {
		ResourceLocation to = level instanceof ServerLevel server ? RecipeChoice.turn(server, input(), ResearchBookItem.researcher(book.getStackInSlot(0)), chosen, by) : null;
		if (to != null) {
			chosen = to;
			changed();
		}
		return to != null;
	}

	/**
	 * Works everything out on copies. For each place of the grid it takes the same thing as shown there, or something else that the recipe accepts
	 * there. A thing that would come back unchanged, such as a mould, may also be the one on the grid itself.
	 */
	@Nullable
	private Plan plan(ServerLevel level) {
		Recipe<CraftingInput> recipe = recipe();
		if (recipe == null) {
			return null;
		}
		NonNullList<ItemStack> shown = NonNullList.withSize(9, ItemStack.EMPTY);
		for (int i = 0; i < 9; i++) {
			shown.set(i, matrix.getStackInSlot(i).copy());
		}
		CraftingInput.Positioned as = CraftingInput.ofPositioned(3, 3, shown);
		int[] cost = CountedRecipe.cost(recipe, as.input());
		for (int i = 0; i < 9; i++) {
			if (!shown.get(i).isEmpty()) {
				shown.get(i).setCount(cost[(i / 3 - as.top()) * as.input().width() + i % 3 - as.left()]);
			}
		}
		as = CraftingInput.ofPositioned(3, 3, shown);
		ItemStack wanted = recipe.assemble(as.input(), level.registryAccess());
		if (wanted.isEmpty() || !wanted.isItemEnabled(level.enabledFeatures())) {
			return null;
		}
		NonNullList<ItemStack> back = recipe.getRemainingItems(as.input());
		ItemStackHandler from = copy(resources);
		boolean[] shownIsUsed = new boolean[9];
		for (int i = 0; i < 9; i++) {
			ItemStack like = shown.get(i);
			if (like.isEmpty()) {
				continue;
			}
			boolean found = take(from, like);
			int place = (i / 3 - as.top()) * as.input().width() + i % 3 - as.left();
			if (!found && ItemStack.matches(back.get(place), like)) {
				shownIsUsed[i] = true;
				continue;
			}
			for (int k = 0; k < from.getSlots() && !found; k++) {
				if (!from.getStackInSlot(k).isEmpty()) {
					shown.set(i, from.getStackInSlot(k).copyWithCount(like.getCount()));
					found = recipe.matches(CraftingInput.of(3, 3, shown), level) && take(from, shown.get(i));
				}
			}
			if (!found) {
				return null;
			}
		}
		as = CraftingInput.ofPositioned(3, 3, shown);
		if (!recipe.matches(as.input(), level)) {
			return null;
		}
		ItemStack made = recipe.assemble(as.input(), level.registryAccess());
		if (made.isEmpty()) {
			return null;
		}
		back = recipe.getRemainingItems(as.input());
		List<ItemStack> rest = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			int row = i / 3 - as.top();
			int col = i % 3 - as.left();
			if (!shownIsUsed[i] && row >= 0 && col >= 0 && col < as.input().width() && row < as.input().height()) {
				rest.add(back.get(row * as.input().width() + col).copy());
			}
		}
		ItemStackHandler to = copy(products);
		if (!ItemHandlerHelper.insertItemStacked(to, made, false).isEmpty()) {
			return null;
		}
		for (ItemStack r : rest) {
			// what goes in again, such as a worn tool, stays with the resources
			boolean again = shown.stream().anyMatch(s -> !r.isEmpty() && s.is(r.getItem()));
			ItemStack left = again ? ItemHandlerHelper.insertItemStacked(from, r, false) : r;
			if (!ItemHandlerHelper.insertItemStacked(to, left, false).isEmpty()) {
				return null;
			}
		}
		return new Plan(from, to);
	}

	/** All of it, from several places if need be, or nothing. */
	private static boolean take(ItemStackHandler from, ItemStack what) {
		int there = 0;
		for (int k = 0; k < from.getSlots(); k++) {
			there += ItemStack.isSameItemSameComponents(from.getStackInSlot(k), what) ? from.getStackInSlot(k).getCount() : 0;
		}
		int left = there < what.getCount() ? 0 : what.getCount();
		for (int k = 0; k < from.getSlots() && left > 0; k++) {
			if (ItemStack.isSameItemSameComponents(from.getStackInSlot(k), what)) {
				left -= from.extractItem(k, left, false).getCount();
			}
		}
		return there >= what.getCount();
	}

	private static ItemStackHandler copy(ItemStackHandler of) {
		ItemStackHandler copy = new ItemStackHandler(of.getSlots());
		for (int i = 0; i < of.getSlots(); i++) {
			copy.setStackInSlot(i, of.getStackInSlot(i).copy());
		}
		return copy;
	}

	/** @return false if something is missing or there is no room */
	public boolean craft(ServerLevel level) {
		Plan plan = plan(level);
		if (plan == null) {
			return false;
		}
		for (int i = 0; i < resources.getSlots(); i++) {
			resources.setStackInSlot(i, plan.resources.getStackInSlot(i));
		}
		for (int i = 0; i < products.getSlots(); i++) {
			products.setStackInSlot(i, plan.products.getStackInSlot(i));
		}
		return true;
	}

	@Nullable
	@Override
	protected Job next() {
		if (energy() <= 0.0D || idleAt == revision && level.getGameTime() - idleSince < 100) {
			return null; // research and datapacks may change without a word
		}
		if (!(level instanceof ServerLevel server) || plan(server) == null) {
			idleAt = revision;
			idleSince = level.getGameTime();
			return null;
		}
		return new Job(1.0D, this::craft);
	}

	@Override
	protected void spill() {
		for (ItemStackHandler part : List.of(book, matrix, resources, products)) {
			for (int i = 0; i < part.getSlots(); i++) {
				ItemStack stack = part.getStackInSlot(i);
				part.setStackInSlot(i, ItemStack.EMPTY);
				spill(stack);
			}
		}
		super.spill();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new AutoCraftingMenu(id, inventory, this);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.put("book", book.serializeNBT(registries));
		tag.put("matrix", matrix.serializeNBT(registries));
		tag.put("resourceInventory", resources.serializeNBT(registries));
		tag.put("outputInventory", products.serializeNBT(registries));
		if (chosen != null) {
			tag.putString("recipe", chosen.toString());
		}
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		load(book, tag, "book", registries);
		load(matrix, tag, "matrix", registries);
		load(resources, tag, "resourceInventory", registries);
		load(products, tag, "outputInventory", registries);
		chosen = tag.getString("recipe").isEmpty() ? null : ResourceLocation.tryParse(tag.getString("recipe"));
	}

	private static void load(ItemStackHandler into, CompoundTag tag, String key, HolderLookup.Provider registries) {
		if (tag.getCompound(key).getInt("Size") == into.getSlots()) {
			into.deserializeNBT(registries, tag.getCompound(key));
		}
	}
}
