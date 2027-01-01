package net.shadowmage.ancientwarfare.npc.town;

import net.shadowmage.ancientwarfare.npc.person.People;
import java.util.function.Consumer;
import net.shadowmage.ancientwarfare.core.api.Glance;
import net.shadowmage.ancientwarfare.core.api.Owned;
import net.shadowmage.ancientwarfare.core.item.ItemData;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.access.Relation;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** Tells the people around that it exists, stores food for them, gives the alarm under redstone power and remembers the dead. */
public class TownHallBlockEntity extends BlockEntity implements MenuProvider, Owned, Glance {
	/** The oldest are forgotten first. */
	private static final int MOST_DEAD = 100;
	private static final int LONGEST_NAME = 48;

	/** Somebody who died. The portrait has what was kept of their belongings. */
	public record Fallen(HiredKind kind, String subtype, Component name, Component cause, BlockPos pos, CompoundTag portrait) {
		private CompoundTag save(boolean all, HolderLookup.Provider registries) {
			CompoundTag tag = new CompoundTag();
			tag.putString("kind", kind.key());
			tag.putString("subtype", subtype);
			tag.putString("name", Component.Serializer.toJson(name, registries));
			tag.putString("cause", Component.Serializer.toJson(cause, registries));
			tag.putLong("pos", pos.asLong());
			if (all) {
				tag.put("portrait", portrait);
			}
			return tag;
		}

		@Nullable
		static Fallen read(CompoundTag tag, HolderLookup.Provider registries) {
			HiredKind kind = HiredKind.byName(tag.getString("kind"));
			Component name = Component.Serializer.fromJson(tag.getString("name"), registries);
			Component cause = Component.Serializer.fromJson(tag.getString("cause"), registries);
			return kind == null || name == null || cause == null ? null : new Fallen(kind, tag.getString("subtype"), name, cause, BlockPos.of(tag.getLong("pos")), tag.getCompound("portrait"));
		}

		private List<ItemStack> belongings(HolderLookup.Provider registries) {
			List<ItemStack> out = new ArrayList<>();
			for (String key : List.of("HandItems", "ArmorItems")) {
				for (Tag t : portrait.getList(key, Tag.TAG_COMPOUND)) {
					out.add(ItemData.read((CompoundTag) t, registries));
				}
			}
			out.add(ItemData.read(portrait.getCompound("ordersStack"), registries));
			out.add(ItemData.read(portrait.getCompound("upkeepStack"), registries));
			return out;
		}
	}

	public final ItemStackHandler stores = new ItemStackHandler(27) {
		@Override
		protected void onContentsChanged(int slot) {
			setChanged();
		}
	};
	private final List<Fallen> fallen = new ArrayList<>();
	/** Goes up with every change of the list, so that open windows notice. */
	private int revision;
	@Nullable
	private Owner owner;
	private String name = "";
	/** 0: as far as the settings allow. */
	private int range;

	public TownHallBlockEntity(BlockPos pos, BlockState state) {
		super(AncientWarfareNpc.TOWN_HALL_ENTITY.get(), pos, state);
	}

	static void tick(Level level, BlockPos pos, BlockState state, TownHallBlockEntity hall) {
		if (hall.owner != null && (level.getGameTime() + pos.asLong()) % AWNpcConfig.TOWN_INTERVAL.get() == 0) {
			hall.call();
		}
	}

	/** Everybody of the owner's team within range hears of the hall. */
	public void call() {
		if (owner == null || !(level instanceof ServerLevel server)) {
			return;
		}
		int r = range();
		for (HiredNpc npc : level.getEntitiesOfClass(HiredNpc.class, new AABB(worldPosition).inflate(r, r / 2.0D, r), n -> n.isAlive() && n.owner() != null)) {
			Relation relation = Access.relation(server.getServer(), npc.owner(), owner);
			if (relation.mayCommand()) {
				npc.heard(this);
			}
		}
	}

	public boolean alarm() {
		return level != null && level.hasNeighborSignal(worldPosition);
	}

	@Nullable
	@Override
	public Owner owner() {
		return owner;
	}

	public void setOwner(@Nullable Owner owner) {
		this.owner = owner;
		setChanged();
	}

	public boolean mayUse(Player player) {
		return level instanceof ServerLevel server && Access.mayCommand(server.getServer(), owner, player);
	}

	public int range() {
		int most = AWNpcConfig.TOWN_RANGE.get();
		return range <= 0 ? most : Math.min(range, most);
	}

