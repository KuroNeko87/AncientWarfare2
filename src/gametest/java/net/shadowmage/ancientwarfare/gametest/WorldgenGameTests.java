package net.shadowmage.ancientwarfare.gametest;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;
import net.shadowmage.ancientwarfare.structure.worldgen.Catalog;
import net.shadowmage.ancientwarfare.structure.worldgen.Ground;
import net.shadowmage.ancientwarfare.structure.worldgen.Site;
import net.shadowmage.ancientwarfare.structure.worldgen.Territories;
import net.shadowmage.ancientwarfare.structure.worldgen.Territories.Territory;
import net.shadowmage.ancientwarfare.structure.worldgen.TerritoryTypes;
import net.shadowmage.ancientwarfare.structure.worldgen.WorldGenerator;
import net.shadowmage.ancientwarfare.structure.worldgen.WorldgenSettings;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;

/** Territories, and buildings that suit the land. The numbers are those of docs/plans/M6a.md. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class WorldgenGameTests {
	private static final String EMPTY = "gametest/wide";

	private static Holder<Biome> biome(GameTestHelper h, ResourceKey<Biome> key) {
		return h.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(key);
	}

	private static WorldgenSettings settings(String json) {
		return WorldgenSettings.parse(JsonParser.parseString(json).getAsJsonObject(), "", 0);
	}

	// ---- G1: territories

	/** Plains west of a line, desert east of it. */
	private static Territories land(GameTestHelper h, long seed, int[][] visits) {
		Holder<Biome> plains = biome(h, Biomes.PLAINS);
		Holder<Biome> desert = biome(h, Biomes.DESERT);
		Holder<Biome> ocean = biome(h, Biomes.OCEAN);
		Territories t = new Territories();
		for (int[] v : visits) {
			t.claim(v[0], v[1], RandomSource.create(seed ^ v[0] * 31L ^ v[1]), c -> ChunkPos.getZ(c) > 60 ? ocean : ChunkPos.getX(c) < 0 ? plains : desert,
					b -> b == plains ? List.of("empire", "ruins") : b == desert ? List.of("zimba", "ruins") : List.of(), n -> 5);
		}
		return t;
	}

	@GameTest(template = EMPTY)
	public static void territoriesGrowWithinTheirBiomes(GameTestHelper h) {
		int[][] visits = {{-3, 0}, {4, 2}, {-40, -20}, {30, 30}, {0, 61}, {-3, 1}, {-60, 5}};
		Territories a = land(h, 77, visits);
		Territories b = land(h, 77, visits);
		check(a.at(0, 61) == null, "somebody owns the sea");
		long counted = 0;
		for (Territory t : a.all()) {
			int radius = TerritoryTypes.get(t.name).radius();
			counted += t.size();
			for (int x = -100; x <= 100; x++) {
				for (int z = -100; z <= 100; z++) {
					if (a.at(x, z) == t) {
						check(t.name.equals("ruins") || t.name.equals(x < 0 ? "empire" : "zimba"), t.name + " in the wrong biome at " + x + " " + z);
						check(Math.hypot(x * 16 + 8 - t.centerX(), z * 16 + 8 - t.centerZ()) < radius * 16 * 1.6, t.name + " reaches too far, to " + x + " " + z);
						check(b.at(x, z) != null && b.at(x, z).id == t.id && b.at(x, z).name.equals(t.name), "the same seed gave another land");
					}
				}
			}
			check(t.left() == (int) (TerritoryTypes.get(t.name).value() * t.size()), "budget " + t.left());
		}
		check(counted > 200 && a.at(-3, 0) == a.at(-3, 1), "territories are small: " + counted);
		Territories back = Territories.read(a.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
		check(back.all().size() == a.all().size() && back.at(-3, 0).name.equals(a.at(-3, 0).name) && back.at(-3, 0).size() == a.at(-3, 0).size() && back.at(-3, 0).centerX() == a.at(-3, 0).centerX(), "not the same after saving");
		h.succeed();
	}

	/** Every biome a building of 1.12.2 names leads to one of today, and the settings of its territories arrived. */
	@GameTest(template = EMPTY)
	public static void oldBiomesHaveAHome(GameTestHelper h) {
		var biomes = h.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
		Map<String, Integer> tags = new HashMap<>();
		biomes.getTags().filter(p -> p.getFirst().location().getPath().startsWith("legacy/")).forEach(p -> tags.put(p.getFirst().location().getPath(), p.getSecond().size()));
		check(tags.size() == 285 && tags.values().stream().allMatch(n -> n > 0), tags.size() + " old biomes, without any: " + tags.entrySet().stream().filter(e -> e.getValue() == 0).toList());
		WorldgenSettings s = settings("{legacy_biomes: ['minecraft:mutated_forest', 'byg:minecraft:swampland', 'nt:tundra'], legacy_dimensions: ['0']}");
		check(s.fits(biome(h, Biomes.FLOWER_FOREST)) && s.fits(biome(h, Biomes.SNOWY_PLAINS)) && !s.fits(biome(h, Biomes.FOREST)), "whitelist");
		s = settings("{excluded_biomes: ['#minecraft:is_ocean']}");
		check(s.fits(biome(h, Biomes.FOREST)) && !s.fits(biome(h, Biomes.DEEP_OCEAN)) && s.fits(ResourceLocation.parse("overworld")) && !s.fits(ResourceLocation.parse("the_nether")), "blacklist");
		check(!settings("{}").fits(biome(h, Biomes.FOREST)) && settings("{excluded_biomes: []}").fits(biome(h, Biomes.FOREST)), "nowhere and everywhere");
		check(TerritoryTypes.get("empire").radius() == 23 && TerritoryTypes.get("nogg").radius() == 23 && TerritoryTypes.get("generic").value() == 0.1F && TerritoryTypes.get("nobody").radius() == 11, "territory files");
		List<String> errors = new ArrayList<>();
		TerritoryTypes.parse(Map.of(ResourceLocation.parse("a:b"), JsonParser.parseString("{max_radius: 900}"), ResourceLocation.parse("a:c"), JsonParser.parseString("{radius: 3}")), ICondition.IContext.EMPTY, errors);
		check(errors.size() == 2, "errors " + errors);
		h.succeed();
	}

	// ---- G2: the land

	/** Beyond the walls of the tests, where nobody has built. */
	private static BlockPos wild(GameTestHelper h, int which) {
		BlockPos at = h.absolutePos(BlockPos.ZERO).offset(0, 0, 4000 + which * 4000);
		EncounterGameTests.wake(h, at, 64);
		return new BlockPos(at.getX(), Ground.top(h.getLevel(), at.getX(), at.getZ(), false), at.getZ());
	}

	/** A house of 9 by 9 with a cellar one block deep, its door in the south. */
	private static Catalog.Candidate house(GameTestHelper h, String name) {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(9, 6, 9));
		CompoundTag planks = NbtUtils.writeBlockState(Blocks.OAK_PLANKS.defaultBlockState());
		CompoundTag grass = NbtUtils.writeBlockState(Blocks.GRASS_BLOCK.defaultBlockState());
		CompoundTag air = NbtUtils.writeBlockState(Blocks.AIR.defaultBlockState());
		for (BlockPos p : BlockPos.betweenClosed(0, 0, 0, 8, 5, 8)) {
			boolean wall = p.getX() == 2 || p.getX() == 6 || p.getZ() == 2 || p.getZ() == 6;
			boolean in = p.getX() >= 2 && p.getX() <= 6 && p.getZ() >= 2 && p.getZ() <= 6;
			b.block(p.immutable(), p.getY() == 0 ? in && !wall ? air : in ? planks : grass : in && (wall || p.getY() == 5) ? planks : air, null);
		}
		Path file = h.getLevel().getServer().getWorldPath(LevelResource.GENERATED_DIR).resolve("awtest/structures/worldgen_house.nbt");
		try {
			Files.createDirectories(file.getParent());
			NbtIo.writeCompressed(b.build(), file);
		}
		catch (IOException e) {
			throw new IllegalStateException(e);
		}
		BuildingDefinition building = Buildings.all().get(ResourceLocation.fromNamespaceAndPath("awtest", "worldgen_" + name));
		return new Catalog.Candidate(building, building.worldgenSettings());
	}

	private static Site.Refusal force(GameTestHelper h, Catalog.Candidate c, BlockPos at, Rotation rotation) {
		try {
			return WorldGenerator.force(h.getLevel(), c, at, rotation);
		}
		catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Earth up to a height above the flat land, grass on top. */
	private static void shape(ServerLevel level, BlockPos middle, int radius, IntBinaryOperator height) {
		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				int up = height.applyAsInt(x, z);
				for (int y = 1; y <= up; y++) {
					level.setBlock(middle.offset(x, y, z), (y == up ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		}
	}

	private static StructureRecords.Entry stands(GameTestHelper h, Catalog.Candidate c, BlockPos near) {
		return StructureRecords.of(h.getLevel()).entries().stream().filter(e -> e.building.equals(c.id()) && e.box.inflatedBy(20).isInside(near)).findFirst().orElse(null);
	}

	/** On a hillside: refused where it is steeper than allowed; otherwise the ground runs gently to the door, no tree is cut in half, and no hole stays under the house. */
	@GameTest(template = EMPTY, batch = "worldgen_hill", timeoutTicks = 200)
	public static void theLandRunsUpToTheWalls(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos flat = wild(h, 0);
		shape(level, flat, 30, (x, z) -> Math.max(0, Math.min(12, (x + 12) / 2)));
		Catalog.Candidate strict = house(h, "strict");
		Catalog.Candidate house = house(h, "hill");
		BlockPos tree = flat.offset(4, Ground.top(level, flat.getX() + 4, flat.getZ(), false) - flat.getY() + 1, 0);
		for (int y = 0; y < 6; y++) {
			level.setBlockAndUpdate(tree.above(y), Blocks.OAK_LOG.defaultBlockState());
		}
		BlockPos.betweenClosed(tree.offset(-2, 4, -2), tree.offset(2, 6, 2)).forEach(p -> {
			if (level.getBlockState(p).isAir()) {
				level.setBlock(p, Blocks.OAK_LEAVES.defaultBlockState(), Block.UPDATE_CLIENTS);
			}
		});
		check(force(h, strict, flat, Rotation.NONE) == Site.Refusal.SURROUNDINGS, "a slope too steep was taken");
		Site.Refusal why = force(h, house, flat, Rotation.CLOCKWISE_90);
		check(why == null, "the slope was refused: " + why);
		h.succeedWhen(() -> {
			StructureRecords.Entry entry = stands(h, house, flat);
			check(entry != null, "not built yet");
			BoundingBox b = entry.box;
			int ground = b.minY();
			StringBuilder map = new StringBuilder();
			int steepest = 0;
			for (int z = b.minZ() - 8; z <= b.maxZ() + 8; z++) {
				for (int x = b.minX() - 8; x <= b.maxX() + 8; x++) {
					int y = Ground.top(level, x, z, true);
					map.append(y - ground).append(' ');
					boolean house_ = x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ();
					boolean beside = x + 1 >= b.minX() && x + 1 <= b.maxX() && z >= b.minZ() && z <= b.maxZ();
					if (!house_ && !beside) {
						steepest = Math.max(steepest, Math.abs(y - Ground.top(level, x + 1, z, true)));
					}
				}
				map.append('\n');
			}
			check(steepest <= 2, "steps of " + steepest + "\n" + map);
			for (int z = b.minZ(); z <= b.maxZ(); z++) {
				check(Math.abs(Ground.top(level, b.minX() - 1, z, true) - ground) <= 1 && Math.abs(Ground.top(level, b.maxX() + 1, z, true) - ground) <= 1, "a cliff at the wall\n" + map);
				for (int x = b.minX(); x <= b.maxX(); x++) {
					check(!level.getBlockState(new BlockPos(x, b.minY() - 1, z)).isAir(), "a hole under the house");
				}
			}
			check(BlockPos.betweenClosedStream(tree.offset(-3, -3, -3), tree.offset(3, 8, 3)).allMatch(p -> !level.getBlockState(p).is(net.minecraft.tags.BlockTags.LOGS) && !level.getBlockState(p).is(net.minecraft.tags.BlockTags.LEAVES)), "left of the tree: " + BlockPos.betweenClosedStream(tree.offset(-3, -3, -3), tree.offset(3, 8, 3)).filter(p -> level.getBlockState(p).is(net.minecraft.tags.BlockTags.LOGS) || level.getBlockState(p).is(net.minecraft.tags.BlockTags.LEAVES)).map(p -> p.subtract(tree).toShortString() + " " + level.getBlockState(p).getBlock()).toList() + b.moved(-tree.getX(), -tree.getY(), -tree.getZ()));
			check(level.getBlockState(new BlockPos((b.minX() + b.maxX()) / 2, b.minY() + 5, (b.minZ() + b.maxZ()) / 2)).is(Blocks.OAK_PLANKS), "no roof");
			check(force(h, house, flat.offset(8, 0, 0), Rotation.NONE) == Site.Refusal.OTHER_BUILDING, "built into another one");
		});
	}

	/** A pool of 40 by 40, five deep. An island reaches its floor and is wet up to the water line; what floats keeps the water below; on dry land neither comes. */
	@GameTest(template = EMPTY, batch = "worldgen_water", timeoutTicks = 200)
	public static void inTheWater(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos flat = wild(h, 1);
		for (BlockPos p : BlockPos.betweenClosed(flat.offset(-22, 1, -22), flat.offset(22, 5, 22))) {
			boolean rim = Math.abs(p.getX() - flat.getX()) > 20 || Math.abs(p.getZ() - flat.getZ()) > 20;
			level.setBlock(p, (rim ? Blocks.STONE : Blocks.WATER).defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		Catalog.Candidate island = house(h, "island");
		Catalog.Candidate deep = house(h, "deep");
		Catalog.Candidate lava = house(h, "lava");
		check(force(h, deep, flat, Rotation.NONE) == Site.Refusal.WRONG_GROUND && force(h, lava, flat, Rotation.NONE) == Site.Refusal.WRONG_GROUND, "water of five is not seven deep, and no lava");
		check(force(h, island, flat.offset(40, 0, 0), Rotation.NONE) == Site.Refusal.WRONG_GROUND, "an island on land");
		check(force(h, island, flat, Rotation.NONE) == null, "no island");
		h.succeedWhen(() -> {
			StructureRecords.Entry e = stands(h, island, flat);
			check(e != null, "not built yet");
			check(e.box.minY() == flat.getY() + 5, "stands at " + (e.box.minY() - flat.getY()) + e.box + flat + Ground.top(level, flat.getX() + 15, flat.getZ(), false));
			BlockPos cellar = new BlockPos((e.box.minX() + e.box.maxX()) / 2, e.box.minY(), (e.box.minZ() + e.box.maxZ()) / 2);
			check(level.getBlockState(cellar).is(Blocks.WATER) && level.getBlockState(cellar.above()).isAir(), "the cellar is not at the water line: " + level.getBlockState(cellar));
			for (int y = flat.getY() + 1; y < e.box.minY(); y++) {
				BlockState s = level.getBlockState(cellar.atY(y));
				check(s.getFluidState().isEmpty() && !s.isAir(), "no ground under the island, but " + s);
			}
		});
	}

	/** Islands of other mods are land: nobody builds his temple into the open sea because of them. */
	@GameTest(template = EMPTY)
	public static void noTemplesInTheSea(GameTestHelper h) {
		var biomes = h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
		var sea = biomes.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.OCEAN);
		var beach = biomes.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.BEACH);
		java.util.List<String> there = new java.util.ArrayList<>();
		net.shadowmage.ancientwarfare.structure.building.Buildings.all().values().forEach(b -> {
			WorldgenSettings s = WorldgenSettings.parse(b.worldgen(), "", 0);
			if (s.enabled() && s.terrain() == WorldgenSettings.Terrain.GROUND && s.fits(sea)) {
				there.add(b.id().getPath());
			}
			if (b.id().getPath().endsWith("/minossian_temple")) {
				check(s.fits(beach), "the temple does not even come to the beach");
			}
		});
		net.shadowmage.ancientwarfare.core.AncientWarfareCore.LOG.info("On the ground of the sea: {}", there);
		check(there.stream().noneMatch(id -> id.contains("minossian")), "in the sea: " + there);
		h.succeed();
	}
}
