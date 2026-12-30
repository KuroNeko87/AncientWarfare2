package net.shadowmage.ancientwarfare.structure.loot;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What each player has left in a chest or basket of which everyone gets their own share. */
public final class PersonalLoot {
	public static final int SLOTS = 27;

	private final Map<UUID, NonNullList<ItemStack>> items = new HashMap<>();

	/** Seen by one player only. Lid and sound still belong to the block. */
	public static final class View extends SimpleContainer {
		public final BlockEntity block;

		private View(BlockEntity block, NonNullList<ItemStack> items) {
			super(items.toArray(ItemStack[]::new));
			this.block = block;
			addListener(c -> {
				for (int i = 0; i < SLOTS; i++) {
					items.set(i, getItem(i));
				}
				block.setChanged();
			});
		}

		@Override
		public boolean stillValid(Player player) {
			return Container.stillValidBlockEntity(block, player);
		}

		@Override
		public void startOpen(Player player) {
			((Container) block).startOpen(player);
		}

		@Override
		public void stopOpen(Player player) {
			((Container) block).stopOpen(player);
		}
	}

	private static NonNullList<ItemStack> empty() {
		return NonNullList.withSize(SLOTS, ItemStack.EMPTY);
	}

	/** Opens a chest or basket for a player, with their own share or the common one. */
	public <T extends BlockEntity & Container & LootContainer> void open(T block, ServerPlayer player, Component title) {
		ServerLevel level = player.serverLevel();
		LootSettings loot = block.loot();
		Container shown = block;
		boolean open = true;
		if (player.isSpectator()) {
			shown = items.containsKey(player.getUUID()) ? new View(block, items.get(player.getUUID())) : block;
		} else {
			open = loot.trap(level, block.getBlockPos(), player);
			boolean personal = loot.hasLoot() && loot.perPlayer() && block.isEmpty();
			UUID who = personal ? player.getUUID() : null;
			if (personal) {
				boolean fresh = loot.fresh(level, who);
				NonNullList<ItemStack> mine = items.computeIfAbsent(who, u -> empty());
				shown = new View(block, mine);
				if (fresh) {
					give(level, block, player, shown, loot.take(level, block.getBlockPos(), player, who));
				}
			} else if (loot.fresh(level, null)) {
				give(level, block, player, block, loot.take(level, block.getBlockPos(), player, null));
			}
			loot.message(player);
			block.setChanged();
		}
		if (open) {
			Container container = shown;
			player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, container), title));
		}
	}

	private static void give(ServerLevel level, BlockEntity block, ServerPlayer player, Container into, List<ItemStack> found) {
		LootContainer.drop(level, player.blockPosition(), LootSettings.fill(into, found, level.random));
		into.setChanged();
	}

	void read(CompoundTag tag, HolderLookup.Provider registries) {
		items.clear();
		for (Tag t : tag.getList("personal", Tag.TAG_COMPOUND)) {
			NonNullList<ItemStack> list = empty();
			ContainerHelper.loadAllItems((CompoundTag) t, list, registries);
			items.put(((CompoundTag) t).getUUID("player"), list);
		}
	}

	void write(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		items.forEach((player, stacks) -> {
			CompoundTag t = new CompoundTag();
			t.putUUID("player", player);
			ContainerHelper.saveAllItems(t, stacks, registries);
			list.add(t);
		});
		if (!list.isEmpty()) {
			tag.put("personal", list);
		}
	}

	/** Drops one player's share when the block is broken. */
	void spill(ServerLevel level, BlockEntity block, @javax.annotation.Nullable ServerPlayer player) {
		NonNullList<ItemStack> mine = player == null ? null : items.remove(player.getUUID());
		if (mine != null) {
			LootContainer.drop(level, block.getBlockPos(), mine);
		}
		items.clear();
	}

	void clear() {
		items.clear();
	}
}
