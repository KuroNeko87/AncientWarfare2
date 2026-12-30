package net.shadowmage.ancientwarfare.automation.mine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.site.Store;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Digs its area down to one block above the bottom of the world: within one chunk layer by layer, then the next chunk. What it cannot dig, because it is too
 * hard for its tools, liquid, or on land of others, it goes past.
 */
public class QuarryBlockEntity extends WorkSiteBlockEntity {
	/** Blocks looked at in one tick, so that large caves are crossed quickly and no tick takes long. */
	private static final int LOOKS = 1024;
	public static final int FINISHED = 10_000;
	public static final int UNLOADED = 10_001;
	public static final int FULL = 10_002;

	/** Where it digs. Null: at the beginning. */
	@Nullable
	private BlockPos current;
	private boolean finished;
	/** Whether {@link #current} was looked at and can be dug. */
	private boolean found;
	private boolean full;
	/** What the block there will give, asked only once, however long there is no room for it. */
	@Nullable
	private List<ItemStack> goods;
	@Nullable
	private BlockState goodsOf;

	public QuarryBlockEntity(BlockPos pos, BlockState state) {
		super(AncientWarfareAutomation.QUARRY_ENTITY.get(), pos, state);
	}

	@Override
	public WorkType getWorkType() {
		return WorkType.MINING;
	}

	@Override
	protected Set<SiteUpgrade> possibleUpgrades() {
		return EnumSet.of(SiteUpgrade.QUARRY_MEDIUM, SiteUpgrade.QUARRY_LARGE, SiteUpgrade.ENCHANTED_TOOLS_1, SiteUpgrade.ENCHANTED_TOOLS_2, SiteUpgrade.TOOL_QUALITY_1, SiteUpgrade.TOOL_QUALITY_2, SiteUpgrade.TOOL_QUALITY_3, SiteUpgrade.QUARRY_CHUNK_LOADER);
	}

	@Override
	public int widest() {
		return upgrades().contains(SiteUpgrade.QUARRY_LARGE) ? 64 : upgrades().contains(SiteUpgrade.QUARRY_MEDIUM) ? 32 : 16;
	}

	@Override
	protected int lowest() {
		return Math.min(level.getMinBuildHeight() + 1 - worldPosition.getY(), -1);
	}

	@Override
	protected int highest() {
		return -1;
	}

	@Override
	public boolean hasFields() {
		return false;
	}

	@Override
	public boolean uses(Store store) {
		return store == Store.NONE || store == Store.MAIN;
	}

	@Override
	protected int gatherEvery() {
		return 0;
	}

	@Override
	protected boolean isPlant(ItemStack stack) {
		return false;
	}

	@Override
	protected boolean isTool(ItemStack stack) {
		return false;
	}

	/** Also after an upgrade: what was too hard before may not be any more. */
	@Override
	protected void areaChanged() {
		current = null;
		finished = false;
		forget();
	}

	private void forget() {
		found = false;
		full = false;
		goods = null;
		goodsOf = null;
	}

	/** Its own chunk and the one it digs in. */
	@Override
	protected Set<ChunkPos> chunksToKeep() {
		ChunkPos own = new ChunkPos(worldPosition);
		return !upgrades().contains(SiteUpgrade.QUARRY_CHUNK_LOADER) ? Set.of() : finished || current == null || own.equals(new ChunkPos(current)) ? Set.of(own) : Set.of(own, new ChunkPos(current));
	}

	// ---- looking

	/** 1.12.2 went by numbers: 2 for iron, 3 for diamond, and the best tools dig everything. */
	private boolean isTooHard(BlockState state) {
		Set<SiteUpgrade> u = upgrades();
		return !u.contains(SiteUpgrade.TOOL_QUALITY_3) && state.is(u.contains(SiteUpgrade.TOOL_QUALITY_2) ? BlockTags.INCORRECT_FOR_DIAMOND_TOOL : u.contains(SiteUpgrade.TOOL_QUALITY_1) ? BlockTags.INCORRECT_FOR_IRON_TOOL : BlockTags.INCORRECT_FOR_STONE_TOOL);
	}

	private boolean canDig(ServerLevel level, BlockPos pos, BlockState state) {
		return !state.isAir() && !(state.canBeReplaced() && !state.getFluidState().isEmpty()) && state.getDestroySpeed(level, pos) >= 0.0F && !isTooHard(state) && may(pos);
	}

	@Override
	protected void watch(ServerLevel level) {
		if (finished || found) {
			return;
		}
		if (current == null) {
			current = min().atY(max().getY());
			setChanged();
		}
		for (int i = 0; i < LOOKS && !finished; i++) {
			if (!level.isLoaded(current)) {
				return;
			}
			if (canDig(level, current, level.getBlockState(current))) {
				found = true;
				return;
			}
			goOn();
		}
	}

