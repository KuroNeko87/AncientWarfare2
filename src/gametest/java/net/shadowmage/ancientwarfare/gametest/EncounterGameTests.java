package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.world.InteractionResult;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.faction.Faction;
import net.shadowmage.ancientwarfare.npc.faction.Factions;
import net.shadowmage.ancientwarfare.npc.faction.Standings;
import net.shadowmage.ancientwarfare.npc.item.CoinItem;
import net.shadowmage.ancientwarfare.structure.block.DecorBlock;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties;
import net.shadowmage.ancientwarfare.structure.block.FlagBlockEntity;
import net.shadowmage.ancientwarfare.structure.block.Layout;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer.Spot;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;
import net.shadowmage.ancientwarfare.structure.encounter.AdvancedSpawnerBlockEntity;
import net.shadowmage.ancientwarfare.structure.encounter.EncounterMobs;
import net.shadowmage.ancientwarfare.structure.encounter.Encounters;
import net.shadowmage.ancientwarfare.structure.encounter.SpawnerScheduler;
import net.shadowmage.ancientwarfare.structure.entity.SeatEntity;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import net.shadowmage.ancientwarfare.structure.loot.LootContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Spawners, loot containers, claiming, and the furniture that comes in several blocks. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class EncounterGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final BlockPos MID = new BlockPos(4, 1, 4);

	static void check(boolean ok, String message) {
		if (!ok) {
			throw new net.minecraft.gametest.framework.GameTestAssertException(message);
		}
	}

	static CompoundTag snbt(String text) {
		try {
			return TagParser.parseTag(text);
		}
		catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new IllegalArgumentException(e);
		}
	}

	static AABB area(BlockPos a, BlockPos b) {
		return new AABB(a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ());
	}

	/** What the game does when somebody clicks a block, without the item's own part. */
	static InteractionResult click(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player, InteractionHand hand, BlockHitResult hit) {
		var first = state.useItemOn(player.getItemInHand(hand), level, player, hand, hit);
		return first == net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION && hand == InteractionHand.MAIN_HAND ? state.useWithoutItem(level, player, hit) : first.result();
	}

	/** An item stack as 1.20.1 saved it, brought up to date the way buildings are. */
	static CompoundTag old(String text) {
		CompoundTag tag = snbt(text);
		var fixer = net.minecraft.util.datafix.DataFixers.getDataFixer();
		java.util.function.UnaryOperator<CompoundTag> item = t -> (CompoundTag) fixer.update(net.minecraft.util.datafix.fixes.References.ITEM_STACK, new com.mojang.serialization.Dynamic<net.minecraft.nbt.Tag>(net.minecraft.nbt.NbtOps.INSTANCE, t), 3465,
				net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion()).getValue();
		CompoundTag now = item.apply(tag);
		net.shadowmage.ancientwarfare.structure.legacy.OldItems.settle(now, item);
		return now;
	}

	/** Everything around moves, also beyond the test's own chunks. Tests do not wait for real time, so on a slow computer a creature could stand still through one. */
	static void wake(GameTestHelper h, BlockPos middle, int range) {
		ServerLevel level = h.getLevel();
		List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(middle.offset(-range, 0, -range)), new ChunkPos(middle.offset(range, 0, range))).toList();
		chunks.forEach(c -> level.setChunkForced(c.x, c.z, true));
		long end = System.nanoTime() + 20_000_000_000L;
		while (System.nanoTime() < end && !chunks.stream().allMatch(c -> level.isPositionEntityTicking(c.getWorldPosition()))) {
			if (!level.getChunkSource().pollTask()) {
				java.util.concurrent.locks.LockSupport.parkNanos(100_000L);
			}
		}
	}

	/** A real player in survival mode, standing in the test area. */
	static ServerPlayer player(GameTestHelper h, BlockPos at) {
		GameProfile profile = new GameProfile(UUID.randomUUID(), "t" + h.getLevel().random.nextInt(1_000_000));
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
		ServerPlayer player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
		h.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		player.setInvulnerable(true);
		player.getInventory().clearContent(); // other mods welcome players with books
		BlockPos p = h.absolutePos(at);
		wake(h, p, 16);
		player.teleportTo(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D);
		h.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener() { // or spawners of later tests would see them
			@Override
			public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo test) {}

			@Override
			public void testPassed(net.minecraft.gametest.framework.GameTestInfo test, net.minecraft.gametest.framework.GameTestRunner runner) {
				leave(player);
			}

			@Override
			public void testFailed(net.minecraft.gametest.framework.GameTestInfo test, net.minecraft.gametest.framework.GameTestRunner runner) {
				leave(player);
			}

			@Override
			public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo old, net.minecraft.gametest.framework.GameTestInfo test, net.minecraft.gametest.framework.GameTestRunner runner) {}
		});
		return player;
	}

	private static String why(GameTestHelper h, ServerPlayer player, BlockPos at) {
		return " [player " + player.isAlive() + " " + player.gameMode.getGameModeForPlayer() + " at " + h.relativePos(player.blockPosition()).toShortString() + " in level " + h.getLevel().players().contains(player)
				+ ", block " + h.getBlockState(at) + (h.getLevel().getBlockEntity(h.absolutePos(at)) instanceof AdvancedSpawnerBlockEntity be ? " left " + be.remaining() + " data " + be.saveWithoutMetadata(h.getLevel().registryAccess()) : "") + ", ticking "
				+ h.getLevel().isPositionEntityTicking(h.absolutePos(at)) + ", near "
				+ h.getLevel().getEntitiesOfClass(LivingEntity.class, new AABB(h.absolutePos(at)).inflate(6)).stream().map(e -> e.getType().toShortString() + " " + e.getPersistentData()).toList() + "]";
	}

	private static void leave(ServerPlayer player) {
		if (player.server.getPlayerList().getPlayer(player.getUUID()) == player) {
			player.server.getPlayerList().remove(player);
		}
	}

	static String settings(String entity, int min, int max, int total, String more, String custom) {
		return "{playerRange:4,minDelay:10,maxDelay:10,spawnDelay:10,transparent:1b" + more + ",spawnGroups:[{groupWeight:1,settingsList:[{entityId:\"" + entity + "\",minToSpawn:" + min
				+ ",maxToSpawn:" + max + ",remainingSpawnCount:" + total + ",customTag:{" + custom + "}}]}]}";
	}

	private static AdvancedSpawnerBlockEntity spawner(GameTestHelper h, BlockPos at, String settings) {
		h.setBlock(at, AWStructureRegistries.ADVANCED_SPAWNER.get());
		AdvancedSpawnerBlockEntity be = (AdvancedSpawnerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
		be.configure(null, snbt(settings));
		return be;
	}

	private static AdvancedSpawnerBlockEntity encounter(GameTestHelper h, BlockPos at, String id) {
		h.setBlock(at, AWStructureRegistries.ADVANCED_SPAWNER.get());
		AdvancedSpawnerBlockEntity be = (AdvancedSpawnerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
		be.configure(ResourceLocation.parse(id), new CompoundTag());
		return be;
	}

	private static <T extends LivingEntity> List<T> mobs(GameTestHelper h, Class<T> type) {
		return h.getLevel().getEntitiesOfClass(type, area(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(8, 8, 8))).inflate(3), e -> e.getPersistentData().contains(EncounterMobs.TAG)
				&& (EncounterMobs.mark(e).get("spawner") == null || area(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(10, 9, 10))).inflate(1).contains(NbtUtils.readBlockPos(EncounterMobs.mark(e), "spawner").orElseThrow().getCenter())));
	}

	private static int items(GameTestHelper h, net.minecraft.world.item.Item item) {
		return h.getLevel().getEntitiesOfClass(ItemEntity.class, area(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(8, 8, 8))).inflate(3)).stream()
				.map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	@GameTest(batch = "nobodyNear", template = EMPTY, timeoutTicks = 200)
	public static void oldGuardWaitsForAPlayerAndComesOnce(GameTestHelper h) {
		spawner(h, MID, settings("minecraft:zombie", 1, 1, 1, "", "CustomName:'{\"text\":\"Bob\"}',HandItems:[{id:\"minecraft:stone_axe\",count:1},{}],UUID:[I;1,2,3,4]"));
		List<String> passing = new java.util.ArrayList<>();
		h.onEachTick(() -> h.getLevel().players().stream().filter(p -> h.getTick() < 40 && p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(MID))) < 100).forEach(p -> passing.add(h.getTick() + ": " + p.getGameProfile().getName() + " " + h.relativePos(p.blockPosition()).toShortString())));
		h.runAfterDelay(40, () -> {
			check(mobs(h, Mob.class).isEmpty(), "spawned without a player: " + passing + mobs(h, Mob.class) + h.getLevel().players().stream().map(p -> h.relativePos(p.blockPosition()).toShortString()).toList());
			h.assertBlockPresent(AWStructureRegistries.ADVANCED_SPAWNER.get(), MID);
			ServerPlayer player = player(h, MID.offset(2, 0, 0));
			Mob[] came = new Mob[1]; // soldiers of a neighbouring test may shoot at a zombie; they shall not have this one
			for (int i = 1; i < 60; i++) {
				h.runAfterDelay(i, () -> {
					if (came[0] == null && !mobs(h, Mob.class).isEmpty()) {
						came[0] = mobs(h, Mob.class).get(0);
						came[0].setInvulnerable(true);
					}
				});
			}
			h.runAfterDelay(60, () -> {
				List<Mob> mobs = mobs(h, Mob.class);
				leave(player);
				check(mobs.size() == 1, "expected one guard, got " + mobs.size() + ", came: " + came[0] + (came[0] == null ? "" : " " + came[0].getRemovalReason()) + why(h, player, MID));
				Mob mob = mobs.get(0);
				check(mob.getCustomName() != null && mob.getCustomName().getString().equals("Bob") && mob.getMainHandItem().is(Items.STONE_AXE), "recorded name or weapon missing");
				check(!mob.getUUID().equals(new UUID(0x100000002L, 0x300000004L)), "recorded UUID used again");
				h.assertBlockPresent(Blocks.AIR, MID);
				mob.discard();
				h.succeed();
			});
		});
	}

	@GameTest(batch = "nobodyNear", template = EMPTY, timeoutTicks = 200)
	public static void creativePlayersWakeNothing(GameTestHelper h) {
		spawner(h, MID, settings("minecraft:zombie", 1, 1, 1, "", ""));
		ServerPlayer player = player(h, MID.offset(2, 0, 0));
		player.setGameMode(GameType.CREATIVE);
		h.runAfterDelay(50, () -> {
			leave(player);
			check(mobs(h, Mob.class).isEmpty(), "spawned for a creative player");
			h.succeed();
		});
	}

	@GameTest(template = EMPTY, timeoutTicks = 100)
	public static void despawnedGuardTakesUpItsPostAgain(GameTestHelper h) {
		spawner(h, MID, settings("minecraft:zombie", 1, 1, 1, "", ""));
		ServerPlayer player = player(h, MID.offset(2, 0, 0));
		h.runAfterDelay(40, () -> {
			leave(player);
			List<Mob> mobs = mobs(h, Mob.class);
			check(mobs.size() == 1, "no guard: " + mobs.size() + why(h, player, MID));
			mobs.get(0).setNoActionTime(700);
			mobs.get(0).discard();
			h.runAfterDelay(3, () -> {
				h.assertBlockPresent(AWStructureRegistries.ADVANCED_SPAWNER.get(), MID);
				AdvancedSpawnerBlockEntity back = (AdvancedSpawnerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(MID));
				check(back.encounter() != null && back.encounter().single(), "settings lost");
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY, timeoutTicks = 100)
	public static void killedGuardStaysDead(GameTestHelper h) {
		spawner(h, MID, settings("minecraft:zombie", 1, 1, 1, "", ""));
		ServerPlayer player = player(h, MID.offset(2, 0, 0));
		h.runAfterDelay(40, () -> {
			leave(player);
			mobs(h, Mob.class).forEach(LivingEntity::kill);
			h.runAfterDelay(30, () -> {
				h.assertBlockPresent(Blocks.AIR, MID);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY, timeoutTicks = 100)
	public static void creatureThatDoesNotExistYetIsNotUsedUp(GameTestHelper h) {
		AdvancedSpawnerBlockEntity be = spawner(h, MID, settings("ancientwarfarenpc:faction.not_ported", 1, 1, 1, "", "factionName:\"undead\""));
		ServerPlayer player = player(h, MID.offset(2, 0, 0));
		h.runAfterDelay(40, () -> {
			leave(player);
			h.assertBlockPresent(AWStructureRegistries.ADVANCED_SPAWNER.get(), MID);
			check(be.remaining() == 1, "count went down to " + be.remaining());
			check(be.saveWithoutMetadata(h.getLevel().registryAccess()).getCompound("spawnerSettings").toString().contains("not_ported"), "settings changed");
			h.succeed();
		});
	}

	@GameTest(template = EMPTY, timeoutTicks = 100)
	public static void budgetEquipmentAndAliveLimit(GameTestHelper h) {
		AdvancedSpawnerBlockEntity be = encounter(h, MID, "awtest:patrol");
		ServerPlayer player = player(h, MID.offset(2, 0, 0));
		h.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		int first = be.activate(h.getLevel(), h.getLevel().getGameTime());
		List<Mob> mobs = mobs(h, Mob.class);
		int cost = mobs.stream().mapToInt(m -> m.getType() == EntityType.SKELETON ? 3 : 1).sum();
		check(first == mobs.size() && cost == 6, "spent " + cost + " of 6 on " + first);
		for (Mob m : mobs) {
			if (m.getType() == EntityType.ZOMBIE) {
				check(m.getMainHandItem().is(Items.IRON_SWORD) && m.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.IRON_HELMET), "no equipment");
			} else {
				check(m.getMaxHealth() == 40.0F && m.getHealth() == 40.0F && m.getCustomName().getString().equals("Captain"), "captain is not strengthened");
			}
		}
		for (int i = 1; i < 6; i++) {
			be.activate(h.getLevel(), h.getLevel().getGameTime() + i * 100);
		}
		check(mobs(h, Mob.class).size() <= 8, "limit of living creatures passed: " + mobs(h, Mob.class).size());
		CompoundTag saved = be.saveWithoutMetadata(h.getLevel().registryAccess());
		AdvancedSpawnerBlockEntity copy = new AdvancedSpawnerBlockEntity(be.getBlockPos(), be.getBlockState());
		copy.loadWithComponents(saved, h.getLevel().registryAccess());
		check(copy.saveWithoutMetadata(h.getLevel().registryAccess()).equals(saved), "state changes when saved and loaded");
		leave(player);
		mobs(h, Mob.class).forEach(EncounterMobs::remove);
		h.succeed();
	}

	@GameTest(template = EMPTY, timeoutTicks = 200)
	public static void bossComesOnceAndAgainAfterItsRest(GameTestHelper h) {
		AdvancedSpawnerBlockEntity be = encounter(h, MID, "awtest:boss");
		ServerPlayer player = player(h, MID.offset(2, 0, 0));
		ServerPlayer second = player(h, MID.offset(-2, 0, 0));
		h.runAfterDelay(30, () -> {
			List<Mob> mobs = mobs(h, Mob.class);
			check(mobs.size() == 1 && mobs.get(0).isPersistenceRequired(), "expected one lasting boss, got " + mobs.size() + why(h, player, MID));
			h.assertBlockPresent(AWStructureRegistries.ADVANCED_SPAWNER.get(), MID);
			mobs.forEach(EncounterMobs::remove);
			h.runAfterDelay(45, () -> {
				int n = mobs(h, Mob.class).size();
				leave(player);
				leave(second);
				mobs(h, Mob.class).forEach(EncounterMobs::remove);
				check(n == 1, "boss did not return after its cooldown: " + n);
				check(be.encounterId() != null, "encounter id lost");
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY, timeoutTicks = 100)
	public static void workIsSpreadOverTicks(GameTestHelper h) {
		for (BlockPos p : BlockPos.betweenClosed(0, 1, 0, 7, 3, 7)) {
			spawner(h, p.immutable(), settings("minecraft:bat", 1, 1, 1, ",spawnRange:0", ""));
		}
		ServerPlayer player = player(h, new BlockPos(3, 5, 3));
		int[] most = new int[1];
		int[] before = {mobs(h, Mob.class).size()};
		for (int i = 1; i <= 40; i++) {
			h.runAfterDelay(i, () -> {
				int now = mobs(h, Mob.class).size();
				most[0] = Math.max(most[0], now - before[0]);
				before[0] = now;
			});
		}
		h.runAfterDelay(50, () -> {
			leave(player);
			int n = mobs(h, Mob.class).size();
			mobs(h, Mob.class).forEach(EncounterMobs::remove);
			check(n > 100, "only " + n + " of the spawners in reach worked");
			check(most[0] <= 24, most[0] + " creatures in one tick");
			h.succeed();
		});
	}

	@GameTest(template = EMPTY)
	public static void badEncountersAreRejectedWithAReason(GameTestHelper h) {
		List<String> errors = new ArrayList<>();
		for (String bad : List.of("{\"pools\":[]}", "{\"pools\":[{\"entries\":[{\"entity\":\"a b\"}]}]}", "{\"pools\":[{\"entries\":[{\"entity\":\"minecraft:pig\",\"rank\":\"king\"}]}]}",
				"{\"pools\":[{\"entries\":[{\"entity\":\"minecraft:pig\"}]}],\"timeing\":{}}")) {
			int n = errors.size();
			Encounters.parse(Map.of(ResourceLocation.parse("awtest:bad"), JsonParser.parseString(bad)), ICondition.IContext.EMPTY, errors);
			check(errors.size() == n + 1, "accepted: " + bad);
		}
		check(errors.get(2).contains("king") && errors.get(3).contains("timeing"), "reason not given: " + errors);
		h.succeed();
	}

	// ---- loot

	static void use(GameTestHelper h, ServerPlayer player, BlockPos at) {
		BlockPos pos = h.absolutePos(at);
		EncounterGameTests.click(h.getLevel().getBlockState(pos), h.getLevel(), player, InteractionHand.MAIN_HAND, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
	}

	private static int inMenu(ServerPlayer player, net.minecraft.world.item.Item item) {
		return player.containerMenu instanceof ChestMenu menu ? menu.getContainer().countItem(item) : -1;
	}

	private static void loot(GameTestHelper h, BlockPos at, Block block, String loot) {
		h.setBlock(at, block);
		((LootContainer) h.getLevel().getBlockEntity(h.absolutePos(at))).loot().set(snbt(loot));
	}

	@GameTest(template = EMPTY)
	public static void sharedChestFillsOnce(GameTestHelper h) {
		AWStructureConfig.PerPlayer before = AWStructureConfig.LOOT_PER_PLAYER.get();
		Settings.set(AWStructureConfig.LOOT_PER_PLAYER, AWStructureConfig.PerPlayer.NEVER);
		try {
			sharedChest(h);
		}
		finally {
			Settings.set(AWStructureConfig.LOOT_PER_PLAYER, before);
		}
		h.succeed();
	}

	private static void sharedChest(GameTestHelper h) {
		loot(h, MID, AWStructureRegistries.ADVANCED_LOOT_CHEST.get(), "{hasLoot:1b,lootTableName:\"awtest:diamond\",lootRolls:5}");
		ServerPlayer a = player(h, MID.offset(1, 0, 0));
		ServerPlayer b = player(h, MID.offset(-1, 0, 0));
		use(h, a, MID);
		check(inMenu(a, Items.DIAMOND) == 5, "expected 5 diamonds, got " + inMenu(a, Items.DIAMOND));
		((ChestMenu) a.containerMenu).getContainer().clearContent();
		a.closeContainer();
		CompoundTag saved = h.getLevel().getBlockEntity(h.absolutePos(MID)).saveWithoutMetadata(h.getLevel().registryAccess());
		h.getLevel().getBlockEntity(h.absolutePos(MID)).loadWithComponents(saved, h.getLevel().registryAccess());
		use(h, b, MID);
		check(inMenu(b, Items.DIAMOND) == 0, "loot came twice");
		leave(a);
		leave(b);
		h.destroyBlock(MID);
		check(items(h, Items.DIAMOND) == 0, "breaking the empty chest gave loot");
	}

	@GameTest(template = EMPTY)
	public static void personalLootIsPerPlayerAndSurvivesSaving(GameTestHelper h) {
		loot(h, MID, AWStructureRegistries.LOOT_BASKET.get(), "{plan:\"awtest:hoard\"}");
		ServerPlayer a = player(h, MID.offset(1, 0, 0));
		ServerPlayer b = player(h, MID.offset(-1, 0, 0));
		use(h, a, MID);
		check(inMenu(a, Items.DIAMOND) == 2, "first player got " + inMenu(a, Items.DIAMOND));
		for (int i = 0; i < 27; i++) {
			if (((ChestMenu) a.containerMenu).getContainer().getItem(i).is(Items.DIAMOND)) {
				((ChestMenu) a.containerMenu).getContainer().removeItem(i, 1);
				break;
			}
		}
		a.closeContainer();
		h.getLevel().getBlockEntity(h.absolutePos(MID)).loadWithComponents(h.getLevel().getBlockEntity(h.absolutePos(MID)).saveWithoutMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
		use(h, b, MID);
		check(inMenu(b, Items.DIAMOND) == 2, "second player got " + inMenu(b, Items.DIAMOND));
		use(h, a, MID);
		check(inMenu(a, Items.DIAMOND) == 1, "first player finds " + inMenu(a, Items.DIAMOND) + " instead of the one left behind");
		leave(a);
		leave(b);
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void trappedChestStaysShutOnce(GameTestHelper h) {
		loot(h, MID, AWStructureRegistries.ADVANCED_LOOT_CHEST.get(),
				"{hasLoot:1b,lootTableName:\"awtest:diamond\",lootRolls:1,spawnEntity:1b,entity:\"minecraft:silverfish\",splashPotion:1b,effects:[{RegistryName:\"minecraft:poison\",Amplifier:0b,Duration:100}]}");
		ServerPlayer a = player(h, MID.offset(1, 0, 0));
		use(h, a, MID);
		check(!(a.containerMenu instanceof ChestMenu), "opened although a trap went off");
		check(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Silverfish.class, new AABB(h.absolutePos(MID)).inflate(3)).size() == 1, "nothing jumped out");
		check(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.projectile.ThrownPotion.class, new AABB(h.absolutePos(MID)).inflate(3)).size() == 1, "no potion");
		use(h, a, MID);
		check(inMenu(a, Items.DIAMOND) == 1, "loot missing after the trap");
		leave(a);
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void urnGivesLootWhenBrokenButNotWhenUndone(GameTestHelper h) {
		loot(h, MID, AWStructureRegistries.URN.get(), "{hasLoot:1b,lootTableName:\"awtest:diamond\",lootRolls:3}");
		h.destroyBlock(MID);
		check(items(h, Items.DIAMOND) == 3, "urn gave " + items(h, Items.DIAMOND));
		h.killAllEntities();
		TemplateBuilder b = new TemplateBuilder(new Vec3i(1, 1, 1));
		b.block(BlockPos.ZERO, NbtUtils.writeBlockState(AWStructureRegistries.URN.get().defaultBlockState()), snbt("{lootSettings:{hasLoot:1b,lootTableName:\"awtest:diamond\",lootRolls:3}}"));
		UUID who = UUID.randomUUID();
		BuildingPlacer.place(h.getLevel(), BuildingResolver.resolve(building(""), b.build(), ReplacementContext.NONE), new Spot(h.absolutePos(MID), Rotation.NONE, Mirror.NONE), who);
		h.assertBlockPresent(AWStructureRegistries.URN.get(), MID);
		BuildingPlacer.undo(h.getLevel(), who);
		h.assertBlockPresent(Blocks.AIR, MID);
		check(items(h, Items.DIAMOND) == 0, "undo spilled loot");
		h.succeed();
	}

	static BuildingDefinition building(String faction) {
		return BuildingDefinition.fromJson(ResourceLocation.parse("awtest:test"), JsonParser.parseString("{\"entrance\":{\"pos\":[0,0,0],\"facing\":\"south\"},\"faction\":\"" + faction + "\"}").getAsJsonObject());
	}

	/** Every recorded loot table loads and can be rolled, even with none of the old mods present. */
	@GameTest(template = EMPTY)
	public static void allOldLootTablesWork(GameTestHelper h) {
		var data = h.getLevel().getServer().reloadableRegistries();
		int tables = 0;
		int coins = 0;
		for (ResourceLocation id : data.getKeys(Registries.LOOT_TABLE)) {
			if (id.getNamespace().equals("ancientwarfare") && id.getPath().startsWith("chests/")) {
				tables++;
				for (int i = 0; i < 5; i++) {
					for (ItemStack s : data.getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id)).getRandomItems(new LootParams.Builder(h.getLevel()).withParameter(LootContextParams.ORIGIN, h.absolutePos(MID).getCenter()).create(LootContextParamSets.CHEST))) {
						coins += CoinItem.is(s, CoinItem.Metal.GOLD) ? 1 : 0;
						// the bottles of Rustic have a plain potion as their fallback, see BUG-N0-05
						check(!s.is(Items.POTION) || s.has(DataComponents.CUSTOM_DATA) || s.has(DataComponents.POTION_CONTENTS) && !s.get(DataComponents.POTION_CONTENTS).equals(PotionContents.EMPTY), "a potion of nothing in " + id);
						check(!s.is(Items.ENCHANTED_BOOK) || !s.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty(), "a blank enchanted book in " + id);
						if (!s.isEmpty()) {
							s.save(h.getLevel().registryAccess(), new CompoundTag());
						}
					}
				}
			}
		}
		check(tables >= 165, "only " + tables + " tables");
		check(coins > 0, "no gold coins in any table");
		h.succeed();
	}

	// ---- blocks made of several parts

	@GameTest(template = EMPTY)
	public static void largeFurnitureSurvivesEveryTurnAndMirror(GameTestHelper h) {
		BlockPos at = h.absolutePos(MID);
		int checked = 0;
		for (Block block : BuiltInRegistries.BLOCK) {
			if (!(block instanceof DecorBlock decor) || decor.layout() == Layout.SINGLE) {
				continue;
			}
			List<BlockState> mains = block.getStateDefinition().getPossibleStates().stream().filter(s -> decor.layout().isMain(s) && !decor.layout().parts(s).isEmpty()
					&& (!s.hasProperty(DecorProperties.UPRIGHT) || s.getValue(DecorProperties.UPRIGHT) || s.getValue(DecorProperties.COFFIN_DIRECTION).angle() % 90 == 0)).toList(); // lying coffins never point sideways
			for (BlockState main : mains) {
				if (mains.size() > 100 && h.getLevel().random.nextInt(4) != 0) {
					continue; // a sample is enough
				}
				for (Rotation rotation : Rotation.values()) {
					for (Mirror mirror : Mirror.values()) {
						Map<BlockPos, BlockState> placed = new java.util.HashMap<>();
						placed.put(BlockPos.ZERO, main.mirror(mirror).rotate(rotation));
						decor.layout().parts(main).forEach((o, s) -> placed.put(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(o, mirror, rotation, BlockPos.ZERO),
								s.mirror(mirror).rotate(rotation)));
						List<Map.Entry<BlockPos, BlockState>> first = placed.entrySet().stream().filter(e -> decor.layout().isMain(e.getValue()) && decor.layout().parts(e.getValue()).size() == placed.size() - 1
								&& decor.layout().parts(e.getValue()).entrySet().stream().allMatch(p -> p.getValue().equals(placed.get(e.getKey().offset(p.getKey()))))).toList();
						check(first.size() == 1, block + " falls apart with " + rotation + " " + mirror + ": " + main);
						checked++;
					}
				}
			}
			BlockState main = mains.get(0);
			h.getLevel().setBlock(at, main, 2);
			decor.layout().parts(main).forEach((o, s) -> h.getLevel().setBlock(at.offset(o), s, 2));
			BlockPos last = decor.layout().parts(main).keySet().stream().reduce((x, y) -> y).orElseThrow();
			h.getLevel().destroyBlock(at.offset(last), false);
			check(h.getLevel().getBlockState(at).isAir() && decor.layout().parts(main).keySet().stream().allMatch(o -> h.getLevel().getBlockState(at.offset(o)).isAir()), "breaking one part of " + block + " left others");
		}
		check(checked > 100, "only " + checked + " checked");
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void nobodyClimbsOutOfACoffinThatIsTakenBack(GameTestHelper h) {
		DecorBlock coffin = (DecorBlock) AWStructureRegistries.STONE_COFFIN.get();
		BlockState main = coffin.defaultBlockState();
		TemplateBuilder b = new TemplateBuilder(new Vec3i(4, 1, 5));
		BlockPos start = new BlockPos(1, 0, 3);
		b.block(start, NbtUtils.writeBlockState(main), snbt("{lootSettings:{hasLoot:1b,lootTableName:\"awtest:diamond\",lootRolls:2,spawnEntity:1b,entity:\"minecraft:husk\"}}"));
		coffin.layout().parts(main).forEach((o, s) -> b.block(start.offset(o), NbtUtils.writeBlockState(s), null));
		UUID who = UUID.randomUUID();
		BuildingPlacer.place(h.getLevel(), BuildingResolver.resolve(building(""), b.build(), ReplacementContext.NONE), new Spot(h.absolutePos(new BlockPos(3, 1, 5)), Rotation.NONE, Mirror.NONE), who);
		check(BuildingPlacer.undo(h.getLevel(), who)[0] > 1, "no coffin was placed");
		h.assertEntityNotPresent(EntityType.HUSK);
		check(items(h, Items.DIAMOND) == 0, "treasure lies around");
		h.succeed();
	}

	@GameTest(template = EMPTY, timeoutTicks = 150)
	public static void mirroredCoffinStillGivesItsLoot(GameTestHelper h) {
		DecorBlock coffin = (DecorBlock) AWStructureRegistries.STONE_COFFIN.get();
		BlockState main = coffin.defaultBlockState();
		TemplateBuilder b = new TemplateBuilder(new Vec3i(2, 1, 4));
		BlockPos start = new BlockPos(1, 0, 3);
		b.block(start, NbtUtils.writeBlockState(main), snbt("{lootSettings:{hasLoot:1b,lootTableName:\"awtest:diamond\",lootRolls:2}}"));
		coffin.layout().parts(main).forEach((o, s) -> b.block(start.offset(o), NbtUtils.writeBlockState(s), null));
		BlockPos at = h.absolutePos(new BlockPos(3, 1, 2));
		var resolved = BuildingResolver.resolve(building(""), b.build(), ReplacementContext.NONE);
		Spot spot = new Spot(at, Rotation.NONE, Mirror.FRONT_BACK);
		BuildingPlacer.place(h.getLevel(), resolved, spot, null);
		ServerPlayer player = player(h, new BlockPos(6, 1, 6));
		EncounterGameTests.click(h.getLevel().getBlockState(at), h.getLevel(), player, InteractionHand.MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.UP, at, false));
		h.runAfterDelay(20, () -> check(items(h, Items.DIAMOND) == 0, "loot before the lid is open"));
		h.runAfterDelay(80, () -> {
			leave(player);
			check(items(h, Items.DIAMOND) == 2, "coffin gave " + items(h, Items.DIAMOND));
			h.killAllEntities();
			h.succeed();
		});
	}

	@GameTest(template = EMPTY, timeoutTicks = 60)
	public static void sittingDownAndGettingUp(GameTestHelper h) {
		BlockState chair = AWStructureRegistries.CHAIR.get().defaultBlockState().setValue(DecorProperties.WOOD, DecorProperties.Wood.BIRCH);
		h.setBlock(MID, chair);
		h.setBlock(MID.above(), chair.setValue(DecorProperties.VISIBLE, false));
		ServerPlayer player = player(h, MID.offset(1, 0, 0));
		use(h, player, MID.above());
		check(player.getVehicle() instanceof SeatEntity, "not sitting");
		h.runAfterDelay(10, () -> {
			check(player.getVehicle() != null, "thrown off");
			player.stopRiding();
			h.runAfterDelay(5, () -> {
				leave(player);
				check(SeatEntity.free(h.getLevel(), h.absolutePos(MID)), "seat stays behind");
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY)
	public static void tablesShareLegsAfterPlacement(GameTestHelper h) {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(2, 1, 1));
		CompoundTag table = NbtUtils.writeBlockState(AWStructureRegistries.TABLE.get().defaultBlockState());
		b.block(BlockPos.ZERO, table, null);
		b.block(new BlockPos(1, 0, 0), table, null);
		BuildingPlacer.place(h.getLevel(), BuildingResolver.resolve(building(""), b.build(), ReplacementContext.NONE), new Spot(h.absolutePos(MID), Rotation.NONE, Mirror.NONE), null);
		BlockState west = h.getBlockState(MID);
		check(west.getValue(DecorProperties.LEG_NORTHWEST) && !west.getValue(DecorProperties.LEG_NORTHEAST), "legs wrong: " + west);
		h.succeed();
	}

	// ---- people

	private static FactionNpc npc(GameTestHelper h, NpcRole role, String faction, BlockPos at) {
		FactionNpc npc = AncientWarfareNpc.PEOPLE.get(role).get().create(h.getLevel());
		BlockPos p = h.absolutePos(at);
		npc.moveTo(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, 0.0F, 0.0F);
		npc.join(faction);
		h.getLevel().addFreshEntity(npc);
		return npc;
	}

	@GameTest(template = EMPTY)
	public static void factionsLoadWithAllTheirPeople(GameTestHelper h) {
		check(Factions.all().size() == 44, "factions: " + Factions.all().size());
		for (Faction faction : Factions.all().values()) {
			check(Factions.all().keySet().containsAll(faction.enemies()), faction.name() + " has enemies that do not exist: " + faction.enemies());
			faction.people().forEach((role, t) -> {
				t.equipment().values().forEach(i -> check(BuiltInRegistries.ITEM.containsKey(i), faction.name() + " " + role + " carries " + i));
				check(t.lootTable() == null || t.lootTable().getPath().equals("empty") || h.getLevel().getServer().reloadableRegistries().getKeys(Registries.LOOT_TABLE).contains(t.lootTable()), "no loot table " + t.lootTable());
				check(BuiltInRegistries.ENTITY_TYPE.containsKey(t.mount()), "no mount " + t.mount());
			});
		}
		h.succeed();
	}

	@GameTest(template = EMPTY, timeoutTicks = 100)
	public static void recordedSoldierComesOutOfItsSpawner(GameTestHelper h) {
		AdvancedSpawnerBlockEntity be = spawner(h, MID, settings("ancientwarfarenpc:faction.soldier.elite", 1, 1, 1, "",
				"factionName:\"undead\",hasCustomEquipment:1b,HandItems:[{id:\"minecraft:diamond_axe\",count:1},{}],ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",count:1}],skinSettings:{skinTypeSelected:\"npc_type\",npcTypeName:\"undead.leader\"}"));
		ServerPlayer player = player(h, MID.offset(3, 0, 0));
		h.runAfterDelay(40, () -> {
			leave(player);
			List<FactionNpc> npcs = mobs(h, FactionNpc.class);
			check(npcs.size() == 1, "came: " + npcs.size() + why(h, player, MID));
			FactionNpc npc = npcs.get(0);
			check(npc.faction().equals("undead") && npc.getMainHandItem().is(Items.DIAMOND_AXE) && npc.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.IRON_HELMET), "wrong faction or gear");
			check(npc.getMaxHealth() == npc.traits().health() && npc.isInvertedHealAndHarm() && !npc.canBeAffected(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 20)), "not made to its faction's measure: " + npc.getMaxHealth());
			check(npc.skin().getString("npcTypeName").equals("undead.leader"), "skin lost");
			CompoundTag saved = npc.saveWithoutId(new CompoundTag());
			FactionNpc copy = AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER_ELITE).get().create(h.getLevel());
			copy.load(saved);
			CompoundTag again = copy.saveWithoutId(new CompoundTag());
			List<String> changed = saved.getAllKeys().stream().filter(k -> !k.equals("attributes") && !k.equals("Rotation") && !saved.get(k).equals(again.get(k))).toList();
			check(changed.isEmpty(), "changes when saved and loaded: " + changed + (changed.isEmpty() ? "" : " " + saved.get(changed.get(0)) + " / " + again.get(changed.get(0))));
			npc.discard();
			h.succeed();
		});
	}

	@GameTest(batch = "enemiesFightAndFriendsDoNot", template = EMPTY, timeoutTicks = 300)
	public static void enemiesFightAndFriendsDoNot(GameTestHelper h) {
		FactionNpc a = npc(h, NpcRole.SOLDIER, "empire", new BlockPos(2, 1, 2));
		FactionNpc friend = npc(h, NpcRole.SOLDIER, "empire", new BlockPos(2, 1, 7));
		FactionNpc b = npc(h, NpcRole.SOLDIER, "undead", new BlockPos(7, 1, 4));
		check(a.isEnemy(b) && !a.isEnemy(friend) && !a.canAttack(friend), "sides wrong");
		h.succeedWhen(() -> {
			check(a.getHealth() + friend.getHealth() < a.getMaxHealth() + friend.getMaxHealth() || b.getHealth() < b.getMaxHealth(), "nobody was hurt");
			check(a.getTarget() != friend && friend.getTarget() != a, "comrades attack each other");
			List.of(a, friend, b).forEach(net.minecraft.world.entity.Entity::discard);
		});
	}

	@GameTest(batch = "archerShootsAndPriestHeals", template = EMPTY, timeoutTicks = 300)
	public static void archerShootsAndPriestHeals(GameTestHelper h) {
		FactionNpc archer = npc(h, NpcRole.ARCHER_ELITE, "elf", new BlockPos(1, 1, 1));
		FactionNpc priest = npc(h, NpcRole.PRIEST, "elf", new BlockPos(1, 1, 4));
		FactionNpc hurt = npc(h, NpcRole.CIVILIAN_MALE, "elf", new BlockPos(1, 1, 7));
		hurt.setHealth(2.0F);
		Mob dummy = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(8, 1, 1));
		h.onEachTick(() -> {
			if (hurt.isDeadOrDying()) {
				h.fail("civilian died of " + hurt.getLastDamageSource() + " by " + (hurt.getLastDamageSource() == null ? null : hurt.getLastDamageSource().getDirectEntity()) + " health " + hurt.getHealth());
			}
		});
		dummy.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		h.succeedWhen(() -> {
			check(dummy.getHealth() < dummy.getMaxHealth() || !dummy.isAlive(), "zombie not hit");
			check(hurt.getHealth() > 2.0F, "civilian not healed: " + (hurt.getLastDamageSource() == null ? "" : hurt.getLastDamageSource() + " by " + hurt.getLastDamageSource().getEntity() + " ") + hurt.getCombatTracker().getDeathMessage().getString() + hurt + " " + priest + " " + priest.goalSelector.getAvailableGoals().stream().filter(net.minecraft.world.entity.ai.goal.WrappedGoal::isRunning).map(g -> g.getGoal().getClass().getSimpleName()).toList() + " at " + priest.distanceTo(hurt));
			List.of(archer, priest, hurt, dummy).forEach(net.minecraft.world.entity.Entity::discard);
		});
	}

	/** A registered sound without a recording plays nothing, and the game only warns while it starts. */
	@GameTest(template = EMPTY)
	public static void everySoundHasARecording(GameTestHelper h) {
		var sounds = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT;
		for (String mod : List.of("ancientwarfarenpc", "ancientwarfarestructure")) {
			java.nio.file.Path file = net.neoforged.fml.ModList.get().getModFileById(mod).getFile().findResource("assets", mod, "sounds.json");
			try (java.io.Reader in = java.nio.file.Files.newBufferedReader(file)) {
				var recorded = JsonParser.parseReader(in).getAsJsonObject();
				List<String> silent = sounds.keySet().stream().filter(id -> id.getNamespace().equals(mod) && !recorded.has(id.getPath())).map(Object::toString).toList();
				check(silent.isEmpty(), "silent: " + silent);
			} catch (java.io.IOException e) {
				h.fail(e.toString());
			}
		}
		var none = net.minecraft.sounds.SoundEvents.GENERIC_DEATH;
		check(net.shadowmage.ancientwarfare.npc.AncientWarfareNpc.voice("barbarian", "death", none).getLocation().getPath().equals("human_death"), "barbarians die without a sound");
		check(net.shadowmage.ancientwarfare.npc.AncientWarfareNpc.voice("coven_dryad", "attack", none) == none, "no fallback for a missing recording");
		h.succeed();
	}

	/** Somebody behind a raised shield who looks at the attacker takes nothing, and has time to strike back. */
	/** People who live in a building are there before the player sees them; ambushes of enemies and what comes again and again keep their range. */
	@GameTest(batch = "residents", template = EMPTY)
	public static void residentsAreThereInTime(GameTestHelper h) {
		ServerPlayer player = player(h, new BlockPos(4, 1, 4));
		player.teleportTo(player.getX() + 24.0D, player.getY(), player.getZ());
		check(!net.shadowmage.ancientwarfare.npc.faction.Standings.of(h.getLevel().getServer()).hostile(player.getUUID(), "empire") && net.shadowmage.ancientwarfare.npc.faction.Standings.of(h.getLevel().getServer()).hostile(player.getUUID(), "orc"), "the empire is neutral and the orcs are not");
		try {
			Settings.set(AWStructureConfig.RESIDENTS_RANGE, 40);
			check(resident(h, 4, "empire", 1) == 1, "a citizen appears only when somebody is near");
			check(resident(h, 10, "orc", 1) == 1, "a guard of enemies appears only when somebody is near");
			check(resident(h, 4, "orc", 1) == 0, "an ambush is no surprise any more");
			check(resident(h, 4, "empire", -1) == 0, "what comes again and again comes from far away");
			Settings.set(AWStructureConfig.RESIDENTS_RANGE, 0);
			check(resident(h, 4, "empire", 1) == 0, "switched off, but he is there");
		}
		finally {
			Settings.set(AWStructureConfig.RESIDENTS_RANGE, 0);
			leave(player);
		}
		h.succeed();
	}

	private static int resident(GameTestHelper h, int range, String faction, int total) {
		BlockPos at = new BlockPos(4, 1, 4);
		AdvancedSpawnerBlockEntity be = spawner(h, at, settings("ancientwarfarenpc:faction.soldier", 1, 1, total, "", "factionName:\"" + faction + "\"").replace("playerRange:4", "playerRange:" + range));
		int n = be.activate(h.getLevel(), h.getLevel().getGameTime());
		h.setBlock(at, net.minecraft.world.level.block.Blocks.AIR);
		mobs(h, FactionNpc.class).forEach(net.minecraft.world.entity.Entity::discard);
		return n;
	}

	/** As deep in the saddle as a player; people differ a little in height. */
	@GameTest(template = EMPTY)
	public static void ridersSitInTheSaddle(GameTestHelper h) {
		var horse = h.spawn(net.minecraft.world.entity.EntityType.HORSE, new BlockPos(4, 1, 4));
		horse.setNoAi(true);
		FactionNpc npc = npc(h, NpcRole.SOLDIER, "norska", new BlockPos(4, 1, 6));
		ServerPlayer player = player(h, new BlockPos(6, 1, 6));
		check(npc.startRiding(horse, true), "he does not mount");
		horse.positionRider(npc);
		double his = npc.getY() - horse.getY();
		npc.stopRiding();
		check(player.startRiding(horse, true), "the player does not mount");
		horse.positionRider(player);
		double players = player.getY() - horse.getY();
		player.stopRiding();
		npc.discard();
		horse.discard();
		leave(player);
		check(Math.abs(his - players) < 0.1D, "he sits at " + his + ", a player at " + players);
		h.succeed();
	}

	/** Somebody told to fight a neutral player goes on, and the enemy may be gone in any moment while the shield is up. */
	@GameTest(batch = "shieldWithoutEnemy", template = EMPTY, timeoutTicks = 400)
	public static void shieldWithoutEnemy(GameTestHelper h) {
		ServerPlayer player = player(h, new BlockPos(7, 1, 4));
		FactionNpc npc = npc(h, NpcRole.SOLDIER, "empire", new BlockPos(7, 1, 12));
		npc.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ancientwarfarenpc:iron_shield"))));
		check(!npc.isEnemy(player), "the empire is neutral");
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
		player.getInventory().add(new ItemStack(Items.ARROW, 9));
		int[] up = {0};
		h.onEachTick(() -> {
			player.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND); // whoever aims at him makes him raise it
			if (h.getTick() == 1) {
				npc.setTarget(player);
			} else if (h.getTick() == 50) {
				check(npc.getTarget() == player, "he has let go of whom he was told to fight");
			} else if (h.getTick() > 50 && npc.shielding()) {
				npc.setTarget(null);
				if (++up[0] == 4) {
					npc.discard();
					leave(player);
					h.succeed();
				}
			} else if (h.getTick() > 50) {
				npc.setTarget(player);
			}
		});
	}

	@GameTest(batch = "shieldsStopBlows", template = EMPTY, timeoutTicks = 500)
	public static void shieldsStopBlows(GameTestHelper h) {
		String[] arms = {"minecraft:diamond_sword", "ancientwarfarenpc:iron_spear", "ancientwarfarenpc:iron_halberd"};
		int each = 150;
		ServerPlayer player = player(h, new BlockPos(7, 1, 7));
		player.setInvulnerable(false);
		int[] state = {-1, 0};
		FactionNpc[] npc = {null};
		List<Long> blocked = new java.util.ArrayList<>();
		h.onEachTick(() -> {
			int turn = (int) (h.getTick() / each);
			if (turn >= arms.length) {
				if (npc[0] != null) {
					npc[0].discard();
					npc[0] = null;
					leave(player);
					h.succeed();
				}
				return;
			}
			if (turn != state[0]) {
				if (npc[0] != null) {
					npc[0].discard();
				}
				state[0] = turn;
				blocked.clear();
				npc[0] = npc(h, NpcRole.SOLDIER, "empire", new BlockPos(7, 1, 10));
				npc[0].setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(arms[turn]))));
				player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
				player.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
				state[1] = 0;
			}
			npc[0].setTarget(h.getTick() % each > 10 ? player : null); // a shield needs a moment to work
			player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, npc[0].getEyePosition());
			player.doTick();
			check(player.getHealth() >= player.getMaxHealth(), arms[turn] + " went through the shield in tick " + h.getTick() % each + ", " + player.getLastDamageSource() + ", blocking " + player.isBlocking() + " at " + h.relativePos(player.blockPosition()).toShortString() + " in " + player.getInBlockState());
			int wear = player.getOffhandItem().getDamageValue();
			if (wear > state[1]) {
				state[1] = wear;
				blocked.add(h.getTick());
				int n = blocked.size();
				check(n < 2 || !net.neoforged.fml.ModList.get().isLoaded("bettercombat") || blocked.get(n - 1) - blocked.get(n - 2) >= 30, "no time to strike back: " + blocked);
			}
			if (h.getTick() % each == each - 1) {
				check(blocked.size() >= 2, arms[turn] + " was blocked only at " + blocked + ", " + npc[0] + " swings " + npc[0].swinging + " target " + npc[0].getTarget() + " player " + player.position() + " blocking " + player.isBlocking() + " doing " + npc[0].goalSelector.getAvailableGoals().stream().filter(net.minecraft.world.entity.ai.goal.WrappedGoal::isRunning).map(g -> g.getGoal().getClass().getSimpleName()).toList());
			}
		});
	}

	/** Guards that only come for enemies also come for a stranger who strikes one of them. */
	@GameTest(batch = "strikingOneCallsTheOthers", template = EMPTY, timeoutTicks = 200)
	public static void strikingOneCallsTheOthers(GameTestHelper h) {
		ServerPlayer player = player(h, new BlockPos(7, 1, 7));
		player.setInvulnerable(false);
		AdvancedSpawnerBlockEntity spawner = encounter(h, new BlockPos(3, 1, 3), "awtest:guards_for_enemies");
		FactionNpc captain = npc(h, NpcRole.LEADER, "empire", new BlockPos(10, 1, 10));
		captain.setNoAi(true);
		h.runAfterDelay(60, () -> {
			check(mobs(h, FactionNpc.class).isEmpty(), "they came for a stranger who did nothing");
			captain.hurt(h.getLevel().damageSources().playerAttack(player), 1.0F);
			spawner.restart();
		});
		h.runAfterDelay(61, () -> h.succeedWhen(() -> {
			check(mobs(h, FactionNpc.class).size() == 2, "they do not help the captain: " + mobs(h, FactionNpc.class).size());
			mobs(h, FactionNpc.class).forEach(net.minecraft.world.entity.Entity::discard);
			captain.discard();
			leave(player);
		}));
	}

	/** Everybody the example tower is said to have is there, also for somebody the Empire has nothing against. */
	@GameTest(batch = "exampleGuardsAreThere", template = EMPTY, timeoutTicks = 200)
	public static void exampleGuardsAreThere(GameTestHelper h) {
		ServerPlayer player = player(h, new BlockPos(7, 1, 7));
		encounter(h, new BlockPos(3, 1, 3), "aw_watchtower:garrison");
		encounter(h, new BlockPos(9, 1, 3), "aw_watchtower:captain");
		encounter(h, new BlockPos(3, 1, 9), "aw_watchtower:lookouts");
		java.util.Set<String> came = new java.util.TreeSet<>(); // whoever sees an enemy may walk off again
		h.succeedWhen(() -> {
			mobs(h, FactionNpc.class).forEach(n -> came.add(n.role().key().replace(".elite", "")));
			check(came.containsAll(List.of("soldier", "leader", "archer")), "only these came: " + came + why(h, player, new BlockPos(9, 1, 3)));
			mobs(h, FactionNpc.class).forEach(net.minecraft.world.entity.Entity::discard);
			leave(player);
		});
	}

	@GameTest(template = EMPTY, timeoutTicks = 100)
	public static void standingDecidesWhoIsAttacked(GameTestHelper h) {
		ServerPlayer player = player(h, new BlockPos(7, 1, 7));
		Standings standings = Standings.of(h.getLevel().getServer());
		FactionNpc npc = npc(h, NpcRole.SOLDIER, "empire", new BlockPos(1, 1, 1));
		standings.set(player.getUUID(), "empire", 50);
		player.getAbilities().invulnerable = false;
		check(!npc.isEnemy(player), "a friend is attacked");
		npc.hurt(h.getLevel().damageSources().playerAttack(player), 1.0F);
		check(npc.isEnemy(player), "no revenge");
		FactionNpc victim = npc(h, NpcRole.CIVILIAN_FEMALE, "empire", new BlockPos(1, 1, 7));
		victim.hurt(h.getLevel().damageSources().playerAttack(player), 1000.0F);
		int left = standings.get(player.getUUID(), "empire");
		check(left == 50 + Factions.get("empire").killChange() && left < 50, "standing after a kill: " + left);
		check(standings.get(player.getUUID(), "undead") == -1000, "starting value: " + standings.get(player.getUUID(), "undead"));
		leave(player);
		npc.discard();
		victim.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY, timeoutTicks = 100)
	public static void riderGetsOneMount(GameTestHelper h) {
		FactionNpc rider = npc(h, NpcRole.CAVALRY, "empire", MID);
		h.succeedWhen(() -> {
			check(rider.getVehicle() instanceof net.minecraft.world.entity.animal.horse.AbstractHorse, "rides " + rider.getVehicle());
			CompoundTag saved = rider.saveWithoutId(new CompoundTag());
			check(saved.getBoolean("mountGiven"), "would get another mount after loading");
			var horse = rider.getVehicle();
			rider.discard();
			check(horse.isRemoved(), "horse stays behind");
		});
	}

	// ---- with other mods; these pass at once when the mod is missing

	@GameTest(template = EMPTY, timeoutTicks = 400)
	public static void spellcasterUsesIronsSpells(GameTestHelper h) {
		if (!ModList.get().isLoaded("irons_spellbooks")) {
			h.succeed();
			return;
		}
		AdvancedSpawnerBlockEntity be = spawner(h, new BlockPos(1, 1, 1), settings("minecraft:skeleton", 1, 1, 1, "", ""));
		be.configure(ResourceLocation.parse("awtest:wizard"), new CompoundTag());
		ServerPlayer player = player(h, new BlockPos(1, 1, 3));
		Mob dummy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(8, 1, 8));
		h.runAfterDelay(20, () -> {
			leave(player);
			mobs(h, Mob.class).forEach(m -> m.setTarget(dummy));
		});
		h.succeedWhen(() -> {
			check(!mobs(h, Mob.class).isEmpty(), "no wizard");
			mobs(h, Mob.class).forEach(m -> m.setTarget(dummy));
			check(dummy.getHealth() < dummy.getMaxHealth(), "no spell hit");
			dummy.discard();
			mobs(h, Mob.class).forEach(EncounterMobs::remove);
		});
	}

	@GameTest(template = EMPTY, timeoutTicks = 200)
	public static void plainChestsGoToLootrAndOthersStay(GameTestHelper h) {
		if (!ModList.get().isLoaded("lootr")) {
			h.succeed();
			return;
		}
		TemplateBuilder b = new TemplateBuilder(new Vec3i(3, 1, 1));
		CompoundTag chest = NbtUtils.writeBlockState(AWStructureRegistries.ADVANCED_LOOT_CHEST.get().defaultBlockState());
		b.block(BlockPos.ZERO, chest, snbt("{lootSettings:{hasLoot:1b,lootTableName:\"awtest:diamond\",lootRolls:1}}"));
		b.block(new BlockPos(2, 0, 0), chest, snbt("{lootSettings:{hasLoot:1b,lootTableName:\"awtest:diamond\",lootRolls:2}}"));
		BuildingPlacer.place(h.getLevel(), BuildingResolver.resolve(building(""), b.build(), ReplacementContext.NONE), new Spot(h.absolutePos(MID), Rotation.NONE, Mirror.NONE), null);
		h.assertBlockPresent(AWStructureRegistries.ADVANCED_LOOT_CHEST.get(), MID.offset(2, 0, 0));
		ServerPlayer x = player(h, MID.offset(1, 0, 2));
		ServerPlayer y = player(h, MID.offset(-1, 0, 2));
		h.runAfterDelay(100, () -> {
			String id = BuiltInRegistries.BLOCK.getKey(h.getBlockState(MID).getBlock()).toString();
			check(id.startsWith("lootr:"), "Lootr did not take over: " + id);
			for (BlockPos at : List.of(MID, MID.offset(2, 0, 0))) {
				int want = at.equals(MID) ? 1 : 2;
				for (ServerPlayer p : List.of(x, y)) {
					use(h, p, at);
					check(inMenu(p, Items.DIAMOND) == want, "at " + at + ": " + inMenu(p, Items.DIAMOND) + " instead of " + want);
					p.closeContainer();
				}
			}
			leave(x);
			leave(y);
			h.succeed();
		});
	}

	// ---- claiming

	@GameTest(template = EMPTY, timeoutTicks = 100)
	public static void buildingIsClaimedOnceItsDefendersAreBeaten(GameTestHelper h) {
		TemplateBuilder b = new TemplateBuilder(new Vec3i(5, 3, 5));
		b.block(new BlockPos(2, 0, 2), NbtUtils.writeBlockState(AWStructureRegistries.PROTECTION_FLAG.get().defaultBlockState()), snbt("{name:\"undead\"}"));
		for (int i = 0; i < 5; i++) {
			b.block(new BlockPos(i, 0, 0), NbtUtils.writeBlockState(AWStructureRegistries.ADVANCED_SPAWNER.get().defaultBlockState()),
					snbt("{spawnerSettings:" + settings("minecraft:zombie", 1, 1, 1, "", "") + "}"));
		}
		BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
		BuildingPlacer.place(h.getLevel(), BuildingResolver.resolve(building("undead"), b.build(), ReplacementContext.NONE), new Spot(at, Rotation.NONE, Mirror.NONE), null);
		ServerPlayer player = player(h, new BlockPos(3, 6, 6));
		BlockPos flagAt = new BlockPos(3, 1, 3);
		use(h, player, flagAt);
		FlagBlockEntity flag = (FlagBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(flagAt));
		check(flag.owner() == null, "claimed although five spawners are left");
		check(h.getBlockState(flagAt).getDestroyProgress(player, h.getLevel(), h.absolutePos(flagAt)) == 0.0F, "flag can be broken");
		h.setBlock(new BlockPos(1, 1, 1), Blocks.AIR);
		use(h, player, flagAt);
		check(player.getUUID().equals(flag.owner()) && flag.faction().equals("undead"), "not claimed with four left");
		check(SpawnerScheduler.inside(h.getLevel(), net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(at, at.offset(4, 2, 4))).isEmpty(), "spawners of the beaten side remain");
		StructureRecords.Entry entry = StructureRecords.of(h.getLevel()).at(h.absolutePos(flagAt));
		check(entry != null && entry.claimed() && entry.faction.equals("undead"), "claim not recorded");
		check(h.getBlockState(flagAt).getDestroyProgress(player, h.getLevel(), h.absolutePos(flagAt)) > 0.0F, "owner cannot take the flag");
		leave(player);
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void coinsStackAndComeBack(GameTestHelper h) {
		ServerPlayer player = player(h, MID.offset(1, 0, 0));
		h.setBlock(MID, AWStructureRegistries.COIN_STACKS.get(CoinItem.Metal.SILVER).get().defaultBlockState().setValue(DecorProperties.SIZE, 16));
		player.setItemInHand(InteractionHand.MAIN_HAND, CoinItem.of(CoinItem.Metal.SILVER, 9));
		use(h, player, MID);
		check(h.getBlockState(MID).getValue(DecorProperties.SIZE) == 24 && player.getMainHandItem().getCount() == 1, "coins not added");
		List<ItemStack> drops = Block.getDrops(h.getBlockState(MID), h.getLevel(), h.absolutePos(MID), null);
		check(drops.size() == 1 && drops.get(0).getCount() == 24 && CoinItem.is(drops.get(0), CoinItem.Metal.SILVER), "drops: " + drops);
		leave(player);
		h.succeed();
	}
}
