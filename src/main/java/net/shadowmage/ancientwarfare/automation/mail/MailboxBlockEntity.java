package net.shadowmage.ancientwarfare.automation.mail;

import java.util.Arrays;
import java.util.function.Consumer;
import net.shadowmage.ancientwarfare.core.api.Glance;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.api.Owned;

/** Sends what is put into one half of it to a mailbox with another name, and keeps what arrives in the other half. */
public class MailboxBlockEntity extends BlockEntity implements MenuProvider, Owned, Glance {
	public static final int PLACES = 18;

	/** What pipes and couriers find at a side. */
	public enum Side { CLOSED, SEND, ARRIVED }

	/** Kept in the order top, bottom, front, back, left, right, which turns with the block. */
	public static final int SIDES = 6;

	public final Half outgoing = new Half();
	public final Half arrived = new Half();
	/** Pipes only take from here, or what one brings in would never be sent. */
	private final IItemHandler takeOnly = new IItemHandler() {
		@Override
		public int getSlots() {
			return arrived.getSlots();
		}

		@Override
		public ItemStack getStackInSlot(int slot) {
			return arrived.getStackInSlot(slot);
		}

		@Override
		public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
			return stack;
		}

		@Override
		public ItemStack extractItem(int slot, int amount, boolean simulate) {
			return arrived.extractItem(slot, amount, simulate);
		}

		@Override
		public int getSlotLimit(int slot) {
			return arrived.getSlotLimit(slot);
		}

