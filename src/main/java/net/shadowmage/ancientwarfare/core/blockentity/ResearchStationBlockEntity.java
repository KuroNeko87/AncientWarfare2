package net.shadowmage.ancientwarfare.core.blockentity;

import net.shadowmage.ancientwarfare.core.api.TorqueTile;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraft.core.HolderLookup;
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
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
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

public class ResearchStationBlockEntity extends StationBlockEntity implements IWorkSite, TorqueTile {
	public static final double MAX_ENERGY = 1600.0D;
	private static final int START_CHECK_INTERVAL = 40;
	public final ItemStackHandler resources = inventory(9);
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
		IItemHandler neighbour = level.getCapability(Capabilities.ItemHandler.BLOCK, target, inventorySide);
		return neighbour != null && CountedIngredient.consumeAll(neighbour, goal.resources());
	}

	public void addEnergy(double amount) {
		double updated = Math.min(MAX_ENERGY, energy + amount);
		if (updated != energy) {
			energy = updated;
			setChanged();
		}
	}

	public double energy() {return energy;}

	@Override
	public boolean takesTorque(Direction side) {return true;}

	@Override
	public boolean givesTorque(Direction side) {return false;}

	@Override
	public double torqueRoom(Direction side) {return Math.max(0.0D, MAX_ENERGY - energy);}

	@Override
	public double addTorque(Direction side, double amount) {
		double taken = amount > 0.0D ? Math.min(torqueRoom(side), amount) : 0.0D;
		addEnergy(taken);
		return taken;
	}

	@Override
	public double torqueStored(Direction side) {return energy;}

	@Override
	public double mostTorque(Direction side) {return MAX_ENERGY;}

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
	public void addEnergyFromPlayer(Player player) {addEnergyFromWorker(1.0D);}

	@Override
	public void addEnergyFromWorker(double effectiveness) {addEnergy(AWCoreConfig.ENERGY_PER_WORK_UNIT.get() * effectiveness);}

	/** Whoever's book lies there. */
	@Nullable
	@Override
	public Owner owner() {
		UUID researcher = researcher();
		return researcher == null ? null : new Owner(researcher, "");
	}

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
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.put("book", book.serializeNBT(registries));
		tag.put("resources", resources.serializeNBT(registries));
		tag.putDouble("energy", energy);
		tag.putBoolean("useAdjacentInventory", useAdjacentInventory);
		tag.putByte("inventoryDirection", (byte) inventoryDirection.get3DDataValue());
		tag.putByte("inventorySide", (byte) inventorySide.get3DDataValue());
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		book.deserializeNBT(registries, tag.getCompound("book"));
		resources.deserializeNBT(registries, tag.getCompound("resources"));
		energy = Math.max(0.0D, Math.min(MAX_ENERGY, tag.getDouble("energy")));
		useAdjacentInventory = tag.getBoolean("useAdjacentInventory");
		inventoryDirection = Direction.from3DDataValue(tag.getByte("inventoryDirection"));
		inventorySide = Direction.from3DDataValue(tag.getByte("inventorySide"));
	}
}
