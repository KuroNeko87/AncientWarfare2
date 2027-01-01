package net.shadowmage.ancientwarfare.core.menu;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.inventory.CraftingContainer;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.shadowmage.ancientwarfare.core.blockentity.StationBlockEntity;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.crafting.HandlerCraftingContainer;
import net.shadowmage.ancientwarfare.core.crafting.RecipeChoice;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.research.ResearchData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * A grid for normal and research recipes with a book beside it. Items come from the storage of the bench first, then from the grid. What the
 * storage is, places of its own or a whole warehouse, is up to the kind of bench.
 */
public abstract class CraftingMenu<T extends StationBlockEntity> extends StationMenu<T> {
	public static final int RESULT = 0, BOOK = 1, MATRIX_START = 2, STORAGE_START = 11;

	/** Buttons where several recipes fit. */
	public static final int PREVIOUS = 1, NEXT = 2;

	public enum TransferResult {DONE, INVALID, LOCKED, MISSING_ITEMS, NO_ROOM}

	private final DataSlot choices = DataSlot.standalone();
	private final ResultContainer result = new ResultContainer();
	private final CraftingContainer matrix;
	private int seenRevision = -1;
	private boolean seenResearchEnabled;
	private int seenCompleted = -1;

	private final ItemStackHandler grid;
	private final int playerStart;
	private final int playerY;

	/** @param slots the storage, if it is shown as slots */
	protected CraftingMenu(MenuType<?> type, int id, Inventory inventory, T station, ItemStackHandler grid, @Nullable ItemStackHandler slots, int playerY) {
		super(type, id, inventory, station);
		this.grid = grid;
		this.playerY = playerY;
		matrix = new HandlerCraftingContainer(grid);
		addSlot(new OutputSlot(result, 0, 124, 35));
		addSlot(new SlotItemHandler(station.book, 0, 8, 17));
		for (int i = 0; i < 9; i++) {
			addSlot(new SlotItemHandler(grid, i, 35 + i % 3 * 18, 17 + i / 3 * 18));
		}
		for (int i = 0; slots != null && i < slots.getSlots(); i++) {
			addSlot(new SlotItemHandler(slots, i, 8 + i % 9 * 18, 77 + i / 9 * 18));
		}
		playerStart = this.slots.size();
		addPlayerSlots(inventory, 8, playerY);
		addDataSlot(choices);
	}

	/** Where the player's own things begin in the window. */
	public int playerY() {
		return playerY;
	}

	/** Takes one of these out of the storage. */
	protected abstract boolean takeFromStorage(ItemStack wanted);

	/** @return what the storage has no room for */
	protected abstract ItemStack putAway(ItemStack stack);

	/** The storage as somewhere to try things out. */
	protected abstract Shelf shelf();

	/** Something to take from and put into on trial. Nothing really happens before {@link #commit}. */
	public interface Shelf {
		ItemStack takeOne(Ingredient wanted);

		/** @return what does not fit */
		ItemStack put(ItemStack stack);

		void commit();

		static Shelf of(ItemStackHandler real) {
			ItemStackHandler copy = copyOf(real);
			return new Shelf() {
				@Override
				public ItemStack takeOne(Ingredient wanted) {
					return CraftingMenu.takeOne(copy, wanted);
				}

				@Override
				public ItemStack put(ItemStack stack) {
					return ItemHandlerHelper.insertItemStacked(copy, stack, false);
				}

				@Override
				public void commit() {
					for (int i = 0; i < copy.getSlots(); i++) {
						real.setStackInSlot(i, copy.getStackInSlot(i));
					}
				}
			};
		}
	}

	@Nullable
	private Recipe<CraftingInput> findRecipe() {
		return player.level() instanceof ServerLevel level ? RecipeChoice.find(level, matrix.asCraftInput(), researcher(), station.recipe()) : null;
	}

	/** How many recipes fit, for the buttons on the client. */
	public int choices() {
		return choices.get();
	}

	@Override
	public boolean clickMenuButton(Player player, int button) {
		if (button != PREVIOUS && button != NEXT || !stillValid(player) || !(player.level() instanceof ServerLevel level)) {
			return false;
		}
		ResourceLocation to = RecipeChoice.turn(level, matrix.asCraftInput(), researcher(), station.recipe(), button == NEXT ? 1 : -1);
		if (to != null) {
			station.choose(to);
		}
		return to != null;
	}