	private void goOn() {
		forget();
		setChanged();
		int x = current.getX();
		int z = current.getZ();
		int left = Math.max(min().getX(), x & ~15);
		int top = Math.max(min().getZ(), z & ~15);
		if ((x & 15) != 15 && x < max().getX()) {
			current = current.east();
		} else if ((z & 15) != 15 && z < max().getZ()) {
			current = new BlockPos(left, current.getY(), z + 1);
		} else if (current.getY() > min().getY()) {
			current = new BlockPos(left, current.getY() - 1, top);
		} else if ((x | 15) < max().getX()) {
			current = new BlockPos((x | 15) + 1, max().getY(), top);
		} else if ((z | 15) < max().getZ()) {
			current = new BlockPos(min().getX(), max().getY(), (z | 15) + 1);
		} else {
			finished = true;
		}
	}

	// ---- doing

	@Nullable
	@Override
	protected Job next() {
		return found ? new Job(1.0D, this::dig) : null;
	}

	private boolean dig(ServerLevel level) {
		if (!level.isLoaded(current)) {
			return false;
		}
		BlockState state = level.getBlockState(current);
		if (!canDig(level, current, state)) {
			found = false; // changed since it was looked at
			return false;
		}
		if (goods == null || goodsOf != state) {
			goods = goods(level, current, state);
			goodsOf = state;
		}
		full = !fits(goods);
		if (full) {
			return false;
		}
		boolean taken = take(level, current, state);
		if (taken) {
			store(level, worldPosition, goods);
		}
		goOn(); // past it also if another mod objects, or it would stand there forever
		return taken;
	}

	private List<ItemStack> goods(ServerLevel level, BlockPos pos, BlockState state) {
		Set<SiteUpgrade> u = upgrades();
		ItemStack tool = new ItemStack(u.contains(SiteUpgrade.TOOL_QUALITY_3) ? Items.NETHERITE_PICKAXE : u.contains(SiteUpgrade.TOOL_QUALITY_2) ? Items.DIAMOND_PICKAXE : u.contains(SiteUpgrade.TOOL_QUALITY_1) ? Items.IRON_PICKAXE : Items.STONE_PICKAXE);
		int fortune = SiteUpgrade.fortune(u);
		if (fortune > 0) {
			tool.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.FORTUNE), fortune);
		}
		List<ItemStack> all = drops(level, pos, state, tool);
		if (!AWAutomationConfig.BREAK_EVENTS.get()) {
			return all;
		}
		List<ItemEntity> entities = new ArrayList<>();
		all.stream().filter(s -> !s.isEmpty()).forEach(s -> entities.add(new ItemEntity(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, s)));
		BlockDropsEvent event = new BlockDropsEvent(level, pos, state, level.getBlockEntity(pos), entities, hand(level), tool);
		return NeoForge.EVENT_BUS.post(event).isCanceled() ? List.of() : new ArrayList<>(event.getDrops().stream().map(ItemEntity::getItem).toList());
	}

	// ---- shown and saved

	public boolean isFinished() {
		return finished;
	}

	/** The height it digs at, or one of the numbers above. */
	@Override
	protected int status() {
		return finished ? FINISHED : full ? FULL : current == null ? worldPosition.getY() - 1 : level.isLoaded(current) ? current.getY() : UNLOADED;
	}

	@Override
	public Component describe(int status) {
		String key = "gui.ancientwarfareautomation.quarry.";
		return switch (status) {
			case FINISHED -> Component.translatable(key + "finished");
			case UNLOADED -> Component.translatable(key + "unloaded");
			case FULL -> Component.translatable(key + "full");
			default -> Component.translatable(key + "height", status);
		};
	}

	@Override
	protected void writeOwn(CompoundTag tag) {
		tag.putBoolean("finished", finished);
		if (current != null) {
			BlockPos p = current.subtract(worldPosition);
			tag.putIntArray("current", new int[] {p.getX(), p.getY(), p.getZ()});
		}
	}

	@Override
	protected void readOwn(CompoundTag tag) {
		finished = tag.getBoolean("finished");
		int[] p = tag.getIntArray("current");
		current = p.length == 3 && min() != null ? worldPosition.offset(p[0], p[1], p[2]) : null;
		if (current != null && (current.getX() < min().getX() || current.getX() > max().getX() || current.getZ() < min().getZ() || current.getZ() > max().getZ() || current.getY() < min().getY() || current.getY() > max().getY())) {
			current = null;
		}
		forget();
	}
}
