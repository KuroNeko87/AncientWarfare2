package net.shadowmage.ancientwarfare.core.menu;

import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.shadowmage.ancientwarfare.core.blockentity.ResearchStationBlockEntity;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.research.ResearchData;
import net.shadowmage.ancientwarfare.core.research.ResearchEntry;
import net.shadowmage.ancientwarfare.core.research.ResearchGoal;
import net.shadowmage.ancientwarfare.core.research.ResearchGoals;

import java.util.UUID;

public class ResearchStationMenu extends StationMenu<ResearchStationBlockEntity> {
	public static final int BUTTON_ADJACENT = 0, BUTTON_DIRECTION = 1, BUTTON_SIDE = 2;
	private static final int PLAYER_START = 10, PLAYER_END = 46;
	private final ContainerData data = new SimpleContainerData(5);

	public ResearchStationMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
		this(id, inventory, find(ResearchStationBlockEntity.class, inventory, buf));
	}

	public ResearchStationMenu(int id, Inventory inventory, ResearchStationBlockEntity station) {
		super(AWCoreRegistries.RESEARCH_STATION_MENU.get(), id, inventory, station);
		addSlot(new SlotItemHandler(station.book, 0, 8, 18));
		for (int i = 0; i < 9; i++) {
			addSlot(new SlotItemHandler(station.resources, i, 8 + i % 3 * 18, 74 + i / 3 * 18));
		}
		addPlayerSlots(inventory, 59, 140);
		addDataSlots(data);
	}

	/** 0 to 1000. */
	public int progressPermille() {return data.get(0);}

	public int energy() {return data.get(1);}

	public boolean useAdjacent() {return data.get(2) != 0;}

	public Direction direction() {return Direction.from3DDataValue(data.get(3));}

	public Direction side() {return Direction.from3DDataValue(data.get(4));}

	@Override
	public void broadcastChanges() {
		if (player instanceof ServerPlayer serverPlayer) {
			station.addEnergy(AWCoreConfig.RESEARCH_PER_TICK.get());
			UUID researcher = researcher();
			int permille = 0;
			if (researcher != null) {
				ResearchEntry entry = ResearchData.get(serverPlayer.server).entry(researcher);
				ResearchGoal goal = entry.current() == null ? null : ResearchGoals.all().get(entry.current());
				permille = goal == null ? 0 : (int) (entry.progress() * 1000L / goal.time());
			}
			data.set(0, permille);
			data.set(1, (int) station.energy());
			data.set(2, station.useAdjacentInventory() ? 1 : 0);
			data.set(3, station.inventoryDirection().get3DDataValue());
			data.set(4, station.inventorySide().get3DDataValue());
		}
		super.broadcastChanges();
	}

	@Override
	public boolean clickMenuButton(Player player, int button) {
		switch (button) {
			case BUTTON_ADJACENT -> station.toggleAdjacentInventory();
			case BUTTON_DIRECTION -> station.cycleInventoryDirection();
			case BUTTON_SIDE -> station.cycleInventorySide();
			default -> {return false;}
		}
		return true;
	}

	/** Called on the server after the packet handler has checked this is the player's open menu. */
	public boolean changeQueue(ServerPlayer player, ResourceLocation goal, boolean add) {
		UUID researcher = researcher();
		if (researcher == null || !stillValid(player)) {
			return false;
		}
		ResearchData data = ResearchData.get(player.server);
		return add ? data.queue(player.server, researcher, goal) : data.unqueue(player.server, researcher, goal);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem().copy();
		ItemStack original = stack.copy();
		if (index < PLAYER_START ? !moveItemStackTo(stack, PLAYER_START, PLAYER_END, true) : !moveItemStackTo(stack, 0, PLAYER_START, false)) {
			return ItemStack.EMPTY;
		}
		slot.setByPlayer(stack);
		return original;
	}
}
