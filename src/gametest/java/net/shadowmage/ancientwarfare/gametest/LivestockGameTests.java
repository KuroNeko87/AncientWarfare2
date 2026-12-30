package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.shadowmage.ancientwarfare.automation.farm.AnimalFarmBlockEntity;
import net.shadowmage.ancientwarfare.automation.farm.FishFarmBlockEntity;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.site.Store;
import net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity;
import net.shadowmage.ancientwarfare.core.access.Verdict;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.absent;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.lying;
import static net.shadowmage.ancientwarfare.gametest.WorkGameTests.count;

/** Animal farm and fish farm. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class LivestockGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final String BATCH = HiredGameTests.BATCH;
	/** Its area: x 0 to 6, z 3 to 6. */
	private static final BlockPos SITE = new BlockPos(4, 1, 2);
	private static final int COWS = 0, SHEEP = 1, PIGS = 3;

	@SuppressWarnings("unchecked")
	private static <T extends WorkSiteBlockEntity> T site(GameTestHelper h, BlockPos pos, Block block) {
		h.setBlock(pos, block);
		T site = (T) h.getLevel().getBlockEntity(h.absolutePos(pos));
		site.begin(absent(), Direction.SOUTH);
		return site;
	}

	private static AnimalFarmBlockEntity farm(GameTestHelper h) {
		BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(8, 0, 8)).forEach(p -> h.setBlock(p, Blocks.STONE));
		return site(h, SITE, AncientWarfareAutomation.ANIMAL_FARM.get());
	}

	private static <A extends Animal> A animal(GameTestHelper h, EntityType<A> type, int x, int z) {
		A a = h.spawn(type, new BlockPos(x, 1, z));
		a.setNoAi(true);
		a.setPersistenceRequired();
		a.setAge(0);
		return a;
	}

	/** Livestock Overhaul takes the game's own animals away as soon as they appear, so nothing can be tested on them. */
	private static boolean replaced(GameTestHelper h) {
		if (ModList.get().isLoaded("dragnlivestock")) {
			com.mojang.logging.LogUtils.getLogger().info("Not run with Livestock Overhaul: a test of the game's own animals");
			h.succeed();
			return true;
		}
		return false;
	}

	private static void limit(WorkSiteBlockEntity farm, int row, int to) {
		while (farm.settings().get(row).value() != to) {
			farm.adjust(row, farm.settings().get(row).value() < to);
		}
	}

	private static long alive(List<? extends Animal> all) {
		return all.stream().filter(Animal::isAlive).count();
	}

	/** One cow alone gave no milk in 1.12.2. Nothing falls to the ground, shears stay whole, each thing costs the ordinary 50. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1600)
	public static void sheepAndCowsGive(GameTestHelper h) {
		if (replaced(h)) {
			return;
		}
		AnimalFarmBlockEntity farm = farm(h);
		Sheep sheep = animal(h, EntityType.SHEEP, 1, 4);
		Sheep shorn = animal(h, EntityType.SHEEP, 2, 4);
		shorn.setSheared(true);
		Sheep lamb = animal(h, EntityType.SHEEP, 3, 4);
		lamb.setBaby(true);
		sheep.setColor(net.minecraft.world.item.DyeColor.RED);
		animal(h, EntityType.COW, 5, 5);
		farm.tools.setStackInSlot(0, new ItemStack(Items.SHEARS));
		farm.tools.setStackInSlot(1, new ItemStack(Items.BUCKET, 2));
		check(farm.tools.isItemValid(0, new ItemStack(Items.BUCKET)) && !farm.tools.isItemValid(0, new ItemStack(Items.MILK_BUCKET)) && farm.plants.isItemValid(0, new ItemStack(Items.WHEAT)) && !farm.plants.isItemValid(0, new ItemStack(Items.LEATHER)), "what goes where");
		farm.addEnergyFromWorker(3.0D);
		h.succeedWhen(() -> {
			h.assertTrue(count(farm.main, Items.MILK_BUCKET) == 2, count(farm.main, Items.MILK_BUCKET) + " milk");
			check(sheep.isSheared() && !lamb.isSheared() && count(farm.main, Items.RED_WOOL) > 0 && lying(h, Items.RED_WOOL) == 0, count(farm.main, Items.RED_WOOL) + " wool, on the ground " + lying(h, Items.RED_WOOL));
			check(count(farm.tools, Items.BUCKET) == 0 && !farm.tools.getStackInSlot(0).isDamaged() && farm.energy() == 0.0D, "left: " + farm.tools.getStackInSlot(1) + ", " + farm.energy());
		});
	}

	/** B12: more than the limit are culled, their goods come once and into the storage. Young ones and those with a name stay. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 900)
	public static void onlyTooManyAreCulled(GameTestHelper h) {
		if (replaced(h)) {
			return;
		}
		AnimalFarmBlockEntity farm = farm(h);
		List<Animal> pigs = new java.util.ArrayList<>();
		for (int i = 0; i < 9; i++) {
			pigs.add(animal(h, EntityType.PIG, i % 6, 3 + i / 6));
		}
		pigs.get(0).setCustomName(Component.literal("Wilbur"));
		pigs.get(1).setBaby(true);
		pigs.get(2).setInLove(null);
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(300, () -> {
			check(alive(pigs) == 7, "limit 6: " + (alive(pigs) - 1) + " grown ones are left"); // eight grown ones
			int meat = count(farm.main, Items.PORKCHOP);
			check(meat >= 2 && meat <= 6 && lying(h, Items.PORKCHOP) == 0, meat + " porkchops, on the ground " + lying(h, Items.PORKCHOP));
			limit(farm, PIGS, 0);
		});
		h.runAtTickTime(320, () -> check(pigs.get(2).isAlive(), "one in love was culled"));
		h.runAtTickTime(860, () -> {
			check(pigs.get(0).isAlive() && pigs.get(1).isAlive() && alive(pigs) == 2, "limit 0: " + alive(pigs) + " are left"); // love lasts 600 ticks
			h.succeed();
		});
	}

	/** B13: two of the same food for two that mate, and then there is a calf. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1200)
	public static void foodMakesYoung(GameTestHelper h) {
		if (replaced(h)) {
			return;
		}
		AnimalFarmBlockEntity farm = farm(h);
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(1, 1, 3), new BlockPos(5, 2, 6))) {
			if (p.getX() == 1 || p.getX() == 5 || p.getZ() == 3 || p.getZ() == 6) {
				h.setBlock(p, Blocks.GLASS);
			}
		}
		animal(h, EntityType.COW, 2, 4).setNoAi(false);
		animal(h, EntityType.COW, 4, 5).setNoAi(false);
		farm.plants.setStackInSlot(0, new ItemStack(Items.WHEAT_SEEDS, 5));
		farm.plants.setStackInSlot(1, new ItemStack(Items.WHEAT, 1));
		farm.plants.setStackInSlot(2, new ItemStack(Items.WHEAT, 2));
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.succeedWhen(() -> {
			h.assertTrue(h.getLevel().getEntitiesOfClass(Animal.class, EncounterGameTests.area(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(8, 4, 8))), Animal::isBaby).size() == 1, "no calf");
			check(count(farm.plants, Items.WHEAT) == 1 && count(farm.plants, Items.WHEAT_SEEDS) == 5, count(farm.plants, Items.WHEAT) + " wheat left");
		});
	}

	/** B4: animals and things on land of others are left alone. What one has set is saved. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 500)
	public static void animalsOfOthers(GameTestHelper h) {
		if (replaced(h)) {
			return;
		}
		AnimalFarmBlockEntity farm = farm(h);
		Animal theirs = animal(h, EntityType.PIG, 1, 4);
		Animal ours = animal(h, EntityType.PIG, 5, 4);
		limit(farm, PIGS, 0);
		limit(farm, SHEEP, 9);
		BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(2, 4, 8)).forEach(p -> HiredGameTests.LAND.put(h.absolutePos(p), Verdict.DENY));
		for (Item item : List.of(Items.EGG, Items.STICK, Items.BLUE_WOOL)) {
			for (int x : new int[] {1, 5}) {
				BlockPos at = h.absolutePos(new BlockPos(x, 1, 6));
				ItemEntity e = new ItemEntity(h.getLevel(), at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, new ItemStack(item), 0, 0, 0);
				h.getLevel().addFreshEntity(e);
			}
		}
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(400, () -> {
			BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(2, 4, 8)).forEach(p -> HiredGameTests.LAND.remove(h.absolutePos(p)));
			check(theirs.isAlive() && !ours.isAlive(), "theirs " + theirs.isAlive() + ", ours " + ours.isAlive());
			check(count(farm.main, Items.EGG) == 1 && lying(h, Items.EGG) == 1 && count(farm.main, Items.BLUE_WOOL) == 1 && lying(h, Items.STICK) == 2, count(farm.main, Items.EGG) + " eggs, " + lying(h, Items.STICK) + " sticks lie");
			CompoundTag saved = farm.saveWithoutMetadata(h.getLevel().registryAccess());
			limit(farm, SHEEP, 3);
			farm.loadWithComponents(saved, h.getLevel().registryAccess());
			check(farm.settings().get(SHEEP).value() == 9 && farm.settings().get(PIGS).value() == 0 && farm.settings().get(COWS).value() == 6, "saved: " + farm.settings());
			h.succeed();
		});
	}

	@SuppressWarnings("unchecked")
	private static Animal overhauled(GameTestHelper h, String id, int gender, int x) {
		var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse("dragnlivestock:" + id));
		check(type.isPresent(), "the names have changed: " + id);
		Animal a = animal(h, (EntityType<Animal>) type.get(), x, 4);
		CompoundTag tag = a.saveWithoutId(new CompoundTag());
		tag.putInt("Gender", gender);
		tag.putInt("Breed", 0);
		a.load(tag);
		return a;
	}

	private static String tell(Animal a) {
		CompoundTag t = a.saveWithoutId(new CompoundTag());
		return " [" + a.isAlive() + a.isRemoved() + " age " + a.getAge() + " gender " + t.get("Gender") + " breed " + t.get("Breed") + " milked " + t.get("Milked") + " " + t.get("MilkedTime") + " at " + a.position() + " health " + a.getHealth() + "]";
	}

	private static String where(GameTestHelper h) {
		return h.getLevel().getEntitiesOfClass(ItemEntity.class, EncounterGameTests.area(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(8, 4, 8)))).stream().map(e -> " " + e.position().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(h.absolutePos(BlockPos.ZERO))) + " age " + e.getAge()).toList().toString();
	}

	/** Livestock Overhaul puts its own animals in the place of the game's. Without it, only the kinds are looked at. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 2000)
	public static void animalsOfLivestockOverhaul(GameTestHelper h) {
		if (!ModList.get().isLoaded("dragnlivestock")) {
			check(EntityType.MOOSHROOM.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, AncientWarfareAutomation.id("livestock/cows"))), "mooshrooms are cows");
			h.succeed();
			return;
		}
		AnimalFarmBlockEntity farm = farm(h);
		Animal cow = overhauled(h, "o_cow", 0, 1);
		Animal cow2 = overhauled(h, "o_cow", 0, 2);
		Animal bull = overhauled(h, "o_cow", 1, 3);
		Animal sheep = overhauled(h, "o_sheep", 0, 5);
		Animal pig = overhauled(h, "o_pig", 0, 6);
		farm.tools.setStackInSlot(0, new ItemStack(Items.SHEARS));
		farm.tools.setStackInSlot(1, new ItemStack(Items.BUCKET, 5));
		limit(farm, PIGS, 0);
		h.onEachTick(() -> farm.addEnergyFromWorker(1.0D));
		h.runAtTickTime(900, () -> {
			check(count(farm.main, Items.MILK_BUCKET) == 2 && count(farm.tools, Items.BUCKET) == 3, count(farm.main, Items.MILK_BUCKET) + " milk of two cows and a bull that need a rest: " + tell(cow) + tell(cow2) + tell(bull) + where(h) + farm.energy());
			int wool = 0;
			for (int i = 0; i < farm.main.getSlots(); i++) {
				String id = BuiltInRegistries.ITEM.getKey(farm.main.getStackInSlot(i).getItem()).getPath();
				wool += id.contains("wool") ? farm.main.getStackInSlot(i).getCount() : 0;
			}
			check(wool >= 3, wool + " wool in the storage: " + java.util.stream.IntStream.range(0, 6).mapToObj(farm.main::getStackInSlot).toList());
			List<ItemStack> lie = h.getLevel().getEntitiesOfClass(ItemEntity.class, EncounterGameTests.area(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(8, 4, 8)))).stream().map(ItemEntity::getItem).toList();
			check(!pig.isAlive() && sheep.isAlive() && lie.isEmpty(), "pig " + pig.isAlive() + ", sheep " + sheep.isAlive() + ", cows " + cow.isAlive() + cow2.isAlive() + bull.isAlive() + ", on the ground " + lie + ", in the storage " + java.util.stream.IntStream.range(0, 12).mapToObj(farm.main::getStackInSlot).toList() + where(h));
			farm.plants.setStackInSlot(0, new ItemStack(Items.WHEAT, 10));
		});
		h.runAtTickTime(1150, () -> {
			check(bull.isInLove() && cow.isInLove() != cow2.isInLove() && count(farm.plants, Items.WHEAT) == 8, "in love: bull " + bull.isInLove() + ", cows " + cow.isInLove() + cow2.isInLove() + ", wheat " + count(farm.plants, Items.WHEAT));
			farm.plants.setStackInSlot(0, ItemStack.EMPTY);
			List.of(cow, cow2, bull).forEach(Animal::resetLove);
			limit(farm, COWS, 2);
		});
		h.runAtTickTime(1400, () -> {
			check(bull.isAlive() && cow.isAlive() != cow2.isAlive(), "of the pair one was culled: bull " + bull.isAlive() + ", cows " + cow.isAlive() + cow2.isAlive());
			h.succeed();
		});
	}

	/** Water is counted from the surface down. Treasure comes too, though there is no hook. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1700)
	public static void fishInkAndTreasure(GameTestHelper h) {
		for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 0, 0), new BlockPos(15, 5, 15))) {
			boolean rim = p.getY() == 0 || p.getX() == 0 || p.getX() == 15 || p.getZ() == 0 || p.getZ() == 15;
			h.setBlock(p, rim ? Blocks.GLASS : Blocks.WATER);
		}
		h.setBlock(new BlockPos(3, 4, 3), Blocks.STONE); // of five below each other one counts
		FishFarmBlockEntity farm = site(h, new BlockPos(8, 6, 0), AncientWarfareAutomation.FISH_FARM.get());
		farm.improve(SiteUpgrade.SIZE_LARGE);
		for (int i = 0; i < 10; i++) {
			if (i < 7) {
				farm.resize(Direction.Axis.X, true);
			}
			farm.resize(Direction.Axis.Z, true);
		}
		for (int i = 0; i < 4; i++) {
			farm.move(Direction.EAST);
		}
		check(farm.min().equals(h.absolutePos(new BlockPos(1, 1, 1))) && farm.max().equals(h.absolutePos(new BlockPos(14, 5, 14))), "area " + farm.min().subtract(h.absolutePos(BlockPos.ZERO)) + " to " + farm.max().subtract(h.absolutePos(BlockPos.ZERO)));
		farm.nextStore(Store.Side.TOP);
		check(farm.store(Store.Side.TOP) == Store.MAIN && farm.store(Store.Side.FRONT) == Store.NONE, "sides");
		farm.nextStore(Store.Side.TOP);
		check(farm.store(Store.Side.TOP) == Store.NONE, "a side leads to what this site does not have");
		farm.adjust(0, false);
		Map<Item, Integer> got = new HashMap<>();
		int[] treasure = {0};
		h.onEachTick(() -> {
			farm.addEnergyFromWorker(1.0D);
			for (int i = 0; i < farm.main.getSlots(); i++) {
				ItemStack s = farm.main.getStackInSlot(i);
				if (!s.isEmpty()) {
					got.merge(s.getItem(), s.getCount(), Integer::sum);
					treasure[0] += s.isEnchanted() || s.is(Items.ENCHANTED_BOOK) || s.is(Items.NAME_TAG) || s.is(Items.SADDLE) || s.is(Items.NAUTILUS_SHELL) ? 1 : 0;
					farm.main.setStackInSlot(i, ItemStack.EMPTY);
				}
			}
		});
		h.runAtTickTime(200, () -> {
			check(farm.water() == 14 * 14 * 5 - 4, farm.water() + " water");
			check(got.keySet().equals(java.util.Set.of(Items.INK_SAC)), "only ink: " + got);
			got.clear();
			farm.adjust(0, true);
			farm.adjust(1, false);
		});
		h.runAtTickTime(1600, () -> {
			int all = got.values().stream().mapToInt(Integer::intValue).sum();
			com.mojang.logging.LogUtils.getLogger().info("Fish farm: {} things, {} of them treasure: {}", all, treasure[0], got);
			boolean plain = !ModList.get().isLoaded("aquaculture");
			check(all > 100 && treasure[0] > 0 && treasure[0] < all / 6 && (!plain || got.getOrDefault(Items.COD, 0) > all / 4), all + " things, treasure " + treasure[0] + ": " + got);
			h.succeed();
		});
	}
}
