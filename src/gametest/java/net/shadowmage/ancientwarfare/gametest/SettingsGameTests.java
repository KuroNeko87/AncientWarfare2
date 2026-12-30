package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.structure.block.SoundBlockEntity;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;
import net.shadowmage.ancientwarfare.structure.encounter.AdvancedSpawnerBlockEntity;
import net.shadowmage.ancientwarfare.structure.encounter.Encounters;
import net.shadowmage.ancientwarfare.structure.gate.GateEntity;
import net.shadowmage.ancientwarfare.structure.gate.GateType;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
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
		check(wanted.apply(operator) && ((LootContainer) h.getBlockEntity(MID)).loot().rolls() == 3, "the operator could not change it");
		leave(operator);
		h.succeed();
	}

	@GameTest(template = WIDE)
	public static void spawnerSettingsAreCheckedAndKept(GameTestHelper h) {
		h.setBlock(MID, AWStructureRegistries.ADVANCED_SPAWNER.get());
		AdvancedSpawnerBlockEntity spawner = (AdvancedSpawnerBlockEntity) h.getBlockEntity(MID);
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
		CompoundTag loot = ((LootContainer) h.getBlockEntity(MID)).loot().tag();
		check(!loot.getBoolean("hasLoot") && loot.getInt("lootRolls") == 64 && !loot.contains("looted") && loot.getBoolean("hasMessage") && !loot.getBoolean("spawnEntity") && loot.getBoolean("splashPotion")
				&& loot.getList("effects", Tag.TAG_COMPOUND).getCompound(0).getInt("Duration") == 1, "stored as " + loot);
		check(settings(h, Kind.LOOT, "{lootRolls:1}").apply(player) && ((LootContainer) h.getBlockEntity(MID)).loot().tag().isEmpty(), "an urn with nothing set still has settings");
		h.setBlock(MID, AWStructureRegistries.SOUND_BLOCK.get());
		SoundBlockEntity sound = (SoundBlockEntity) h.getBlockEntity(MID);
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

	/** Guards and traders without a faction of their own belong to whoever has the building. */
	@GameTest(template = WIDE, timeoutTicks = 200)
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
			visitor[0].server.getPlayerList().remove(visitor[0]);
			people(h).forEach(FactionNpc::discard);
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
		return h.getLevel().getEntitiesOfClass(FactionNpc.class, new AABB(h.absolutePos(new BlockPos(-3, 0, -3)), h.absolutePos(new BlockPos(12, 8, 12))));
	}

	private static void marker(TemplateBuilder b, BlockPos at, MarkerKind kind, String id, String faction, int count) {
		b.block(at, NbtUtils.writeBlockState(AWStructureRegistries.BUILDING_MARKER.get().defaultBlockState().setValue(BuildingMarkerBlock.KIND, kind)),
				snbt("{id:\"ancientwarfarestructure:building_marker\",target:\"" + id + "\",faction:\"" + faction + "\",count:" + count + ",armed:1b}"));
	}
}
