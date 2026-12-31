package net.shadowmage.ancientwarfare.automation.warehouse;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.shadowmage.ancientwarfare.core.menu.CraftingMenu;

/** Its storage is the warehouse. */
public class WarehouseCraftingMenu extends CraftingMenu<WarehouseCraftingBlockEntity> {
	public WarehouseCraftingMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, find(WarehouseCraftingBlockEntity.class, inventory, buf));
	}

	WarehouseCraftingMenu(int id, Inventory inventory, WarehouseCraftingBlockEntity station) {
		super(Storages.CRAFTING_MENU.get(), id, inventory, station, station.matrix, null, 84);
	}

	@Override
	protected boolean takeFromStorage(ItemStack wanted) {
		return station.warehouse() != null && station.warehouse().extract(wanted, 1) == 1;
	}

	@Override
	protected ItemStack putAway(ItemStack stack) {
		if (station.warehouse() != null) {
			stack.shrink(station.warehouse().insert(stack, stack.getCount(), false));
		}
		return stack;
	}

	@Override
	protected Shelf shelf() {
		WarehouseBlockEntity warehouse = station.warehouse();
		Pile out = new Pile();
		Pile in = new Pile();
		return new Shelf() {
			@Override
			public ItemStack takeOne(Ingredient wanted) {
				if (warehouse != null) {
					for (Object2IntMap.Entry<ItemStack> e : warehouse.all().object2IntEntrySet()) {
						if (wanted.test(e.getKey()) && e.getIntValue() > out.things.getInt(e.getKey())) {
							out.add(e.getKey(), 1);
							return e.getKey().copy();
						}
					}
				}
				return ItemStack.EMPTY;
			}

			@Override
			public ItemStack put(ItemStack stack) {
				if (warehouse == null || stack.isEmpty()) {
					return stack;
				}
				// each kind is looked at alone; together they may be too many, and then the rest of them falls to the player's feet
				int fits = Math.min(stack.getCount(), warehouse.insert(stack, stack.getCount() + in.total(), true) - in.total());
				if (fits <= 0) {
					return stack;
				}
				in.add(stack, fits);
				return stack.copyWithCount(stack.getCount() - fits);
			}

			@Override
			public void commit() {
				out.things.object2IntEntrySet().forEach(e -> warehouse.extract(e.getKey(), e.getIntValue()));
				in.things.object2IntEntrySet().forEach(e -> {
					int left = e.getIntValue() - warehouse.insert(e.getKey(), e.getIntValue(), false);
					if (left > 0) {
						player.drop(e.getKey().copyWithCount(left), false);
					}
				});
			}
		};
	}
}
