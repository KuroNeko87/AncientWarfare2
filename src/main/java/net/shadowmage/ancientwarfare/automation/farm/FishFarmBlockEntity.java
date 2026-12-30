package net.shadowmage.ancientwarfare.automation.farm;

import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.site.Store;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** Fishes in the five layers below it. The more water, the more often something bites; a try that brings nothing costs nothing. */
public class FishFarmBlockEntity extends WorkSiteBlockEntity {
	private static final int DEEP = 5;
	/** With this much, each try brings something. */
	public static final int MOST_WATER = ROW * ROW * DEEP;
	private boolean fish = true;
	private boolean ink = true;
	private int water;
	private int scan;

	public FishFarmBlockEntity(BlockPos pos, BlockState state) {
		super(AncientWarfareAutomation.FISH_FARM_ENTITY.get(), pos, state);
	}

	@Override
	public WorkType getWorkType() {
		return WorkType.FARMING;
	}

	@Override
	protected int lowest() {
		return -DEEP;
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

	@Override
	protected void areaChanged() {
		water = 0;
		scan = 0;
	}

	public int water() {
		return water;
	}

	@Override
	protected int status() {
		return water;
	}

	@Override
	public Component describe(int status) {
		return Component.translatable("gui.ancientwarfareautomation.water", status, MOST_WATER);
	}

	/** Each column from its surface down to the first thing that is not water. */
	@Override
	protected void watch(ServerLevel level) {
		if (scan-- > 0) {
			return;
		}
		scan = 200;
		water = 0;
		for (int x = min().getX(); x <= max().getX(); x++) {
			for (int z = min().getZ(); z <= max().getZ(); z++) {
				BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, max().getY(), z);
				if (!level.isLoaded(p) || !may(p)) {
					continue;
				}
				for (; p.getY() >= min().getY() && level.getFluidState(p).is(FluidTags.WATER); p.move(0, -1, 0)) {
					water++;
				}
			}
		}
	}

	@Nullable
	@Override
	protected Job next() {
		return water > 0 && (fish || ink) ? new Job(1.0D, this::fish) : null;
	}

	private boolean fish(ServerLevel level) {
		RandomSource random = level.random;
		if (random.nextFloat() * MOST_WATER > water) {
			return false;
		}
		int fortune = SiteUpgrade.fortune(upgrades());
		List<ItemStack> goods = fish && (!ink || random.nextBoolean()) ? caught(level, random, fortune) : List.of(new ItemStack(Items.INK_SAC, 1 + random.nextInt(fortune + 1)));
		if (goods.isEmpty() || !fits(goods)) {
			return false;
		}
		store(level, worldPosition, goods);
		return true;
	}

	/** Since 1.16 the game's own table gives treasure only to a hook in open water, and here is no hook. So treasure is drawn beside it, as often as in 1.12.2. */
	private List<ItemStack> caught(ServerLevel level, RandomSource random, int fortune) {
		LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, worldPosition.getCenter()).withParameter(LootContextParams.TOOL, new ItemStack(Items.FISHING_ROD)).withLuck(fortune).create(LootContextParamSets.FISHING);
		boolean treasure = random.nextInt(100 - fortune) < 5 + 2 * fortune;
		return new ArrayList<>(level.getServer().reloadableRegistries().getLootTable(treasure ? BuiltInLootTables.FISHING_TREASURE : BuiltInLootTables.FISHING).getRandomItems(params));
	}

	@Override
	public List<Setting> settings() {
		return List.of(new Setting("fish", fish ? 1 : 0, false), new Setting("ink", ink ? 1 : 0, false));
	}

	@Override
	protected void set(int setting, boolean up) {
		if (setting == 0) {
			fish = up;
		} else {
			ink = up;
		}
	}

	@Override
	protected void writeOwn(CompoundTag tag) {
		tag.putBoolean("fish", fish);
		tag.putBoolean("ink", ink);
	}

	@Override
	protected void readOwn(CompoundTag tag) {
		fish = !tag.contains("fish") || tag.getBoolean("fish");
		ink = !tag.contains("ink") || tag.getBoolean("ink");
	}
}
