package net.shadowmage.ancientwarfare.automation.chunk;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;

import javax.annotation.Nullable;

/** 25 chunks, one number each. A click is one of the game's own menu buttons. */
public class ChunkLoaderMenu extends AbstractContainerMenu {
	@Nullable
	private final ChunkLoaderBlockEntity loader;
	private final ContainerData chunks;

	public ChunkLoaderMenu(int id, Inventory inventory) {
		this(id, inventory, null);
	}

	ChunkLoaderMenu(int id, Inventory inventory, @Nullable ChunkLoaderBlockEntity loader) {
		super(AncientWarfareAutomation.LOADER_MENU.get(), id);
		this.loader = loader;
		int n = ChunkLoaderBlockEntity.WIDE * ChunkLoaderBlockEntity.WIDE;
		chunks = loader == null ? new SimpleContainerData(n) : new ContainerData() {
			@Override
			public int get(int i) {
				return loader.isKept(i) ? 1 : 0;
			}

			@Override
			public void set(int i, int value) {}

			@Override
			public int getCount() {
				return n;
			}
		};
		addDataSlots(chunks);
	}

	public boolean isKept(int chunk) {
		return chunks.get(chunk) == 1;
	}

	@Override
	public boolean clickMenuButton(Player player, int chunk) {
		if (loader == null || !stillValid(player)) {
			return false;
		}
		loader.turn(chunk);
		return true;
	}

	@Override
	public boolean stillValid(Player player) {
		return loader == null || !loader.isRemoved() && player.canInteractWithBlock(loader.getBlockPos(), 4.0D);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slot) {
		return ItemStack.EMPTY;
	}
}
