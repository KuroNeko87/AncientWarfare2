package net.shadowmage.ancientwarfare.core.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.shadowmage.ancientwarfare.core.blockentity.StationBlockEntity;
import net.shadowmage.ancientwarfare.core.network.AWNetwork;
import net.shadowmage.ancientwarfare.core.research.IResearcherMenu;
import net.shadowmage.ancientwarfare.core.research.ResearchData;

import javax.annotation.Nullable;
import java.util.Objects;
import java.util.UUID;

public abstract class StationMenu<T extends StationBlockEntity> extends AbstractContainerMenu implements IResearcherMenu {
	public final T station;
	protected final Player player;
	@Nullable
	private UUID sentResearcher;

	protected StationMenu(MenuType<?> type, int id, Inventory inventory, T station) {
		super(type, id);
		this.station = station;
		this.player = inventory.player;
	}

	protected static <B extends StationBlockEntity> B find(Class<B> type, Inventory inventory, FriendlyByteBuf buf) {
		BlockPos pos = buf.readBlockPos();
		BlockEntity be = inventory.player.level().getBlockEntity(pos);
		if (!type.isInstance(be)) {
			throw new IllegalStateException("No " + type.getSimpleName() + " at " + pos);
		}
		return type.cast(be);
	}

	protected void addPlayerSlots(Inventory inventory, int x, int y) {
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(inventory, 9 + row * 9 + col, x + col * 18, y + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(inventory, col, x + col * 18, y + 58));
		}
	}

	@Nullable
	@Override
	public UUID researcher() {
		return station.researcher();
	}

	@Override
	public void broadcastChanges() {
		UUID researcher = researcher();
		if (player instanceof ServerPlayer serverPlayer && !Objects.equals(researcher, sentResearcher)) {
			sentResearcher = researcher;
			if (researcher != null) {
				AWNetwork.sendEntry(serverPlayer, researcher, ResearchData.get(serverPlayer.server).entry(researcher));
			}
		}
		super.broadcastChanges();
	}

	@Override
	public boolean stillValid(Player player) {
		return station.stillValid(player);
	}
}
