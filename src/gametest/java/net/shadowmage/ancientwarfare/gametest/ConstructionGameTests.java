package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.structure.building.BuildJobs;
import net.shadowmage.ancientwarfare.structure.building.BuildPlan;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.building.Survey;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;
import net.shadowmage.ancientwarfare.structure.construction.ConstructionSiteBlockEntity;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/** Buildings that go up over time: large ones by operators, and construction sites with materials. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class ConstructionGameTests {
	private static final String WIDE = "gametest/wide";

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new GameTestAssertException(message);
		}
	}

	private static CompoundTag nbt(String text) {
		try {
			return TagParser.parseTag(text);
		}
		catch (Exception e) {
			throw new IllegalArgumentException(e);
		}
	}

	private static CompoundTag state(BlockState state) {
		return NbtUtils.writeBlockState(state);
	}

	/** A 4x4x3 hut with things that lean on each other, treasure, a spawner and a cow. */
	private static BuildingDefinition hut(GameTestHelper h, String name) throws Exception {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(4, 4, 3));
		for (int x = 0; x < 4; x++) {
			for (int z = 0; z < 3; z++) {
				b.block(new BlockPos(x, 0, z), state(Blocks.OAK_PLANKS.defaultBlockState()), null);
				for (int y = 1; y < 4; y++) {
					b.block(new BlockPos(x, y, z), state(Blocks.AIR.defaultBlockState()), null);
				}
			}
		}
		b.block(new BlockPos(0, 1, 0), nbt("{Name:'minecraft:oak_fence',Properties:{east:'true'}}"), null);
		b.block(new BlockPos(1, 1, 0), nbt("{Name:'minecraft:oak_fence',Properties:{west:'true'}}"), null);
		b.block(new BlockPos(2, 1, 0), nbt("{Name:'minecraft:oak_door',Properties:{half:'lower'}}"), null);
		b.block(new BlockPos(2, 2, 0), nbt("{Name:'minecraft:oak_door',Properties:{half:'upper'}}"), null);
		b.block(new BlockPos(3, 1, 0), state(Blocks.STONE.defaultBlockState()), null);
		b.block(new BlockPos(3, 1, 1), nbt("{Name:'minecraft:wall_torch',Properties:{facing:'south'}}"), null);
		b.block(new BlockPos(0, 1, 2), state(Blocks.CHEST.defaultBlockState()), nbt("{id:'minecraft:chest',Items:[{Slot:0b,id:'minecraft:diamond',Count:5b}]}"));
		b.block(new BlockPos(1, 1, 2), state(Blocks.SPAWNER.defaultBlockState()), nbt("{id:'minecraft:mob_spawner'}"));
		b.entity(2.5D, 1.0D, 1.5D, nbt("{id:'minecraft:armor_stand'}"));
		ResourceLocation id = new ResourceLocation("awtest", name);
		Path file = h.getLevel().getServer().getWorldPath(LevelResource.GENERATED_DIR).resolve("awtest/structures/" + name + ".nbt");
		Files.createDirectories(file.getParent());
		NbtIo.writeCompressed(b.build(), file.toFile());
		return BuildingDefinition.bare(id);
	}

	@GameTest(template = WIDE, timeoutTicks = 200)
	public static void overTimeGivesTheSameAsAtOnce(GameTestHelper h) throws Exception {
		BuildingDefinition hut = hut(h, "hut_job");
		Spot fast = new Spot(h.absolutePos(new BlockPos(2, 2, 5)), Rotation.NONE, Mirror.NONE);
		Spot slow = new Spot(fast.entrance().east(5), Rotation.NONE, Mirror.NONE);
		BuildingPlacer.place(h.getLevel(), BuildingPlacer.resolve(h.getLevel(), hut, fast.entrance()), fast, null);
		BuildPlan plan = new BuildPlan(h.getLevel(), hut, slow);
		for (int i = 0; i < 10; i++) {
			BuildPlan.set(h.getLevel(), plan.peek(h.getLevel()));
			plan.advance();
		}
		BuildJobs.of(h.getLevel()).add(BuildPlan.load(h.getLevel(), plan.save()), null); // as after a restart
		BlockPos corner = h.absolutePos(new BlockPos(0, 2, 3));
		h.succeedWhen(() -> {
			check(BuildJobs.of(h.getLevel()).describe().get(0).getString().contains("othing"), "still building");
			for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(3, 3, 2))) {
				BlockState a = h.getLevel().getBlockState(p);
				BlockState b = h.getLevel().getBlockState(p.east(5));
				check(a == b, "at " + p.subtract(corner).toShortString() + " " + a + " became " + b);
			}
			check(((ChestBlockEntity) h.getLevel().getBlockEntity(corner.offset(5, 1, 2))).getItem(0).getCount() == 5, "the chest is empty");
			h.assertEntityPresent(EntityType.ARMOR_STAND, new BlockPos(7, 3, 4), 1.5D);
		});
	}

	private static ConstructionSiteBlockEntity site(GameTestHelper h, BuildingDefinition hut, Spot spot, Player player, ItemStack... materials) throws Exception {
		BlockPos at = new BlockPos(8, 2, 8);
		h.setBlock(at.east(), Blocks.CHEST);
		ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(at.east());
		for (int i = 0; i < materials.length; i++) {
			chest.setItem(i, materials[i]);
		}
		h.setBlock(at, AWStructureRegistries.CONSTRUCTION_SITE.get());
		ConstructionSiteBlockEntity site = (ConstructionSiteBlockEntity) h.getBlockEntity(at);
		site.begin(player, new BuildPlan(h.getLevel(), hut, spot));
		return site;
	}

	@GameTest(template = WIDE, timeoutTicks = 600)
	public static void siteTakesMaterialsAndNeverMakesTreasure(GameTestHelper h) throws Exception {
		BuildingDefinition hut = hut(h, "hut_site");
		Spot spot = new Spot(h.absolutePos(new BlockPos(2, 2, 3)), Rotation.NONE, Mirror.NONE);
		Survey survey = Survey.of(h.getLevel(), hut, spot.entrance());
		check(survey.materials().items().get(Items.OAK_PLANKS) == 12 && survey.materials().items().get(Items.OAK_DOOR) == 1 && survey.materials().unknown().containsKey("minecraft:spawner"), "costs: " + survey.materials());
		h.setBlock(new BlockPos(1, 2, 2), Blocks.COBBLESTONE); // in the way
		site(h, hut, spot, h.makeMockPlayer(), new ItemStack(Items.OAK_PLANKS, 20), new ItemStack(Items.OAK_FENCE, 2), new ItemStack(Items.OAK_DOOR), new ItemStack(Items.TORCH), new ItemStack(Items.CHEST));
		BlockPos at = new BlockPos(8, 2, 8);
		h.runAfterDelay(60, () -> { // the site is unloaded and comes back
			CompoundTag saved = h.getBlockEntity(at).saveWithFullMetadata();
			h.getBlockEntity(at).load(saved);
		});
		h.runAfterDelay(200, () -> {
			ConstructionSiteBlockEntity site = (ConstructionSiteBlockEntity) h.getBlockEntity(at);
			check(site.status() == ConstructionSiteBlockEntity.Status.MATERIALS, "should wait for stone but is " + site.status() + " at " + site.percent());
			((ChestBlockEntity) h.getBlockEntity(at.east())).setItem(10, new ItemStack(Items.STONE, 3));
		});
		h.runAfterDelay(210, () -> h.succeedWhen(() -> {
			h.assertBlockPresent(Blocks.AIR, at);
			BlockPos corner = new BlockPos(0, 2, 1);
			h.assertBlockPresent(Blocks.STONE, corner.offset(3, 1, 0));
			h.assertBlockPresent(Blocks.AIR, corner.offset(1, 1, 2)); // no spawner
			h.assertBlockPresent(Blocks.OAK_DOOR, corner.offset(2, 2, 0));
			check(((ChestBlockEntity) h.getBlockEntity(corner.offset(0, 1, 2))).isEmpty(), "materials became treasure");
			h.assertEntityNotPresent(EntityType.ARMOR_STAND);
			ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(at.east());
			check(chest.countItem(Items.OAK_PLANKS) == 8 && chest.countItem(Items.STONE) == 2 && chest.countItem(Items.OAK_FENCE) == 0 && chest.countItem(Items.OAK_DOOR) == 0, "left over: " + chest.countItem(Items.OAK_PLANKS) + " planks");
			check(chest.countItem(Items.COBBLESTONE) == 1, "what was dug up is gone");
		}));
	}

	@GameTest(template = WIDE, timeoutTicks = 200)
	public static void siteRespectsProtection(GameTestHelper h) throws Exception {
		BuildingDefinition hut = hut(h, "hut_claimed");
		Spot spot = new Spot(h.absolutePos(new BlockPos(2, 2, 3)), Rotation.NONE, Mirror.NONE);
		BlockPos corner = h.absolutePos(new BlockPos(0, 2, 1));
		Consumer<BlockEvent.EntityPlaceEvent> claim = e -> {
			if (e.getPos().distSqr(corner) < 40 && e.getLevel() == h.getLevel()) {
				e.setCanceled(true);
			}
		};
		MinecraftForge.EVENT_BUS.addListener(claim);
		site(h, hut, spot, h.makeMockPlayer(), new ItemStack(Items.OAK_PLANKS, 20));
		h.runAfterDelay(80, () -> {
			MinecraftForge.EVENT_BUS.unregister(claim);
			ConstructionSiteBlockEntity site = (ConstructionSiteBlockEntity) h.getBlockEntity(new BlockPos(8, 2, 8));
			check(site.status() == ConstructionSiteBlockEntity.Status.PROTECTED, "status " + site.status());
			h.assertBlockPresent(Blocks.AIR, new BlockPos(0, 2, 1));
			check(((ChestBlockEntity) h.getBlockEntity(new BlockPos(9, 2, 8))).countItem(Items.OAK_PLANKS) == 20, "paid for a block that was refused");
			h.succeed();
		});
	}

	@GameTest(template = WIDE)
	public static void buildingsStayClearOfTheirSite(GameTestHelper h) throws Exception {
		BuildingDefinition hut = hut(h, "hut_spot");
		BlockPos site = h.absolutePos(new BlockPos(5, 2, 5));
		for (Direction look : Direction.Plane.HORIZONTAL) {
			Spot spot = ConstructionSiteBlockEntity.spot(h.getLevel(), hut, site, look, Mirror.NONE);
			BuildPlan plan = new BuildPlan(h.getLevel(), hut, spot);
			check(!plan.box().inflatedBy(1).isInside(site), "building over its site, looking " + look);
			check(plan.box().getCenter().subtract(site).get(look.getAxis()) * look.getAxisDirection().getStep() > 0, "behind the player, looking " + look);
		}
		h.succeed();
	}

	/** The example datapacks in examples/ are part of the test data. */
	@GameTest(template = WIDE)
	public static void examplesAreComplete(GameTestHelper h) throws Exception {
		int buildings = 0;
		for (BuildingDefinition building : net.shadowmage.ancientwarfare.structure.building.Buildings.all().values()) {
			if (!java.util.Set.of("aw_watchtower", "aw_faction_farm", "aw_settlement").contains(building.id().getNamespace())) {
				continue;
			}
			buildings++;
			Survey survey = Survey.of(h.getLevel(), building, h.absolutePos(BlockPos.ZERO));
			check(survey.report().missing().isEmpty() && survey.refusal() == null, building.id() + ": " + survey.report().lines());
			check(survey.materials().unknown().keySet().stream().allMatch(b -> b.endsWith("advanced_spawner") || b.endsWith("advanced_loot_chest")), building.id() + " has no price for " + survey.materials().unknown());
			for (net.minecraft.nbt.Tag t : net.shadowmage.ancientwarfare.structure.building.Buildings.readRaw(h.getLevel().getServer(), building).getList("blocks", 10)) {
				CompoundTag data = ((CompoundTag) t).getCompound("nbt");
				if (data.contains("encounter")) {
					check(net.shadowmage.ancientwarfare.structure.encounter.Encounters.all().containsKey(new ResourceLocation(data.getString("encounter"))), "no encounter " + data.getString("encounter"));
				}
				if (data.contains("lootSettings")) {
					check(net.shadowmage.ancientwarfare.structure.loot.LootPlans.all().containsKey(new ResourceLocation(data.getCompound("lootSettings").getString("plan"))), "no loot plan " + data);
				}
			}
		}
		check(buildings == 7, "expected 7 example buildings, got " + buildings);
		h.succeed();
	}
}