		@Override
		public boolean isItemValid(int slot, ItemStack stack) {
			return false;
		}
	};
	private final Side[] sides = {Side.SEND, Side.ARRIVED, Side.CLOSED, Side.CLOSED, Side.CLOSED, Side.CLOSED};
	@Nullable
	private Owner owner;
	private boolean secret;
	private String name = "";
	private String target = "";

	public final class Half extends ItemStackHandler {
		private Half() {
			super(PLACES);
		}

		@Override
		protected void onContentsChanged(int slot) {
			setChanged();
		}
	}

	public MailboxBlockEntity(BlockPos pos, BlockState state) {
		super(Mailboxes.MAILBOX_ENTITY.get(), pos, state);
	}

	@Nullable
	@Override
	public Owner owner() {
		return owner;
	}

	public void setOwner(Owner owner) {
		String was = name;
		call("");
		this.owner = owner;
		call(was);
		setChanged();
	}

	public boolean mayUse(Player player) {
		return owner == null || level instanceof ServerLevel server && Access.mayCommand(server.getServer(), owner, player);
	}

	// ---- names

	/** Whose names these are; null: everybody's. */
	@Nullable
	private Owner circle() {
		return secret ? owner : null;
	}

	public boolean secret() {
		return secret;
	}

	/** Names of the one kind mean nothing among the other, so both are given up. */
	public void setSecret(boolean value) {
		if (value != secret && !(value && owner == null)) {
			call("");
			target = "";
			secret = value;
			setChanged();
		}
	}

	public String name() {
		return name;
	}

	/** @param name empty: none, then nothing arrives here */
	public void call(String name) {
		if (level instanceof ServerLevel server) {
			GlobalPos here = GlobalPos.of(server.dimension(), worldPosition);
			PostOffice office = PostOffice.of(server.getServer());
			if (!this.name.isEmpty()) {
				office.leave(circle(), this.name, here);
			}
			if (!name.isEmpty()) {
				office.join(circle(), name, here);
			}
		}
		this.name = name;
		setChanged();
	}

	public String target() {
		return target;
	}

	/** @param target empty: send nothing */
	public void sendTo(String target) {
		this.target = target;
		setChanged();
	}

	// ---- sides

	public Side side(int which) {
		return sides[which];
	}

	public void setSide(int which, Side use) {
		sides[which] = use;
		setChanged();
		invalidateCapabilities();
	}

	@Nullable
	public IItemHandler through(@Nullable Direction side) {
		if (side == null) {
			return null;
		}
		Direction front = getBlockState().getValue(MailboxBlock.FACING);
		int which = side == Direction.UP ? 0 : side == Direction.DOWN ? 1 : side == front ? 2 : side == front.getOpposite() ? 3 : side == front.getClockWise() ? 4 : 5;
		return switch (sides[which]) {
			case SEND -> outgoing;
			case ARRIVED -> takeOnly;
			case CLOSED -> null;
		};
	}

	@SuppressWarnings("deprecation") // the sides turn with the block
	@Override
	public void setBlockState(BlockState state) {
		super.setBlockState(state);
		if (level != null) {
			invalidateCapabilities();
		}
	}

	// ---- mail

	void tick(ServerLevel level) {
		if (name.isEmpty() && target.isEmpty()) {
			return;
		}
		PostOffice office = PostOffice.of(level.getServer());
		GlobalPos here = GlobalPos.of(level.dimension(), worldPosition);
		if (!name.isEmpty()) {
			office.deliver(circle(), name, here, arrived);
		}
		if (!target.isEmpty() && !target.equals(name) && office.accepts(circle(), target)) {
			for (int i = 0; i < PLACES; i++) {
				ItemStack stack = outgoing.getStackInSlot(i);
				if (!stack.isEmpty()) {
					outgoing.setStackInSlot(i, ItemStack.EMPTY);
					office.post(circle(), target, stack, here);
					return;
				}
			}
		}
	}

	/** Broken, not just asleep. Mail on its way waits for the next box of that name. */
	void goneForGood() {
		if (level instanceof ServerLevel server && !name.isEmpty()) {
			PostOffice.of(server.getServer()).leave(circle(), name, GlobalPos.of(server.dimension(), worldPosition));
		}
		for (Half half : new Half[] {outgoing, arrived}) {
			for (int i = 0; i < PLACES; i++) {
				ItemStack stack = half.getStackInSlot(i);
				half.setStackInSlot(i, ItemStack.EMPTY);
				Block.popResource(level, worldPosition, stack);
			}
		}
	}

	/** One that was copied here with a building is not in the list yet. */
	@Override
	public void onLoad() {
		super.onLoad();
		if (level instanceof ServerLevel server && !name.isEmpty()) {
			PostOffice.of(server.getServer()).join(circle(), name, GlobalPos.of(server.dimension(), worldPosition));
		}
	}

	// ---- window and saving

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new MailboxMenu(id, inventory, this);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		Owner.write(tag, owner);
		tag.putBoolean("privateBox", secret);
		tag.putString("mailboxName", name);
		tag.putString("targetName", target);
		tag.put("sendInventory", outgoing.serializeNBT(registries));
		tag.put("receivedInventory", arrived.serializeNBT(registries));
		tag.putIntArray("sides", Arrays.stream(sides).mapToInt(Side::ordinal).toArray());
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		owner = Owner.read(tag);
		secret = tag.getBoolean("privateBox") && owner != null;
		name = PostOffice.clean(tag.getString("mailboxName"));
		target = PostOffice.clean(tag.getString("targetName"));
		if (tag.getCompound("sendInventory").getInt("Size") == PLACES) {
			outgoing.deserializeNBT(registries, tag.getCompound("sendInventory"));
		}
		if (tag.getCompound("receivedInventory").getInt("Size") == PLACES) {
			arrived.deserializeNBT(registries, tag.getCompound("receivedInventory"));
		}
		int[] kept = tag.getIntArray("sides");
		for (int i = 0; i < SIDES && kept.length == SIDES; i++) {
			sides[i] = Side.values()[Math.floorMod(kept[i], Side.values().length)];
		}
	}

	@Override
	public void glance(Player who, Consumer<Component> say) {
		Glance.owner(this, say);
		if (!name.isEmpty() && (!secret || mayUse(who))) {
			say.accept(Glance.line("name", name));
		}
	}
}
