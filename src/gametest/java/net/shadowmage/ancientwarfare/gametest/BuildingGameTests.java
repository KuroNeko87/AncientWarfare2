package net.shadowmage.ancientwarfare.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.config.AWCompatConfig;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.core.replace.Replacements.Status;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingExporter;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.building.Materials;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.legacy.AwsTemplate;
import net.shadowmage.ancientwarfare.structure.legacy.LegacyConverter;
import net.shadowmage.ancientwarfare.structure.marker.BuildingMarkerBlockEntity;
import net.shadowmage.ancientwarfare.structure.marker.MarkerKind;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class BuildingGameTests {
	private static final String EMPTY = "gametest/empty";
	private static final BlockPos ORIGIN = new BlockPos(1, 1, 1);

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new net.minecraft.gametest.framework.GameTestAssertException(message);
		}
	}

	private static ResourceLocation rl(String id) {
		return ResourceLocation.parse(id);
	}

	private static CompoundTag state(String name, String... properties) {
		CompoundTag tag = new CompoundTag();
		tag.putString("Name", name);
		CompoundTag p = new CompoundTag();
		for (int i = 0; i < properties.length; i += 2) {
			p.putString(properties[i], properties[i + 1]);
		}
		if (!p.isEmpty()) {
			tag.put("Properties", p);
		}
		return tag;
	}

	private static CompoundTag snbt(String text) {
		try {
			return TagParser.parseTag(text);
		}
		catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new IllegalArgumentException(e);
		}
	}

	private static BuildingDefinition building(String json) {
		return BuildingDefinition.fromJson(rl("awtest:test"), JsonParser.parseString(json).getAsJsonObject());
	}

	private static final BuildingDefinition CORNER = building("{\"entrance\":{\"pos\":[0,0,0],\"facing\":\"south\"}}");

	private static BuildingResolver.Resolved place(GameTestHelper h, BuildingDefinition b, CompoundTag raw, UUID undo) {
		BlockPos at = h.absolutePos(ORIGIN);
		BuildingResolver.Resolved r = BuildingResolver.resolve(b, raw, ReplacementContext.of(h.getLevel(), at, b.id(), b.category(), b.faction(), b.tier()));
		BuildingPlacer.place(h.getLevel(), r, new Spot(at, Rotation.NONE, Mirror.NONE), undo);
		return r;
	}

	private interface Parser {
		Map<?, ?> parse(Map<ResourceLocation, JsonElement> files, ICondition.IContext conditions, List<String> errors);
	}

	/** Every kind of file of this mod can depend on another mod. */
	@GameTest(template = EMPTY)
	public static void conditionsDecideWhetherAFileCounts(GameTestHelper h) {
		Map<String, Parser> kinds = Map.of("{\"template\":\"t:house\"", Buildings::parse, "{\"original\":\"t:a\",\"type\":\"block\",\"fallback\":\"minecraft:stone\"",
				(f, c, e) -> Replacements.parse(f, c, e).values().stream().allMatch(List::isEmpty) ? Map.of() : Map.of(1, 1),
				"{\"pools\":[{\"entries\":[{\"entity\":\"minecraft:zombie\"}]}]", net.shadowmage.ancientwarfare.structure.encounter.Encounters::parse, "{\"pools\":[[{\"table\":\"minecraft:chests/simple_dungeon\"}]]", net.shadowmage.ancientwarfare.structure.loot.LootPlans::parse,
				"{\"offers\":[]", net.shadowmage.ancientwarfare.npc.trade.TradeLists::parse, "{\"enemies\":[]", net.shadowmage.ancientwarfare.npc.faction.Factions::parse);
		kinds.forEach((text, parser) -> {
			for (String mod : new String[] {"minecraft", "no_such_mod"}) {
				List<String> errors = new ArrayList<>();
				String json = text + ",\"neoforge:conditions\":[{\"type\":\"neoforge:mod_loaded\",\"modid\":\"" + mod + "\"}]}";
				int found = parser.parse(Map.of(rl("t:file"), JsonParser.parseString(json)), ICondition.IContext.EMPTY, errors).size();
				check(errors.isEmpty() && found == (mod.equals("minecraft") ? 1 : 0), json + " gave " + found + " " + errors);
			}
		});
		h.succeed();
	}

	private static String parseError(String json) {
		List<String> errors = new ArrayList<>();
		Map<ResourceLocation, JsonElement> files = Map.of(rl("awtest:bad"), JsonParser.parseString(json));
		Replacements.parse(files, ICondition.IContext.EMPTY, errors);
		return String.join("", errors);
	}

	@GameTest(template = EMPTY)
	public static void badRulesAreRejectedWithAReason(GameTestHelper h) {
		check(parseError("{\"original\":\"a:b\",\"type\":\"block\"}").contains("fallback"), "missing fallback accepted");
		check(parseError("{\"original\":\"a:b\",\"type\":\"blok\",\"fallback\":\"none\"}").contains("blok"), "unknown type accepted");
		check(parseError("{\"original\":\"a:b\",\"type\":\"block\",\"fallback\":\"none\",\"replacments\":[]}").contains("replacments"), "misspelt key accepted");
		check(parseError("{\"original\":\"a:b\",\"type\":\"block\",\"fallback\":\"none\",\"replacements\":[{\"block\":\"a:c\",\"weight\":0}]}").contains("weight"), "zero weight accepted");
		check(parseError("{\"original\":\"a:b\",\"type\":\"block\",\"fallback\":\"NOT AN ID\"}").contains("NOT AN ID"), "bad id accepted");
		String directive = "{\"original\":\"ebwizardry:crystal_flower\",\"type\":\"block\",\"replacements\":[{\"block\":\"hexalia:celestial_bloom\",\"required_mod\":\"hexalia\",\"weight\":60}],\"fallback\":\"minecraft:allium\"}";
		check(parseError(directive).isEmpty(), "the directive's own example is refused: " + parseError(directive));
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void choicesRepeatAndFollowWeights(GameTestHelper h) {
		ReplacementContext c = new ReplacementContext(42L, new BlockPos(100, 64, 100), null, "", "", 0, null, null, "");
		Map<String, Integer> seen = new HashMap<>();
		for (int i = 0; i < 4000; i++) {
			BlockPos at = new BlockPos(i % 20, i / 400, i / 20 % 20);
			var a = Replacements.resolve(ReplacementType.BLOCK, rl("awtest:flower"), Map.of(), c, at);
			var b = Replacements.resolve(ReplacementType.BLOCK, rl("awtest:flower"), Map.of(), c, at);
			check(a.id().equals(b.id()), "same place, different choice");
			seen.merge(a.id().toString(), 1, Integer::sum);
		}
		check(seen.size() == 3, "expected three flowers, got " + seen);
		check(Math.abs(seen.get("minecraft:poppy") - 2400) < 200 && Math.abs(seen.get("minecraft:cornflower") - 1200) < 200, "weights ignored: " + seen);
		Set<ResourceLocation> elsewhere = new HashSet<>();
		for (int i = 0; i < 40; i++) {
			elsewhere.add(Replacements.resolve(ReplacementType.BLOCK, rl("awtest:flower"), Map.of(),
					new ReplacementContext(42L, new BlockPos(i * 500, 64, 0), null, "", "", 0, null, null, ""), BlockPos.ZERO).id());
		}
		check(elsewhere.size() > 1, "every placement made the same choice");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void statusesAndConditions(GameTestHelper h) {
		ReplacementContext c = ReplacementContext.NONE;
		check(Replacements.resolve(ReplacementType.BLOCK, rl("minecraft:stone"), c).status() == Status.KEPT, "installed block changed");
		check(Replacements.resolve(ReplacementType.BLOCK, rl("awtest:gone"), c).status() == Status.FALLBACK, "fallback not used");
		check(Replacements.resolve(ReplacementType.BLOCK, rl("awtest:empty"), c).status() == Status.REMOVED, "removal not reported");
		check(Replacements.resolve(ReplacementType.BLOCK, rl("awtest:unknown"), c).status() == Status.UNRESOLVED, "unknown block not reported");
		check(Replacements.resolve(ReplacementType.BLOCK, rl("ancientwarfarevehicle:vehicle"), c).status() == Status.PENDING, "unported AW block not reported as such");
		check(Replacements.resolve(ReplacementType.ENTITY, rl("awtest:beast"), c).id().equals(rl("minecraft:bat")), "plain rule");
		ReplacementContext coven = new ReplacementContext(0, BlockPos.ZERO, null, "", "coven", 0, null, null, "");
		check(Replacements.resolve(ReplacementType.ENTITY, rl("awtest:beast"), coven).id().equals(rl("minecraft:axolotl")), "faction rule with higher priority");
		check(Replacements.resolve(ReplacementType.ITEM, rl("awtest:sword_of_testing"), c).id().equals(rl("minecraft:iron_sword")), "wildcard");
		check(Replacements.resolve(ReplacementType.LOOT_TABLE, rl("minecraft:chests/simple_dungeon"), c).status() == Status.KEPT, "vanilla loot table missing");
		check(Replacements.resolve(ReplacementType.BIOME, rl("minecraft:plains"), c).status() == Status.KEPT, "vanilla biome missing");
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = "compatConfig")
	public static void serverConfigBeatsDatapacks(GameTestHelper h) {
		try {
			Settings.set(AWCompatConfig.OVERRIDES, List.of("block awtest:gone=minecraft:diamond_block"));
			check(Replacements.resolve(ReplacementType.BLOCK, rl("awtest:gone"), ReplacementContext.NONE).id().equals(rl("minecraft:diamond_block")), "override ignored");
			Settings.set(AWCompatConfig.OVERRIDES, List.of());
			Settings.set(AWCompatConfig.WEIGHTS, List.of("minecraft:poppy=0", "awtest:flower>minecraft:cornflower=0", "other:rule>minecraft:allium=0"));
			Set<ResourceLocation> seen = new HashSet<>();
			for (int i = 0; i < 40; i++) {
				seen.add(Replacements.resolve(ReplacementType.BLOCK, rl("awtest:flower"), Map.of(), new ReplacementContext(i, BlockPos.ZERO, null, "", "", 0, null, null, ""), BlockPos.ZERO).id());
			}
			check(seen.equals(Set.of(rl("minecraft:allium"))), "weight 0 was still chosen: " + seen);
			CompoundTag raw = new TemplateBuilder(new Vec3i(1, 1, 1)).build();
			TemplateBuilder missing = new TemplateBuilder(new Vec3i(1, 1, 1));
			missing.block(BlockPos.ZERO, state("awtest:unknown"), null);
			TemplateBuilder fallback = new TemplateBuilder(new Vec3i(1, 1, 1));
			fallback.block(BlockPos.ZERO, state("awtest:gone"), null);
			var unknown = BuildingResolver.resolve(CORNER, missing.build(), ReplacementContext.NONE);
			var fell = BuildingResolver.resolve(CORNER, fallback.build(), ReplacementContext.NONE);
			Settings.set(AWCompatConfig.MODE, AWCompatConfig.Mode.STRICT);
			check(fell.refusal() != null && unknown.refusal() != null, "STRICT accepted a fallback");
			Settings.set(AWCompatConfig.MODE, AWCompatConfig.Mode.PERMISSIVE);
			check(unknown.refusal() == null, "PERMISSIVE refused");
			Settings.set(AWCompatConfig.MODE, AWCompatConfig.Mode.FALLBACK);
			check(fell.refusal() == null && unknown.refusal() != null, "FALLBACK mode wrong");
			check(BuildingResolver.resolve(CORNER, raw, ReplacementContext.NONE).refusal() == null, "empty building refused");
		}
		finally {
			Settings.set(AWCompatConfig.OVERRIDES, List.of());
			Settings.set(AWCompatConfig.WEIGHTS, AWCompatConfig.WEIGHTS.getDefault());
			Settings.set(AWCompatConfig.MODE, AWCompatConfig.Mode.FALLBACK);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void replacementsArePlacedAndReported(GameTestHelper h) {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(3, 1, 2));
		b.block(new BlockPos(0, 0, 0), state("awtest:slab", "half", "top"), null);
		b.block(new BlockPos(1, 0, 0), state("awtest:chest"), snbt("{id:\"awtest:chest\",aw_legacy:1b,secret:1,Items:[{Slot:3b,id:\"awtest:sword_x\",count:1,components:{\"minecraft:damage\":5}},{Slot:4b,id:\"minecraft:bread\",count:7},{Slot:5b,id:\"awtest:nothing\",count:1}]}"));
		b.block(new BlockPos(2, 0, 0), state("awtest:empty"), null);
		b.block(new BlockPos(0, 0, 1), state("minecraft:chest", "facing", "north"), snbt("{id:\"minecraft:chest\",Items:[{Slot:0b,id:\"awtest:sword_x\",count:1}]}"));
		b.entity(1.5, 1, 1.5, snbt("{id:\"awtest:beast\",Health:900f,CustomName:'{\"text\":\"Bob\"}'}"));
		b.entity(1.5, 1, 1.5, snbt("{id:\"awtest:unknown_beast\"}"));
		BuildingResolver.Resolved r = place(h, CORNER, b.build(), null);
		check(h.getBlockState(ORIGIN).getValue(BlockStateProperties.SLAB_TYPE) == SlabType.TOP, "property map ignored");
		BarrelBlockEntity barrel = (BarrelBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(ORIGIN.east()));
		check(barrel.getItem(3).is(Items.IRON_SWORD) && !barrel.getItem(3).isDamaged(), "item not replaced cleanly: " + barrel.getItem(3));
		check(barrel.getItem(4).is(Items.BREAD) && barrel.getItem(4).getCount() == 7, "installed item lost");
		check(barrel.getItem(5).isEmpty(), "uncovered item appeared");
		check(((ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(ORIGIN.south()))).getItem(0).is(Items.IRON_SWORD), "item in a kept chest not replaced");
		h.assertBlockPresent(Blocks.AIR, ORIGIN.east(2));
		h.assertEntityPresent(EntityType.BAT, ORIGIN.offset(1, 1, 1));
		var pig = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ambient.Bat.class, new net.minecraft.world.phys.AABB(h.absolutePos(ORIGIN)).inflate(3)).get(0);
		check(pig.getCustomName() != null && pig.getHealth() <= pig.getMaxHealth(), "replacement kept foreign stats or lost its name");
		String all = String.join("\n", r.report().lines());
		check(all.contains("awtest:unknown_beast") && all.contains("awtest:empty") && all.contains("awtest:nothing"), "something vanished without a report:\n" + all);
		pig.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void wideReplacementNeedsRoom(GameTestHelper h) {
		TemplateBuilder open = new TemplateBuilder(new Vec3i(3, 1, 3));
		for (BlockPos p : BlockPos.betweenClosed(0, 0, 0, 2, 0, 2)) {
			open.block(p.immutable(), p.equals(new BlockPos(1, 0, 1)) ? state("awtest:long_table") : p.equals(new BlockPos(1, 0, 0)) ? state("minecraft:stone") : state("minecraft:air"), null);
		}
		place(h, CORNER, open.build(), null);
		BlockState foot = h.getBlockState(ORIGIN.offset(1, 0, 1));
		check(foot.is(Blocks.RED_BED), "no bed: " + foot);
		Direction facing = foot.getValue(BlockStateProperties.HORIZONTAL_FACING);
		check(facing != Direction.NORTH && h.getBlockState(ORIGIN.offset(1, 0, 1).relative(facing)).is(Blocks.RED_BED), "second half missing or in the wall");
		TemplateBuilder tight = new TemplateBuilder(new Vec3i(1, 1, 1));
		tight.block(BlockPos.ZERO, state("awtest:long_table"), null);
		var r = BuildingResolver.resolve(CORNER, tight.build(), ReplacementContext.NONE);
		check(r.nbt().getList("palette", Tag.TAG_COMPOUND).getCompound(0).getString("Name").equals("minecraft:lectern"), "no fallback without room");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void unsupportedPlantsGiveWay(GameTestHelper h) {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(1, 2, 1));
		b.block(BlockPos.ZERO, state("minecraft:stone"), null);
		b.block(BlockPos.ZERO.above(), state("awtest:plant"), null); // sugar cane cannot stand on stone
		var r = place(h, CORNER, b.build(), null);
		h.assertBlockPresent(Blocks.MOSS_CARPET, ORIGIN.above());
		check(r.report().notes().keySet().stream().anyMatch(n -> n.contains("moss_carpet")), "switch not reported");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void everyTurnAndMirrorKeepsTheEntrance(GameTestHelper h) {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(3, 1, 2));
		for (BlockPos p : BlockPos.betweenClosed(0, 0, 0, 2, 0, 1)) {
			b.block(p.immutable(), state("minecraft:stone"), null);
		}
		b.block(new BlockPos(2, 0, 1), state("minecraft:oak_stairs", "facing", "south"), null);
		b.block(new BlockPos(0, 0, 1), state("minecraft:gold_block"), null);
		BuildingDefinition def = building("{\"entrance\":{\"pos\":[2,0,1],\"facing\":\"south\"}}");
		BlockPos at = h.absolutePos(new BlockPos(2, 1, 2));
		for (Mirror mirror : new Mirror[] {Mirror.NONE, Mirror.FRONT_BACK}) {
			for (Direction look : Direction.Plane.HORIZONTAL) {
				Spot spot = Spot.facing(def, at, look, mirror);
				var r = BuildingResolver.resolve(def, b.build(), ReplacementContext.NONE);
				BuildingPlacer.place(h.getLevel(), r, spot, null);
				BlockState stairs = h.getLevel().getBlockState(at);
				check(stairs.is(Blocks.OAK_STAIRS) && stairs.getValue(StairBlock.FACING) == look.getOpposite(), "entrance wrong for " + look + " " + mirror + ": " + stairs);
				Direction side = mirror == Mirror.NONE ? look.getCounterClockWise() : look.getClockWise();
				check(h.getLevel().getBlockState(at.relative(side, 2)).is(Blocks.GOLD_BLOCK), "mirror or turn wrong for " + look + " " + mirror);
				check(BuildingPlacer.box(def, r.size(), spot).isInside(at.relative(look)), "box does not match blocks");
				BlockPos.betweenClosedStream(BuildingPlacer.box(def, r.size(), spot)).forEach(p -> h.getLevel().setBlockAndUpdate(p, Blocks.AIR.defaultBlockState()));
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void undoKeepsWhatPlayersChanged(GameTestHelper h) {
		UUID who = UUID.randomUUID();
		h.setBlock(ORIGIN, Blocks.CHEST);
		((ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(ORIGIN))).setItem(0, new ItemStack(Items.DIAMOND, 3));
		h.setBlock(ORIGIN.east(), Blocks.GRASS_BLOCK);
		TemplateBuilder b = new TemplateBuilder(new Vec3i(3, 1, 1));
		b.block(new BlockPos(0, 0, 0), state("minecraft:stone"), null);
		b.block(new BlockPos(1, 0, 0), state("minecraft:barrel"), snbt("{id:\"minecraft:barrel\",Items:[{Slot:0b,id:\"minecraft:bread\",count:1}]}"));
		b.block(new BlockPos(2, 0, 0), state("minecraft:barrel"), snbt("{id:\"minecraft:barrel\"}"));
		b.entity(1.5, 1, 0.5, snbt("{id:\"minecraft:bat\"}"));
		place(h, CORNER, b.build(), who);
		h.assertEntityPresent(EntityType.BAT, ORIGIN.offset(1, 1, 0));
		((BarrelBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(ORIGIN.east(2)))).setItem(0, new ItemStack(Items.EMERALD));
		int[] n = BuildingPlacer.undo(h.getLevel(), who);
		check(n != null && n[0] == 2 && n[1] == 1, "undo counts: " + java.util.Arrays.toString(n));
		check(h.getLevel().getBlockEntity(h.absolutePos(ORIGIN)) instanceof ChestBlockEntity c && c.getItem(0).getCount() == 3, "old chest contents lost");
		h.assertBlockPresent(Blocks.GRASS_BLOCK, ORIGIN.east());
		check(((BarrelBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(ORIGIN.east(2)))).getItem(0).is(Items.EMERALD), "undo removed a player's items");
		h.assertEntityNotPresent(EntityType.BAT);
		place(h, CORNER, b.build(), who);
		h.setBlock(ORIGIN, Blocks.AIR); // mined out: comes back as it was before the building
		check(BuildingPlacer.undo(h.getLevel(), who) != null && h.getLevel().getBlockEntity(h.absolutePos(ORIGIN)) instanceof ChestBlockEntity, "a removed block was not put back");
		check(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(ORIGIN)).inflate(3)).isEmpty(), "undo spilled items");
		check(BuildingPlacer.undo(h.getLevel(), who) == null, "undid twice");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void foundationFillsTheGap(GameTestHelper h) {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(1, 1, 1));
		b.block(BlockPos.ZERO, state("minecraft:grass_block"), null);
		BlockPos at = h.absolutePos(ORIGIN.above(2));
		h.setBlock(ORIGIN, Blocks.STONE);
		BuildingDefinition def = building("{\"entrance\":{\"pos\":[0,0,0],\"facing\":\"south\"},\"foundation\":{\"depth\":8}}");
		BuildingPlacer.place(h.getLevel(), BuildingResolver.resolve(def, b.build(), ReplacementContext.NONE), new Spot(at, Rotation.NONE, Mirror.NONE), null);
		h.assertBlockPresent(Blocks.DIRT, ORIGIN.above());
		h.assertBlockPresent(Blocks.STONE, ORIGIN);
		h.succeed();
	}

	private static BuildingExporter.Request request(GameTestHelper h, String id, boolean contents, boolean vanilla, boolean overwrite) {
		return new BuildingExporter.Request(h.absolutePos(ORIGIN), h.absolutePos(ORIGIN.offset(2, 1, 1)), h.absolutePos(ORIGIN.offset(1, 0, 1)), Direction.SOUTH, rl(id), "Test", "KuroNeko87",
				"house", "coven", true, contents, true, vanilla, overwrite, new com.google.gson.JsonObject());
	}

	private static void delete(Path dir) {
		if (!dir.startsWith(BuildingExporter.root()) || !Files.exists(dir)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(dir)) {
			for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
				Files.delete(p);
			}
		}
		catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	@GameTest(template = EMPTY)
	public static void exportedDatapackPlacesTheSameBuilding(GameTestHelper h) throws Exception {
		Path pack = BuildingExporter.root().resolve("awtest_export");
		delete(pack);
		h.setBlock(ORIGIN, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST));
		ChestBlockEntity chest = (ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(ORIGIN));
		chest.setItem(0, new ItemStack(Items.BREAD, 5));
		chest.getPersistentData().putString("OwnerName", "Somebody");
		h.setBlock(ORIGIN.east(), Blocks.COMMAND_BLOCK);
		h.setBlock(ORIGIN.east(2), AWStructureRegistries.BUILDING_MARKER.get());
		((BuildingMarkerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(ORIGIN.east(2)))).set(MarkerKind.ENTITY, "awtest:beast", "coven", 1);
		h.setBlock(ORIGIN.south(), Blocks.BRICKS);

		var result = BuildingExporter.export(h.getLevel(), request(h, "awtest_export:deep/house", true, false, false));
		check(result.errors().isEmpty() && result.pack() != null, "export failed: " + result.errors());
		check(result.warnings().size() == 2, "expected notes about the owned chest and the command block: " + result.warnings());
		String mcmeta = Files.readString(pack.resolve("pack.mcmeta"));
		check(JsonParser.parseString(mcmeta).getAsJsonObject().getAsJsonObject("pack").get("pack_format").getAsInt() == 48, "pack format");
		CompoundTag raw = NbtIo.readCompressed(pack.resolve("data/awtest_export/structure/deep/house.nbt"), net.minecraft.nbt.NbtAccounter.unlimitedHeap());
		String text = raw.toString();
		check(!text.contains("Somebody") && !text.contains("command_block") && !text.contains("bread") && !text.contains("UUID"), "private or command data exported");
		BuildingDefinition def = BuildingDefinition.fromJson(rl("awtest_export:deep/house"),
				JsonParser.parseString(Files.readString(pack.resolve("data/awtest_export/aw_buildings/deep/house.json"))).getAsJsonObject());
		check(def.entrance().pos().equals(new BlockPos(1, 0, 1)) && def.constructionEnabled() && def.faction().equals("coven") && def.requiredMods().contains("awtest")
				&& def.requiredMods().contains("ancientwarfarestructure"), "properties lost: " + def);

		var again = BuildingExporter.export(h.getLevel(), request(h, "awtest_export:deep/house", true, false, false));
		check(again.pack() == null && !again.errors().isEmpty(), "overwrote without being asked");
		check(BuildingExporter.export(h.getLevel(), request(h, "awtest_export:deep/house", true, false, true)).pack() != null, "overwrite refused");
		check(BuildingExporter.export(h.getLevel(), request(h, "awtest_export:../../evil", true, false, true)).pack() == null, "path left the export folder");
		check(BuildingExporter.export(h.getLevel(), request(h, "minecraft:village", true, false, true)).pack() == null, "vanilla namespace allowed");
		check(BuildingExporter.export(h.getLevel(), request(h, "con:house", true, false, true)).pack() == null, "Windows device name allowed");

		for (BlockPos p : BlockPos.betweenClosed(ORIGIN, ORIGIN.offset(2, 1, 1))) {
			h.setBlock(p, Blocks.AIR);
		}
		var resolved = BuildingResolver.resolve(def, raw, ReplacementContext.NONE);
		BuildingPlacer.place(h.getLevel(), resolved, new Spot(h.absolutePos(ORIGIN.offset(1, 0, 1)), Rotation.NONE, Mirror.NONE), null);
		h.assertBlockProperty(ORIGIN, ChestBlock.FACING, Direction.WEST);
		h.assertBlockPresent(Blocks.BRICKS, ORIGIN.south());
		h.assertBlockPresent(Blocks.AIR, ORIGIN.east());
		h.runAfterDelay(5, () -> {
			h.assertBlockPresent(Blocks.AIR, ORIGIN.east(2));
			List<?> sheep = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.axolotl.Axolotl.class, new net.minecraft.world.phys.AABB(h.absolutePos(ORIGIN.east(2))).inflate(2));
			check(sheep.size() == 1, "marker should spawn exactly one creature through the faction rule, got " + sheep.size());
			sheep.forEach(s -> ((net.minecraft.world.entity.Entity) s).discard());
			delete(pack);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY)
	public static void vanillaOnlyExportRefusesModContent(GameTestHelper h) {
		Path pack = BuildingExporter.root().resolve("awtest_vanilla");
		delete(pack);
		h.setBlock(ORIGIN, net.shadowmage.ancientwarfare.core.init.AWCoreRegistries.RESEARCH_STATION.get());
		check(BuildingExporter.export(h.getLevel(), request(h, "awtest_vanilla:a", false, true, false)).pack() == null, "mod block in a vanilla-only export");
		h.setBlock(ORIGIN, Blocks.STONE);
		var ok = BuildingExporter.export(h.getLevel(), request(h, "awtest_vanilla:a", false, true, false));
		check(ok.pack() != null && ok.files() == 1 && !Files.exists(pack.resolve("data/awtest_vanilla/aw_buildings")), "vanilla export should be one plain structure file");
		delete(pack);
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void lootMarkerFillsTheChestBelow(GameTestHelper h) {
		h.setBlock(ORIGIN, Blocks.CHEST);
		h.setBlock(ORIGIN.above(), AWStructureRegistries.BUILDING_MARKER.get());
		BuildingMarkerBlockEntity marker = (BuildingMarkerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(ORIGIN.above()));
		marker.set(MarkerKind.LOOT, "minecraft:chests/simple_dungeon", "", 1);
		h.runAfterDelay(3, () -> {
			check(h.getLevel().getBlockEntity(h.absolutePos(ORIGIN.above())) instanceof BuildingMarkerBlockEntity, "a marker that is still being edited went off");
			CompoundTag armed = marker.saveWithoutMetadata(h.getLevel().registryAccess());
			armed.putBoolean("armed", true);
			marker.loadWithComponents(armed, h.getLevel().registryAccess());
			h.runAfterDelay(3, () -> {
				h.assertBlockPresent(Blocks.AIR, ORIGIN.above());
				check(h.getLevel().getBlockEntity(h.absolutePos(ORIGIN)).saveWithoutMetadata(h.getLevel().registryAccess()).getString("LootTable").equals("minecraft:chests/simple_dungeon"), "no loot table");
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY)
	public static void largeBuildingsSurviveCutting(GameTestHelper h) {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(100, 5, 50));
		for (int i = 0; i < 100; i++) {
			b.block(new BlockPos(i, i % 5, i / 2), state(i % 3 == 0 ? "somemod:block_" + i : "minecraft:stone"), i % 7 == 0 ? snbt("{n:" + i + "}") : null);
		}
		b.entity(99.5, 2.25, 49.9, snbt("{id:\"somemod:thing\"}"));
		b.entity(48.0, 0, 48.0, snbt("{id:\"somemod:edge\"}"));
		CompoundTag whole = b.build();
		Map<String, CompoundTag> parts = TemplateBuilder.split(whole, 48);
		check(parts.size() == 6, "expected 3x1x2 pieces, got " + parts.keySet());
		TemplateBuilder joined = new TemplateBuilder(new Vec3i(100, 5, 50));
		parts.forEach((name, part) -> {
			String[] n = name.split("_");
			joined.add(part, new BlockPos(Integer.parseInt(n[0]) * 48, Integer.parseInt(n[1]) * 48, Integer.parseInt(n[2]) * 48));
		});
		check(contents(joined.build()).equals(contents(whole)), "cutting and joining changed the building");
		h.succeed();
	}

	/** Palette order does not matter; blocks, data and creatures do. */
	private static Set<String> contents(CompoundTag raw) {
		Set<String> out = new HashSet<>();
		ListTag palette = raw.getList("palette", Tag.TAG_COMPOUND);
		raw.getList("blocks", Tag.TAG_COMPOUND).forEach(t -> out.add(((CompoundTag) t).getList("pos", Tag.TAG_INT) + " " + palette.getCompound(((CompoundTag) t).getInt("state")) + ((CompoundTag) t).get("nbt")));
		raw.getList("entities", Tag.TAG_COMPOUND).forEach(t -> out.add(t.toString()));
		return out;
	}

	@GameTest(template = EMPTY)
	public static void plainVanillaStructuresWorkById(GameTestHelper h) throws Exception {
		var server = h.getLevel().getServer();
		for (String id : List.of("minecraft:village/plains/houses/plains_small_house_1", "minecraft:igloo/top", "minecraft:shipwreck/with_mast")) {
			BuildingDefinition def = Buildings.find(server, rl(id)).orElseThrow();
			check(!def.constructionEnabled(), "a plain structure must not be constructible");
			var r = BuildingResolver.resolve(def, Buildings.readRaw(server, def), ReplacementContext.NONE);
			check(r.refusal() == null && r.nbt().getList("blocks", Tag.TAG_COMPOUND).size() > 20, id + " did not load: " + r.report().lines());
		}
		check(Buildings.find(server, rl("awtest:nope")).isEmpty(), "found a structure that does not exist");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void materialsCountPairsOnceAndFlagTheUnpayable(GameTestHelper h) {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(6, 2, 1));
		b.block(new BlockPos(0, 0, 0), state("minecraft:oak_door", "half", "lower"), null);
		b.block(new BlockPos(0, 1, 0), state("minecraft:oak_door", "half", "upper"), null);
		b.block(new BlockPos(1, 0, 0), state("minecraft:stone_slab", "type", "double"), null);
		b.block(new BlockPos(2, 0, 0), state("minecraft:air"), null);
		Materials m = Materials.of(b.build(), h.getLevel().registryAccess());
		check(m.items().get(Items.OAK_DOOR) == 1 && m.items().get(Items.STONE_SLAB) == 2 && m.items().size() == 2 && m.payable(), "costs: " + m);
		b.block(new BlockPos(3, 0, 0), state("minecraft:nether_portal"), null);
		check(!Materials.of(b.build(), h.getLevel().registryAccess()).payable(), "a portal has no price");
		h.succeed();
	}

	/** Vanilla's own upgrade gets these wrong for single blocks, because it expects a whole chunk. */
	@GameTest(template = EMPTY)
	public static void legacyDoorsPlantsAndVinesKeepTheirShape(GameTestHelper h) throws Exception {
		String rule = "rule:\nplugin=vanillaBlocks\nnumber=%d\ndata:\nJSON:{blockState:{blockName:\"minecraft:%s\",properties:{%s}}}\n:enddata\n:endrule\n";
		String text = "header:\nversion=2.11\nname=t\nmods=\nsize=4,2,1\noffset=0,0,0\n:endheader\nlayer: 0\n1,3,5,6\n:endlayer\nlayer: 1\n2,4,0,0\n:endlayer\n"
				+ String.format(rule, 1, "wooden_door", "hinge:\"left\",half:\"lower\",powered:\"false\",facing:\"west\",open:\"true\"")
				+ String.format(rule, 2, "wooden_door", "hinge:\"right\",half:\"upper\",powered:\"false\",facing:\"north\",open:\"false\"")
				+ String.format(rule, 3, "double_plant", "variant:\"syringa\",half:\"lower\",facing:\"north\"")
				+ String.format(rule, 4, "double_plant", "variant:\"sunflower\",half:\"upper\",facing:\"north\"")
				+ String.format(rule, 5, "vine", "east:\"false\",south:\"false\",north:\"false\",west:\"true\",up:\"false\"")
				+ String.format(rule, 6, "stone_slab", "half:\"top\",variant:\"brick\"");
		var result = LegacyConverter.convert(AwsTemplate.parse(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)), rl("awtest:t"), h.getLevel().getServer().getFixerUpper());
		ListTag palette = result.nbt().getList("palette", Tag.TAG_COMPOUND);
		Map<BlockPos, String> at = new HashMap<>();
		result.nbt().getList("blocks", Tag.TAG_COMPOUND).forEach(t -> {
			CompoundTag s = palette.getCompound(((CompoundTag) t).getInt("state"));
			at.put(TemplateBuilder.pos((CompoundTag) t), s.getString("Name").replace("minecraft:", "") + new java.util.TreeMap<>(properties(s)));
		});
		check(at.get(new BlockPos(0, 0, 0)).equals("oak_door{facing=west, half=lower, hinge=right, open=true, powered=false}"), "lower door " + at);
		check(at.get(new BlockPos(0, 1, 0)).equals("oak_door{facing=west, half=upper, hinge=right, open=true, powered=false}"), "upper door " + at);
		check(at.get(new BlockPos(1, 0, 0)).equals("lilac{half=lower}") && at.get(new BlockPos(1, 1, 0)).equals("lilac{half=upper}"), "tall plant " + at);
		check(at.get(new BlockPos(2, 0, 0)).equals("vine{east=false, north=false, south=false, up=false, west=true}"), "vine " + at);
		check(at.get(new BlockPos(3, 0, 0)).startsWith("brick_slab{type=top"), "slab " + at);
		h.succeed();
	}

	/** They pointed somewhere in the block entity, and the three kinds of a shaft were one block. */
	@GameTest(template = EMPTY)
	public static void legacyMachinesPointWhereTheyDid(GameTestHelper h) throws Exception {
		String rule = "rule:\nplugin=rotatable\nnumber=%d\ndata:\nJSON:{blockState:{blockName:\"ancientwarfareautomation:%s\"%s},orientation:%d,teData:{orientation:%d,id:\"ancientwarfareautomation:x_tile\",torqueEnergy:5.0d}}\n:enddata\n:endrule\n";
		String text = "header:\nversion=2.11\nname=t\nmods=\nsize=4,1,1\noffset=0,0,0\n:endheader\nlayer: 0\n1,2,3,4\n:endlayer\n" + String.format(rule, 1, "stirling_generator", "", 5, 5)
				+ String.format(rule, 2, "torque_shaft", ",properties:{tier:\"heavy\"}", 1, 1) + String.format(rule, 3, "warehouse_storage", ",properties:{size:\"medium\"}", 0, 0) + String.format(rule, 4, "torque_junction", ",properties:{tier:\"light\"}", 4, 4);
		var result = LegacyConverter.convert(AwsTemplate.parse(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)), rl("awtest:m"), h.getLevel().getServer().getFixerUpper());
		ListTag palette = result.nbt().getList("palette", Tag.TAG_COMPOUND);
		Map<BlockPos, String> at = new HashMap<>();
		result.nbt().getList("blocks", Tag.TAG_COMPOUND).forEach(t -> {
			CompoundTag s = palette.getCompound(((CompoundTag) t).getInt("state"));
			at.put(TemplateBuilder.pos((CompoundTag) t), s.getString("Name").replace("ancientwarfareautomation:", "") + new java.util.TreeMap<>(properties(s)));
		});
		check(at.values().containsAll(List.of("stirling_generator{facing=east}", "torque_shaft_heavy{facing=up}", "warehouse_storage_medium{}", "torque_junction_light{facing=west}")), "machines " + at);
		h.succeed();
	}

	/** Trunk at the west, vines recorded a quarter off; the last one has nothing on any side and stays as it was. */
	@GameTest(template = EMPTY)
	public static void legacyVinesHangOnTheirTrunk(GameTestHelper h) throws Exception {
		String rule = "rule:\nplugin=%s\nnumber=%d\ndata:\nJSON:{blockState:{blockName:\"minecraft:%s\",properties:{%s}}}\n:enddata\n:endrule\n";
		String vine = "east:\"false\",south:\"false\",north:\"true\",west:\"false\",up:\"false\"";
		String text = "header:\nversion=2.11\nname=t\nmods=\nsize=4,3,1\noffset=0,0,0\n:endheader\nlayer: 0\n0,2,0,2\n:endlayer\nlayer: 1\n0,2,0,0\n:endlayer\nlayer: 2\n1,2,0,0\n:endlayer\n"
				+ String.format(rule, "vanillaBlocks", 1, "planks", "variant:\"oak\"") + String.format(rule, "vine", 2, "vine", vine);
		var result = LegacyConverter.convert(AwsTemplate.parse(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)), rl("awtest:v"), h.getLevel().getServer().getFixerUpper());
		ListTag palette = result.nbt().getList("palette", Tag.TAG_COMPOUND);
		Map<BlockPos, String> at = new HashMap<>();
		result.nbt().getList("blocks", Tag.TAG_COMPOUND).forEach(t -> {
			CompoundTag s = palette.getCompound(((CompoundTag) t).getInt("state"));
			properties(s).forEach((k, v) -> {
				if (v.equals("true")) {
					at.merge(TemplateBuilder.pos((CompoundTag) t), k, String::concat);
				}
			});
		});
		check(at.equals(Map.of(new BlockPos(1, 2, 0), "west", new BlockPos(1, 1, 0), "west", new BlockPos(1, 0, 0), "west", new BlockPos(3, 0, 0), "north")), "vines: " + at);
		h.succeed();
	}

	private static Map<String, String> properties(CompoundTag state) {
		Map<String, String> out = new HashMap<>();
		CompoundTag p = state.getCompound("Properties");
		p.getAllKeys().forEach(k -> out.put(k, p.getString(k)));
		return out;
	}

	@GameTest(template = EMPTY)
	public static void legacyVillageConverts(GameTestHelper h) throws Exception {
		AwsTemplate aws;
		try (InputStream in = BuildingGameTests.class.getResourceAsStream("/legacy/CovenMushroomVillage.aws")) {
			aws = AwsTemplate.parse(in.readAllBytes());
		}
		check(aws.problems().isEmpty(), "problems: " + aws.problems());
		check(aws.size().equals(new Vec3i(43, 24, 44)) && aws.blocks().size() == 179, "size or rules: " + aws.size() + " " + aws.blocks().size());
		var result = LegacyConverter.convert(aws, rl("awtest:coven"), h.getLevel().getServer().getFixerUpper());
		check(result.building().entrance().equals(new BuildingDefinition.Entrance(new BlockPos(22, 3, 43), Direction.SOUTH)), "entrance " + result.building().entrance());
		check(result.building().faction().equals("coven"), "faction lost");
		check(result.nbt().getList("blocks", Tag.TAG_COMPOUND).size() == 43 * 24 * 44, "blocks lost");
		Map<String, Integer> names = new HashMap<>();
		ListTag palette = result.nbt().getList("palette", Tag.TAG_COMPOUND);
		result.nbt().getList("blocks", Tag.TAG_COMPOUND).forEach(t -> names.merge(palette.getCompound(((CompoundTag) t).getInt("state")).getString("Name"), 1, Integer::sum));
		check(names.getOrDefault("minecraft:grass_block", 0) > 100 && names.containsKey("minecraft:brown_mushroom_block") | names.containsKey("minecraft:red_mushroom_block"), "blocks: " + names);
		check(names.keySet().stream().anyMatch(n -> n.endsWith("_bed")) && names.keySet().stream().anyMatch(n -> n.endsWith("_wall_banner")), "beds or banners: " + names.keySet());
		check(names.keySet().stream().noneMatch(n -> n.contains("%")), "made-up names: " + names.keySet());
		check(names.keySet().stream().anyMatch(n -> n.startsWith("ancientwarfarestructure:")), "content that is not ported yet must stay in the file");
		int[] spawners = new int[1];
		for (Tag t : result.nbt().getList("blocks", Tag.TAG_COMPOUND)) {
			CompoundTag block = (CompoundTag) t;
			CompoundTag nbt = block.getCompound("nbt");
			switch (palette.getCompound(block.getInt("state")).getString("Name")) {
				case "ancientwarfarestructure:advanced_spawner" -> {
					spawners[0]++;
					check(!nbt.contains(BuildingResolver.LEGACY) && !nbt.getCompound("spawnerSettings").getList("spawnGroups", Tag.TAG_COMPOUND).isEmpty(), "spawner lost its settings: " + nbt);
				}
				case "ancientwarfarestructure:protection_flag" -> check(nbt.getString("name").equals("coven"), "flag lost its faction: " + nbt);
				default -> {}
			}
		}
		check(spawners[0] >= 51, "only " + spawners[0] + " spawners");
		h.succeed();
	}
}
