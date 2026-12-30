package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ForcedChunksSavedData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.chunk.ChunkLoaderBlockEntity;
import net.shadowmage.ancientwarfare.automation.config.AWAutomationConfig;
import net.shadowmage.ancientwarfare.automation.farm.CropFarmBlockEntity;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.mine.QuarryBlockEntity;
import net.shadowmage.ancientwarfare.core.access.Verdict;

import java.util.Map;
import java.util.Set;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.absent;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.lying;
import static net.shadowmage.ancientwarfare.gametest.WorkGameTests.count;

/** The quarry, and what keeps chunks loaded. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class QuarryGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final String BATCH = HiredGameTests.BATCH;
	/** Its area: x 0 to 6, z 3 to 6. */
	private static final BlockPos SITE = new BlockPos(4, 5, 2);
	private static final BlockPos LOW = new BlockPos(0, 1, 3);
	private static final BlockPos HIGH = new BlockPos(6, 4, 6);

	/** Four layers of stone. What is below them belongs to somebody else, so that the ground of the test world stays. */
	private static QuarryBlockEntity quarry(GameTestHelper h) {
		land(h, true);
		BlockPos.betweenClosed(LOW, HIGH).forEach(p -> h.setBlock(p, Blocks.STONE));
		h.setBlock(SITE, AncientWarfareAutomation.QUARRY.get());
		QuarryBlockEntity site = (QuarryBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(SITE));
		site.begin(absent(), Direction.SOUTH);
		return site;
	}

	private static void land(GameTestHelper h, boolean theirs) {
		int down = h.getLevel().getMinBuildHeight() - h.absolutePos(BlockPos.ZERO).getY();
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, down, 3), new BlockPos(6, 0, 6))) {
			if (theirs) {
				HiredGameTests.LAND.put(h.absolutePos(p), Verdict.DENY);
			} else {
				HiredGameTests.LAND.remove(h.absolutePos(p));
			}
		}
	}

	private static int standing(GameTestHelper h, Block block) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(LOW, HIGH)) {
			n += h.getBlockState(p).is(block) ? 1 : 0;
		}
		return n;
	}

	/** Goes past what is too hard, liquid or unbreakable; better tools begin again and dig it. Fifty units for each block. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 900)
	public static void quarryDigsWhatItsToolsCan(GameTestHelper h) {
		QuarryBlockEntity site = quarry(h);
		check(site.min().getY() == h.getLevel().getMinBuildHeight() + 1 && site.max().equals(h.absolutePos(HIGH)), "area " + site.min() + " to " + site.max());
		h.setBlock(new BlockPos(1, 3, 4), Blocks.DIAMOND_ORE);
		h.setBlock(new BlockPos(2, 3, 4), Blocks.OBSIDIAN);
		h.setBlock(new BlockPos(3, 1, 4), Blocks.BEDROCK);
		h.setBlock(new BlockPos(5, 4, 6), Blocks.IRON_ORE);
		h.setBlock(new BlockPos(6, 1, 6), Blocks.WATER);
		h.setBlock(new BlockPos(0, 2, 3), Blocks.AIR);
		h.runAtTickTime(20, () -> site.addEnergyFromWorker(3.0D));
		h.runAtTickTime(60, () -> check(site.energy() == 0.0D && count(site.main, Items.COBBLESTONE) == 3, "150 units: " + count(site.main, Items.COBBLESTONE) + " blocks, " + site.energy() + " left"));
		boolean[] supplied = {false};
		h.onEachTick(() -> {
			if (supplied[0]) {
				site.addEnergyFromWorker(1.0D);
			}
		});
		h.runAtTickTime(61, () -> supplied[0] = true);
		h.runAtTickTime(500, () -> {
			check(site.isFinished() && standing(h, Blocks.STONE) == 0 && standing(h, Blocks.DIAMOND_ORE) == 1 && standing(h, Blocks.OBSIDIAN) == 1 && standing(h, Blocks.BEDROCK) == 1, "finished " + site.isFinished() + ", stone left " + standing(h, Blocks.STONE));
			check(count(site.main, Items.COBBLESTONE) == 7 * 4 * 4 - 6 && count(site.main, Items.RAW_IRON) == 1, count(site.main, Items.COBBLESTONE) + " cobblestone, " + count(site.main, Items.RAW_IRON) + " iron");
			site.improve(SiteUpgrade.TOOL_QUALITY_1);
		});
		h.runAtTickTime(620, () -> {
			check(site.isFinished() && count(site.main, Items.DIAMOND) == 1 && standing(h, Blocks.OBSIDIAN) == 1, "iron tools: " + count(site.main, Items.DIAMOND) + " diamonds");
			site.improve(SiteUpgrade.TOOL_QUALITY_3);
		});
		h.runAtTickTime(740, () -> {
			land(h, false);
			check(count(site.main, Items.OBSIDIAN) == 1 && standing(h, Blocks.BEDROCK) == 1, "the best tools: " + count(site.main, Items.OBSIDIAN) + " obsidian");
			h.succeed();
		});
	}

	private static BlockPos watched;
	private static int asked;

	private static void more(BlockDropsEvent event) {
		if (event.getPos().equals(watched)) {
			asked++;
			event.getDrops().add(new ItemEntity(event.getLevel(), 0, 0, 0, new ItemStack(Items.EMERALD)));
		}
	}

	/** B1 and B8, and the event of Tweaked: other mods are asked once for each block, however long there is no room. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 700)
	public static void quarryWaitsForRoomAndGoesOn(GameTestHelper h) {
		QuarryBlockEntity site = quarry(h);
		watched = h.absolutePos(new BlockPos(0, 4, 3));
		asked = 0;
		java.util.function.Consumer<BlockDropsEvent> listener = QuarryGameTests::more;
		NeoForge.EVENT_BUS.addListener(BlockDropsEvent.class, listener);
		// Chunks are dug one after the other, so the first block is the corner whatever the grid of chunks is.
		for (int i = 0; i < 27; i++) {
			site.main.setStackInSlot(i, new ItemStack(Items.STICK, 64));
		}
		h.onEachTick(() -> site.addEnergyFromWorker(1.0D));
		h.runAtTickTime(200, () -> {
			check(standing(h, Blocks.STONE) == 112 && asked == 1 && lying(h, Items.COBBLESTONE) == 0, "full: " + standing(h, Blocks.STONE) + " stand, asked " + asked + " times");
			for (int i = 0; i < 27; i++) {
				site.main.setStackInSlot(i, ItemStack.EMPTY);
			}
		});
		h.runAtTickTime(240, () -> {
			int left = standing(h, Blocks.STONE);
			check(left < 112 && left > 40, "dug in 40 ticks: " + (112 - left));
			check(count(site.main, Items.EMERALD) == 1, "what another mod added: " + count(site.main, Items.EMERALD));
			CompoundTag saved = site.saveWithoutMetadata(h.getLevel().registryAccess());
			check(saved.getIntArray("current").length == 3 && !saved.getBoolean("finished"), "saved " + saved);
			// A block that was put back where it has been already stays, because it goes on where it was.
			h.setBlock(new BlockPos(0, 4, 3), Blocks.GOLD_BLOCK);
			site.loadWithComponents(saved, h.getLevel().registryAccess());
		});
		h.runAtTickTime(600, () -> {
			NeoForge.EVENT_BUS.unregister(listener);
			land(h, false);
			check(site.isFinished() && standing(h, Blocks.STONE) == 0 && standing(h, Blocks.GOLD_BLOCK) == 1 && count(site.main, Items.COBBLESTONE) == 112, "in the end " + standing(h, Blocks.STONE) + " stand, " + count(site.main, Items.COBBLESTONE) + " cobblestone");
			h.succeed();
		});
	}

	/** Every ticket that NeoForge remembers for blocks, by owner. */
	private static int tickets(GameTestHelper h, BlockPos owner) {
		ForcedChunksSavedData data = h.getLevel().getDataStorage().get(ForcedChunksSavedData.factory(), ForcedChunksSavedData.FILE_ID);
		if (data == null) {
			return 0;
		}
		Map<?, ? extends it.unimi.dsi.fastutil.longs.LongSet> all = data.getBlockForcedChunks().getTickingChunks();
		return all.entrySet().stream().filter(e -> owner.equals(ownerOf(e.getKey()))).mapToInt(e -> e.getValue().size()).sum();
	}

	/** NeoForge does not let others see this. */
	private static Object ownerOf(Object key) {
		try {
			var field = key.getClass().getDeclaredField("owner");
			field.setAccessible(true);
			return field.get(key);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 500)
	public static void chunksAreKeptAndLetGo(GameTestHelper h) {
		QuarryBlockEntity site = quarry(h);
		BlockPos at = h.absolutePos(SITE);
		ChunkPos own = new ChunkPos(at);
		check(!site.improve(SiteUpgrade.BASIC_CHUNK_LOADER) && !site.improve(SiteUpgrade.SIZE_LARGE) && site.widest() == 16, "a quarry took what is for farms");
		check(site.improve(SiteUpgrade.QUARRY_MEDIUM) && site.widest() == 32 && site.improve(SiteUpgrade.QUARRY_LARGE) && site.widest() == 64 && !site.improve(SiteUpgrade.QUARRY_MEDIUM), "size of quarries");
		check(site.improve(SiteUpgrade.QUARRY_CHUNK_LOADER), "no chunk loader for quarries");
		h.setBlock(new BlockPos(12, 1, 2), AncientWarfareAutomation.CROP_FARM.get());
		CropFarmBlockEntity farm = (CropFarmBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(12, 1, 2)));
		farm.begin(absent(), Direction.SOUTH);
		check(!farm.improve(SiteUpgrade.QUARRY_CHUNK_LOADER) && farm.improve(SiteUpgrade.BASIC_CHUNK_LOADER), "chunk loader for farms");
		BlockPos simple = new BlockPos(12, 1, 10);
		BlockPos deluxe = new BlockPos(14, 1, 10);
		h.setBlock(simple, AncientWarfareAutomation.SIMPLE_LOADER.get());
		h.setBlock(deluxe, AncientWarfareAutomation.DELUXE_LOADER.get());
		h.setBlock(new BlockPos(14, 1, 12), AncientWarfareAutomation.DELUXE_LOADER.get()); // two for the same chunk do not get in each other's way
		ChunkLoaderBlockEntity loader = (ChunkLoaderBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(deluxe));
		int[] farmChunks = {0};
		h.runAtTickTime(40, () -> {
			check(site.keptChunks().contains(own) && site.keptChunks().size() <= 2 && tickets(h, at) == site.keptChunks().size(), "quarry " + site.keptChunks() + ", " + tickets(h, at) + " tickets");
			Set<ChunkPos> fields = new java.util.HashSet<>(Set.of(new ChunkPos(farm.getBlockPos())));
			ChunkPos.rangeClosed(new ChunkPos(farm.min()), new ChunkPos(farm.max())).forEach(fields::add);
			farmChunks[0] = fields.size();
			check(farm.keptChunks().equals(fields) && tickets(h, farm.getBlockPos()) == fields.size(), "farm " + farm.keptChunks());
			check(tickets(h, h.absolutePos(simple)) == 9 && tickets(h, h.absolutePos(deluxe)) == 1, "loaders " + tickets(h, h.absolutePos(simple)) + " and " + tickets(h, h.absolutePos(deluxe)));
			loader.turn(12); // its own
			loader.turn(0);
			loader.turn(24);
			loader.turn(25);
			check(tickets(h, h.absolutePos(deluxe)) == 3 && loader.isKept(12) && loader.isKept(0), "chosen: " + tickets(h, h.absolutePos(deluxe)));
			loader.turn(24);
			check(loader.kept().size() == 2, "one let go: " + loader.kept());
			CompoundTag saved = loader.saveWithoutMetadata(h.getLevel().registryAccess());
			loader.loadWithComponents(saved, h.getLevel().registryAccess());
			check(loader.isKept(0) && !loader.isKept(24), "saved " + saved);
			Settings.set(AWAutomationConfig.KEEP_CHUNKS, false);
		});
		h.runAtTickTime(70, () -> {
			check(tickets(h, at) + tickets(h, farm.getBlockPos()) + tickets(h, h.absolutePos(simple)) + tickets(h, h.absolutePos(deluxe)) == 0, "switched off");
			Settings.set(AWAutomationConfig.KEEP_CHUNKS, true);
		});
		h.runAtTickTime(100, () -> {
			check(tickets(h, h.absolutePos(simple)) == 9 && tickets(h, h.absolutePos(deluxe)) == 2 && tickets(h, farm.getBlockPos()) == farmChunks[0], "switched on again");
			h.getLevel().destroyBlock(at, false);
			h.getLevel().destroyBlock(farm.getBlockPos(), false);
			h.getLevel().destroyBlock(h.absolutePos(simple), false);
			h.getLevel().destroyBlock(h.absolutePos(deluxe), false);
			check(tickets(h, at) + tickets(h, farm.getBlockPos()) + tickets(h, h.absolutePos(simple)) + tickets(h, h.absolutePos(deluxe)) == 0 && tickets(h, h.absolutePos(new BlockPos(14, 1, 12))) == 1, "broken ones keep chunks, or others let go too");
			h.getLevel().destroyBlock(h.absolutePos(new BlockPos(14, 1, 12)), false);
			land(h, false);
			h.succeed();
		});
	}

	/** B9: whatever kind of site, an area that is not loaded stays so. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 400)
	public static void farPlacesAreNotLoaded(GameTestHelper h) {
		java.util.List<net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity> sites = new java.util.ArrayList<>();
		int x = 1;
		for (Block block : new Block[] {AncientWarfareAutomation.CROP_FARM.get(), AncientWarfareAutomation.TREE_FARM.get(), AncientWarfareAutomation.FRUIT_FARM.get(), AncientWarfareAutomation.ANIMAL_FARM.get(), AncientWarfareAutomation.FISH_FARM.get(), AncientWarfareAutomation.QUARRY.get()}) {
			BlockPos pos = new BlockPos(x, 2, 2);
			x += 2;
			h.setBlock(pos, block);
			var site = (net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
			site.begin(absent(), Direction.SOUTH);
			CompoundTag tag = site.saveWithoutMetadata(h.getLevel().registryAccess());
			int[] area = tag.getIntArray("area");
			for (int i : new int[] {0, 3}) {
				area[i] += 3000 + x * 32;
			}
			tag.putIntArray("area", area);
			tag.remove("current");
			site.loadWithComponents(tag, h.getLevel().registryAccess());
			site.main.setStackInSlot(0, new ItemStack(Items.STICK));
			site.addEnergyFromWorker(3.0D);
			sites.add(site);
		}
		h.runAtTickTime(300, () -> {
			for (var site : sites) {
				check(site.min().getX() > site.getBlockPos().getX() + 2000 && !h.getLevel().hasChunkAt(site.min()) && !h.getLevel().hasChunkAt(site.max()), site.getBlockState().getBlock() + " loaded its area");
				check(site.energy() == 150.0D, site.getBlockState().getBlock() + " paid for nothing: " + site.energy());
			}
			h.succeed();
		});
	}
}