	private ItemStack currentResult() {
		Recipe<CraftingInput> recipe = findRecipe();
		ItemStack stack = recipe == null ? ItemStack.EMPTY : recipe.assemble(matrix.asCraftInput(), player.level().registryAccess());
		return stack.isItemEnabled(player.level().enabledFeatures()) ? stack : ItemStack.EMPTY;
	}

	private void refreshResult() {
		result.setItem(0, currentResult());
		choices.set(player.level() instanceof ServerLevel level ? RecipeChoice.all(level, matrix.asCraftInput(), researcher()).size() : 0);
		seenRevision = station.revision();
	}

	@Override
	public void broadcastChanges() {
		if (player instanceof ServerPlayer serverPlayer) {
			boolean enabled = AWCoreConfig.researchEnabled();
			int completed = researcher() == null ? 0 : ResearchData.get(serverPlayer.server).entry(researcher()).completed().hashCode();
			if (seenRevision != station.revision() || enabled != seenResearchEnabled || completed != seenCompleted) {
				seenResearchEnabled = enabled;
				seenCompleted = completed;
				refreshResult();
			}
		}
		super.broadcastChanges();
	}

	/** Server only. Uses up one set of ingredients for the recipe that is on the grid right now. */
	private void consumeIngredients() {
		Recipe<CraftingInput> recipe = findRecipe();
		if (recipe == null) {
			return;
		}
		CommonHooks.setCraftingPlayer(player);
		CraftingInput.Positioned input = matrix.asPositionedCraftInput();
		NonNullList<ItemStack> remaining = NonNullList.withSize(9, ItemStack.EMPTY);
		NonNullList<ItemStack> leftovers = recipe.getRemainingItems(input.input()); // only as large as the used part of the grid
		for (int i = 0; i < leftovers.size(); i++) {
			remaining.set((input.top() + i / input.input().width()) * 3 + input.left() + i % input.input().width(), leftovers.get(i));
		}
		CommonHooks.setCraftingPlayer(null);
		for (int i = 0; i < 9; i++) {
			ItemStack inGrid = grid.getStackInSlot(i);
			if (!inGrid.isEmpty() && !takeFromStorage(inGrid)) {
				grid.extractItem(i, 1, false);
			}
			ItemStack left = remaining.get(i);
			if (!left.isEmpty()) {
				if (grid.getStackInSlot(i).isEmpty()) {
					grid.setStackInSlot(i, left);
				} else {
					ItemHandlerHelper.giveItemToPlayer(player, putAway(left));
				}
			}
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem() || index == RESULT && (!slot.mayPickup(player) || !fitsInPlayerInventory(slot.getItem()))) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem().copy();
		ItemStack original = stack.copy();
		boolean moved;
		if (index < MATRIX_START) {
			moved = moveItemStackTo(stack, playerStart, slots.size(), index == RESULT);
		} else if (index < STORAGE_START) {
			moved = storage(stack) || moveItemStackTo(stack, playerStart, slots.size(), false);
		} else if (index < playerStart) {
			moved = moveItemStackTo(stack, playerStart, slots.size(), false);
		} else {
			moved = moveItemStackTo(stack, BOOK, BOOK + 1, false) || storage(stack);
		}
		if (!moved) {
			return ItemStack.EMPTY;
		}
		if (index == RESULT) {
			slot.set(ItemStack.EMPTY);
			slot.onTake(player, original.copy());
		} else {
			slot.setByPlayer(stack);
		}
		return original;
	}

	private boolean storage(ItemStack stack) {
		if (playerStart > STORAGE_START) {
			return moveItemStackTo(stack, STORAGE_START, playerStart, false);
		}
		int before = stack.getCount();
		if (!player.level().isClientSide) {
			stack.setCount(putAway(stack.copy()).getCount());
		}
		return stack.getCount() != before;
	}

