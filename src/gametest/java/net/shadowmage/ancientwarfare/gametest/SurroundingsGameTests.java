package net.shadowmage.ancientwarfare.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;
import net.shadowmage.ancientwarfare.structure.encounter.EncounterMobs;
import net.shadowmage.ancientwarfare.structure.worldgen.BiomeChange;
import net.shadowmage.ancientwarfare.structure.worldgen.WorldgenForm;
import net.shadowmage.ancientwarfare.structure.worldgen.WorldgenSettings;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;

/** G5 of docs/plans/M6a.md: what belongs to a building that came by itself. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class SurroundingsGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final BlockPos MID = new BlockPos(4, 1, 4);

	private static Holder<Biome> biome(GameTestHelper h, ResourceKey<Biome> key) {
		return h.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(key);
	}

	private static BuildingDefinition building(String worldgen) {
		JsonObject json = JsonParser.parseString("{worldgen: " + worldgen + "}").getAsJsonObject();
		return BuildingDefinition.fromJson(ResourceLocation.parse("awtest:quiet"), json);
	}

	private static BoundingBox box(GameTestHelper h) {
		return BoundingBox.fromCorners(h.absolutePos(new BlockPos(2, 0, 2)), h.absolutePos(new BlockPos(6, 4, 6)));
	}

	/** Through the event of the game, as spawning in the dark does it. @return whether one stands there */
	private static boolean comes(GameTestHelper h, EntityType<? extends Mob> type, BlockPos at, MobSpawnType why) {
		Mob mob = type.spawn(h.getLevel(), h.absolutePos(at), why);
		boolean there = mob != null && !mob.isRemoved() && h.getLevel().getEntity(mob.getUUID()) == mob;
		if (there) {
			mob.discard();
		}
		return there;
	}

	private static Zombie defender(GameTestHelper h, int worth) {
		Zombie zombie = h.spawn(EntityType.ZOMBIE, MID);
		zombie.setNoAi(true);
		CompoundTag mark = new CompoundTag();
		mark.putInt("resistance", worth);
		zombie.getPersistentData().put(EncounterMobs.TAG, mark);
		return zombie;
	}

	@GameTest(template = EMPTY, timeoutTicks = 300)
	public static void noMonstersFromNowhere(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		StructureRecords records = StructureRecords.of(level);
		BlockPos outside = new BlockPos(0, 1, 0);
		StructureRecords.Entry plain = records.add(level, building("{}"), box(h));
		check(comes(h, EntityType.ZOMBIE, MID, MobSpawnType.NATURAL), "G5: a building that says nothing keeps monsters out");
		records.remove(plain);

		Zombie guard = defender(h, 1000);
		StructureRecords.Entry entry = records.add(level, building("{prevent_hostile_spawns: true}"), box(h));
		for (MobSpawnType why : List.of(MobSpawnType.NATURAL, MobSpawnType.PATROL, MobSpawnType.REINFORCEMENT)) {
			check(!comes(h, EntityType.ZOMBIE, MID, why), "G5: a zombie by " + why);
			check(comes(h, EntityType.ZOMBIE, outside, why), "G5: none outside by " + why);
		}
		check(comes(h, EntityType.ZOMBIE, MID, MobSpawnType.SPAWNER) && comes(h, EntityType.ZOMBIE, MID, MobSpawnType.SPAWN_EGG), "G5: its own spawners and eggs stopped too");
		check(comes(h, EntityType.BAT, MID, MobSpawnType.NATURAL), "G5: a bat is no monster");
		CompoundTag saved = records.save(new CompoundTag(), level.registryAccess());
		ListTag all = saved.getList("structures", 10);
		check(all.getCompound(all.size() - 1).getBoolean("quiet"), "G5: not saved");

		guard.discard();
		h.runAfterDelay(210, () -> {
			check(comes(h, EntityType.ZOMBIE, MID, MobSpawnType.NATURAL), "G5: nobody defends it, and still no monsters");
			check(StructureRecords.of(level).at(h.absolutePos(MID)) == entry, "lookup by place");
			records.remove(entry);
			check(records.at(h.absolutePos(MID)) != entry, "lookup after removal");
			h.succeed();
		});
	}

	/** What the many buildings of the default pack say, without a flag in sight: found by chunk, also across borders. */
	@GameTest(template = EMPTY)
	public static void buildingsAreFoundByPlace(GameTestHelper h) {
		StructureRecords records = new StructureRecords();
		BlockPos far = h.absolutePos(MID).offset(100_000, 0, 100_000);
		ServerLevel level = h.getLevel();
		BoundingBox big = BoundingBox.fromCorners(far.offset(-40, -5, -40), far.offset(40, 20, 40));
		StructureRecords.Entry town = records.add(level, building("{}"), big);
		StructureRecords.Entry tower = records.add(level, building("{}"), BoundingBox.fromCorners(far, far.offset(17, 10, 3)));
		check(records.at(far.offset(16, 1, 1)) == tower && records.at(far.offset(18, 1, 1)) == town && records.at(far.offset(-40, -5, 40)) == town && records.at(far.offset(41, 0, 0)) == null, "at");
		check(records.around(far.offset(50, 0, 0), 9).isEmpty() && records.around(far.offset(50, 0, 0), 10).equals(List.of(town)) && records.around(far, 5).size() == 2, "around");
		StructureRecords back = StructureRecords.read(records.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
		check(back.entries().size() == 2 && back.at(far).box.equals(tower.box), "after loading");
		records.remove(tower);
		check(records.at(far) == town, "after removing");
		h.succeed();
	}

	private static Map<String, String> made(GameTestHelper h, BuildingDefinition building, ResourceKey<Biome> where, String... blocks) {
		TemplateBuilder raw = new TemplateBuilder(new Vec3i(blocks.length, 1, 1));
		for (int i = 0; i < blocks.length; i++) {
			raw.block(new BlockPos(i, 0, 0), NbtUtils.writeBlockState(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse(blocks[i])).defaultBlockState()), null);
		}
		ReplacementContext context = new ReplacementContext(1, BlockPos.ZERO, building.id(), "", "", 0, ResourceLocation.parse("overworld"), biome(h, where), "normal");
		CompoundTag nbt = BuildingResolver.resolve(building, raw.build(), context).nbt();
		Map<String, String> out = new HashMap<>();
		nbt.getList("blocks", 10).forEach(t -> out.put(blocks[TemplateBuilder.pos((CompoundTag) t).getX()], nbt.getList("palette", 10).getCompound(((CompoundTag) t).getInt("state")).getString("Name").replace("minecraft:", "")));
		return out;
	}

	@GameTest(template = EMPTY)
	public static void blocksOfTheBiome(GameTestHelper h) {
		String[] blocks = {"birch_log", "oak_planks", "oak_stairs", "cobblestone", "oak_fence", "bricks", "gravel"};
		BuildingDefinition swaps = building("{swap_biome_blocks: true}");
		check(made(h, swaps, Biomes.DESERT, blocks).equals(Map.of("birch_log", "sandstone", "oak_planks", "cut_sandstone", "oak_stairs", "sandstone_stairs", "cobblestone", "sandstone", "oak_fence", "oak_fence", "bricks", "bricks", "gravel", "sandstone")), "desert " + made(h, swaps, Biomes.DESERT, blocks));
		check(made(h, swaps, Biomes.SNOWY_TAIGA, blocks).equals(Map.of("birch_log", "spruce_log", "oak_planks", "spruce_planks", "oak_stairs", "spruce_stairs", "cobblestone", "cobblestone", "oak_fence", "spruce_fence", "bricks", "bricks", "gravel", "gravel")), "taiga " + made(h, swaps, Biomes.SNOWY_TAIGA, blocks));
		check(made(h, swaps, Biomes.SAVANNA, blocks).get("cobblestone").equals("acacia_log"), "savanna");
		check(made(h, swaps, Biomes.PLAINS, blocks).get("oak_planks").equals("oak_planks") && made(h, building("{}"), Biomes.DESERT, blocks).get("oak_planks").equals("oak_planks"), "swapped without being asked");
		h.succeed();
	}

	/** All names the old buildings use lead somewhere, and land changes while water does not. */
	@GameTest(template = EMPTY)
	public static void theBiomeOfABuilding(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		for (BuildingDefinition b : Buildings.all().values()) {
			String name = b.worldgenSettings().biome();
			check(name.isEmpty() || name.equals("minecraft:minecraft:") || BiomeChange.find(level, name) != null, "nothing for " + name + " of " + b.id());
		}
		check(BiomeChange.find(level, "minecraft:minecraft:mutated_mesa").is(Biomes.ERODED_BADLANDS) && BiomeChange.find(level, "minecraft:hell").is(Biomes.NETHER_WASTES) && BiomeChange.find(level, "minecraft:cherry_grove").is(Biomes.CHERRY_GROVE), "names");
		BlockPos at = new BlockPos(h.absolutePos(MID).getX() & ~15, h.absolutePos(MID).getY(), (h.absolutePos(MID).getZ() & ~15) + 4096);
		level.getChunk(at);
		for (int x = 8; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				level.setBlockAndUpdate(at.offset(x, 0, z), Blocks.WATER.defaultBlockState());
			}
		}
		Holder<Biome> before = level.getBiome(at.offset(2, 1, 2));
		BiomeChange.apply(level, BoundingBox.fromCorners(at, at.offset(11, 10, 11)), biome(h, Biomes.CHERRY_GROVE));
		check(at(level, at.offset(2, 1, 2)).is(Biomes.CHERRY_GROVE) && at(level, at.offset(2, 80, 2)).is(Biomes.CHERRY_GROVE), "land");
		check(at(level, at.offset(10, 1, 2)).is(before) && at(level, at.offset(2, 1, 14)).is(before), "water or beside it");
		for (int x = 8; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				level.setBlockAndUpdate(at.offset(x, 0, z), Blocks.AIR.defaultBlockState());
			}
		}
		h.succeed();
	}

	private static Holder<Biome> at(ServerLevel level, BlockPos pos) {
		return level.getNoiseBiome(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2);
	}

	/** What the scanner's window writes is what the game reads. */
	@GameTest(template = EMPTY)
	public static void theFormOfTheScanner(GameTestHelper h) {
		check(WorldgenForm.toJson(WorldgenForm.clean(new CompoundTag())).size() == 0, "something out of nothing");
		CompoundTag form = WorldgenForm.fresh();
		WorldgenForm.FLAGS.forEach(k -> form.putBoolean(k, true));
		form.putString("terrain", "island");
		form.putString("territory", "empire");
		form.putInt("max_water_depth", 9);
		form.putString("nonsense", "x");
		ListTag list = new ListTag();
		for (int i = 0; i < 100; i++) {
			CompoundTag line = new CompoundTag();
			line.putString("id", i == 0 ? "#minecraft:is_ocean" : "a:b" + i);
			list.add(line);
		}
		form.put("biomes", list);
		JsonObject json = WorldgenForm.toJson(WorldgenForm.clean(form));
		WorldgenSettings s = WorldgenSettings.parse(json, "", 0);
		check(s.enabled() && s.unique() && s.keepTerrain() && s.swapBlocks() && s.noHostileSpawns() && s.terrain() == WorldgenSettings.Terrain.ISLAND && s.territory().equals("empire") && s.weight() == 10 && s.fill() == 4 && s.maxWater() == 9, "values " + json);
		check(json.getAsJsonArray("biomes").size() == 64 && s.fits(biome(h, Biomes.OCEAN)) && !s.fits(biome(h, Biomes.PLAINS)) && !json.has("nonsense"), "biomes");
		form.putBoolean(WorldgenForm.EVERYWHERE, true);
		check(WorldgenSettings.parse(WorldgenForm.toJson(WorldgenForm.clean(form)), "", 0).fits(biome(h, Biomes.PLAINS)), "everywhere");
		h.succeed();
	}
}
