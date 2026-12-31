package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.api.HiredOrders;
import net.shadowmage.ancientwarfare.npc.api.HiredOrders.Answer;
import net.shadowmage.ancientwarfare.npc.api.HiredOrders.Task;
import net.shadowmage.ancientwarfare.npc.api.HiredPeople;
import net.shadowmage.ancientwarfare.npc.api.HiredPeople.Whereabouts;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcTask;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem.Mode;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;
import net.shadowmage.ancientwarfare.npc.person.People;
import net.shadowmage.ancientwarfare.npc.town.TownHallBlockEntity;

import java.util.UUID;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.player;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.absent;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.hire;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.kill;

/** Orders by other mods. The numbers O1 to O12 are those of docs/hired-people.md. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class OrdersGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final String BATCH = HiredGameTests.BATCH;
	private static final BlockPos MID = new BlockPos(4, 1, 4);
	private static final BlockPos FAR = new BlockPos(7, 1, 7);

	private static HiredNpc soldier(GameTestHelper h, Owner owner, BlockPos at) {
		HiredNpc npc = hire(h, HiredKind.COMBAT, owner, at);
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		npc.setFood(6000);
		return npc;
	}

	private static Zombie enemy(GameTestHelper h, BlockPos at) {
		Zombie zombie = h.spawn(EntityType.ZOMBIE, at);
		zombie.setNoAi(true);
		HiredGameTests.tough(zombie);
		return zombie;
	}

	private static Task post(GameTestHelper h, BlockPos at, boolean atOnce) {
		return new Task(UUID.randomUUID(), null, GlobalPos.of(h.getLevel().dimension(), h.absolutePos(at)), null, atOnce);
	}

	private static Task follow(ServerPlayer player) {
		return new Task(UUID.randomUUID(), player.getUUID(), null, null, false);
	}

	private static Task attack(Entity target, boolean atOnce) {
		return new Task(UUID.randomUUID(), null, null, target.getUUID(), atOnce);
	}

	private static boolean guards(HiredNpc npc) {
		return (npc.tasks() & NpcTask.GUARD.bit()) != 0;
	}

	private static double distance(GameTestHelper h, HiredNpc npc, BlockPos to) {
		return npc.position().subtract(Vec3.atBottomCenterOf(h.absolutePos(to))).horizontalDistance();
	}

	private static void is(Answer expected, Answer is, String what) {
		check(is == expected, what + ": " + is + " instead of " + expected);
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void onlySoldiersTakeTasks(GameTestHelper h) {
		Task task = post(h, FAR, false);
		for (HiredKind kind : HiredKind.values()) {
			HiredNpc npc = hire(h, kind, absent(), MID);
			npc.setFood(6000);
			boolean soldier = kind == HiredKind.COMBAT;
			check(HiredOrders.isSoldier(npc) == soldier && HiredOrders.canAttack(npc) == soldier, "O1: " + kind);
			is(soldier ? Answer.ON_IT : Answer.REFUSED, HiredOrders.give(npc, task), "O1: " + kind);
			npc.discard();
			check(!HiredOrders.isSoldier(npc) && HiredOrders.ask(npc, task.id()) == Answer.OTHER_TASK, "O1: gone, but listens");
		}
		HiredNpc medic = soldier(h, absent(), MID);
		medic.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(BuiltInRegistries.ITEM.getTag(HiredKind.MEDIC_TOOLS).orElseThrow().get(0)));
		check(HiredOrders.isSoldier(medic) && !HiredOrders.canAttack(medic), "O1: a medic attacks");
		Zombie zombie = enemy(h, FAR);
		is(Answer.REFUSED, HiredOrders.give(medic, attack(zombie, true)), "O1: a medic");
		check(!HiredOrders.isSoldier(zombie), "O1: a zombie");
		is(Answer.REFUSED, HiredOrders.give(medic, new Task(UUID.randomUUID(), null, GlobalPos.of(Level.NETHER, BlockPos.ZERO), null, false)), "O1: a post in the Nether");
		for (int wrong = 0; wrong < 2; wrong++) {
			try {
				new Task(UUID.randomUUID(), wrong == 0 ? null : UUID.randomUUID(), null, wrong == 0 ? null : UUID.randomUUID(), false);
				check(false, "O1: a task with " + wrong * 2 + " aims");
			}
			catch (IllegalArgumentException expected) {
				// as it should be
			}
		}
		h.succeed();
	}

	/** O2, O3: baton, player and tasks from outside in quick alternation; and old messages. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void theLastWordCounts(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 6));
		HiredNpc npc = soldier(h, Owner.of(owner), MID);
		Zombie zombie = enemy(h, FAR);
		for (int i = 0; i < 5; i++) {
			Task a = post(h, FAR, i % 2 == 0);
			npc.obey(Mode.MOVE, h.absolutePos(MID), null);
			is(Answer.ON_IT, HiredOrders.give(npc, a), "O2: after the baton");
			check(npc.command() == null && npc.following() == null, "O2: still does what the baton said");
			switch (i) {
				case 0 -> npc.obey(Mode.MOVE, h.absolutePos(MID), null);
				case 1 -> npc.obey(Mode.ATTACK, null, zombie);
				case 2 -> npc.obey(Mode.ATTACK, h.absolutePos(MID), null);
				case 3 -> npc.obey(Mode.CLEAR, null, null);
				default -> npc.follow(owner);
			}
			is(Answer.OTHER_TASK, HiredOrders.ask(npc, a.id()), "O2: after order " + i);
			check(i > 3 || npc.following() == null, "O2: follows");
		}
		Task first = post(h, MID, false);
		Task second = follow(owner);
		HiredOrders.give(npc, first);
		npc.obey(Mode.SET_HOME, h.absolutePos(MID), null);
		npc.obey(Mode.ATTACK, null, owner);
		is(Answer.ON_IT, HiredOrders.ask(npc, first.id()), "O2: a new home, or an order he refuses, is no new order");
		is(Answer.REFUSED, HiredOrders.give(npc, attack(owner, true)), "O2: his own master");
		is(Answer.ON_IT, HiredOrders.ask(npc, first.id()), "O2: refused, and lost what he had");
		HiredOrders.give(npc, second);
		HiredOrders.end(npc, first.id());
		HiredOrders.place(npc, first.id(), Vec3.ZERO, true);
		is(Answer.OTHER_TASK, HiredOrders.ask(npc, first.id()), "O3: the old one");
		is(Answer.ON_IT, HiredOrders.ask(npc, second.id()), "O3: an old message ended the new task");
		HiredOrders.end(npc, second.id());
		is(Answer.OTHER_TASK, HiredOrders.ask(npc, second.id()), "O3: after the end");
		h.succeed();
	}

	/** O4: with somebody asking it goes on, without it is over after 100 ticks. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 320)
	public static void tasksNobodyAsksAboutEnd(GameTestHelper h) {
		HiredNpc asked = soldier(h, absent(), new BlockPos(1, 1, 1));
		HiredNpc forgotten = soldier(h, absent(), new BlockPos(7, 1, 1));
		Task a = post(h, new BlockPos(1, 1, 7), false);
		Task b = post(h, new BlockPos(7, 1, 7), false);
		HiredOrders.give(asked, a);
		HiredOrders.give(forgotten, b);
		HiredOrders.place(forgotten, b.id(), null, true);
		h.onEachTick(() -> {
			if (h.getTick() % 90 == 0 && h.getTick() > 0) {
				is(Answer.ON_IT, HiredOrders.ask(asked, a.id()), "O4: asked every 90 ticks");
			}
		});
		h.runAtTickTime(95, () -> check(guards(forgotten), "O4: over too soon"));
		h.runAtTickTime(110, () -> {
			check(!guards(forgotten), "O4: still stands there");
			is(Answer.OTHER_TASK, HiredOrders.ask(forgotten, b.id()), "O4: nobody asked for 110 ticks");
		});
		h.runAtTickTime(300, () -> {
			check(distance(h, asked, new BlockPos(1, 1, 7)) < 3.0D, "O5: did not stay at his post: " + distance(h, asked, new BlockPos(1, 1, 7)));
			h.succeed();
		});
	}

	/** O5: a place beside the post, and one that moves. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 300)
	public static void placesInTheRanks(GameTestHelper h) {
		HiredNpc npc = soldier(h, absent(), MID);
		Task task = post(h, MID, false);
		HiredOrders.give(npc, task);
		BlockPos one = new BlockPos(1, 1, 7);
		BlockPos two = new BlockPos(7, 1, 1);
		h.onEachTick(() -> {
			HiredOrders.ask(npc, task.id());
			HiredOrders.place(npc, task.id(), h.getTick() < 200 ? Vec3.atBottomCenterOf(h.absolutePos(h.getTick() < 100 ? one : two)) : null, true);
		});
		h.runAtTickTime(99, () -> check(distance(h, npc, one) < 1.3D, "O5: first place missed by " + distance(h, npc, one)));
		h.runAtTickTime(199, () -> check(distance(h, npc, two) < 1.3D, "O5: second place missed by " + distance(h, npc, two)));
		h.runAtTickTime(290, () -> {
			check(distance(h, npc, MID) < 2.3D, "O5: not back at the post");
			h.succeed();
		});
	}

	/** O6: hungry he eats first, without anybody giving the task again. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 400)
	public static void theHungryEatFirst(GameTestHelper h) {
		boolean eat = AWNpcConfig.SOLDIERS_EAT.get();
		BlockPos chest = new BlockPos(1, 1, 7);
		HiredGameTests.larder(h, chest, 20);
		HiredNpc npc = soldier(h, absent(), MID);
		npc.setPaper(HiredNpc.UPKEEP, HiredGameTests.upkeep(h, chest));
		npc.setFood(npc.needsFood() ? 0 : 1);
		Task task = post(h, new BlockPos(7, 1, 1), true);
		Answer first = HiredOrders.give(npc, task);
		check(!eat || first == Answer.OWN_NEEDS_FIRST, "O6: hungry, but " + first);
		h.onEachTick(() -> {
			Answer now = HiredOrders.ask(npc, task.id());
			check(now == (npc.hungry() ? Answer.OWN_NEEDS_FIRST : Answer.ON_IT), "O6: " + now);
			if (h.getTick() > 20 && !npc.hungry() && distance(h, npc, new BlockPos(7, 1, 1)) < 2.0D) {
				check(!eat || npc.food() > 1000, "O6: went without eating");
				h.succeed();
			}
		});
	}

	/** O7: at once he leaves the fight, otherwise the fight comes first. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
	public static void atOnceLeavesTheFight(GameTestHelper h) {
		HiredNpc hurried = soldier(h, absent(), new BlockPos(1, 1, 1));
		HiredNpc calm = soldier(h, absent(), new BlockPos(7, 1, 1));
		Zombie a = enemy(h, new BlockPos(2, 1, 1));
		Zombie b = enemy(h, new BlockPos(7, 1, 2));
		hurried.setTarget(a);
		calm.setTarget(b);
		Task go = post(h, new BlockPos(1, 1, 7), true);
		Task later = post(h, new BlockPos(7, 1, 7), false);
		HiredOrders.give(hurried, go);
		HiredOrders.give(calm, later);
		boolean[] there = {false};
		h.onEachTick(() -> {
			HiredOrders.ask(hurried, go.id());
			is(Answer.ON_IT, HiredOrders.ask(calm, later.id()), "O7: calm");
			if (!there[0] && distance(h, hurried, new BlockPos(1, 1, 7)) < 2.3D) {
				there[0] = true;
				check(hurried.melee().blows == 0, "O7: fought on the way");
			}
			if (there[0] && calm.melee().blows > 0) {
				check(distance(h, calm, new BlockPos(7, 1, 7)) > 3.0D, "O7: went away from the fight");
				a.discard();
				b.discard();
				h.succeed();
			}
		});
	}

	/** O8: goes for the one he was told to attack and says when it is done. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
	public static void attacksWhoItIsTold(GameTestHelper h) {
		HiredNpc npc = soldier(h, absent(), new BlockPos(1, 1, 1));
		Zombie near = enemy(h, new BlockPos(2, 1, 1));
		Zombie far = enemy(h, FAR);
		npc.setTarget(near);
		Task task = attack(far, true);
		is(Answer.ON_IT, HiredOrders.give(npc, task), "O8");
		check(npc.getTarget() == far, "O8: goes for somebody else");
		h.runAtTickTime(20, () -> npc.setTarget(near));
		h.runAtTickTime(30, () -> {
			is(Answer.ON_IT, HiredOrders.ask(npc, task.id()), "O8");
			check(npc.getTarget() == far, "O8: drawn away");
			far.discard();
			is(Answer.DONE, HiredOrders.ask(npc, task.id()), "O8: the enemy is gone");
			is(Answer.DONE, HiredOrders.ask(npc, task.id()), "O8: asked twice");
			Task other = attack(near, true);
			HiredOrders.give(npc, other);
			HiredOrders.end(npc, other.id());
			check(npc.getTarget() == null, "O8: goes on after the end");
			near.discard();
			h.succeed();
		});
	}

	/** O9: a written patrol rests as long as he has a task. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 400)
	public static void patrolsRest(GameTestHelper h) {
		HiredNpc npc = soldier(h, absent(), MID);
		npc.setPaper(HiredNpc.ORDERS, HiredGameTests.patrol(h, new BlockPos(1, 0, 1), new BlockPos(1, 0, 7)));
		Task task = post(h, new BlockPos(7, 1, 4), false);
		HiredOrders.give(npc, task);
		h.onEachTick(() -> {
			if (h.getTick() < 150) {
				HiredOrders.ask(npc, task.id());
			}
		});
		h.runAtTickTime(149, () -> {
			check(distance(h, npc, new BlockPos(7, 1, 4)) < 2.3D, "O9: not at the post");
			HiredOrders.end(npc, task.id());
		});
		h.succeedWhen(() -> check(h.getTick() > 150 && distance(h, npc, new BlockPos(1, 1, 1)) < 2.5D, "O9: does not patrol again"));
	}

	/** O10: nothing is left of a task after packing, a sale, death, or in the saved data; O11: what is known about somebody. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void tasksBelongToTheBody(GameTestHelper h) {
		MinecraftServer server = h.getLevel().getServer();
		Owner owner = absent();
		HiredNpc npc = soldier(h, owner, MID);
		UUID person = npc.person();
		CompoundTag before = npc.saveWithoutId(new CompoundTag());
		Task task = post(h, FAR, false);
		HiredOrders.give(npc, task);
		check(npc.saveWithoutId(new CompoundTag()).equals(before), "O10: something of it is saved");
		check(HiredPeople.whereabouts(server, person) == Whereabouts.LOADED, "O11: loaded");
		ItemStack contract = npc.packUp();
		check(HiredPeople.whereabouts(server, person) == Whereabouts.PACKED, "O11: packed: " + HiredPeople.whereabouts(server, person));
		is(Answer.OTHER_TASK, HiredOrders.ask(npc, task.id()), "O10: packed");
		npc = NpcContractItem.hire(h.getLevel(), contract, h.absolutePos(MID), owner);
		check(person.equals(npc.person()) && HiredPeople.whereabouts(server, person) == Whereabouts.LOADED, "O11: back");
		is(Answer.OTHER_TASK, HiredOrders.ask(npc, task.id()), "O10: unpacked");
		HiredOrders.give(npc, task);
		npc.setOwner(absent());
		is(Answer.OTHER_TASK, HiredOrders.ask(npc, task.id()), "O10: sold");
		npc.setOwner(owner);

		BlockPos at = new BlockPos(1, 1, 1);
		h.setBlock(at, AncientWarfareNpc.TOWN_HALL.get());
		TownHallBlockEntity hall = (TownHallBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
		hall.setOwner(owner);
		hall.call();
		HiredOrders.give(npc, task);
		kill(npc);
		is(Answer.OTHER_TASK, HiredOrders.ask(npc, task.id()), "O10: fallen");
		is(Answer.REFUSED, HiredOrders.give(npc, task), "O10: fallen, but takes a new one");
		check(HiredPeople.whereabouts(server, person) == Whereabouts.FALLEN, "O11: fallen: " + HiredPeople.whereabouts(server, person));
		People again = People.read(People.of(server).save(new CompoundTag(), server.registryAccess()), server.registryAccess());
		check(again.gone(person) == People.Gone.FALLEN, "O11: forgotten after a restart");
		hall.forget();
		check(HiredPeople.whereabouts(server, person) == Whereabouts.DEAD, "O11: given up");
		HiredNpc other = soldier(h, absent(), FAR);
		kill(other);
		check(HiredPeople.whereabouts(server, other.person()) == Whereabouts.DEAD && HiredPeople.whereabouts(server, UUID.randomUUID()) == Whereabouts.UNKNOWN, "O11: dead, and nobody");
		h.succeed();
	}

	/** O12: an archer who keeps his place goes there first and then shoots, also when the place moves. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 300)
	public static void archersKeepTheirPlace(GameTestHelper h) {
		HiredNpc npc = soldier(h, absent(), MID);
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		Zombie zombie = enemy(h, new BlockPos(7, 1, 4));
		npc.setTarget(zombie);
		BlockPos one = new BlockPos(1, 1, 7);
		BlockPos two = new BlockPos(1, 1, 1);
		Task task = post(h, MID, false);
		HiredOrders.give(npc, task);
		float[] health = {0.0F};
		h.onEachTick(() -> {
			HiredOrders.ask(npc, task.id());
			HiredOrders.place(npc, task.id(), Vec3.atBottomCenterOf(h.absolutePos(h.getTick() < 140 ? one : two)), true);
		});
		for (int part = 0; part < 2; part++) {
			BlockPos to = part == 0 ? one : two;
			h.runAtTickTime(60 + part * 140, () -> {
				check(distance(h, npc, to) < 1.6D, "O12: not at his place, " + distance(h, npc, to));
				check(npc.getTarget() == zombie, "O12: has forgotten his enemy");
				health[0] = zombie.getHealth();
			});
			h.runAtTickTime(135 + part * 140, () -> {
				check(zombie.getHealth() < health[0], "O12: does not shoot from his place");
				check(distance(h, npc, to) < 2.1D, "O12: left his place");
			});
		}
		h.runAtTickTime(280, () -> {
			zombie.discard();
			h.succeed();
		});
	}

	/** O13: he gets to a point between blocks, and where he cannot get to he stops trying all the time, and an archer shoots from there. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 300)
	public static void nobodySearchesForEver(GameTestHelper h) {
		HiredNpc odd = soldier(h, absent(), new BlockPos(1, 1, 1));
		HiredNpc archer = soldier(h, absent(), new BlockPos(7, 1, 1));
		archer.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		BlockPos wall = new BlockPos(6, 1, 6);
		for (int x = 5; x <= 7; x++) {
			for (int z = 5; z <= 7; z++) {
				for (int y = 0; y <= 3; y++) {
					h.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
				}
			}
		}
		Zombie zombie = enemy(h, new BlockPos(1, 1, 7));
		Task a = post(h, MID, false);
		Task b = post(h, MID, false);
		HiredOrders.give(odd, a);
		HiredOrders.give(archer, b);
		Vec3 corner = Vec3.atLowerCornerOf(h.absolutePos(new BlockPos(3, 1, 4)));
		int[] moving = {0};
		h.onEachTick(() -> {
			HiredOrders.ask(odd, a.id());
			HiredOrders.place(odd, a.id(), corner, true);
			HiredOrders.ask(archer, b.id());
			HiredOrders.place(archer, b.id(), Vec3.atBottomCenterOf(h.absolutePos(wall)), true);
			if (h.getTick() > 150 && (odd.tasks() & NpcTask.MOVE.bit()) != 0) {
				moving[0]++;
			}
			if (h.getTick() == 150) {
				archer.setTarget(zombie);
			}
		});
		h.runAtTickTime(290, () -> {
			check(odd.position().subtract(corner).horizontalDistance() <= 1.0D, "O13: stands " + odd.position().subtract(corner).horizontalDistance() + " away");
			check(moving[0] < 10, "O13: under way in " + moving[0] + " of 140 ticks");
			check((archer.tasks() & NpcTask.MOVE.bit()) == 0, "O13: still tries to get into the wall");
			check(zombie.getHealth() < zombie.getMaxHealth(), "O13: does not shoot because he cannot get to his place");
			zombie.discard();
			h.succeed();
		});
	}

	/** O14: enemies too far from the post or the player are left alone, those beside the way are not, and orders to attack have no limit. */
	@GameTest(template = EMPTY, batch = "ancientwarfare_task_range")
	public static void nobodyRunsTooFar(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(1, 1, 1));
		HiredNpc npc = soldier(h, Owner.of(owner), new BlockPos(1, 1, 1));
		Zombie near = enemy(h, new BlockPos(1, 1, 3));
		Zombie far = enemy(h, FAR);
		int usual = AWNpcConfig.TASK_RANGE.get();
		try {
			Settings.set(AWNpcConfig.TASK_RANGE, 4);
			check(npc.canAttack(near) && npc.canAttack(far), "O14: limited without a task");
			npc.setTarget(far);
			for (Task task : new Task[] {post(h, new BlockPos(1, 1, 1), false), follow(owner)}) {
				npc.setTarget(far);
				HiredOrders.give(npc, task);
				check(npc.getTarget() == null && npc.canAttack(near) && !npc.canAttack(far), "O14: too far from the post or the player");
			}
			Task away = post(h, FAR, false);
			HiredOrders.give(npc, away);
			check(npc.canAttack(near) && npc.canAttack(far), "O14: on the way he must defend himself");
			npc.outside().walked(npc.position(), true);
			check(!npc.canAttack(near) && npc.canAttack(far), "O14: after he has been there");
			HiredOrders.give(npc, follow(owner));
			Task attack = attack(far, true);
			is(Answer.ON_IT, HiredOrders.give(npc, attack), "O14: an attack from outside");
			check(npc.getTarget() == far && npc.canAttack(far), "O14: an attack has no limit");
			HiredOrders.give(npc, follow(owner));
			npc.obey(Mode.ATTACK, null, far);
			check(npc.getTarget() == far && npc.canAttack(far), "O14: the baton has no limit");
			npc.setTarget(null);
			HiredOrders.give(npc, follow(owner));
			Settings.set(AWNpcConfig.TASK_RANGE, 0);
			check(npc.canAttack(far), "O14: 0 is no limit");
		}
		finally {
			Settings.set(AWNpcConfig.TASK_RANGE, usual);
		}
		h.succeed();
	}

	/** O11: who asks while the body is leaving gets the right answer. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void packedFromTheFirstMoment(GameTestHelper h) {
		HiredNpc npc = soldier(h, absent(), MID);
		UUID person = npc.person();
		Whereabouts[] heard = {null};
		java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent> listener = e -> {
			if (e.getEntity() == npc) {
				heard[0] = HiredPeople.whereabouts(h.getLevel().getServer(), person);
			}
		};
		net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent.class, listener);
		try {
			npc.packUp();
		}
		finally {
			net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listener);
		}
		check(heard[0] == Whereabouts.PACKED, "O11: while leaving: " + heard[0]);
		h.succeed();
	}
}