	public void setRange(int blocks) {
		range = Mth.clamp(blocks, 8, AWNpcConfig.TOWN_RANGE.get());
		setChanged();
	}

	public String name() {
		return name;
	}

	public void setName(String name) {
		String clean = net.minecraft.util.StringUtil.filterText(name).strip();
		this.name = clean.substring(0, Math.min(LONGEST_NAME, clean.length()));
		setChanged();
	}

	// ---- the dead

	public List<Fallen> fallen() {
		return fallen;
	}

	public int revision() {
		return revision;
	}

	private void changed() {
		revision++;
		setChanged();
	}

	/** Called when what is not kept has been taken from the dead. */
	public void mourn(HiredNpc npc, String subtype, Component name, Component cause) {
		while (fallen.size() >= MOST_DEAD) {
			giveUp(fallen.remove(0));
		}
		CompoundTag portrait = npc.portrait();
		portrait.remove("Health");
		fallen.add(new Fallen(npc.kind(), subtype, name, cause, npc.blockPosition(), portrait));
		changed();
	}

	public boolean anybodyToRevive() {
		return !fallen.isEmpty();
	}

	/** The one who has waited longest comes back beside the priest, with half health and hungry. */
	public void revive(HiredNpc priest) {
		if (fallen.isEmpty() || !(level instanceof ServerLevel server)) {
			return;
		}
		Fallen first = fallen.get(0);
		ItemStack contract = NpcContractItem.of(first.kind);
		NpcContractItem.setPortrait(contract, first.portrait);
		HiredNpc back = NpcContractItem.hire(server, contract, priest.blockPosition(), priest.owner());
		if (back == null) {
			return; // no room; the next try comes
		}
		fallen.remove(0);
		back.setHealth(back.getMaxHealth() / 2.0F);
		back.setHome(priest.home() == null ? worldPosition.above() : priest.home());
		back.heard(this);
		changed();
	}

	private void giveUp(Fallen f) {
		f.belongings(level.registryAccess()).forEach(this::spill);
		if (level instanceof ServerLevel server && f.portrait.hasUUID("person")) {
			People.note(server, f.portrait.getUUID("person"), People.Gone.DEAD);
		}
	}

	/** Gives up on everybody in the list. What was kept for them comes out. */
	public void forget() {
		fallen.forEach(this::giveUp);
		fallen.clear();
		changed();
	}

	private void spill(ItemStack stack) {
		if (level != null && !stack.isEmpty()) {
			Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1.0D, worldPosition.getZ(), stack);
		}
	}

	void spill() {
		for (int i = 0; i < stores.getSlots(); i++) {
			ItemStack stack = stores.getStackInSlot(i);
			stores.setStackInSlot(i, ItemStack.EMPTY);
			spill(stack);
		}
		forget();
	}

	/** For the window: without what they carried. */
	public ListTag list() {
		ListTag list = new ListTag();
		fallen.forEach(f -> list.add(f.save(false, level.registryAccess())));
		return list;
	}

	// ---- the rest

	@Override
	public Component getDisplayName() {
		return name.isEmpty() ? getBlockState().getBlock().getName() : Component.literal(name);
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new TownHallMenu(id, inventory, this);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		Owner.write(tag, owner);
		tag.put("inventory", stores.serializeNBT(registries));
		tag.putString("name", name);
		tag.putInt("range", range);
		ListTag list = new ListTag();
		fallen.forEach(f -> list.add(f.save(true, registries)));
		tag.put("deathNotices", list);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		owner = Owner.read(tag);
		if (tag.getCompound("inventory").getInt("Size") == stores.getSlots()) {
			stores.deserializeNBT(registries, tag.getCompound("inventory"));
		}
		name = tag.getString("name");
		range = tag.getInt("range");
		fallen.clear();
		for (Tag t : tag.getList("deathNotices", Tag.TAG_COMPOUND)) {
			Fallen f = Fallen.read((CompoundTag) t, registries);
			if (f != null) {
				fallen.add(f);
			}
		}
	}

	@Override
	public void glance(Player who, Consumer<Component> say) {
		Glance.owner(this, say);
		if (!name.isEmpty()) {
			say.accept(Glance.line("name", name));
		}
		if (mayUse(who) && !fallen.isEmpty()) {
			say.accept(Glance.line("fallen", fallen.size()));
		}
	}
}
