package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.conquest.Conquest;
import net.shadowmage.ancientwarfare.structure.conquest.Protection;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import java.util.UUID;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.player;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.snbt;

/** What a building keeps from strangers. The numbers F13 to F16 are those of docs/plans/M2d.md. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class PropertyGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final BlockPos CORNER = new BlockPos(1, 1, 1);
	private static final BlockPos CHEST = new BlockPos(1, 1, 1);
	private static final BlockPos FLAG = new BlockPos(3, 1, 3);
	private static final BlockPos WALL = new BlockPos(5, 1, 1);

	private static CompoundTag state(Block block) {
		return NbtUtils.writeBlockState(block.defaultBlockState());
	}

	private static UUID build(GameTestHelper h, boolean flag) {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(6, 4, 6));
		b.block(BlockPos.ZERO, state(Blocks.CHEST), snbt("{id:\"minecraft:chest\",Items:[{Slot:0b,id:\"minecraft:diamond\",count:3}]}"));
		b.block(new BlockPos(4, 0, 0), state(Blocks.STONE), null);
		b.block(new BlockPos(4, 1, 0), state(Blocks.SPAWNER), null);
		if (flag) {
			b.block(new BlockPos(2, 0, 2), state(AWStructureRegistries.PROTECTION_FLAG.get()), snbt("{name:\"empire\"}"));
		}
		UUID who = UUID.randomUUID();
		BuildingPlacer.place(h.getLevel(), BuildingResolver.resolve(EncounterGameTests.building("empire"), b.build(), ReplacementContext.NONE), new Spot(h.absolutePos(CORNER), Rotation.NONE, Mirror.NONE), who);
		return who;
	}

	private static FactionNpc npc(GameTestHelper h, NpcRole role, BlockPos at) {
		FactionNpc npc = h.spawn(AncientWarfareNpc.PEOPLE.get(role).get(), at);
		npc.join("empire");
		npc.setNoAi(true);
		return npc;
	}

	private static boolean opens(GameTestHelper h, ServerPlayer player, BlockPos at) {
		return Protection.refusal(h.getLevel(), h.absolutePos(at), player) == null;
	}

	/** With everything that happens before the block hears of it. */
	private static void click(GameTestHelper h, ServerPlayer player, BlockPos at) {
		BlockPos pos = h.absolutePos(at);
		player.gameMode.useItemOn(player, h.getLevel(), net.minecraft.world.item.ItemStack.EMPTY, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), net.minecraft.core.Direction.UP, pos, false));
	}

	private static float digging(GameTestHelper h, ServerPlayer player, BlockPos at) {
		return h.getBlockState(at).getDestroyProgress(player, h.getLevel(), h.absolutePos(at));
	}

	private static <T> void with(ModConfigSpec.ConfigValue<T> setting, T value, Runnable test) {
		T before = setting.get();
		Settings.set(setting, value);
		try {
			test.run();
		}
		finally {
			Settings.set(setting, before);
		}
	}

	@GameTest(template = EMPTY)
	public static void chestsOpenOnlyUnseen(GameTestHelper h) {
		build(h, true);
		ServerPlayer player = player(h, new BlockPos(2, 1, 2));
		check(opens(h, player, CHEST), "refused though nobody is there");
		FactionNpc trader = npc(h, NpcRole.TRADER, new BlockPos(4, 1, 5));
		FactionNpc bard = npc(h, NpcRole.BARD, new BlockPos(5, 1, 5));
		check(opens(h, player, CHEST), "F13: a trader or bard minds");
		FactionNpc guard = npc(h, NpcRole.SOLDIER, new BlockPos(5, 1, 4));
		check(!opens(h, player, CHEST) && guard.hasEffect(MobEffects.GLOWING) && !trader.hasEffect(MobEffects.GLOWING) && !bard.hasEffect(MobEffects.GLOWING), "F13: a guard sees it and says nothing");
		click(h, player, CHEST);
		check(player.containerMenu == player.inventoryMenu, "the chest opened although the guard saw it");
		for (int y = 1; y <= 3; y++) {
			for (int z = 1; z <= 7; z++) {
				h.setBlock(new BlockPos(4, y, z), Blocks.STONE);
			}
		}
		check(opens(h, player, CHEST), "F13: seen through a wall");
		for (int y = 1; y <= 3; y++) {
			for (int z = 1; z <= 7; z++) {
				h.setBlock(new BlockPos(4, y, z), Blocks.AIR);
			}
		}
		check(!opens(h, player, CHEST), "guard is blind now");
		player.setGameMode(GameType.CREATIVE);
		check(opens(h, player, CHEST), "F13: creative players are bound");
		player.setGameMode(GameType.SURVIVAL);
		with(AWStructureConfig.CHEST_PROTECTION, false, () -> check(opens(h, player, CHEST), "setting has no effect"));
		guard.discard();
		click(h, player, CHEST);
		check(player.containerMenu != player.inventoryMenu, "an unseen thief finds it locked");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void withoutStealingTheBuildingMustBeTaken(GameTestHelper h) {
		build(h, true);
		ServerPlayer player = player(h, new BlockPos(2, 1, 2));
		ServerPlayer other = player(h, new BlockPos(2, 1, 3));
		with(AWStructureConfig.ALLOW_STEALING, false, () -> {
			check(!opens(h, player, CHEST), "open before the building is taken");
			EncounterGameTests.use(h, player, FLAG);
			check(opens(h, player, CHEST) && !opens(h, other, CHEST), "F15: open for the wrong ones after it was taken");
			FactionNpc guard = npc(h, NpcRole.ARCHER, new BlockPos(5, 1, 5));
			check(!opens(h, player, CHEST), "open although an archer is left");
			guard.discard();
			npc(h, NpcRole.CIVILIAN_MALE, new BlockPos(5, 1, 5));
			check(opens(h, player, CHEST), "a farmer keeps it shut");
		});
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void wallsAreSlowUntilTheBuildingIsTaken(GameTestHelper h) {
		build(h, true);
		ServerPlayer player = player(h, new BlockPos(2, 1, 2));
		ServerPlayer other = player(h, new BlockPos(2, 1, 3));
		BlockPos spawner = WALL.above();
		h.setBlock(new BlockPos(6, 1, 6), Blocks.TORCH);
		BlockPos outside = new BlockPos(8, 1, 8);
		h.setBlock(outside, Blocks.STONE);
		float usual = digging(h, player, outside);
		check(Math.abs(digging(h, player, WALL) * 100 - usual) < usual * 0.01F, "wall: " + digging(h, player, WALL) + " outside " + usual);
		float chest = digging(h, player, CHEST);
		float free = Blocks.SPAWNER.defaultBlockState().getDestroyProgress(player, h.getLevel(), h.absolutePos(outside));
		check(digging(h, player, spawner) == free && digging(h, player, new BlockPos(6, 1, 6)) >= 1.0F, "spawner or torch is slow");
		with(AWStructureConfig.BLOCK_PROTECTION, false, () -> check(Math.abs(digging(h, player, CHEST) - chest * 100) < chest, "chest was not slow"));
		EncounterGameTests.use(h, player, FLAG);
		check(digging(h, player, WALL) == usual && digging(h, other, WALL) < usual / 50, "F15: after it was taken");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void whatPlayersPutThereIsTheirs(GameTestHelper h) {
		UUID builder = build(h, true);
		ServerPlayer player = player(h, new BlockPos(2, 1, 2));
		npc(h, NpcRole.SOLDIER, new BlockPos(5, 1, 4));
		BlockPos own = new BlockPos(2, 1, 1);
		h.setBlock(own, Blocks.BARREL);
		check(opens(h, player, own) && !opens(h, player, CHEST), "F16: own barrel is watched");
		StructureRecords records = StructureRecords.of(h.getLevel());
		StructureRecords.Entry entry = records.at(h.absolutePos(CHEST));
		CompoundTag saved = records.save(new CompoundTag(), h.getLevel().registryAccess());
		check(saved.toString().contains(String.valueOf(h.absolutePos(CHEST).asLong())) && !saved.toString().contains(String.valueOf(h.absolutePos(own).asLong())), "F15: not saved");
		player.setGameMode(GameType.CREATIVE); // breaks at once
		player.gameMode.destroyBlock(h.absolutePos(CHEST));
		player.setGameMode(GameType.SURVIVAL);
		h.setBlock(CHEST, Blocks.CHEST);
		check(opens(h, player, CHEST), "F16: a new chest in the old place is watched");
		h.setBlock(CHEST, Blocks.AIR);
		h.setBlock(own, Blocks.AIR);
		BuildingPlacer.undo(h.getLevel(), builder);
		check(!records.entries().contains(entry), "F15: record stays after undo");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void buildingsWithoutAFlagAreNotSlow(GameTestHelper h) {
		build(h, false);
		ServerPlayer player = player(h, new BlockPos(2, 1, 2));
		BlockPos outside = new BlockPos(8, 1, 8);
		h.setBlock(outside, Blocks.STONE);
		check(digging(h, player, WALL) == digging(h, player, outside), "slow without a flag");
		npc(h, NpcRole.SOLDIER, new BlockPos(5, 1, 4));
		check(!opens(h, player, CHEST), "guards do not mind");
		h.succeed();
	}

	@GameTest(template = EMPTY, timeoutTicks = 100)
	public static void demonsDoNotBurn(GameTestHelper h) {
		FactionNpc demon = npc(h, NpcRole.SOLDIER, new BlockPos(3, 1, 3));
		demon.join("demon");
		FactionNpc man = npc(h, NpcRole.SOLDIER, new BlockPos(5, 1, 5));
		var fire = h.getLevel().damageSources().lava();
		float health = demon.getHealth();
		check(!demon.hurt(fire, 4.0F) && demon.getHealth() == health && man.hurt(fire, 4.0F), "fire hurts the wrong one");
		with(AWNpcConfig.FIREPROOF_DEMONS, false, () -> check(demon.hurt(fire, 4.0F), "setting has no effect"));
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void unusedSpawnersHaveTheirOwnWeight(GameTestHelper h) {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(4, 3, 4));
		b.block(BlockPos.ZERO, state(AWStructureRegistries.ADVANCED_SPAWNER.get()), snbt("{spawnerSettings:" + EncounterGameTests.settings("minecraft:zombie", 1, 1, 1, "", "") + "}"));
		BuildingPlacer.place(h.getLevel(), BuildingResolver.resolve(EncounterGameTests.building("undead"), b.build(), ReplacementContext.NONE), new Spot(h.absolutePos(CORNER), Rotation.NONE, Mirror.NONE), null);
		var box = StructureRecords.of(h.getLevel()).at(h.absolutePos(CORNER)).box;
		int one = Conquest.defence(h.getLevel(), box).resistance();
		check(one == 1, "resistance " + one);
		with(AWStructureConfig.SPAWNER_RESISTANCE, 7, () -> check(Conquest.defence(h.getLevel(), box).resistance() == 7, "setting has no effect"));
		h.succeed();
	}

	private static java.util.List<String> glance(java.util.function.Consumer<java.util.function.Consumer<net.minecraft.network.chat.Component>> of) {
		java.util.List<String> out = new java.util.ArrayList<>();
		of.accept(c -> out.add(((net.minecraft.network.chat.contents.TranslatableContents) c.getContents()).getKey().replaceFirst(".*[.]", "")));
		return out;
	}

	/** What mods that show things are told: whose a chest is until the building is taken, and numbers only to those who may use the thing. */
	@GameTest(template = EMPTY)
	public static void aGlanceTellsOnlyWhatOneMayKnow(GameTestHelper h) {
		build(h, true);
		ServerPlayer player = player(h, new BlockPos(2, 1, 2));
		ServerPlayer other = player(h, new BlockPos(2, 1, 3));
		BlockPos chest = h.absolutePos(CHEST);
		check(glance(say -> Protection.glance(h.getLevel(), chest, player, say)).equals(java.util.List.of("faction_owner")), "a guarded chest");
		check(glance(say -> Protection.glance(h.getLevel(), h.absolutePos(WALL), player, say)).isEmpty(), "a wall");
		EncounterGameTests.use(h, player, FLAG);
		check(glance(say -> Protection.glance(h.getLevel(), chest, player, say)).isEmpty() && glance(say -> Protection.glance(h.getLevel(), chest, other, say)).equals(java.util.List.of("owner")), "after it was taken");
		h.setBlock(new BlockPos(8, 1, 8), net.shadowmage.ancientwarfare.automation.warehouse.Storages.AUTO_CRAFTING.get());
		var site = (net.shadowmage.ancientwarfare.automation.site.WorkSiteBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(8, 1, 8)));
		site.begin(net.shadowmage.ancientwarfare.core.access.Owner.of(player), net.minecraft.core.Direction.SOUTH);
		check(glance(say -> site.glance(player, say)).equals(java.util.List.of("owner", "energy")) && glance(say -> site.glance(other, say)).equals(java.util.List.of("owner")), "a machine: " + glance(say -> site.glance(other, say)));
		FactionNpc npc = npc(h, NpcRole.SOLDIER, new BlockPos(7, 1, 3));
		npc.join("pirate");
		check(glance(say -> npc.glance(player, say)).equals(java.util.List.of("enemy")), "a pirate");
		npc.join("empire");
		npc.discard();
		h.succeed();
	}
}
