package net.shadowmage.ancientwarfare.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;
import net.shadowmage.ancientwarfare.structure.town.TownLayout;
import net.shadowmage.ancientwarfare.structure.town.TownLayout.Area;
import net.shadowmage.ancientwarfare.structure.town.TownLayout.Piece;
import net.shadowmage.ancientwarfare.structure.town.TownLayout.Rect;
import net.shadowmage.ancientwarfare.structure.town.TownType;
import net.shadowmage.ancientwarfare.structure.town.TownTypes;
import net.shadowmage.ancientwarfare.structure.town.Towns;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;

/** Towns: the ten of 1.12.2, their plans, their files, and one that is really built. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class TownGameTests {
	private static final String EMPTY = "gametest/wide";

	private static boolean over(BoundingBox a, BoundingBox b) {
		return a.minX() <= b.maxX() && b.minX() <= a.maxX() && a.minZ() <= b.maxZ() && b.minZ() <= a.maxZ();
	}

	/** Every kind in every size it can have: walls without a gap, nothing in anything else, all halls find room. */
	@GameTest(template = EMPTY, timeoutTicks = 200)
	public static void townPlans(GameTestHelper h) {
		check(TownTypes.all().size() == 10, "ten kinds of towns, not " + TownTypes.all().size());
		check(TownTypes.usable().size() == 10, "all of them may come, not " + TownTypes.usable().size());
		Map<String, Integer> left = new TreeMap<>();
		for (TownType type : TownTypes.all().values()) {
			type.buildings().forEach(b -> check(Buildings.all().containsKey(b), type.id() + ": no building " + b));
			int least = Integer.MAX_VALUE;
			int most = 0;
			int plans = 0;
			for (int size = type.minSize(); size <= type.maxSize() + 1; size++) {
				for (int[] at : new int[][] {{0, 0, 0}, {-70, 33, 0}, {500, -900, 2}}) {
					Area area = new Area(at[0], at[1], at[0] + size - 1 + at[2], at[1] + size - 1, 70);
					TownLayout plan = Towns.layout(h.getLevel(), type, area);
					String name = type.id() + " " + area;
					plans++;
					plan.left.forEach(l -> left.merge(type.id().getPath() + " " + l.getPath(), 1, Integer::sum));
					least = Math.min(least, plan.buildings.size());
					most = Math.max(most, plan.buildings.size());
					walls(type, plan, name);
					overlaps(plan, name);
					TownLayout again = Towns.layout(h.getLevel(), type, area);
					check(again.buildings.equals(plan.buildings) && again.walls.equals(plan.walls) && again.lamps.equals(plan.lamps), name + " is not the same twice");
				}
			}
			AncientWarfareCore.LOG.info("Town plans {}: {} plans, {} to {} buildings", type.id(), plans, least, most);
		}
		AncientWarfareCore.LOG.info("Town plans without room: {}", left);
		h.succeed();
	}

	private static void walls(TownType type, TownLayout plan, String name) {
		if (type.walls().style() == TownType.Style.NONE) {
			check(plan.walls.isEmpty(), name + " has walls");
			return;
		}
		Rect w = plan.wall;
		Set<Long> covered = new HashSet<>();
		for (Piece p : plan.walls) {
			check(p.box().minX() >= w.minX() && p.box().maxX() <= w.maxX() && p.box().minZ() >= w.minZ() && p.box().maxZ() <= w.maxZ(), name + ": wall " + p + " stands outside " + w);
			for (int x = p.box().minX(); x <= p.box().maxX(); x++) {
				for (int z = p.box().minZ(); z <= p.box().maxZ(); z++) {
					check(covered.add(BlockPos.asLong(x, 0, z)) , name + ": two walls at " + x + " " + z);
				}
			}
		}
		for (int x = w.minX(); x <= w.maxX(); x++) {
			check(covered.contains(BlockPos.asLong(x, 0, w.minZ())) && covered.contains(BlockPos.asLong(x, 0, w.maxZ())), name + ": gap in the wall at " + x);
		}
		for (int z = w.minZ(); z <= w.maxZ(); z++) {
			check(covered.contains(BlockPos.asLong(w.minX(), 0, z)) && covered.contains(BlockPos.asLong(w.maxX(), 0, z)), name + ": gap in the wall at z " + z);
		}
	}

	private static void overlaps(TownLayout plan, String name) {
		List<Piece> all = new ArrayList<>(plan.buildings);
		all.addAll(plan.walls);
		for (int i = 0; i < plan.buildings.size(); i++) {
			BoundingBox a = all.get(i).box();
			check(a.minX() >= plan.outer.minX() && a.maxX() <= plan.outer.maxX() && a.minZ() >= plan.outer.minZ() && a.maxZ() <= plan.outer.maxZ(), name + ": " + all.get(i) + " stands outside the town");
			for (int k = i + 1; k < all.size(); k++) {
				check(!over(a, all.get(k).box()), name + ": " + all.get(i) + " stands in " + all.get(k));
			}
			for (Rect r : plan.streets) {
				check(a.minX() > r.maxX() || a.maxX() < r.minX() || a.minZ() > r.maxZ() || a.maxZ() < r.minZ(), name + ": " + all.get(i) + " stands on the street " + r);
			}
		}
	}

	private static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath("test", path);
	}

	private static JsonObject json(String text) {
		return JsonParser.parseString(text.replace('\'', '"')).getAsJsonObject();
	}

	/** Files of datapacks: a broken one keeps none of the others away. */
	@GameTest(template = EMPTY)
	public static void townFiles(GameTestHelper h) {
		List<String> errors = new ArrayList<>();
		Map<ResourceLocation, JsonElement> files = Map.of(
				id("good"), json("{'houses': {'a:b': 2}, 'streets': ['minecraft:stone_slab[type=double]'], 'biomes': ['#minecraft:is_forest']}"),
				id("off"), json("{'enabled': false}"),
				id("missing"), json("{'neoforge:conditions': [{'type': 'neoforge:mod_loaded', 'modid': 'nobody'}]}"),
				id("key"), json("{'house': {}}"),
				id("street"), json("{'streets': ['minecraft:no_such_block']}"),
				id("narrow"), json("{'min_size': 6, 'outskirts': 2, 'walls': {'style': 'random', 'size': 16}}"),
				id("pattern"), json("{'walls': {'style': 'pattern', 'sections': {'a': {'building': 'a:b'}}, 'patterns': {'3': 'a c a'}}}"),
				id("length"), json("{'walls': {'style': 'pattern', 'sections': {'a': {'building': 'a:b'}}, 'patterns': {'4': 'a a a'}}}"));
		Map<ResourceLocation, TownType> read = TownTypes.parse(files, ICondition.IContext.EMPTY, errors);
		check(read.keySet().equals(Set.of(id("good"), id("off"))), "read were " + read.keySet() + " " + errors);
		check(errors.size() == 5, "five errors, not " + errors);
		check(read.get(id("good")).settings().enabled() && !read.get(id("off")).settings().enabled(), "enabled");
		check(read.get(id("good")).streets().get(0).toString().contains("double"), "streets " + read.get(id("good")).streets());
		h.succeed();
	}

	/** Books with an enchantment that 1.12.2 only had as a number: the book stays, and can be loaded. */
	@GameTest(template = EMPTY)
	public static void namelessEnchantments(GameTestHelper h) throws java.io.IOException {
		var hovel = Buildings.all().get(AncientWarfareCore.id("town_house_norska/norska_town_gen_hovel1"));
		CompoundTag raw = Buildings.readRaw(h.getLevel().getServer(), hovel);
		check(raw.toString().contains("levels:{null:"), "the file has one");
		var resolved = net.shadowmage.ancientwarfare.structure.building.BuildingResolver.resolve(hovel, raw, net.shadowmage.ancientwarfare.core.replace.ReplacementContext.NONE);
		check(!resolved.nbt().toString().contains("null:"), "it is gone");
		check(resolved.nbt().toString().contains("\"minecraft:book\""), "the book is still there");
		h.succeed();
	}

	/** A small town far away from everything: it digs, builds, survives being written down in between, and leaves its marks. */
	@GameTest(template = EMPTY, timeoutTicks = 4000, batch = "town")
	public static void townStands(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		TownType type = TownType.parse(id("small"), json("{'min_size': 5, 'max_size': 5, 'block_size': 16, 'plot_size': 4, 'streets': ['minecraft:bricks'], 'prevent_hostile_spawns': true, 'villagers_per_chunk': 1,"
				+ "'set_biome': 'minecraft:savanna', 'lamp': 'ancientwarfare:town_cosmetic_sarkonid/sarkonid_town_gen_lamp',"
				+ "'main': ['ancientwarfare:town_house_norska/norska_town_gen_hovel1'], 'houses': {'ancientwarfare:town_house_norska/norska_town_gen_hovel2': 1}}"));
		BlockPos middle = h.absolutePos(BlockPos.ZERO).offset(3000, 0, 3000);
		int x = middle.getX() >> 4;
		int z = middle.getZ() >> 4;
		int ground = level.getSeaLevel();
		Towns towns = new Towns();
		check(towns.begin(level, type, new Area(x, z, x + 4, z + 4, ground)), "it begins");
		check(!towns.begin(level, type, new Area(x + 50, z, x + 54, z + 4, ground)), "only one at a time");
		Towns[] now = {towns};
		TownLayout plan = Towns.layout(level, type, new Area(x, z, x + 4, z + 4, ground));
		String[] last = {""};
		h.onEachTick(() -> {
			String doing = now[0].doing();
			if (doing == null) {
				return;
			}
			if (!doing.equals(last[0])) { // as if the server had been stopped here
				last[0] = doing;
				now[0] = Towns.read(now[0].save(new CompoundTag(), level.registryAccess()), level.registryAccess());
				check(doing.equals(now[0].doing()), "written down as " + doing + ", read as " + now[0].doing());
			}
			now[0].tick(level);
		});
		h.succeedWhen(() -> {
			h.assertTrue(now[0].doing() == null, "still " + now[0].doing());
			check(now[0].all().size() == 1, "one town");
			check(plan.left.isEmpty() && plan.buildings.size() > 2, "buildings " + plan.buildings.size() + ", no room for " + plan.left);
			int bricks = 0;
			for (Rect r : plan.streets) {
				BlockState s = level.getBlockState(new BlockPos(r.minX(), ground, r.minZ()));
				bricks += s.is(Blocks.BRICKS) ? 1 : 0;
			}
			check(bricks > plan.streets.size() / 2, "streets " + bricks + " of " + plan.streets.size());
			for (Piece p : plan.buildings) {
				check(BlockPos.betweenClosedStream(p.box()).filter(b -> b.getY() > ground).anyMatch(b -> !level.isEmptyBlock(b)), "nothing stands at " + p);
			}
			check(!plan.lamps.isEmpty() && plan.lamps.stream().anyMatch(l -> !level.isEmptyBlock(l.spot().entrance())), "lamps");
			for (int i = 0; i < 40; i++) {
				BlockPos p = new BlockPos(plan.outer.minX() + i, ground, plan.outer.minZ());
				check(!level.isEmptyBlock(p), "no ground at " + p);
			}
			BlockPos center = new BlockPos((plan.outer.minX() + plan.outer.maxX()) / 2, ground + 1, (plan.outer.minZ() + plan.outer.maxZ()) / 2);
			check(level.getBiome(center).is(ResourceLocation.withDefaultNamespace("savanna")), "biome " + level.getBiome(center));
			check(StructureRecords.of(level).keepsMonstersOut(level, center), "no monsters come in the town");
			check(StructureRecords.of(level).at(center).building.equals(type.id()), "the town is written down");
		});
	}
}
