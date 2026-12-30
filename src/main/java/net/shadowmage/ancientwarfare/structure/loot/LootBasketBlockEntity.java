package net.shadowmage.ancientwarfare.structure.loot;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;

public class LootBasketBlockEntity extends RandomizableContainerBlockEntity implements LootContainer {
	private NonNullList<ItemStack> items = NonNullList.withSize(PersonalLoot.SLOTS, ItemStack.EMPTY);
	private final LootSettings loot = new LootSettings();
	private final PersonalLoot personal = new PersonalLoot();

	public LootBasketBlockEntity(BlockPos pos, BlockState state) {
		super(AWStructureRegistries.LOOT_BASKET_BE.get(), pos, state);
	}

	@Override
	public LootSettings loot() {
		return loot;
	}

	void open(ServerPlayer player) {
		personal.open(this, player, getDisplayName());
	}

	@Override
	public void spill(@Nullable ServerPlayer player) {
		LootContainer.super.spill(player);
		if (level instanceof ServerLevel server) {
			personal.spill(server, this, player);
		}
	}

	@Override
	public void startOpen(Player player) {
		if (level != null && !player.isSpectator()) {
			level.playSound(null, worldPosition, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.4F, 1.3F);
		}
	}

	@Override
	public int getContainerSize() {
		return items.size();
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> list) {
		items = list;
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("block.ancientwarfarestructure.loot_basket");
	}

	@Override
	protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
		return ChestMenu.threeRows(id, inventory, this);
	}

	@Override
	public void clearContent() {
		super.clearContent();
		loot.clear();
		personal.clear();
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		items = NonNullList.withSize(PersonalLoot.SLOTS, ItemStack.EMPTY);
		if (!tryLoadLootTable(tag)) {
			ContainerHelper.loadAllItems(tag, items, registries);
		}
		loot.read(tag);
		personal.read(tag, registries);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		if (!trySaveLootTable(tag)) {
			ContainerHelper.saveAllItems(tag, items, registries);
		}
		loot.write(tag);
		personal.write(tag, registries);
	}
}
