package net.shadowmage.ancientwarfare.automation.warehouse;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.shadowmage.ancientwarfare.core.menu.CraftingMenu;

import javax.annotation.Nullable;

/** Pattern, book, resources, products. The button crafts once by hand, without energy, as in 1.12.2. */
public class AutoCraftingMenu extends AbstractContainerMenu {
	public static final int MATRIX = 2, PRODUCTS = 11, RESOURCES = 20, PLAYER = 38;
	@Nullable
	private final AutoCraftingBlockEntity site;
	private final Player player;
	private final SimpleContainer shown = new SimpleContainer(1);
	private final DataSlot energy = DataSlot.standalone();
	private final DataSlot choices = DataSlot.standalone();
	private int seen = -1;
	private int untilLook;

	public AutoCraftingMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof AutoCraftingBlockEntity site ? site : null);
	}

	AutoCraftingMenu(int id, Inventory inventory, AutoCraftingBlockEntity site) {
		super(Storages.AUTO_CRAFTING_MENU.get(), id);
		this.site = site;
		this.player = inventory.player;
		addSlot(new Slot(shown, 0, 124, 26) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}

			@Override
			public boolean mayPickup(Player player) {
				return false;
			}
		});
		addSlot(new SlotItemHandler(site.book, 0, 8, 17));
		for (int i = 0; i < 9; i++) {
			addSlot(new SlotItemHandler(site.matrix, i, 35 + i % 3 * 18, 17 + i / 3 * 18));
		}
		for (int i = 0; i < 9; i++) {
			addSlot(new SlotItemHandler(site.products, i, 8 + i * 18, 77) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return false;
				}
			});
		}
		for (int i = 0; i < 18; i++) {
			addSlot(new SlotItemHandler(site.resources, i, 8 + i % 9 * 18, 99 + i / 9 * 18));
		}
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(inventory, 9 + row * 9 + col, 8 + col * 18, 148 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(inventory, col, 8 + col * 18, 206));
		}
		addDataSlot(energy);
		addDataSlot(choices);
	}

	public int energy() {
		return energy.get();
	}

	public int choices() {
		return choices.get();
	}

	@Override
	public void broadcastChanges() {
		if (player.level() instanceof ServerLevel level) {
			energy.set((int) site.energy());
			if (seen != site.revision() || --untilLook <= 0) {
				seen = site.revision();
				untilLook = 20;
				Recipe<CraftingInput> recipe = site.recipe();
				choices.set(site.choices());
				shown.setItem(0, recipe == null ? ItemStack.EMPTY : recipe.assemble(CraftingInput.of(3, 3, java.util.stream.IntStream.range(0, 9).mapToObj(site.matrix::getStackInSlot).toList()), level.registryAccess()));
			}
		}
		super.broadcastChanges();
	}

	@Override
	public boolean clickMenuButton(Player player, int button) {
		return stillValid(player) && player.level() instanceof ServerLevel level && switch (button) {
			case 0 -> site.craft(level);
			case CraftingMenu.PREVIOUS -> site.turn(-1);
			case CraftingMenu.NEXT -> site.turn(1);
			default -> false;
		};
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		if (index == 0 || stack.isEmpty() || !(index < PLAYER ? moveItemStackTo(stack, PLAYER, slots.size(), true) : moveItemStackTo(stack, 1, 2, false) || moveItemStackTo(stack, RESOURCES, PLAYER, false))) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return before;
	}

	@Override
	public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
		return slot.container != shown && super.canTakeItemForPickAll(stack, slot);
	}

	@Override
	public boolean stillValid(Player player) {
		return !site.isRemoved() && player.canInteractWithBlock(site.getBlockPos(), 4.0D) && (player.level().isClientSide || site.mayUse(player));
	}
}
