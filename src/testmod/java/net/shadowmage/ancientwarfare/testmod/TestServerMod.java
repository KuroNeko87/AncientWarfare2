package net.shadowmage.ancientwarfare.testmod;

import net.shadowmage.ancientwarfare.gametest.PersonGameTests;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.shadowmage.ancientwarfare.structure.building.BuildPlan;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.construction.ConstructionSiteBlockEntity;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestBatchFactory;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.gametest.framework.MultipleTestTracker;
import net.minecraft.gametest.framework.StructureGridSpawner;
import net.minecraft.server.network.CommonListenerCookie;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLLoader;

import net.shadowmage.ancientwarfare.gametest.AccessGameTests;
import net.shadowmage.ancientwarfare.gametest.BuildingGameTests;
import net.shadowmage.ancientwarfare.gametest.CombatGameTests;
import net.shadowmage.ancientwarfare.gametest.ConstructionGameTests;
import net.shadowmage.ancientwarfare.gametest.EncounterGameTests;
import net.shadowmage.ancientwarfare.gametest.GateGameTests;
import net.shadowmage.ancientwarfare.gametest.HiredGameTests;
import net.shadowmage.ancientwarfare.gametest.PropertyGameTests;
import net.shadowmage.ancientwarfare.gametest.QuarryGameTests;
import net.shadowmage.ancientwarfare.gametest.ResearchGameTests;
import net.shadowmage.ancientwarfare.gametest.SettingsGameTests;
import net.shadowmage.ancientwarfare.gametest.TradeGameTests;
import net.shadowmage.ancientwarfare.gametest.WorkGameTests;
import net.shadowmage.ancientwarfare.gametest.WorkEnergyGameTests;
import net.shadowmage.ancientwarfare.gametest.LivestockGameTests;
import net.shadowmage.ancientwarfare.gametest.OrchardGameTests;
import net.shadowmage.ancientwarfare.gametest.OtherModsGameTests;

import java.util.ArrayList;

/** Forge leaves GameTests out of finished servers; this brings them back for the test jar (gradlew gametestJar). */
@Mod("awtests")
public class TestServerMod {
	private MultipleTestTracker tracker;

