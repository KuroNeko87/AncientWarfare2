package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Integration;
import net.shadowmage.ancientwarfare.core.config.AWCoreConfig;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.access.Relation;
import net.shadowmage.ancientwarfare.core.access.Verdict;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.Food;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;
import net.shadowmage.ancientwarfare.npc.item.OrderItem;
import net.shadowmage.ancientwarfare.npc.item.Orders;
import net.shadowmage.ancientwarfare.npc.menu.NpcMenu;
import net.shadowmage.ancientwarfare.npc.town.TownHallBlockEntity;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.player;

/** People who work for players, and who may tell them what to do. The numbers A1 to A14 are those of docs/plans/M3a.md. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class HiredGameTests {
	private static final String EMPTY = "gametest/wide";
	static final String BATCH = "hired";
	private static final BlockPos MID = new BlockPos(4, 1, 4);
	/** What the tests' own providers say. */
	private static final Map<Set<UUID>, Relation> RELATIONS = new ConcurrentHashMap<>();
	static final Map<BlockPos, Verdict> LAND = new ConcurrentHashMap<>();

	static void relate(Owner a, Owner b, Relation relation) {
		RELATIONS.put(Set.of(a.id(), b.id()), relation);
	}

	@BeforeBatch(batch = BATCH)
	public static void begin(ServerLevel level) {
		level.getServer().setPvpAllowed(true); // a test server starts without
		// These tests count what grows. Trees and seasons of other mods have their own, OtherModsGameTests.
		Settings.set(AWCoreConfig.INTEGRATIONS.get(Integration.DYNAMIC_TREES), Integration.Mode.OFF);
		Settings.set(AWCoreConfig.INTEGRATIONS.get(Integration.SERENE_SEASONS), Integration.Mode.OFF);
		Settings.set(AWNpcConfig.ATTACK_STRANGERS, false); // or the people of neighbouring tests would go for each other
		Access.register("tests", (Access.Teams) (server, owner, other) -> RELATIONS.getOrDefault(Set.of(owner.id(), other.id()), Relation.NONE));
		Access.register("tests", (Access.Claims) (l, pos, owner, action) -> {
			Verdict v = LAND.getOrDefault(pos, Verdict.ALLOW);
			if (v == Verdict.UNKNOWN) {
				throw new IllegalStateException("a claim mod in trouble");
			}
			return v;
		});
	}

	@AfterBatch(batch = BATCH)
	public static void end(ServerLevel level) {
		Settings.set(AWCoreConfig.INTEGRATIONS.get(Integration.DYNAMIC_TREES), Integration.Mode.AUTO);
		Settings.set(AWCoreConfig.INTEGRATIONS.get(Integration.SERENE_SEASONS), Integration.Mode.AUTO);
		Settings.set(AWNpcConfig.ATTACK_STRANGERS, true);
		Access.register("tests", (Access.Teams) null);
		Access.register("tests", (Access.Claims) null);
		net.shadowmage.ancientwarfare.npc.api.OtherPeople.register("tests", null);
		RELATIONS.clear();
		LAND.clear();
		List<Entity> left = new java.util.ArrayList<>();
		level.getAllEntities().forEach(e -> {
			if (e instanceof HiredNpc) {
				left.add(e);
			}
		});
		left.forEach(Entity::discard); // they would fight each other now
	}

	static void relate(ServerPlayer a, ServerPlayer b, Relation relation) {
		RELATIONS.put(Set.of(a.getUUID(), b.getUUID()), relation);
	}

	static HiredNpc hire(GameTestHelper h, HiredKind kind, Owner owner, BlockPos at) {
		HiredNpc npc = NpcContractItem.hire(h.getLevel(), NpcContractItem.of(kind), h.absolutePos(at), owner);
		check(npc != null, "nobody came for " + kind);
		return npc;
	}

	static Owner absent() {
		UUID id = UUID.randomUUID();
		return new Owner(id, "offline" + id.toString().substring(0, 6));
	}

	static NpcMenu open(ServerPlayer player, HiredNpc npc) {
		npc.interact(player, InteractionHand.MAIN_HAND);
		return player.containerMenu instanceof NpcMenu menu ? menu : null;
	}

	static int lying(GameTestHelper h, Item item) {
		return h.getLevel().getEntitiesOfClass(ItemEntity.class, EncounterGameTests.area(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(9, 8, 9))).inflate(1.0D)).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	static void kill(HiredNpc npc) {
		npc.hurt(npc.damageSources().fellOutOfWorld(), 10000.0F);
	}

	static ItemStack baton(CommandBatonItem.Mode mode) {
		ItemStack stack = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ancientwarfarenpc", "iron_command_baton")));
		CommandBatonItem.setMode(stack, mode);
		return stack;
	}

	/** Not invulnerable, or nobody would count it as an enemy. */
	static void tough(LivingEntity e) {
		e.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0D);
		e.setHealth(1000.0F);
	}

	static BlockHitResult at(GameTestHelper h, BlockPos pos) {
		BlockPos p = h.absolutePos(pos);
		return new BlockHitResult(p.getCenter(), Direction.UP, p, false);
	}

	static void larder(GameTestHelper h, BlockPos at, int bread) {
		h.setBlock(at, Blocks.CHEST);
		((ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at))).setItem(3, new ItemStack(Items.BREAD, bread));
	}

	private static int bread(GameTestHelper h, BlockPos at) {
		return ((ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at))).countItem(Items.BREAD);
	}

	static ItemStack upkeep(GameTestHelper h, BlockPos at) {
		ItemStack order = new ItemStack(AncientWarfareNpc.UPKEEP_ORDER.get());
		new Orders.Upkeep(h.absolutePos(at), h.getLevel().dimension().location(), null, Orders.DEFAULT_UPKEEP).write(order);
		return order;
	}

	static ItemStack patrol(GameTestHelper h, BlockPos... points) {
		ItemStack order = new ItemStack(AncientWarfareNpc.COMBAT_ORDER.get());
		for (BlockPos p : points) {
			Orders.addPoint(order, h.getLevel(), h.absolutePos(p));
		}
		return order;
	}

	// ---- who may what

	@GameTest(template = EMPTY, batch = BATCH)
	public static void strangersAreIgnored(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 4));
		ServerPlayer stranger = player(h, new BlockPos(5, 1, 4));
		HiredNpc npc = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 4));
		check(open(stranger, npc) == null && npc.food() == 0 && stranger.getMainHandItem().getCount() == 4, "A1: a stranger could open or feed");
		check(open(owner, npc) != null, "the owner could not open");
		NpcMenu forged = new NpcMenu(99, stranger.getInventory(), npc);
		check(!forged.stillValid(stranger), "A1: a window of a stranger is valid");
		forged.request(stranger, NpcMenu.Request.PACK_UP, "");
		forged.request(stranger, NpcMenu.Request.NAME, "Mine");
		check(npc.isAlive() && !npc.hasCustomName(), "A1: a stranger could rename or pack up");
		ItemStack baton = baton(CommandBatonItem.Mode.MOVE);
		CommandBatonItem.point(stranger, baton, new EntityHitResult(npc));
		check(CommandBatonItem.group(baton).isEmpty(), "A1: a stranger could add to a group");
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void teamsCommandAlliesAreSpared(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 4));
		ServerPlayer mate = player(h, new BlockPos(5, 1, 4));
		ServerPlayer ally = player(h, new BlockPos(5, 1, 5));
		mate.setInvulnerable(false);
		ally.setInvulnerable(false);
		HiredNpc npc = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		relate(owner, mate, Relation.TEAM);
		relate(owner, ally, Relation.ALLY);
		NpcMenu menu = open(mate, npc);
		check(menu != null && menu.stillValid(mate), "A2: a team member could not open");
		check(open(ally, npc) == null, "A3: an ally could open");
		Settings.set(AWNpcConfig.ATTACK_STRANGERS, true);
		try {
			check(!npc.isEnemy(mate) && !npc.isEnemy(ally) && !npc.canAttack(ally) && !npc.isEnemy(owner), "A3: friends count as enemies");
			relate(owner, ally, Relation.UNKNOWN);
			check(!npc.isEnemy(ally) && !npc.canAttack(ally) && !npc.mayCommand(ally), "an unknown relation is a reason to attack or to obey");
			relate(owner, ally, Relation.NONE);
			check(npc.isEnemy(ally) && npc.canAttack(ally), "A4: a former ally is still spared");
			LAND.put(ally.blockPosition(), Verdict.DENY);
			check(!npc.isEnemy(ally) && !npc.canAttack(ally), "a player is attacked on land without fights");
		}
		finally {
			Settings.set(AWNpcConfig.ATTACK_STRANGERS, false);
		}
		relate(owner, mate, Relation.NONE);
		check(!menu.stillValid(mate), "the window outlives the team");
		menu.request(mate, NpcMenu.Request.NAME, "Mine");
		check(!npc.hasCustomName(), "a former team member could still rename");
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void scoreboardTeamsWork(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 4));
		ServerPlayer mate = player(h, new BlockPos(5, 1, 4));
		HiredNpc npc = hire(h, HiredKind.WORKER, Owner.of(owner), MID);
		var scoreboard = h.getLevel().getServer().getScoreboard();
		var team = scoreboard.addPlayerTeam("aw" + owner.getId());
		scoreboard.addPlayerToTeam(owner.getScoreboardName(), team);
		check(!npc.mayCommand(mate), "commanded without a team");
		scoreboard.addPlayerToTeam(mate.getScoreboardName(), team);
		check(npc.mayCommand(mate), "A8: the scoreboard team does not count");
		scoreboard.removePlayerTeam(team);
		check(!npc.mayCommand(mate), "A8: the team is gone, its rights are not");
		h.succeed();
	}

	/** A5 to A7: three hungry workers of people who are not here, one on land that allows it, one where it is forbidden, one where nobody knows. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
	public static void foodIsFetchedInTheOwnersName(GameTestHelper h) {
		Verdict[] verdicts = {Verdict.ALLOW, Verdict.DENY, Verdict.UNKNOWN};
		HiredNpc[] people = new HiredNpc[3];
		for (int i = 0; i < 3; i++) {
			BlockPos chest = new BlockPos(1 + i * 3, 1, 7);
			larder(h, chest, 5);
			LAND.put(h.absolutePos(chest), verdicts[i]);
			people[i] = hire(h, HiredKind.WORKER, absent(), new BlockPos(1 + i * 3, 1, 2));
			people[i].setPaper(HiredNpc.UPKEEP, upkeep(h, chest));
		}
		h.runAtTickTime(150, () -> {
			int one = Food.value(new ItemStack(Items.BREAD));
			int eaten = 5 - bread(h, new BlockPos(1, 1, 7));
			check(eaten == (Orders.DEFAULT_UPKEEP + one - 1) / one && people[0].food() > 0, "A5: ate " + eaten + ", has " + people[0].food());
			for (int i = 1; i < 3; i++) {
				check(bread(h, new BlockPos(1 + i * 3, 1, 7)) == 5 && people[i].food() == 0, "A6/A7: took food where it is " + verdicts[i]);
			}
			h.succeed();
		});
	}

	// ---- the baton

	@GameTest(template = EMPTY, batch = BATCH)
	public static void batonReachesOnlyOnesOwn(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 4));
		ServerPlayer mate = player(h, new BlockPos(5, 1, 4));
		HiredNpc npc = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		relate(owner, mate, Relation.TEAM);
		ItemStack baton = baton(CommandBatonItem.Mode.MOVE);
		CommandBatonItem.point(mate, baton, new EntityHitResult(npc));
		check(CommandBatonItem.group(baton).size() == 1, "not added");
		CommandBatonItem.point(mate, baton, at(h, new BlockPos(7, 0, 7)));
		check(npc.command() != null && npc.command().pos().equals(h.absolutePos(new BlockPos(7, 1, 7))), "command not taken: " + npc.command());
		CommandBatonItem.setMode(baton, CommandBatonItem.Mode.CLEAR);
		CommandBatonItem.point(mate, baton, at(h, MID));
		check(npc.command() == null, "command not cleared");
		relate(owner, mate, Relation.NONE);
		CommandBatonItem.setMode(baton, CommandBatonItem.Mode.MOVE);
		CommandBatonItem.point(mate, baton, at(h, new BlockPos(7, 0, 7)));
		check(npc.command() == null, "A9: obeyed somebody who left the team, though in the group");
		CommandBatonItem.setMode(baton, CommandBatonItem.Mode.SET_UPKEEP);
		relate(owner, mate, Relation.TEAM);
		CommandBatonItem.point(mate, baton, at(h, new BlockPos(7, 0, 7)));
		check(npc.larder() == null, "fetches food from the ground");
		larder(h, new BlockPos(7, 1, 7), 1);
		CommandBatonItem.point(mate, baton, at(h, new BlockPos(7, 1, 7)));
		check(h.absolutePos(new BlockPos(7, 1, 7)).equals(npc.larder()), "upkeep not set");
		CommandBatonItem.point(mate, baton, new EntityHitResult(npc));
		check(CommandBatonItem.group(baton).isEmpty(), "not removed");
		h.succeed();
	}

	/** W-023: who is told to go goes, whoever stands there. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
	public static void moveOrdersComeFirst(GameTestHelper h) {
		HiredNpc npc = hire(h, HiredKind.COMBAT, absent(), new BlockPos(1, 1, 1));
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		npc.setFood(6000);
		Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(4, 1, 1));
		zombie.setNoAi(true);
		tough(zombie);
		npc.setTarget(zombie);
		npc.obey(CommandBatonItem.Mode.MOVE, h.absolutePos(new BlockPos(1, 1, 7)), null);
		boolean[] arrived = {false};
		h.onEachTick(() -> {
			if (!arrived[0] && npc.command() == null) {
				arrived[0] = true;
				check(npc.distanceToSqr(h.absolutePos(new BlockPos(1, 1, 7)).getCenter()) < 9.0D, "stopped on the way at " + h.relativePos(npc.blockPosition()));
				check(npc.melee().blows == 0, "fought on the way");
				zombie.discard();
				h.succeed();
			}
		});
	}

	// ---- windows

	@GameTest(template = EMPTY, batch = BATCH)
	public static void twoHandsOneSword(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 4));
		ServerPlayer mate = player(h, new BlockPos(5, 1, 4));
		relate(owner, mate, Relation.TEAM);
		HiredNpc npc = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		NpcMenu first = open(owner, npc);
		NpcMenu second = open(mate, npc);
		first.clicked(0, 0, ClickType.QUICK_MOVE, owner);
		second.clicked(0, 0, ClickType.QUICK_MOVE, mate);
		check(owner.getInventory().countItem(Items.IRON_SWORD) == 1 && mate.getInventory().countItem(Items.IRON_SWORD) == 0 && npc.getMainHandItem().isEmpty(), "A10: one sword became "
				+ owner.getInventory().countItem(Items.IRON_SWORD) + " and " + mate.getInventory().countItem(Items.IRON_SWORD));
		owner.getInventory().add(new ItemStack(Items.IRON_HELMET));
		int helmet = first.slots.stream().filter(s -> s.getItem().is(Items.IRON_HELMET)).findFirst().orElseThrow().index;
		first.clicked(helmet, 0, ClickType.QUICK_MOVE, owner);
		// Hands accept everything, so a click with a held item is the way to an exact slot; quick moving fills the first that fits.
		check(npc.getMainHandItem().is(Items.IRON_HELMET) || npc.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "the helmet went nowhere");
		first.setCarried(new ItemStack(Items.STICK));
		first.clicked(3, 0, ClickType.PICKUP, owner);
		check(npc.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "wears a stick");
		first.setCarried(NpcContractItem.of(HiredKind.WORKER));
		first.clicked(1, 0, ClickType.PICKUP, owner);
		check(npc.getOffhandItem().isEmpty(), "carries a person in the hand");
		first.setCarried(ItemStack.EMPTY);
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void packedOnceAndTheSameAfterwards(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 4));
		ServerPlayer mate = player(h, new BlockPos(5, 1, 4));
		relate(owner, mate, Relation.TEAM);
		HiredNpc npc = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		npc.setPaper(HiredNpc.UPKEEP, upkeep(h, MID));
		npc.setFood(1234);
		npc.addExperience(500);
		int level = npc.levels().level();
		NpcMenu first = open(owner, npc);
		NpcMenu second = open(mate, npc);
		first.request(owner, NpcMenu.Request.NAME, "Berta");
		first.request(owner, NpcMenu.Request.PACK_UP, "");
		second.request(mate, NpcMenu.Request.PACK_UP, "");
		check(npc.isRemoved() && !second.stillValid(mate), "A11: still there");
		check(owner.getInventory().countItem(AncientWarfareNpc.CONTRACT.get()) == 1 && mate.getInventory().countItem(AncientWarfareNpc.CONTRACT.get()) == 0 && lying(h, Items.BOW) == 0, "A11: packed twice");
		ItemStack contract = owner.getInventory().items.stream().filter(s -> s.is(AncientWarfareNpc.CONTRACT.get())).findFirst().orElseThrow();
		check(contract.getHoverName().getString().equals("Berta") && contract.getMaxStackSize() == 1, "contract says " + contract.getHoverName().getString());
		HiredNpc back = NpcContractItem.hire(h.getLevel(), contract, h.absolutePos(MID), Owner.of(mate));
		check(back != null && back.getMainHandItem().is(Items.BOW) && back.food() == 1234 && back.levels().level() == level && level > 0 && back.getName().getString().equals("Berta")
				&& Orders.Upkeep.read(back.paper(HiredNpc.UPKEEP)) != null && mate.getUUID().equals(back.owner().id()) && back.subtype().equals("archer"), "came back different: " + back.saveWithoutId(new CompoundTag()));
		h.succeed();
	}

	/** As traders of old templates sell them. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void oldMercenariesComeWithTheirWeapons(GameTestHelper h) {
		ItemStack contract = ItemStack.parseOptional(h.getLevel().registryAccess(), EncounterGameTests.old("{id:\"ancientwarfarenpc:npc_spawner\",Count:1b,tag:{npcType:\"combat\",npcSubtype:\"soldier\",npcStoredData:{name:\"Mercenary Reiksgard Landsknecht\",equipment:[{slotNum:0,id:\"ancientwarfarenpc:iron_halberd\",Count:1b},"
				+ "{slotNum:5,id:\"minecraft:iron_helmet\",Count:1b}],skinSettings:{npcTypeName:\"reiksgard.soldier.elite\",skinTypeSelected:\"npc_type\",random:1b},levelingStats:{xp:3,level:2,entryList:[{type:\"combat.soldier\",level:4,xp:0}]},"
				+ "health:22.0f,food:6000,ownerName:\"somebody\",ownerIdMost:1L,ownerIdLeast:2L}}}"));
		check(contract.getHoverName().getString().equals("Mercenary Reiksgard Landsknecht"), "the contract says " + contract.getHoverName().getString());
		Owner owner = absent();
		HiredNpc npc = NpcContractItem.hire(h.getLevel(), contract, h.absolutePos(MID), owner);
		check(npc != null && npc.subtype().equals("soldier") && npc.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET) && npc.levels().level("combat.soldier") == 4 && npc.getMaxHealth() == 32.0F && npc.food() == 6000
				&& npc.skin().getString("npcTypeName").equals("reiksgard.soldier.elite") && npc.owner().equals(owner), "came as " + npc.saveWithoutId(new CompoundTag()));
		check(!net.shadowmage.ancientwarfare.npc.trade.Offer.read(EncounterGameTests.snbt("{maxAvailable:1,currentAvailable:1,inputItems:[],outputItems:[{id:\"ancientwarfarenpc:npc_spawner\",count:1,slot:0,components:{\"minecraft:custom_data\":{npcType:\"faction.leader.elite\"}}}]}"), h.getLevel().registryAccess()).usable(),
				"sells somebody who cannot come");
		h.succeed();
	}

	// ---- death

	/** A12: with and without a town hall and with both settings either way, everything exists once: on the ground or with the town hall. */
	private static void death(GameTestHelper h, boolean hall, boolean keepGear, boolean keepPapers) {
		HiredNpc npc = hire(h, HiredKind.COMBAT, absent(), MID);
		TownHallBlockEntity town = null;
		if (hall) {
			h.setBlock(new BlockPos(2, 1, 2), AncientWarfareNpc.TOWN_HALL.get());
			town = (TownHallBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(2, 1, 2)));
			town.setOwner(npc.owner());
			town.call();
			check(npc.townHall() == town, "did not hear of the town hall");
		}
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
		npc.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
		npc.setPaper(HiredNpc.UPKEEP, upkeep(h, MID));
		int sword = lying(h, Items.GOLDEN_SWORD);
		int plate = lying(h, Items.GOLDEN_CHESTPLATE);
		int paper = lying(h, AncientWarfareNpc.UPKEEP_ORDER.get());
		Settings.set(AWNpcConfig.KEEP_EQUIPMENT, keepGear);
		Settings.set(AWNpcConfig.KEEP_ORDERS, keepPapers);
		try {
			kill(npc);
		}
		finally {
			Settings.set(AWNpcConfig.KEEP_EQUIPMENT, false);
			Settings.set(AWNpcConfig.KEEP_ORDERS, true);
		}
		boolean gearKept = hall && keepGear;
		boolean papersKept = hall && keepPapers;
		String what = "A12: town hall " + hall + ", gear " + keepGear + ", papers " + keepPapers + ": ";
		check(lying(h, Items.GOLDEN_SWORD) - sword == (gearKept ? 0 : 1) && lying(h, Items.GOLDEN_CHESTPLATE) - plate == (gearKept ? 0 : 1), what + "equipment on the ground");
		check(lying(h, AncientWarfareNpc.UPKEEP_ORDER.get()) - paper == (papersKept ? 0 : 1), what + "orders on the ground");
		if (hall) {
			check(town.fallen().size() == 1, what + "not on the list");
			town.forget();
			h.setBlock(new BlockPos(2, 1, 2), Blocks.AIR);
		}
		check(lying(h, Items.GOLDEN_SWORD) - sword == 1 && lying(h, Items.GOLDEN_CHESTPLATE) - plate == 1 && lying(h, AncientWarfareNpc.UPKEEP_ORDER.get()) - paper == 1, what + "after giving up not everything is there once");
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void nothingIsLostOrDoubledInDeath(GameTestHelper h) {
		for (int i = 0; i < 8; i++) {
			death(h, (i & 1) != 0, (i & 2) != 0, (i & 4) != 0);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 600)
	public static void priestsBringBackOnce(GameTestHelper h) {
		Owner owner = absent();
		h.setBlock(MID, AncientWarfareNpc.TOWN_HALL.get());
		TownHallBlockEntity hall = (TownHallBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(MID));
		hall.setOwner(owner);
		HiredNpc soldier = hire(h, HiredKind.COMBAT, owner, new BlockPos(6, 1, 4));
		soldier.setCustomName(Component.literal("Karl"));
		for (BlockPos at : List.of(new BlockPos(1, 1, 1), new BlockPos(7, 1, 7))) {
			hire(h, HiredKind.PRIEST, owner, at).setFood(6000);
		}
		hall.call();
		kill(soldier);
		check(hall.fallen().size() == 1, "not on the list");
		h.runAtTickTime(500, () -> {
			List<HiredNpc> back = new java.util.ArrayList<>(); // may have run after an enemy in another test
			for (Entity e : h.getLevel().getAllEntities()) {
				if (e instanceof HiredNpc n && n.kind() == HiredKind.COMBAT && n.isAlive() && n.owner() != null && n.owner().id().equals(owner.id())) {
					back.add(n);
				}
			}
			check(back.size() == 1 && back.get(0).getName().getString().equals("Karl") && hall.fallen().isEmpty(), "A13: " + back.size() + " came back, " + hall.fallen().size() + " on the list");
			h.succeed();
		});
	}

	// ---- saving

	@GameTest(template = EMPTY, batch = BATCH)
	public static void everythingIsSaved(GameTestHelper h) {
		HiredNpc npc = hire(h, HiredKind.COMBAT, absent(), MID);
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		ItemStack order = new ItemStack(AncientWarfareNpc.COMBAT_ORDER.get());
		Orders.addPoint(order, h.getLevel(), h.absolutePos(MID));
		Orders.addPoint(order, h.getLevel(), h.absolutePos(new BlockPos(1, 0, 1)));
		npc.setPaper(HiredNpc.ORDERS, order);
		npc.setFood(777);
		npc.addExperience(300);
		npc.setStandGround(true);
		npc.obey(CommandBatonItem.Mode.ATTACK, h.absolutePos(new BlockPos(1, 1, 1)), null);
		CompoundTag saved = npc.saveWithoutId(new CompoundTag());
		HiredNpc read = AncientWarfareNpc.HIRED.get(HiredKind.COMBAT).get().create(h.getLevel());
		read.load(saved);
		CompoundTag again = read.saveWithoutId(new CompoundTag());
		for (String key : List.of("owner", "ownerName", "food", "ordersStack", "home", "command", "levelingStats", "donotpursue", "HandItems")) {
			check(saved.contains(key) && saved.get(key).equals(again.get(key)), "A14: " + key + " was " + saved.get(key) + " and is " + again.get(key));
		}
		check(read.getAttributeBaseValue(Attributes.MAX_HEALTH) == 30.0D + npc.levels().level() && read.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) == npc.getAttributeBaseValue(Attributes.ATTACK_DAMAGE)
				&& read.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) > 1.0D, "A14: strength is lost");
		h.succeed();
	}

	// ---- what they do

	/** Sending soldiers is no way around a faction's anger, and it stays with the owner. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void ownersAnswerForTheirSoldiers(GameTestHelper h) {
		Owner owner = absent();
		HiredNpc soldier = hire(h, HiredKind.COMBAT, owner, MID);
		FactionNpc victim = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get(), new BlockPos(5, 1, 4));
		FactionNpc witness = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get(), new BlockPos(7, 1, 7));
		victim.join("empire");
		witness.join("empire");
		var standings = net.shadowmage.ancientwarfare.npc.faction.Standings.of(h.getLevel().getServer());
		int before = standings.get(owner.id(), "empire");
		check(before >= 0 && !witness.isEnemy(soldier) && !soldier.isEnemy(witness), "enemies from the start");
		victim.hurt(victim.damageSources().mobAttack(soldier), 1000.0F);
		check(!victim.isAlive() && standings.get(owner.id(), "empire") < before, "standing stayed at " + standings.get(owner.id(), "empire"));
		check(witness.isEnemy(soldier), "the witness does not mind");
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = "monstersHuntWorkers", timeoutTicks = 200)
	public static void monstersHuntWorkers(GameTestHelper h) {
		HiredNpc worker = hire(h, HiredKind.WORKER, absent(), new BlockPos(1, 1, 4));
		worker.setNoAi(true);
		h.spawn(EntityType.HUSK, new BlockPos(7, 1, 4));
		h.succeedWhen(() -> check(worker.getHealth() < worker.getMaxHealth(), "nobody has touched the worker"));
	}

	/** Alone, because the enemies of other tests would keep it from its duty. */
	@GameTest(template = EMPTY, batch = "patrolsWalkTheirRoute", timeoutTicks = 500)
	public static void patrolsWalkTheirRoute(GameTestHelper h) {
		HiredNpc npc = hire(h, HiredKind.COMBAT, absent(), new BlockPos(1, 1, 1));
		npc.setFood(6000);
		ItemStack order = new ItemStack(AncientWarfareNpc.COMBAT_ORDER.get());
		List<BlockPos> route = List.of(new BlockPos(1, 0, 1), new BlockPos(7, 0, 1), new BlockPos(7, 0, 7));
		route.forEach(p -> Orders.addPoint(order, h.getLevel(), h.absolutePos(p)));
		npc.setPaper(HiredNpc.ORDERS, order);
		Set<BlockPos> seen = new HashSet<>();
		h.onEachTick(() -> route.stream().filter(p -> npc.distanceToSqr(h.absolutePos(p.above()).getCenter()) < 5.0D).forEach(seen::add));
		h.succeedWhen(() -> check(seen.size() == 3, "seen " + seen.size() + " of 3 points"));
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void ordersAreWrittenAndChanged(GameTestHelper h) {
		OrderItem item = (OrderItem) AncientWarfareNpc.COMBAT_ORDER.get();
		ItemStack order = new ItemStack(item);
		for (int i = 0; i < Orders.MAX_POINTS + 5; i++) {
			check(Orders.addPoint(order, h.getLevel(), new BlockPos(i, 0, 0)) == i < Orders.MAX_POINTS, "point " + i);
		}
		item.change(order, OrderItem.Change.UP, 0);
		item.change(order, OrderItem.Change.DOWN, Orders.MAX_POINTS - 1);
		item.change(order, OrderItem.Change.REMOVE, -1);
		item.change(order, OrderItem.Change.REMOVE, 5000);
		check(Orders.Patrol.read(order).points().size() == Orders.MAX_POINTS && Orders.Patrol.read(order).points().get(0).getX() == 0, "a request out of range did something");
		item.change(order, OrderItem.Change.DOWN, 0);
		item.change(order, OrderItem.Change.REMOVE, 2);
		check(Orders.Patrol.read(order).points().subList(0, 3).equals(List.of(new BlockPos(1, 0, 0), new BlockPos(0, 0, 0), new BlockPos(3, 0, 0))), "wrong order: " + Orders.Patrol.read(order).points().subList(0, 3));
		OrderItem upkeep = (OrderItem) AncientWarfareNpc.UPKEEP_ORDER.get();
		ItemStack paper = upkeep(h, MID);
		for (int i = 0; i < 100; i++) {
			upkeep.change(paper, OrderItem.Change.LONGER, 0);
		}
		check(Orders.Upkeep.read(paper).amount() == Orders.MAX_UPKEEP, "eats without end");
		for (int i = 0; i < 7; i++) {
			upkeep.change(paper, OrderItem.Change.SIDE, 0);
		}
		check(Orders.Upkeep.read(paper).side() == null, "seven sides");
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void toolsMakeTheTrade(GameTestHelper h) {
		Map<Item, String> soldiers = Map.of(Items.IRON_SWORD, "soldier", Items.BOW, "archer", Items.APPLE, "medic", baton(CommandBatonItem.Mode.MOVE).getItem(), "commander", item("ancientwarfare", "iron_hammer"), "engineer", Items.AIR, "");
		Map<Item, String> workers = Map.of(Items.IRON_HOE, "farmer", Items.IRON_AXE, "lumberjack", Items.IRON_PICKAXE, "miner", item("ancientwarfare", "iron_hammer"), "craftsman", item("ancientwarfare", "iron_quill"), "researcher", Items.IRON_SWORD, "");
		soldiers.forEach((tool, trade) -> check(HiredKind.COMBAT.trade(new ItemStack(tool)).equals(trade), tool + " makes a " + HiredKind.COMBAT.trade(new ItemStack(tool))));
		workers.forEach((tool, trade) -> check(HiredKind.WORKER.trade(new ItemStack(tool)).equals(trade), tool + " makes a " + HiredKind.WORKER.trade(new ItemStack(tool))));
		for (String kind : List.of("combat", "worker", "priest")) {
			var recipe = h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("ancientwarfare", "npc/spawner_" + kind)).map(net.minecraft.world.item.crafting.RecipeHolder::value).orElse(null);
			check(recipe instanceof ResearchRecipe r && NpcContractItem.kind(r.getResultItem(h.getLevel().registryAccess())) == HiredKind.byName(kind), "no recipe for a " + kind);
		}
		h.succeed();
	}

	private static Item item(String mod, String name) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(mod, name));
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void experienceMakesStronger(GameTestHelper h) {
		HiredNpc npc = hire(h, HiredKind.COMBAT, absent(), MID);
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		Zombie victim = h.spawn(EntityType.ZOMBIE, new BlockPos(5, 1, 4));
		victim.setNoAi(true);
		victim.setHealth(0.1F);
		npc.doHurtTarget(victim);
		check(!victim.isAlive() && npc.levels().progress("combat.soldier") == 6 * 100 / 9, "one blow and one kill are six of nine points: " + npc.levels().progress("combat.soldier"));
		npc.addExperience(1_000_000);
		check(npc.levels().level() == 10 && npc.getMaxHealth() == 40.0F, "level " + npc.levels().level() + ", health " + npc.getMaxHealth());
		check(Math.abs(npc.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) - 1.5D) < 1.0E-6D, "damage " + npc.getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		check(npc.levels().level(npc.trade()) == 0 && npc.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) == 1.0D, "a master of the sword is one of the bow as well");
		FactionNpc other = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get(), new BlockPos(2, 1, 2));
		other.join("empire");
		double health = other.getAttributeBaseValue(Attributes.MAX_HEALTH);
		other.addExperience(9);
		check(other.getAttributeBaseValue(Attributes.MAX_HEALTH) == health + 1.0D, "people of factions learn nothing");
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 400)
	public static void soldiersHelpWorkers(GameTestHelper h) {
		Owner owner = absent();
		HiredNpc worker = hire(h, HiredKind.WORKER, owner, new BlockPos(1, 1, 4));
		HiredNpc soldier = hire(h, HiredKind.COMBAT, owner, new BlockPos(7, 1, 7));
		HiredNpc medic = hire(h, HiredKind.COMBAT, owner, new BlockPos(7, 1, 1));
		medic.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.APPLE));
		List.of(worker, soldier, medic).forEach(n -> n.setFood(6000));
		soldier.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
		worker.hurt(worker.damageSources().generic(), 10.0F);
		float wounded = worker.getHealth();
		LivingEntity zombie = h.spawn(EntityType.HUSK, new BlockPos(4, 1, 5));
		h.succeedWhen(() -> {
			check(!zombie.isAlive(), "the husk lives with " + zombie.getHealth());
			check(worker.isAlive() && worker.getHealth() > wounded, "nobody healed the worker: " + worker.getHealth());
		});
	}

	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
	public static void shieldsGoUpAndComeDown(GameTestHelper h) {
		HiredNpc npc = hire(h, HiredKind.COMBAT, absent(), MID);
		npc.setFood(6000);
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		npc.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
		Zombie enemy = h.spawn(EntityType.ZOMBIE, new BlockPos(6, 1, 4));
		enemy.setNoAi(true);
		tough(enemy);
		enemy.setTarget(npc);
		npc.setTarget(enemy);
		int[] up = {0};
		int[] longest = {0};
		int[] blows = {0};
		h.onEachTick(() -> {
			enemy.swing(InteractionHand.MAIN_HAND);
			npc.setTarget(enemy);
			up[0] = npc.shielding() ? up[0] + 1 : 0;
			longest[0] = Math.max(longest[0], up[0]);
			blows[0] = npc.melee().blows;
		});
		h.runAtTickTime(180, () -> {
			enemy.discard();
			check(longest[0] >= 15 && longest[0] <= 45, "the shield was up for " + longest[0] + " ticks");
			check(blows[0] >= 3, "struck only " + blows[0] + " times");
			h.succeed();
		});
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void ownPeopleCannotBeHurt(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 4));
		ServerPlayer stranger = player(h, new BlockPos(5, 1, 4));
		HiredNpc npc = hire(h, HiredKind.WORKER, Owner.of(owner), MID);
		DamageSource mine = npc.damageSources().playerAttack(owner);
		DamageSource theirs = npc.damageSources().playerAttack(stranger);
		check(!npc.hurt(mine, 5.0F), "the owner hurt his own worker");
		LAND.put(npc.blockPosition(), Verdict.DENY);
		check(!npc.hurt(theirs, 5.0F), "hurt by a player on land without fights");
		LAND.remove(npc.blockPosition());
		check(npc.hurt(theirs, 5.0F), "cannot be hurt at all");
		h.succeed();
	}

	@BeforeBatch(batch = "workersSleepAtNight")
	public static void nightfall(ServerLevel level) {
		level.setDayTime(14000L);
		level.updateSkyBrightness();
	}

	@AfterBatch(batch = "workersSleepAtNight")
	public static void morning(ServerLevel level) {
		level.setDayTime(1000L);
		level.updateSkyBrightness();
	}

	/** Two workers and one bed at home; a soldier stays up. In the morning the bed is free again. */
	@GameTest(template = EMPTY, batch = "workersSleepAtNight", timeoutTicks = 500)
	public static void workersSleepAtNight(GameTestHelper h) {
		BlockPos head = new BlockPos(6, 1, 6);
		var bed = Blocks.RED_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH);
		h.setBlock(head.north(), bed);
		h.setBlock(head, bed.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
		Owner owner = absent();
		HiredNpc[] people = {hire(h, HiredKind.WORKER, owner, new BlockPos(1, 1, 1)), hire(h, HiredKind.WORKER, owner, new BlockPos(2, 1, 1)), hire(h, HiredKind.COMBAT, owner, new BlockPos(3, 1, 1))};
		for (HiredNpc npc : people) {
			npc.setFood(6000);
			npc.setHome(h.absolutePos(MID));
		}
		h.runAtTickTime(300, () -> {
			check((people[0].isSleeping() ? 1 : 0) + (people[1].isSleeping() ? 1 : 0) == 1 && !people[2].isSleeping(), "asleep: " + people[0].isSleeping() + ", " + people[1].isSleeping() + ", soldier " + people[2].isSleeping());
			morning(h.getLevel());
		});
		h.runAtTickTime(400, () -> {
			check(!people[0].isSleeping() && !people[1].isSleeping() && !h.getBlockState(head).getValue(net.minecraft.world.level.block.BedBlock.OCCUPIED), "still in bed in the morning");
			h.succeed();
		});
	}

	/** Somebody is packed up in the middle of the night. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void bedsAreLeftClean(GameTestHelper h) {
		h.setBlock(new BlockPos(4, 1, 5), Blocks.RED_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
		HiredNpc npc = hire(h, HiredKind.WORKER, absent(), new BlockPos(2, 1, 2));
		npc.startSleeping(h.absolutePos(new BlockPos(4, 1, 5)));
		check(npc.isSleeping() && h.getBlockState(new BlockPos(4, 1, 5)).getValue(net.minecraft.world.level.block.BedBlock.OCCUPIED), "does not lie down");
		ItemStack contract = npc.packUp();
		check(!contract.isEmpty() && !h.getBlockState(new BlockPos(4, 1, 5)).getValue(net.minecraft.world.level.block.BedBlock.OCCUPIED), "the bed stays taken");
		h.succeed();
	}


	/** A look is one of ours, that of a player by name, or the usual one. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void looksAreChosen(GameTestHelper h) {
		ServerPlayer player = player(h, MID);
		HiredNpc npc = hire(h, HiredKind.WORKER, Owner.of(player), MID.east());
		NpcMenu menu = open(player, npc);
		menu.request(player, NpcMenu.Request.SKIN, "KuroNeko87");
		check(npc.skin().getString("skinTypeSelected").equals("player") && npc.skin().getString("playerName").equals("KuroNeko87"), "of a player: " + npc.skin());
		menu.request(player, NpcMenu.Request.SKIN, "a name that no player has");
		check(!npc.skin().getString("skinTypeSelected").equals("player"), "nonsense: " + npc.skin());
		menu.request(player, NpcMenu.Request.SKIN, "worker/one");
		check(npc.skin().getString("npcTypeName").equals("worker"), "one of ours: " + npc.skin());
		menu.request(player, NpcMenu.Request.SKIN, "");
		check(npc.skin().getString("skinTypeSelected").isEmpty(), "the usual one: " + npc.skin());
		h.succeed();
	}
}
