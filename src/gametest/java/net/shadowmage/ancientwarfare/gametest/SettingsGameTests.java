package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties;
import net.shadowmage.ancientwarfare.structure.block.SoundBlockEntity;
import net.shadowmage.ancientwarfare.structure.block.StakeBlockEntity;
import net.shadowmage.ancientwarfare.structure.block.StatueBlockEntity;
import net.shadowmage.ancientwarfare.structure.building.BuildingExporter;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;
import net.shadowmage.ancientwarfare.structure.encounter.AdvancedSpawnerBlockEntity;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.encounter.EncounterMobs;
import net.shadowmage.ancientwarfare.structure.encounter.Encounters;
import net.shadowmage.ancientwarfare.structure.gate.GateEntity;
import net.shadowmage.ancientwarfare.structure.gate.GateType;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.legacy.AwsTemplate;
import net.shadowmage.ancientwarfare.structure.legacy.LegacyConverter;
import net.shadowmage.ancientwarfare.structure.loot.LootContainer;
import net.shadowmage.ancientwarfare.structure.marker.BuildingMarkerBlock;
import net.shadowmage.ancientwarfare.structure.marker.MarkerKind;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings.Kind;

import java.util.List;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.snbt;

/** What the settings screens send, and the markers that become guards and traders. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class SettingsGameTests {
	private static final String WIDE = "gametest/wide";
	private static final BlockPos MID = new BlockPos(4, 1, 4);

	/** Its own player, who is an operator for as long as the test takes. */
	private static ServerPlayer operator(GameTestHelper h) {
		ServerPlayer player = EncounterGameTests.player(h, MID.offset(2, 0, 2));
		player.server.getPlayerList().getOps().add(new ServerOpListEntry(player.getGameProfile(), 2, false)); // op() gives level 0 on a test server
		player.setGameMode(GameType.CREATIVE);
		return player;
	}

	private static void leave(ServerPlayer player) {
		player.server.getPlayerList().deop(player.getGameProfile());
		player.server.getPlayerList().remove(player);
	}

	private static BlockSettings settings(GameTestHelper h, Kind kind, String tag) {
		return new BlockSettings(kind, h.absolutePos(MID), snbt(tag));
	}

	@GameTest(template = WIDE)
	public static void onlyOperatorsNearbyMayChangeSettings(GameTestHelper h) {
		h.setBlock(MID, AWStructureRegistries.ADVANCED_LOOT_CHEST.get());
		BlockSettings wanted = settings(h, Kind.LOOT, "{hasLoot:1b,lootTableName:\"minecraft:chests/simple_dungeon\",lootRolls:3}");
		ServerPlayer visitor = EncounterGameTests.player(h, MID.offset(2, 0, 2));
		check(!wanted.apply(visitor), "a player in survival changed a chest");
		visitor.setGameMode(GameType.CREATIVE);
		check(!wanted.apply(visitor), "a player who is no operator changed a chest");
		visitor.server.getPlayerList().remove(visitor);
		ServerPlayer operator = operator(h);
		BlockPos far = h.absolutePos(MID.offset(0, 20, 0));
		operator.teleportTo(far.getX(), far.getY(), far.getZ());
		check(!wanted.apply(operator), "changed from 20 blocks away");
		BlockPos near = h.absolutePos(MID.offset(2, 0, 2));
		operator.teleportTo(near.getX(), near.getY(), near.getZ());
		check(!settings(h, Kind.SPAWNER, "{encounter:\"\",settings:{}}").apply(operator), "a chest took the settings of a spawner");
		check(wanted.apply(operator) && ((LootContainer) h.getLevel().getBlockEntity(h.absolutePos(MID))).loot().rolls() == 3, "the operator could not change it");
		leave(operator);
		h.succeed();
	}

	@GameTest(template = WIDE)
	public static void spawnerSettingsAreCheckedAndKept(GameTestHelper h) {
		h.setBlock(MID, AWStructureRegistries.ADVANCED_SPAWNER.get());
		AdvancedSpawnerBlockEntity spawner = (AdvancedSpawnerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(MID));
		ServerPlayer player = operator(h);
		check(settings(h, Kind.SPAWNER, "{encounter:\"\",settings:{playerRange:99999,spawnRange:-4,minDelay:50,maxDelay:70,transparent:1b,somethingOld:7,spawnGroups:[{groupWeight:0,settingsList:["
				+ "{entityId:\"minecraft:zombie\",minToSpawn:2,maxToSpawn:1,remainingSpawnCount:-9,customTag:{CanPickUpLoot:1b}},{entityId:\"Not an id\"}]}]}}").apply(player), "refused");
		CompoundTag kept = spawner.legacySettings();
		CompoundTag group = kept.getList("spawnGroups", Tag.TAG_COMPOUND).getCompound(0);
		CompoundTag zombie = group.getList("settingsList", Tag.TAG_COMPOUND).getCompound(0);
		check(kept.getInt("playerRange") == 256 && kept.getInt("spawnRange") == 0 && kept.getInt("somethingOld") == 7 && group.getInt("groupWeight") == 1
				&& group.getList("settingsList", Tag.TAG_COMPOUND).size() == 1 && zombie.getInt("maxToSpawn") == 2 && zombie.getInt("remainingSpawnCount") == -1
				&& zombie.getCompound("customTag").getBoolean("CanPickUpLoot"), "stored as " + kept);
		check(spawner.encounter().timing().delay().max() == 70 && h.getBlockState(MID).getValue(net.shadowmage.ancientwarfare.structure.encounter.AdvancedSpawnerBlock.TRANSPARENT), "not in effect");
		check(!settings(h, Kind.SPAWNER, "{encounter:\"awtest:there_is_none\",settings:{}}").apply(player) && spawner.encounterId() == null, "took an encounter that does not exist");
		ResourceLocation any = Encounters.all().keySet().iterator().next();
		check(settings(h, Kind.SPAWNER, "{encounter:\"" + any + "\",settings:{transparent:0b}}").apply(player) && any.equals(spawner.encounterId()), "encounter not set");
		leave(player);
		h.setBlock(MID, Blocks.AIR);
		h.succeed();
	}

	@GameTest(template = WIDE)
	public static void lootAndSoundSettingsAreChecked(GameTestHelper h) {
		ServerPlayer player = operator(h);
		h.setBlock(MID, AWStructureRegistries.URN.get());
		check(settings(h, Kind.LOOT, "{hasLoot:1b,lootTableName:\"\",lootRolls:900,looted:{all:5L},hasMessage:1b,playerMessage:\"Boo\",spawnEntity:1b,splashPotion:1b,effects:[{RegistryName:\"minecraft:poison\",Duration:0}]}").apply(player), "refused");
		CompoundTag loot = ((LootContainer) h.getLevel().getBlockEntity(h.absolutePos(MID))).loot().tag();
		check(!loot.getBoolean("hasLoot") && loot.getInt("lootRolls") == 64 && !loot.contains("looted") && loot.getBoolean("hasMessage") && !loot.getBoolean("spawnEntity") && loot.getBoolean("splashPotion")
				&& loot.getList("effects", Tag.TAG_COMPOUND).getCompound(0).getInt("Duration") == 1, "stored as " + loot);
		check(settings(h, Kind.LOOT, "{lootRolls:1}").apply(player) && ((LootContainer) h.getLevel().getBlockEntity(h.absolutePos(MID))).loot().tag().isEmpty(), "an urn with nothing set still has settings");
		h.setBlock(MID, AWStructureRegistries.SOUND_BLOCK.get());
		SoundBlockEntity sound = (SoundBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(MID));
		sound.setDisguise(Blocks.STONE.defaultBlockState());
		check(settings(h, Kind.SOUND, "{disguised:0b,tunes:{playerEntry:0b,minDelay:30,maxDelay:5,soundRange:1,timeOfDay:8,entries:[{name:\"minecraft:block.bell.use\",volume:300},{name:\"\",volume:1}]}}").apply(player), "refused");
		check(sound.entries().size() == 1 && sound.entries().get(0).volume() == 1.0F && sound.tunes().getInt("maxDelay") == 30 && sound.tunes().getInt("timeOfDay") == 2 && sound.disguise() == null, "stored as " + sound.tunes());
		leave(player);
		h.succeed();
	}

	@GameTest(template = WIDE)
	public static void gateSettings(GameTestHelper h) {
		ServerPlayer player = operator(h);
		GateEntity gate = GateEntity.create(h.getLevel(), GateType.VERTICAL_IRON, h.absolutePos(new BlockPos(2, 2, 4)), h.absolutePos(new BlockPos(4, 4, 4)), Direction.SOUTH);
		h.getLevel().addFreshEntity(gate);
		String more = ",gate:" + gate.getId() + "}";
		int full = gate.health();
		check(settings(h, Kind.GATE, "{owner:\"" + player.getGameProfile().getName() + "\",faction:\"empire\",health:-3" + more).apply(player), "refused");
		check(gate.faction().equals("empire") && gate.health() == 1 && gate.ownerName().equals(player.getGameProfile().getName()), gate.faction() + " " + gate.health() + " " + gate.ownerName());
		settings(h, Kind.GATE, "{owner:\"\",faction:\"nobody_knows\",health:999999" + more).apply(player);
		check(gate.faction().equals("empire") && gate.health() == full && gate.ownerName().isEmpty(), "unknown faction, or too much health: " + gate.faction() + " " + gate.health());
		settings(h, Kind.GATE, "{takeDown:1b" + more).apply(player);
		check(gate.isRemoved(), "still there");
		leave(player);
		h.succeed();
	}

	static final String SITTING = "{partTransforms:[{transform:{rotationX:1.0471976f,offsetY:0.0625f},name:\"Head\"},{transform:{rotationX:-1.3089969f,offsetY:0.125f,rotationY:0.7853982f,rotationZ:0.08726646f},name:\"Right Leg\"},"
			+ "{transform:{offsetZ:-0.0625f,rotationX:-1.4835298f,offsetY:0.25f},name:\"Left Leg\"}],statueEntityName:\"Zombie Villager\",renderType:\"model\",overallTransform:{offsetY:-0.3125f,rotationY:5.0f}}";

	/** Rules as they are in the old templates. The state recorded for a stake says it burns, whether it does or not. */
	@GameTest(template = WIDE)
	public static void statuesAndStakesKeepTheirFigures(GameTestHelper h) throws Exception {
		boolean upgrades = LegacyConverter.upgradeWorks(h.getLevel().getServer().getFixerUpper()); // not beside some mods; the converter then refuses to work
		String rule = "rule:\nplugin=blockTile\nnumber=%d\ndata:\nJSON:{blockState:{blockName:\"ancientwarfarestructure:%s,teData:{%s}}\n:enddata\n:endrule\n";
		String text = "header:\nversion=2.11\nname=t\nmods=\nsize=2,1,1\noffset=0,0,0\n:endheader\nlayer: 0\n1,2\n:endlayer\n"
				+ String.format(rule, 1, "statue\"},facing:\"west\"", "facing:3b,id:\"ancientwarfarestructure:statue_tile\",entityStatueInfo:" + SITTING)
				+ String.format(rule, 2, "stake\",properties:{visible:\"true\",on_fire:\"true\",part:\"bottom\",facing:\"west\"}}", "ForgeData:{},entityOnFire:1b,entityName:\"" + (upgrades ? "minecraft:zombie_pigman" : "minecraft:zombified_piglin") + "\",id:\"ancientwarfarestructure:stake_tile\",renderType:\"entity\",burns:0b");
		var result = LegacyConverter.convert(AwsTemplate.parse(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)), ResourceLocation.parse("awtest:figures"), h.getLevel().getServer().getFixerUpper());
		var building = EncounterGameTests.building("norska");
		var resolved = BuildingResolver.resolve(building, result.nbt(), ReplacementContext.NONE);
		var spot = new BuildingPlacer.Spot(h.absolutePos(new BlockPos(3, 2, 3)), Rotation.CLOCKWISE_90, Mirror.NONE);
		BuildingPlacer.place(h.getLevel(), resolved, spot, null);
		BoundingBox box = BuildingPlacer.box(building, resolved.size(), spot);
		StatueBlockEntity statue = null;
		StakeBlockEntity stake = null;
		for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) { // the neighbours of this test have stakes too
			statue = h.getLevel().getBlockEntity(p) instanceof StatueBlockEntity s ? s : statue;
			stake = h.getLevel().getBlockEntity(p) instanceof StakeBlockEntity s ? s : stake;
		}
		check(statue != null && statue.creature().toString().equals("minecraft:zombie_villager") && statue.pose().equals(snbt(SITTING)), "statue " + (statue == null ? null : statue.pose()));
		check(statue.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.NORTH, "west turned right is north, not " + statue.getBlockState());
		check(stake != null && String.valueOf(stake.creature()).equals("minecraft:zombified_piglin") && stake.onFire() && !stake.getBlockState().getValue(DecorProperties.ON_FIRE), "stake " + (stake == null ? null : stake.saveWithoutMetadata(h.getLevel().registryAccess()) + " " + stake.getBlockState()));
		h.succeed();
	}

	@GameTest(template = WIDE)
	public static void figureSettingsAreChecked(GameTestHelper h) {
		ServerPlayer player = operator(h);
		h.setBlock(MID, AWStructureRegistries.STATUE.get());
		StatueBlockEntity statue = (StatueBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(MID));
		check(settings(h, Kind.STATUE, SITTING).apply(player) && statue.pose().getCompound("overallTransform").getFloat("offsetY") == -0.3125F && statue.parts().size() == 3
				&& statue.parts().getCompound(1).equals(snbt(SITTING).getList("partTransforms", Tag.TAG_COMPOUND).getCompound(1)), "a good pose was changed: " + statue.pose());
		settings(h, Kind.STATUE, "{statueEntityName:\"minecraft:witch\",junk:1,overallTransform:{offsetX:900f,rotationY:725f,scale:-4f},partTransforms:[{name:\"Head\",transform:{offsetX:0f}}]}").apply(player);
		check(statue.pose().equals(snbt("{renderType:\"model\",statueEntityName:\"minecraft:witch\",partTransforms:[],overallTransform:{offsetX:16f,rotationY:5f,scale:0.05f}}")), "stored as " + statue.pose());
		h.setBlock(MID, AWStructureRegistries.STAKE.get());
		check(settings(h, Kind.STAKE, "{creature:\"minecraft:witch\",onFire:1b,burns:1b}").apply(player), "refused");
		check(((StakeBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(MID))).onFire() && h.getBlockState(MID).getValue(DecorProperties.ON_FIRE), "the stake does not burn");
		settings(h, Kind.STAKE, "{creature:\"\",burns:0b}").apply(player);
		check(((StakeBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(MID))).creature() == null && !h.getBlockState(MID).getValue(DecorProperties.ON_FIRE), "still somebody there");
		leave(player);
		h.succeed();
	}

	/** Guards and traders without a faction of their own belong to whoever has the building. */
	@GameTest(batch = "markers", template = WIDE, timeoutTicks = 200)
	public static void markersBecomeGuardsAndTraders(GameTestHelper h) {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(7, 3, 7));
		b.block(BlockPos.ZERO, NbtUtils.writeBlockState(Blocks.STONE.defaultBlockState()), null);
		marker(b, new BlockPos(1, 0, 1), MarkerKind.GUARD, "ancientwarfarenpc:faction.soldier", "", 2);
		marker(b, new BlockPos(5, 0, 1), MarkerKind.TRADER, "ancientwarfarenpc:simple_grocer", "", 1);
		marker(b, new BlockPos(1, 0, 5), MarkerKind.ENTITY, "ancientwarfarenpc:faction.archer", "coven", 1);
		ResourceLocation encounter = Encounters.all().keySet().iterator().next();
		marker(b, new BlockPos(5, 0, 5), MarkerKind.ENCOUNTER, encounter.toString(), "", 1);
		BuildingPlacer.place(h.getLevel(), BuildingResolver.resolve(EncounterGameTests.building("norska"), b.build(), ReplacementContext.NONE),
				new BuildingPlacer.Spot(h.absolutePos(new BlockPos(1, 1, 1)), Rotation.NONE, Mirror.NONE), null);
		ServerPlayer[] visitor = new ServerPlayer[1];
		h.runAfterDelay(5, () -> {
			List<FactionNpc> early = people(h);
			check(early.stream().noneMatch(n -> n.role() == NpcRole.SOLDIER), "guards came before anybody was there");
			check(early.stream().anyMatch(n -> n.role() == NpcRole.TRADER && n.faction().equals("norska") && !n.offers().list().isEmpty()), "no norska trader with goods: " + early);
			check(early.stream().anyMatch(n -> n.role() == NpcRole.ARCHER && n.faction().equals("coven")), "the archer forgot whose it is: " + early);
			AdvancedSpawnerBlockEntity spawner = spawner(h, encounter);
			check(spawner != null, "no spawner with the encounter");
			h.getLevel().setBlock(spawner.getBlockPos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			visitor[0] = EncounterGameTests.player(h, MID);
		});
		h.succeedWhen(() -> {
			List<FactionNpc> guards = people(h).stream().filter(n -> n.role() == NpcRole.SOLDIER).toList();
			check(guards.size() == 2 && guards.stream().allMatch(n -> n.faction().equals("norska")), "guards: " + guards);
			check(visitor[0] != null, "nobody came");
			visitor[0].server.getPlayerList().remove(visitor[0]);
			people(h).forEach(FactionNpc::discard);
		});
	}

	/** A server owner's lists: not spawned, and recorded as air. */
	@GameTest(template = WIDE)
	public static void excludedThingsStayOut(GameTestHelper h) {
		Settings.set(AWStructureConfig.EXCLUDED_ENTITIES, List.of("minecraft:cave_*"));
		Settings.set(AWStructureConfig.SCANNER_SKIPPED, List.of("minecraft:sponge"));
		try {
			check(EncounterMobs.trap(h.getLevel(), ResourceLocation.parse("cave_spider"), new CompoundTag(), h.absolutePos(MID)) == null, "an excluded creature came");
			check(!AWStructureConfig.lists(AWStructureConfig.EXCLUDED_ENTITIES, ResourceLocation.parse("spider")), "too much is excluded");
			h.setBlock(MID, Blocks.SPONGE);
			h.setBlock(MID.east(), Blocks.STONE);
			var result = BuildingExporter.validate(h.getLevel(), new BuildingExporter.Request(h.absolutePos(MID), h.absolutePos(MID.east()), h.absolutePos(MID), Direction.SOUTH, ResourceLocation.parse("awtest_skip:a"), "", "", "", "", false, false, false, false, false, new com.google.gson.JsonObject()));
			check(result.errors().isEmpty() && result.warnings().stream().anyMatch(w -> w.toString().contains("export.skipped")), "nobody says that the sponge is left out: " + result);
		}
		finally {
			Settings.set(AWStructureConfig.EXCLUDED_ENTITIES, List.of());
			Settings.set(AWStructureConfig.SCANNER_SKIPPED, List.of());
		}
		h.succeed();
	}

	/** The example hamlet, as /place jigsaw builds it, high above the other tests. */
	@GameTest(template = WIDE, timeoutTicks = 200)
	public static void jigsawPiecesWithMarkers(GameTestHelper h) {
		var pool = h.getLevel().registryAccess().registryOrThrow(Registries.TEMPLATE_POOL).getHolderOrThrow(ResourceKey.create(Registries.TEMPLATE_POOL, ResourceLocation.parse("aw_hamlet:square")));
		BlockPos at = h.absolutePos(MID).above(90);
		EncounterGameTests.wake(h, at, 28);
		check(JigsawPlacement.generateJigsaw(h.getLevel(), pool, ResourceLocation.parse("aw_hamlet:road"), 3, at, false), "not built");
		BoundingBox area = new BoundingBox(at).inflatedBy(28);
		h.runAfterDelay(20, () -> {
			int doors = 0;
			int loot = 0;
			int posts = 0;
			for (BlockPos p : BlockPos.betweenClosed(area.minX(), at.getY() - 3, area.minZ(), area.maxX(), at.getY() + 12, area.maxZ())) {
				var state = h.getLevel().getBlockState(p);
				check(!state.is(Blocks.JIGSAW) && !state.is(AWStructureRegistries.BUILDING_MARKER.get()), state + " is still at " + p);
				doors += state.is(Blocks.OAK_DOOR) ? 1 : 0;
				var be = h.getLevel().getBlockEntity(p);
				loot += be != null && be.saveWithoutMetadata(h.getLevel().registryAccess()).getString("LootTable").startsWith("minecraft:chests/village/") ? 1 : 0;
				posts += be instanceof AdvancedSpawnerBlockEntity spawner && spawner.encounter().entries().get(0).faction().equals("norska") ? 1 : 0;
			}
			List<FactionNpc> traders = h.getLevel().getEntitiesOfClass(FactionNpc.class, AABB.of(area));
			check(doors == 8 && loot == 4 && posts == 1, doors + " door halves, " + loot + " barrels with loot, " + posts + " guard posts");
			check(traders.stream().allMatch(n -> n.role() == NpcRole.TRADER && n.faction().equals("norska") && !n.offers().list().isEmpty()), "traders " + traders);
			traders.forEach(FactionNpc::discard);
			BlockPos.betweenClosed(area.minX(), at.getY() - 3, area.minZ(), area.maxX(), at.getY() + 12, area.maxZ()).forEach(p -> h.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16));
			h.succeed();
		});
	}

	private static AdvancedSpawnerBlockEntity spawner(GameTestHelper h, ResourceLocation encounter) {
		for (BlockPos p : BlockPos.betweenClosed(h.absolutePos(new BlockPos(-6, 0, -6)), h.absolutePos(new BlockPos(14, 4, 14)))) {
			if (h.getLevel().getBlockEntity(p) instanceof AdvancedSpawnerBlockEntity be && encounter.equals(be.encounterId())) {
				return be;
			}
		}
		return null;
	}

	private static List<FactionNpc> people(GameTestHelper h) {
		return h.getLevel().getEntitiesOfClass(FactionNpc.class, EncounterGameTests.area(h.absolutePos(new BlockPos(-3, 0, -3)), h.absolutePos(new BlockPos(12, 8, 12))));
	}

	private static void marker(TemplateBuilder b, BlockPos at, MarkerKind kind, String id, String faction, int count) {
		b.block(at, NbtUtils.writeBlockState(AWStructureRegistries.BUILDING_MARKER.get().defaultBlockState().setValue(BuildingMarkerBlock.KIND, kind)),
				snbt("{id:\"ancientwarfarestructure:building_marker\",target:\"" + id + "\",faction:\"" + faction + "\",count:" + count + ",armed:1b}"));
	}
}
