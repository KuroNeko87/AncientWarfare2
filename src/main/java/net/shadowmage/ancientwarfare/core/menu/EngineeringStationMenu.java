package net.shadowmage.ancientwarfare.core.menu;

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
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.inventory.CraftingContainer;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.shadowmage.ancientwarfare.core.blockentity.EngineeringStationBlockEntity;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.crafting.HandlerCraftingContainer;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.research.ResearchData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** Crafts normal and research recipes. Items come from the bench's storage first, then from the grid. */
public class EngineeringStationMenu extends StationMenu<EngineeringStationBlockEntity> {
	public static final int RESULT = 0, BOOK = 1, MATRIX_START = 2, STORAGE_START = 11, PLAYER_START = 29, PLAYER_END = 65;

	public enum TransferResult {DONE, INVALID, LOCKED, MISSING_ITEMS, NO_ROOM}

	private final ResultContainer result = new ResultContainer();
	private final CraftingContainer matrix;
	private int seenRevision = -1;
	private boolean seenResearchEnabled;
	private int seenCompleted = -1;

	public EngineeringStationMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, find(EngineeringStationBlockEntity.class, inventory, buf));
	}

	public EngineeringStationMenu(int id, Inventory inventory, EngineeringStationBlockEntity station) {
		super(AWCoreRegistries.ENGINEERING_STATION_MENU.get(), id, inventory, station);
		matrix = new HandlerCraftingContainer(station.matrix);
		addSlot(new OutputSlot(result, 0, 124, 35));
		addSlot(new SlotItemHandler(station.book, 0, 8, 17));
		for (int i = 0; i < 9; i++) {
			addSlot(new SlotItemHandler(station.matrix, i, 35 + i % 3 * 18, 17 + i / 3 * 18));
		}
		for (int i = 0; i < 18; i++) {
			addSlot(new SlotItemHandler(station.storage, i, 8 + i % 9 * 18, 77 + i / 9 * 18));
		}
		addPlayerSlots(inventory, 8, 126);
	}

	@Nullable
	private Recipe<CraftingInput> findRecipe() {
		if (!(player instanceof ServerPlayer serverPlayer) || matrix.isEmpty()) {
			return null;
		}
		for (RecipeHolder<ResearchRecipe> holder : serverPlayer.server.getRecipeManager().getRecipesFor(AWCoreRegistries.RESEARCH_CRAFTING.get(), matrix.asCraftInput(), player.level())) {
			ResearchRecipe recipe = holder.value();
			if (ResearchData.isUnlocked(serverPlayer.server, researcher(), recipe.research())) {
				return recipe;
			}
		}
		return serverPlayer.server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, matrix.asCraftInput(), player.level()).map(RecipeHolder::value).orElse(null);
	}

	private ItemStack currentResult() {
		Recipe<CraftingInput> recipe = findRecipe();
		ItemStack stack = recipe == null ? ItemStack.EMPTY : recipe.assemble(matrix.asCraftInput(), player.level().registryAccess());
		return stack.isItemEnabled(player.level().enabledFeatures()) ? stack : ItemStack.EMPTY;
	}

	private void refreshResult() {
		result.setItem(0, currentResult());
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
			ItemStack inGrid = station.matrix.getStackInSlot(i);
			if (!inGrid.isEmpty() && !takeFromStorage(inGrid)) {
				station.matrix.extractItem(i, 1, false);
			}
			ItemStack left = remaining.get(i);
			if (!left.isEmpty()) {
				if (station.matrix.getStackInSlot(i).isEmpty()) {
					station.matrix.setStackInSlot(i, left);
				} else {
					ItemHandlerHelper.giveItemToPlayer(player, ItemHandlerHelper.insertItemStacked(station.storage, left, false));
				}
			}
		}
	}

	private boolean takeFromStorage(ItemStack wanted) {
		for (int i = 0; i < station.storage.getSlots(); i++) {
			if (ItemStack.isSameItemSameComponents(wanted, station.storage.getStackInSlot(i))) {
				return !station.storage.extractItem(i, 1, false).isEmpty();
			}
		}
		return false;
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
			moved = moveItemStackTo(stack, PLAYER_START, PLAYER_END, index == RESULT);
		} else if (index < STORAGE_START) {
			moved = moveItemStackTo(stack, STORAGE_START, PLAYER_START, false) || moveItemStackTo(stack, PLAYER_START, PLAYER_END, false);
		} else if (index < PLAYER_START) {
			moved = moveItemStackTo(stack, PLAYER_START, PLAYER_END, false);
		} else {
			moved = moveItemStackTo(stack, BOOK, BOOK + 1, false) || moveItemStackTo(stack, STORAGE_START, PLAYER_START, false);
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

	private boolean fitsInPlayerInventory(ItemStack stack) {
		int left = stack.getCount();
		for (int i = PLAYER_START; i < PLAYER_END && left > 0; i++) {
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
				|| !(player.server.getRecipeManager().byKey(recipeId).map(RecipeHolder::value).orElse(null) instanceof ResearchRecipe recipe)) {
			return TransferResult.INVALID;
		}
		if (!ResearchData.isUnlocked(player.server, researcher(), recipe.research())) {
			return TransferResult.LOCKED;
		}
		ItemStackHandler oldGrid = copyOf(station.matrix);
		ItemStackHandler storage = copyOf(station.storage);
		ItemStackHandler inventory = new ItemStackHandler(36);
		for (int i = 0; i < 36; i++) {
			inventory.setStackInSlot(i, player.getInventory().getItem(i).copy());
		}
		List<ItemStack> newGrid = new ArrayList<>(9);
		for (Ingredient ingredient : recipe.grid()) {
			ItemStack found = ItemStack.EMPTY;
			if (!ingredient.isEmpty()) {
				for (ItemStackHandler source : List.of(oldGrid, storage, inventory)) {
					found = takeOne(source, ingredient);
					if (!found.isEmpty()) {
						break;
					}
				}
				if (found.isEmpty()) {
					return TransferResult.MISSING_ITEMS;
				}
			}
			newGrid.add(found);
		}
		for (int i = 0; i < 9; i++) {
			ItemStack left = ItemHandlerHelper.insertItemStacked(storage, oldGrid.getStackInSlot(i), false);
			if (!ItemHandlerHelper.insertItemStacked(inventory, left, false).isEmpty()) {
				return TransferResult.NO_ROOM;
			}
		}
		for (int i = 0; i < 9; i++) {
			station.matrix.setStackInSlot(i, newGrid.get(i));
		}
		for (int i = 0; i < 18; i++) {
			station.storage.setStackInSlot(i, storage.getStackInSlot(i));
		}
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