	private boolean fitsInPlayerInventory(ItemStack stack) {
		int left = stack.getCount();
		for (int i = playerStart; i < slots.size() && left > 0; i++) {
			ItemStack there = slots.get(i).getItem();
			if (there.isEmpty()) {
				return true;
			}
			if (ItemStack.isSameItemSameComponents(there, stack)) {
				left -= Math.max(0, there.getMaxStackSize() - there.getCount());
			}
		}
		return left <= 0;
	}

	@Override
	public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
		return slot.container != result && super.canTakeItemForPickAll(stack, slot);
	}

	/**
	 * Puts one set of a recipe's ingredients on the grid (used by recipe viewers). Everything is worked out on copies
	 * first, so a request that cannot finish changes nothing. The client only sends a recipe ID; nothing else is trusted.
	 */
	public TransferResult transferRecipe(ServerPlayer player, ResourceLocation recipeId) {
		if (player.containerMenu != this || !stillValid(player)
				|| !(player.server.getRecipeManager().byKey(recipeId).map(RecipeHolder::value).orElse(null) instanceof Recipe<?> recipe)) {
			return TransferResult.INVALID;
		}
		NonNullList<Ingredient> wanted;
		if (recipe instanceof ResearchRecipe gated) {
			if (!ResearchData.isUnlocked(player.server, researcher(), gated.research())) {
				return TransferResult.LOCKED;
			}
			wanted = gated.grid();
		} else if (recipe instanceof CraftingRecipe plain && !plain.isSpecial() && plain.canCraftInDimensions(3, 3)) {
			wanted = ResearchRecipe.grid(plain);
		} else {
			return TransferResult.INVALID;
		}
		ItemStackHandler old = copyOf(grid);
		Shelf storage = shelf();
		ItemStackHandler inventory = new ItemStackHandler(36);
		for (int i = 0; i < 36; i++) {
			inventory.setStackInSlot(i, player.getInventory().getItem(i).copy());
		}
		List<ItemStack> now = new ArrayList<>(9);
		for (Ingredient ingredient : wanted) {
			ItemStack found = ItemStack.EMPTY;
			if (!ingredient.isEmpty()) {
				found = takeOne(old, ingredient);
				found = found.isEmpty() ? storage.takeOne(ingredient) : found;
				found = found.isEmpty() ? takeOne(inventory, ingredient) : found;
				if (found.isEmpty()) {
					return TransferResult.MISSING_ITEMS;
				}
			}
			now.add(found);
		}
		for (int i = 0; i < 9; i++) {
			if (!ItemHandlerHelper.insertItemStacked(inventory, storage.put(old.getStackInSlot(i)), false).isEmpty()) {
				return TransferResult.NO_ROOM;
			}
		}
		for (int i = 0; i < 9; i++) {
			grid.setStackInSlot(i, now.get(i));
		}
		storage.commit();
		station.choose(recipeId); // that one and no other that looks the same
		for (int i = 0; i < 36; i++) {
			player.getInventory().setItem(i, inventory.getStackInSlot(i));
		}
		broadcastChanges();
		return TransferResult.DONE;
	}

	private static ItemStack takeOne(ItemStackHandler source, Ingredient ingredient) {
		for (int i = 0; i < source.getSlots(); i++) {
			if (ingredient.test(source.getStackInSlot(i))) {
				return source.extractItem(i, 1, false);
			}
		}
		return ItemStack.EMPTY;
	}

	private static ItemStackHandler copyOf(ItemStackHandler source) {
		ItemStackHandler copy = new ItemStackHandler(source.getSlots());
		for (int i = 0; i < source.getSlots(); i++) {
			copy.setStackInSlot(i, source.getStackInSlot(i).copy());
		}
		return copy;
	}

	private class OutputSlot extends Slot {
		OutputSlot(Container container, int slot, int x, int y) {
			super(container, slot, x, y);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return false;
		}

		/** Another player may have changed the bench since the result was shown, so the server checks again. */
		@Override
		public boolean mayPickup(Player player) {
			return player.level().isClientSide || !getItem().isEmpty() && ItemStack.matches(getItem(), currentResult());
		}

		@Override
		public void onTake(Player player, ItemStack stack) {
			if (!player.level().isClientSide) {
				stack.onCraftedBy(player.level(), player, stack.getCount());
				EventHooks.firePlayerCraftingEvent(player, stack, matrix);
				consumeIngredients();
				refreshResult();
			}
		}
	}
}
