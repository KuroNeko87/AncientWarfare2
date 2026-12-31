package net.shadowmage.ancientwarfare.automation.warehouse;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.automation.network.AWAutomationNetwork;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** A window in which the filters of a block are changed. The client says which line and what; the thing itself is taken from the cursor on the server. */
public abstract class FilteredMenu extends AbstractContainerMenu {
	/** With a line, and a number for AMOUNT and SIGN. */
	public enum Request {ADD, REMOVE, ITEM, AMOUNT, SIGN}

	/** The block, also on the client. Null if this window has no filters. */
	@Nullable
	public final PartBlockEntity part;
	protected final Player player;
	/** What the client knows. */
	private List<Filter> shown = new ArrayList<>();
	private boolean sent;

	protected FilteredMenu(MenuType<?> type, int id, Inventory inventory, @Nullable PartBlockEntity part) {
		super(type, id);
		this.part = part;
		this.player = inventory.player;
	}

	protected final void playerSlots(Inventory inventory, int y) {
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(inventory, 9 + row * 9 + col, 8 + col * 18, y + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(inventory, col, 8 + col * 18, y + 58));
		}
	}

	public List<Filter> filters() {
		return shown;
	}

	/** Client. */
	public void show(List<Filter> filters) {
		shown = filters;
	}

	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		if (part != null && player instanceof ServerPlayer to) {
			List<Filter> now = part.filters();
			boolean same = sent && now.size() == shown.size();
			for (int i = 0; same && i < now.size(); i++) {
				same = now.get(i).same(shown.get(i));
			}
			if (!same) {
				sent = true;
				shown = List.copyOf(now);
				PacketDistributor.sendToPlayer(to, new AWAutomationNetwork.Filters(containerId, shown));
			}
		}
	}

	public void change(Request what, int line, int number) {
		if (part == null || !stillValid(player)) {
			return;
		}
		List<Filter> all = part.filters();
		if (what == Request.ADD) {
			if (all.size() < part.mostFilters()) {
				all.add(Filter.empty(part.firstAmount()));
				part.filtersChanged();
			}
		} else if (line >= 0 && line < all.size()) {
			Filter f = all.get(line);
			switch (what) {
				case REMOVE -> all.remove(line);
				case ITEM -> all.set(line, f.with(getCarried()));
				case AMOUNT -> all.set(line, f.with(number));
				case SIGN -> all.set(line, f.with(Filter.Sign.values()[Math.floorMod(f.sign().ordinal() + number, Filter.Sign.values().length)]));
				default -> {}
			}
			part.filtersChanged();
		}
	}

	protected abstract BlockEntity block();

	protected abstract boolean mayUse(Player player);

	@Override
	public boolean stillValid(Player player) {
		return block() != null && !block().isRemoved() && player.canInteractWithBlock(block().getBlockPos(), 4.0D) && (player.level().isClientSide || mayUse(player));
	}
}
