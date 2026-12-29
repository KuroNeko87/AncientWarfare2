package net.shadowmage.ancientwarfare.core.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.shadowmage.ancientwarfare.core.api.IWorkSite;
import net.shadowmage.ancientwarfare.core.block.ResearchStationBlock;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.menu.ResearchStationMenu;
import net.shadowmage.ancientwarfare.core.research.CountedIngredient;
import net.shadowmage.ancientwarfare.core.research.ResearchData;
import net.shadowmage.ancientwarfare.core.research.ResearchEntry;
import net.shadowmage.ancientwarfare.core.research.ResearchGoal;
import net.shadowmage.ancientwarfare.core.research.ResearchGoals;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

public class ResearchStationBlockEntity extends StationBlockEntity implements IWorkSite {
	public static final double MAX_ENERGY = 1600.0D;
	private static final int START_CHECK_INTERVAL = 40;
	public final ItemStackHandler resources = inventory(9);
	private LazyOptional<IItemHandler> resourcesCapability = LazyOptional.of(() -> resources);
	private double energy;
	private int startCheckDelay;
	private boolean useAdjacentInventory;
	private Direction inventoryDirection = Direction.NORTH;
	private Direction inventorySide = Direction.NORTH;

	public ResearchStationBlockEntity(BlockPos pos, BlockState state) {
		super(AWCoreRegistries.RESEARCH_STATION_BE.get(), pos, state);
	}

	public void serverTick() {
		UUID researcher = researcher();
		MinecraftServer server = level.getServer();
		if (researcher == null || server == null) {
			return;
		}
		ResearchData data = ResearchData.get(server);
		ResearchEntry entry = data.entry(researcher);
		ResourceLocation current = entry.current();
		if (current == null) {
			if (--startCheckDelay <= 0) {
				tryStartNext(server, data, researcher);
			}
			return;
		}
		ResearchGoal goal = ResearchGoals.all().get(current);
		if (goal == null) {
			data.abandonCurrent(server, researcher);
			return;
		}
		double cost = AWCoreConfig.ENERGY_PER_RESEARCH_UNIT.get();
		if (energy < cost) {
			return;
		}
		energy -= cost;
		setChanged();
		if (entry.progress() + 1 >= goal.time()) {
			data.complete(server, researcher, current);
			tryStartNext(server, data, researcher);
		} else {
			data.setProgress(researcher, entry.progress() + 1);
		}
	}

	private void tryStartNext(MinecraftServer server, ResearchData data, UUID researcher) {
		startCheckDelay = START_CHECK_INTERVAL;
		List<ResourceLocation> queue = data.entry(researcher).queue();
		ResearchGoal goal = queue.isEmpty() ? null : ResearchGoals.all().get(queue.get(0));
		if (goal != null && data.entry(researcher).completed().containsAll(goal.dependencies()) && payFor(goal)) {
			data.start(server, researcher, goal.id());
		}
	}

	private boolean payFor(ResearchGoal goal) {
		if (!AWCoreConfig.USE_RESEARCH_RESOURCES.get() || CountedIngredient.consumeAll(resources, goal.resources())) {
			return true;
		}
		BlockPos target = worldPosition.relative(inventoryDirection);
		if (!useAdjacentInventory || !level.isLoaded(target)) {
			return false;
		}
		BlockEntity neighbour = level.getBlockEntity(target);
		return neighbour != null && neighbour.getCapability(ForgeCapabilities.ITEM_HANDLER, inventorySide)
				.map(h -> CountedIngredient.consumeAll(h, goal.resources())).orElse(false);
	}

	public void addEnergy(double amount) {
		double updated = Math.min(MAX_ENERGY, energy + amount);
		if (updated != energy) {
			energy = updated;
			setChanged();
		}
	}

	public double energy() {return energy;}

	public boolean useAdjacentInventory() {return useAdjacentInventory;}

	public Direction inventoryDirection() {return inventoryDirection;}

	public Direction inventorySide() {return inventorySide;}

	public void toggleAdjacentInventory() {
		useAdjacentInventory = !useAdjacentInventory;
		setChanged();
	}

	public void cycleInventoryDirection() {
		inventoryDirection = Direction.from3DDataValue(inventoryDirection.get3DDataValue() + 1);
		setChanged();
	}

	public void cycleInventorySide() {
		inventorySide = Direction.from3DDataValue(inventorySide.get3DDataValue() + 1);
		setChanged();
	}

	@Override
	public WorkType getWorkType() {return WorkType.RESEARCH;}

	@Override
	public boolean hasWork() {return energy < MAX_ENERGY;}

	@Override
	public void addEnergyFromPlayer(Player player) {addEnergy(AWCoreConfig.ENERGY_PER_WORK_UNIT.get());}

	@Override
	protected void bookChanged() {
		startCheckDelay = 0;
		if (level != null && !level.isClientSide) {
			BlockState state = getBlockState();
			boolean hasBook = !book.getStackInSlot(0).isEmpty();
			if (state.hasProperty(ResearchStationBlock.HAS_BOOK) && state.getValue(ResearchStationBlock.HAS_BOOK) != hasBook && level.getBlockState(worldPosition) == state) {
				level.setBlockAndUpdate(worldPosition, state.setValue(ResearchStationBlock.HAS_BOOK, hasBook));
			}
		}
	}

	@Override
	protected List<ItemStackHandler> inventories() {return List.of(book, resources);}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new ResearchStationMenu(id, inventory, this);
	}

	@Override
	public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
		return !remove && capability == ForgeCapabilities.ITEM_HANDLER ? resourcesCapability.cast() : super.getCapability(capability, side);
	}

	@Override
	public void invalidateCaps() {
		super.invalidateCaps();
		resourcesCapability.invalidate();
	}

	@Override
	public void reviveCaps() {
		super.reviveCaps();
		resourcesCapability = LazyOptional.of(() -> resources);
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.put("book", book.serializeNBT());
		tag.put("resources", resources.serializeNBT());
		tag.putDouble("energy", energy);
		tag.putBoolean("useAdjacentInventory", useAdjacentInventory);
		tag.putByte("inventoryDirection", (byte) inventoryDirection.get3DDataValue());
		tag.putByte("inventorySide", (byte) inventorySide.get3DDataValue());
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		book.deserializeNBT(tag.getCompound("book"));
		resources.deserializeNBT(tag.getCompound("resources"));
		energy = Math.max(0.0D, Math.min(MAX_ENERGY, tag.getDouble("energy")));
		useAdjacentInventory = tag.getBoolean("useAdjacentInventory");
		inventoryDirection = Direction.from3DDataValue(tag.getByte("inventoryDirection"));
		inventorySide = Direction.from3DDataValue(tag.getByte("inventorySide"));
	}
}