	public TestServerMod() {
		if (!FMLLoader.isProduction()) {
			return;
		}
		for (Class<?> tests : new Class<?>[] {AccessGameTests.class, BuildingGameTests.class, CombatGameTests.class, ConstructionGameTests.class, EncounterGameTests.class, GateGameTests.class, HiredGameTests.class, PersonGameTests.class, WorkGameTests.class, WorkEnergyGameTests.class, OrchardGameTests.class, OtherModsGameTests.class, LivestockGameTests.class, QuarryGameTests.class, PropertyGameTests.class, ResearchGameTests.class, SettingsGameTests.class, TradeGameTests.class}) {
			GameTestRegistry.register(tests);
		}
		NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> event.getDispatcher().register(Commands.literal("awtest").requires(s -> s.hasPermission(4)).executes(c -> run(c.getSource().getLevel(), ""))
				.then(Commands.literal("only").then(Commands.argument("names", StringArgumentType.word()).executes(c -> run(c.getSource().getLevel(), StringArgumentType.getString(c, "names")))))
				.then(Commands.literal("player").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> join(c.getSource().getLevel(), BlockPosArgument.getBlockPos(c, "pos")))))
				.then(Commands.literal("measure").then(Commands.argument("ticks", IntegerArgumentType.integer(20)).then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
					times = new long[IntegerArgumentType.getInteger(c, "ticks")];
					measured = 0;
					name = StringArgumentType.getString(c, "name");
					return 1;
				}))))
				.then(Commands.literal("look").then(Commands.argument("from", BlockPosArgument.blockPos()).then(Commands.argument("to", BlockPosArgument.blockPos()).executes(c -> TemplateRun.look(c.getSource().getLevel(),
						BlockPosArgument.getBlockPos(c, "from"), BlockPosArgument.getBlockPos(c, "to"))))))
				.then(Commands.literal("templates").then(Commands.argument("namespace", StringArgumentType.word()).then(Commands.argument("first", IntegerArgumentType.integer(0)).executes(c -> TemplateRun.start(c.getSource().getLevel(),
						StringArgumentType.getString(c, "namespace"), IntegerArgumentType.getInteger(c, "first"))))))
				.then(Commands.literal("creatures").then(Commands.argument("namespace", StringArgumentType.word()).executes(c -> creatures(StringArgumentType.getString(c, "namespace")))))
				.then(Commands.literal("site").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> site(c.getSource().getLevel(), BlockPosArgument.getBlockPos(c, "pos")))))));
		NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) -> {
			if (event.getEntity() instanceof net.minecraft.world.entity.Mob mob && !(mob instanceof net.minecraft.world.entity.ambient.Bat) && !event.getLevel().isClientSide() && mob.getPersistentData().contains("aw_encounter")) {
				System.out.println("AWLEFT " + mob + " " + mob.getRemovalReason() + " health " + mob.getHealth() + " tick " + mob.tickCount + " by " + java.util.Arrays.stream(Thread.currentThread().getStackTrace()).skip(3).limit(9)
						.map(f -> f.getClassName().replaceAll(".*\\.", "") + "." + f.getMethodName()).toList());
			}
		});
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre event) -> started = System.nanoTime());
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
			if (times != null) {
				times[measured++] = System.nanoTime() - started;
				if (measured == times.length) {
					report(event.getServer());
				}
			}
			TemplateRun.tick();
			RestartRun.tick();
			if ("restart".equals(System.getProperty("awtest.only")) && event.getServer().getTickCount() == 40) {
				RestartRun.start(event.getServer().overworld());
				return;
			}
			if (Boolean.getBoolean("awtest.auto") && event.getServer().getTickCount() == 40) { // -Dawtest.auto=true: runs all tests and stops the server
				for (String command : new String[] {"gamerule doMobSpawning false", "forceload add -16 -16 150 150", "awtest" + (System.getProperty("awtest.only") == null ? "" : " only " + System.getProperty("awtest.only"))}) {
					event.getServer().getCommands().performPrefixedCommand(event.getServer().createCommandSourceStack(), command);
				}
			}
			if (!SharedConstants.IS_RUNNING_IN_IDE) {
				GameTestTicker.SINGLETON.tick();
			}
			if (tracker != null && tracker.isDone()) {
				System.out.println("AWTEST DONE: " + tracker.getTotalCount() + " tests, " + tracker.getFailedRequiredCount() + " failed");
				tracker = null;
				if (Boolean.getBoolean("awtest.auto")) {
					event.getServer().halt(false);
				}
			}
		});
	}

	/** @param part of the names of the tests to run, in lower case */
	private int run(ServerLevel level, String part) {
		var tests = new ArrayList<>(GameTestRegistry.getAllTestFunctions().stream().filter(t -> t.testName().contains(part) || t.batchName().toLowerCase(java.util.Locale.ROOT).contains(part)).toList());
		var runner = GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(tests, level), level).newStructureSpawner(new StructureGridSpawner(new BlockPos(0, -59, 0), 8, false)).build();
		tracker = new MultipleTestTracker(runner.getTestInfos());
		runner.start();
		return tracker.getTotalCount();
	}

	private long started;
	private long[] times;
	private int measured;
	private String name;

	private void report(MinecraftServer server) {
		java.util.Arrays.sort(times);
		int npcs = 0;
		int entities = 0;
		for (Entity e : server.overworld().getAllEntities()) {
			entities++;
			npcs += e instanceof net.shadowmage.ancientwarfare.npc.entity.FactionNpc ? 1 : 0;
		}
		System.out.printf("AWMEASURE %s: mean %.2f ms, median %.2f, 95%% %.2f, max %.2f over %d ticks; %d entities, %d faction npcs, %d players, %d chunks%n", name, java.util.Arrays.stream(times).average().orElse(0) / 1e6,
				times[times.length / 2] / 1e6, times[times.length * 95 / 100] / 1e6, times[times.length - 1] / 1e6, times.length, entities, npcs, server.getPlayerCount(), server.overworld().getChunkSource().getLoadedChunksCount());
		times = null;
	}

	/** Somebody standing there who cannot be hurt. */
	private static int join(ServerLevel level, BlockPos pos) {
		GameProfile profile = new GameProfile(UUID.randomUUID(), "crowd" + level.getServer().getPlayerCount());
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
		ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		player.setInvulnerable(true);
		player.setNoGravity(true);
		player.teleportTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
		return 1;
	}

	/** A construction site of a stranger; says after five seconds what became of it. */
	private static int site(ServerLevel level, BlockPos pos) {
		try {
			var building = Buildings.all().get(ResourceLocation.fromNamespaceAndPath("aw_watchtower", "watchtower"));
			level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), 3);
			ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(pos.east());
			for (int i = 0; i < 27; i++) {
				chest.setItem(i, new ItemStack(i < 9 ? Items.COBBLESTONE : i < 20 ? Items.STONE_BRICKS : Items.OAK_PLANKS, 64));
			}
			level.setBlock(pos, AWStructureRegistries.CONSTRUCTION_SITE.get().defaultBlockState(), 3);
			ConstructionSiteBlockEntity site = (ConstructionSiteBlockEntity) level.getBlockEntity(pos);
			site.begin(FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes("stranger".getBytes()), "stranger")), new BuildPlan(level, building, ConstructionSiteBlockEntity.spot(level, building, pos, Direction.NORTH, Mirror.NONE)));
			level.getServer().tell(new net.minecraft.server.TickTask(0, () -> {}));
			new java.util.Timer(true).schedule(new java.util.TimerTask() {
				@Override
				public void run() {
					level.getServer().execute(() -> System.out.println("AWSITE " + pos.toShortString() + ": " + site.status() + ", " + site.percent() + " %, cobblestone left " + chest.countItem(Items.COBBLESTONE)));
				}
			}, 5000L);
			return 1;
		}
		catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Base health, attack and armor of everything a mod adds. */
	private static int creatures(String namespace) {
		int count = 0;
		for (var type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
			var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
			if (id.getNamespace().equals(namespace) && net.minecraft.world.entity.ai.attributes.DefaultAttributes.hasSupplier(type)) {
				@SuppressWarnings("unchecked") var values = net.minecraft.world.entity.ai.attributes.DefaultAttributes.getSupplier((net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.LivingEntity>) type);
				var attack = net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE;
				System.out.println("AWCREATURE " + id + " health " + values.getBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH) + " attack " + (values.hasAttribute(attack) ? values.getBaseValue(attack) : 0) + " armor "
						+ values.getBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) + " size " + type.getWidth() + "x" + type.getHeight());
				count++;
			}
		}
		return count;
	}
}
