package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.access.Relation;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.api.HiredPeople;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem.Whereabouts;
import net.shadowmage.ancientwarfare.npc.item.NpcComponents;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;
import net.shadowmage.ancientwarfare.npc.menu.NpcMenu;
import net.shadowmage.ancientwarfare.npc.person.People;
import net.shadowmage.ancientwarfare.npc.town.TownHallBlockEntity;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.player;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.absent;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.at;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.baton;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.hire;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.kill;

/** Who somebody is stays the same, whatever happens to the body. The numbers I1 to I18 are those of docs/hired-people.md. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class PersonGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final String BATCH = HiredGameTests.BATCH;
	private static final BlockPos MID = new BlockPos(4, 1, 4);
	private static final BlockPos GOAL = new BlockPos(7, 0, 7);

	private static HiredNpc open(GameTestHelper h, ItemStack contract, Owner owner, BlockPos at) {
		HiredNpc npc = NpcContractItem.hire(h.getLevel(), contract, h.absolutePos(at), owner);
		check(npc != null, "nobody came out of the contract");
		return npc;
	}

	/** Adds or removes. */
	private static void click(ServerPlayer player, ItemStack baton, HiredNpc npc) {
		CommandBatonItem.point(player, baton, new EntityHitResult(npc));
	}

	private static boolean obeys(GameTestHelper h, ServerPlayer player, ItemStack baton, HiredNpc npc) {
		npc.obey(CommandBatonItem.Mode.CLEAR, null, null);
		CommandBatonItem.point(player, baton, at(h, GOAL));
		return npc.command() != null;
	}

	private static TownHallBlockEntity hall(GameTestHelper h, Owner owner) {
		BlockPos at = new BlockPos(1, 1, 1);
		h.setBlock(at, AncientWarfareNpc.TOWN_HALL.get());
		TownHallBlockEntity hall = (TownHallBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
		hall.setOwner(owner);
		return hall;
	}

	private static UUID body(GameTestHelper h, UUID person) {
		return People.of(h.getLevel().getServer()).body(person);
	}

	private static HiredNpc find(GameTestHelper h, UUID person) {
		return People.find(h.getLevel().getServer(), person);
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void packingKeepsThePerson(GameTestHelper h) {
		Set<UUID> all = new HashSet<>();
		for (HiredKind kind : HiredKind.values()) {
			HiredNpc npc = hire(h, kind, absent(), MID);
			npc.addExperience(500);
			UUID person = npc.person();
			check(person != null && all.add(person) && !person.equals(npc.getUUID()), "I1: no identity of its own: " + kind);
			Set<UUID> bodies = new HashSet<>(Set.of(npc.getUUID()));
			for (int i = 0; i < 5; i++) {
				CompoundTag levels = npc.portrait().getCompound("levelingStats");
				ItemStack contract = npc.packUp();
				check(HiredPeople.personIn(contract).equals(Optional.of(person)) && body(h, person) == null && find(h, person) == null, "I2: packed, but still about");
				npc = open(h, contract, absent(), MID);
				check(person.equals(npc.person()) && bodies.add(npc.getUUID()) && levels.equals(npc.portrait().getCompound("levelingStats")) && npc.levels().level() > 0, "I2: round " + i + " changed who it is or what it can do");
				check(find(h, person) == npc && npc.getUUID().equals(body(h, person)), "I2: not found after round " + i);
			}
			npc.discard();
			check(body(h, person) == null, "I2: gone, but still has a body");
		}
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void revivalKeepsThePerson(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 6));
		TownHallBlockEntity hall = hall(h, Owner.of(owner));
		HiredNpc priest = hire(h, HiredKind.PRIEST, Owner.of(owner), new BlockPos(7, 1, 1));
		HiredNpc soldier = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		soldier.addExperience(500);
		int level = soldier.levels().level();
		UUID person = soldier.person();
		ItemStack baton = baton(CommandBatonItem.Mode.MOVE);
		click(owner, baton, soldier);
		for (int i = 0; i < 3; i++) {
			hall.call();
			kill(soldier);
			check(hall.fallen().size() == 1 && !soldier.isRemoved() && body(h, person) == null && find(h, person) == null, "I3: the dead still count as here");
			check(CommandBatonItem.whereabouts(owner, person) == Whereabouts.GONE && CommandBatonItem.group(baton).equals(List.of(person)), "I3: the baton forgot the fallen");
			hall.revive(priest); // the old body is still falling over
			HiredNpc back = find(h, person);
			check(back != null && back != soldier && !back.getUUID().equals(soldier.getUUID()) && back.levels().level() == level && hall.fallen().isEmpty(), "I3: somebody else came back");
			soldier.discard();
			check(find(h, person) == back && back.getUUID().equals(body(h, person)), "I3: the old body took the new one along");
			check(obeys(h, owner, baton, back), "I4: does not listen after revival");
			soldier = back;
			soldier.setHealth(soldier.getMaxHealth());
		}
		h.succeed();
	}

	/** Packed up as well. A click on somebody else must not strike off those who are away. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void groupsRememberTheAbsent(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 6));
		HiredNpc a = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		HiredNpc b = hire(h, HiredKind.COMBAT, Owner.of(owner), new BlockPos(6, 1, 4));
		a.setCustomName(Component.literal("Anna"));
		UUID anna = a.person();
		ItemStack baton = baton(CommandBatonItem.Mode.MOVE);
		click(owner, baton, a);
		ItemStack contract = a.packUp();
		check(!obeys(h, owner, baton, b) && CommandBatonItem.whereabouts(owner, anna) == Whereabouts.GONE, "I5: commands without anybody");
		click(owner, baton, b);
		check(CommandBatonItem.group(baton).equals(List.of(anna, b.person())) && CommandBatonItem.members(baton).get(0).label().getString().equals("Anna"), "I5: the absent one was struck off: " + CommandBatonItem.members(baton));
		check(obeys(h, owner, baton, b), "I5: those present do not listen");
		a = open(h, contract, Owner.of(owner), MID);
		check(obeys(h, owner, baton, a), "I5: does not listen after unpacking");
		CommandBatonItem.setMode(baton, CommandBatonItem.Mode.MEMBERS);
		click(owner, baton, a);
		check(CommandBatonItem.group(baton).size() == 2, "I5: showing the list changed it");
		CommandBatonItem.setMode(baton, CommandBatonItem.Mode.MOVE);
		// The absent count, and can be removed one by one or all at once.
		HiredNpc last = hire(h, HiredKind.COMBAT, Owner.of(owner), new BlockPos(2, 1, 6));
		List<CommandBatonItem.Member> many = new java.util.ArrayList<>(CommandBatonItem.members(baton));
		while (many.size() < CommandBatonItem.MAX_GROUP) {
			many.add(new CommandBatonItem.Member(UUID.randomUUID(), Component.empty()));
		}
		baton.set(NpcComponents.BATON_GROUP, List.copyOf(many));
		click(owner, baton, last);
		check(CommandBatonItem.group(baton).size() == CommandBatonItem.MAX_GROUP && !CommandBatonItem.group(baton).contains(last.person()), "I6: the absent do not count");
		CommandBatonItem.leave(baton, Optional.of(many.get(40).person()));
		click(owner, baton, last);
		check(CommandBatonItem.group(baton).size() == CommandBatonItem.MAX_GROUP && CommandBatonItem.group(baton).contains(last.person()) && !CommandBatonItem.group(baton).contains(many.get(40).person()), "I6: no room after removing one");
		CommandBatonItem.leave(baton, Optional.empty());
		check(CommandBatonItem.group(baton).isEmpty(), "I6: not cleared");
		h.succeed();
	}

	/** Whoever dies without a town hall, or is given up there, stays on the list until the player strikes them off. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void theLostCanBeRemoved(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 6));
		ItemStack baton = baton(CommandBatonItem.Mode.MOVE);
		HiredNpc a = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		HiredNpc b = hire(h, HiredKind.COMBAT, Owner.of(owner), new BlockPos(6, 1, 4));
		click(owner, baton, a);
		click(owner, baton, b);
		kill(a);
		TownHallBlockEntity hall = hall(h, Owner.of(owner));
		hall.call();
		kill(b);
		check(hall.fallen().size() == 1, "not on the list of the fallen");
		hall.forget();
		check(CommandBatonItem.group(baton).size() == 2 && CommandBatonItem.whereabouts(owner, a.person()) == Whereabouts.GONE && CommandBatonItem.whereabouts(owner, b.person()) == Whereabouts.GONE, "I7: the lost are not shown as gone");
		CommandBatonItem.leave(baton, Optional.of(a.person()));
		check(CommandBatonItem.group(baton).equals(List.of(b.person())), "I7: not removed");
		CommandBatonItem.leave(baton, Optional.of(b.person()));
		check(CommandBatonItem.group(baton).isEmpty(), "I7: not removed");
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void soldPeopleListenToTheNewOwner(GameTestHelper h) {
		ServerPlayer seller = player(h, new BlockPos(3, 1, 6));
		ServerPlayer buyer = player(h, new BlockPos(5, 1, 6));
		HiredNpc npc = hire(h, HiredKind.COMBAT, Owner.of(seller), MID);
		UUID person = npc.person();
		ItemStack old = baton(CommandBatonItem.Mode.MOVE);
		click(seller, old, npc);
		npc.follow(seller);
		NpcMenu window = HiredGameTests.open(seller, npc);
		ItemStack contract = npc.packUp();
		npc = open(h, contract, Owner.of(buyer), MID);
		check(person.equals(npc.person()) && npc.owner().id().equals(buyer.getUUID()) && npc.following() == null && npc.command() == null, "I8: the new owner got somebody else, or old orders");
		check(!obeys(h, seller, old, npc) && CommandBatonItem.whereabouts(seller, person) == Whereabouts.NOT_YOURS && !HiredPeople.mayCommand(npc, seller), "I8: the seller still commands");
		check(!window.stillValid(seller), "I8: the seller's window still works");
		ItemStack fresh = baton(CommandBatonItem.Mode.MOVE);
		click(buyer, fresh, npc);
		check(obeys(h, buyer, fresh, npc), "I8: the buyer does not command");
		// Handed over without a contract, as another mod might.
		npc.follow(buyer);
		npc.obey(CommandBatonItem.Mode.SET_UPKEEP, h.absolutePos(MID), null);
		npc.setOwner(Owner.of(seller));
		check(person.equals(npc.person()) && npc.command() == null && npc.following() == null && npc.larder() == null, "I9: orders of the last owner go on");
		check(!obeys(h, buyer, fresh, npc) && obeys(h, seller, old, npc), "I9: the present owner decides");
		h.succeed();
	}

	/** As in creative mode, where a contract is not used up; also when nobody can see the first one. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void copiesArePeopleOfTheirOwn(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 6));
		owner.setGameMode(GameType.CREATIVE);
		HiredNpc npc = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		npc.addExperience(500);
		int level = npc.levels().level();
		UUID person = npc.person();
		ItemStack contract = npc.packUp();
		ItemStack before = contract.copy();
		owner.setItemInHand(InteractionHand.MAIN_HAND, contract);
		Set<UUID> people = new HashSet<>();
		for (int x : new int[] {1, 4, 7}) {
			contract.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, at(h, new BlockPos(x, 0, 2))));
			people.addAll(h.getLevel().getEntitiesOfClass(HiredNpc.class, new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(x, 1, 2)))).stream().filter(n -> n.levels().level() == level).map(HiredNpc::person).toList());
		}
		check(people.size() == 3 && people.contains(person) && ItemStack.isSameItemSameComponents(before, contract), "I10: " + people.size() + " people from three copies");
		// The first one's chunk goes to sleep.
		HiredNpc first = find(h, person);
		first.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
		check(find(h, person) == null && first.getUUID().equals(body(h, person)) && CommandBatonItem.whereabouts(owner, person) == Whereabouts.FAR, "I11: not known as asleep");
		HiredNpc copy = open(h, contract, Owner.of(owner), MID);
		check(!person.equals(copy.person()), "I11: the copy took the place of somebody asleep");
		h.succeed();
	}

	/** Something copied an entity with everything it is. Neither replaces the other, and nobody is removed. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void twinsDoNotPushEachOtherOut(GameTestHelper h) {
		Owner owner = absent();
		HiredNpc npc = hire(h, HiredKind.COMBAT, owner, MID);
		UUID person = npc.person();
		CompoundTag saved = npc.saveWithoutId(new CompoundTag());
		saved.remove("UUID");
		HiredNpc twin = AncientWarfareNpc.HIRED.get(HiredKind.COMBAT).get().create(h.getLevel());
		twin.load(saved);
		twin.moveTo(npc.getX() + 2, npc.getY(), npc.getZ());
		check(h.getLevel().addFreshEntity(twin) && person.equals(twin.person()), "the twin did not come");
		check(find(h, person) == npc && npc.getUUID().equals(body(h, person)) && !npc.isRemoved() && !twin.isRemoved(), "I12: the twin took over");
		// Asleep and awake again: still the first one, whoever comes first.
		npc.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
		check(find(h, person) == twin, "I12: nobody is found while the first one sleeps");
		CompoundTag asleep = npc.saveWithoutId(new CompoundTag());
		HiredNpc awake = AncientWarfareNpc.HIRED.get(HiredKind.COMBAT).get().create(h.getLevel());
		awake.load(asleep);
		check(h.getLevel().addFreshEntity(awake) && find(h, person) == awake, "I12: the first one lost its place");
		// Packing the twin does not free the person, and opening it makes somebody new.
		ItemStack contract = twin.packUp();
		check(awake.getUUID().equals(body(h, person)), "I12: packing the twin packed the first one");
		HiredNpc other = open(h, contract, owner, new BlockPos(6, 1, 6));
		check(!person.equals(other.person()) && find(h, person) == awake, "I12: still two of one");
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void contractsAreNeverUsedUpInVain(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 6));
		HiredNpc npc = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		UUID person = npc.person();
		ItemStack contract = npc.packUp();
		ItemStack before = contract.copy();
		owner.setItemInHand(InteractionHand.MAIN_HAND, contract);
		h.setBlock(new BlockPos(6, 1, 2), Blocks.STONE); // no room for the head
		contract.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, at(h, new BlockPos(6, 0, 2))));
		check(ItemStack.matches(before, contract) && find(h, person) == null && body(h, person) == null, "I13: used up without room: " + contract + ", " + find(h, person) + ", " + body(h, person));
		// Turned away by the game or another mod at the last moment.
		java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> no = e -> {
			if (e.getEntity() instanceof HiredNpc n && person.equals(n.person())) {
				e.setCanceled(true);
			}
		};
		net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, no);
		try {
			contract.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, at(h, new BlockPos(2, 0, 2))));
		}
		finally {
			net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(no);
		}
		check(ItemStack.matches(before, contract) && find(h, person) == null && body(h, person) == null, "I13: used up although turned away");
		contract.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, at(h, new BlockPos(2, 0, 2))));
		check(contract.isEmpty() && find(h, person) != null, "I13: does not come although there is room");
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH)
	public static void twoPlayersOnePerson(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 6));
		ServerPlayer mate = player(h, new BlockPos(5, 1, 6));
		HiredGameTests.relate(owner, mate, Relation.TEAM);
		HiredNpc npc = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		UUID person = npc.person();
		ItemStack one = baton(CommandBatonItem.Mode.MOVE);
		ItemStack two = baton(CommandBatonItem.Mode.MOVE);
		click(owner, one, npc);
		click(mate, two, npc);
		check(obeys(h, owner, one, npc) && obeys(h, mate, two, npc), "I14: not both command");
		ItemStack contract = npc.packUp();
		check(npc.packUp().isEmpty(), "I14: packed twice");
		npc.interact(mate, InteractionHand.MAIN_HAND);
		click(mate, two, npc); // the click was on its way when the other packed him up
		check(find(h, person) == null && body(h, person) == null && mate.containerMenu == mate.inventoryMenu, "I14: a packed one came back by a late click");
		// Both have the same contract, as two clicks in one moment.
		HiredNpc a = open(h, contract, Owner.of(owner), MID);
		HiredNpc b = open(h, contract, Owner.of(mate), new BlockPos(6, 1, 4));
		check(person.equals(a.person()) && !person.equals(b.person()) && find(h, person) == a, "I14: two of one person");
		h.succeed();
	}

	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 600)
	public static void journeysKeepThePerson(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(3, 1, 6));
		HiredNpc npc = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		npc.setNoAi(true);
		npc.setNoGravity(true);
		UUID person = npc.person();
		ItemStack baton = baton(CommandBatonItem.Mode.MOVE);
		click(owner, baton, npc);
		ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
		nether.setChunkForced(100, 100, true);
		net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(100, 100), 3).forEach(p -> nether.getChunk(p.x, p.z)); // test ticks are faster than the Nether is made
		Vec3 there = new Vec3(1608.5D, 200.0D, 1608.5D);
		h.startSequence().thenWaitUntil(() -> h.assertTrue(nether.isPositionEntityTicking(BlockPos.containing(there)), "the Nether is not ready")).thenExecute(() -> {
			npc.changeDimension(new DimensionTransition(nether, there, Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING));
			HiredNpc away = find(h, person);
			check(away != null && away != npc && away.level() == nether && away.getUUID().equals(body(h, person)), "I15: lost on the way");
			check(CommandBatonItem.whereabouts(owner, person) == Whereabouts.ELSEWHERE && !obeys(h, owner, baton, away), "I15: commanded across dimensions");
			Vec3 home = h.absolutePos(MID).getBottomCenter();
			away.changeDimension(new DimensionTransition(h.getLevel(), home, Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING));
			nether.setChunkForced(100, 100, false);
			HiredNpc back = find(h, person);
			check(back != null && back.level() == h.getLevel() && obeys(h, owner, baton, back), "I15: does not listen after coming home");
		}).thenSucceed();
	}

	/** Everything through the forms in which it is written to disk and sent. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void savingKeepsThePerson(GameTestHelper h) {
		var registries = h.getLevel().registryAccess();
		ServerPlayer owner = player(h, new BlockPos(3, 1, 6));
		HiredNpc npc = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		UUID person = npc.person();
		HiredNpc read = AncientWarfareNpc.HIRED.get(HiredKind.COMBAT).get().create(h.getLevel());
		read.load(npc.saveWithoutId(new CompoundTag()));
		check(person.equals(read.person()), "I16: another person after loading");
		// While somebody is in the world, commands that change data do not make them somebody else.
		CompoundTag edited = npc.saveWithoutId(new CompoundTag());
		edited.putUUID("person", UUID.randomUUID());
		npc.load(edited);
		check(person.equals(npc.person()) && find(h, person) == npc, "I16: exchanged while in the world");
		ItemStack baton = baton(CommandBatonItem.Mode.MOVE);
		click(owner, baton, npc);
		check(CommandBatonItem.group(ItemStack.parseOptional(registries, (CompoundTag) baton.save(registries))).equals(List.of(person)), "I16: the baton forgets when saved");
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), registries, net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
		ItemStack.STREAM_CODEC.encode(buf, baton);
		check(CommandBatonItem.members(ItemStack.STREAM_CODEC.decode(buf)).equals(CommandBatonItem.members(baton)), "I16: the baton forgets when sent");
		People again = People.read(People.of(h.getLevel().getServer()).save(new CompoundTag(), registries), registries);
		check(npc.getUUID().equals(again.body(person)), "I16: the list of bodies forgets");
		h.succeed();
	}

	/** Worlds of alpha 9 and before: entities, batons, contracts and town halls without persons. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void oldWorldsGetPersons(GameTestHelper h) {
		var registries = h.getLevel().registryAccess();
		ServerPlayer owner = player(h, new BlockPos(3, 1, 6));
		HiredNpc made = hire(h, HiredKind.COMBAT, Owner.of(owner), MID);
		made.addExperience(500);
		int level = made.levels().level();
		CompoundTag old = made.saveWithoutId(new CompoundTag());
		CompoundTag portrait = made.portrait();
		made.discard();
		old.remove("person");
		portrait.remove("person");
		UUID body = old.getUUID("UUID");
		// The baton as it was written then: a plain list of UUIDs.
		CompoundTag stack = (CompoundTag) baton(CommandBatonItem.Mode.MOVE).save(registries);
		ListTag ids = new ListTag();
		ids.add(UUIDUtil.CODEC.encodeStart(NbtOps.INSTANCE, body).getOrThrow());
		stack.getCompound("components").put("ancientwarfarenpc:baton_group", ids);
		ItemStack baton = ItemStack.parseOptional(registries, stack);
		check(CommandBatonItem.group(baton).equals(List.of(body)), "I17: the old baton is not read: " + stack);
		HiredNpc npc = AncientWarfareNpc.HIRED.get(HiredKind.COMBAT).get().create(h.getLevel());
		npc.load(old);
		check(h.getLevel().addFreshEntity(npc) && npc.person() != null && npc.levels().level() == level, "I17: lost something");
		UUID person = npc.person();
		// Packed up and then revived, all before the old baton is used for the first time.
		npc = open(h, npc.packUp(), Owner.of(owner), MID);
		check(!npc.getUUID().equals(body), "the body is the old one");
		TownHallBlockEntity hall = hall(h, Owner.of(owner));
		hall.call();
		kill(npc);
		hall.revive(hire(h, HiredKind.PRIEST, Owner.of(owner), new BlockPos(7, 1, 1)));
		npc = find(h, person);
		check(npc != null && npc.levels().level() == level && obeys(h, owner, baton, npc), "I17: the old baton has lost him");
		// Contracts and entries from before.
		ItemStack contract = NpcContractItem.of(HiredKind.COMBAT);
		NpcContractItem.setPortrait(contract, portrait);
		check(HiredPeople.personIn(contract).isEmpty(), "not an old contract");
		HiredNpc unpacked = open(h, contract, Owner.of(owner), new BlockPos(6, 1, 6));
		check(unpacked.person() != null && unpacked.levels().level() == level, "I17: an old contract lost something");
		hall.call();
		kill(unpacked);
		CompoundTag saved = hall.saveWithoutMetadata(registries);
		((CompoundTag) saved.getList("deathNotices", Tag.TAG_COMPOUND).get(0)).getCompound("portrait").remove("person");
		hall.loadWithComponents(saved, registries);
		Set<Integer> known = new HashSet<>();
		h.getLevel().getAllEntities().forEach(e -> known.add(e.getId()));
		hall.revive(hire(h, HiredKind.PRIEST, Owner.of(owner), new BlockPos(1, 1, 7)));
		List<HiredNpc> back = h.getLevel().getEntitiesOfClass(HiredNpc.class, new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(1, 1, 7))).inflate(1.0D), n -> n.kind() == HiredKind.COMBAT && !known.contains(n.getId()));
		check(back.size() == 1 && back.get(0).person() != null && back.get(0).levels().level() == level, "I17: an old entry lost something");
		h.succeed();
	}

	/** Buildings, spawners and summoned copies. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void otherMobsHaveNoPerson(GameTestHelper h) {
		Entity zombie = h.spawn(EntityType.ZOMBIE, MID);
		check(HiredPeople.personOf(zombie).isEmpty() && HiredPeople.ownerOf(zombie).isEmpty(), "I18: a zombie is a person");
		HiredNpc npc = hire(h, HiredKind.WORKER, absent(), new BlockPos(6, 1, 6));
		check(HiredPeople.personOf(npc).equals(Optional.of(npc.person())) && HiredPeople.ownerOf(npc).equals(Optional.of(npc.owner().id()))
				&& HiredPeople.find(h.getLevel().getServer(), npc.person()).equals(Optional.of(npc)), "I18: the public answers differ");
		CompoundTag horse = new CompoundTag();
		ListTag riders = new ListTag();
		CompoundTag rider = new CompoundTag();
		npc.save(rider);
		riders.add(rider);
		horse.put("Passengers", riders);
		check(rider.hasUUID("person") && rider.hasUUID("UUID"), "I18: nothing to take away");
		net.shadowmage.ancientwarfare.structure.building.BuildPlan.withoutIdentity(horse);
		check(!rider.contains("person") && !rider.contains("UUID") && rider.contains("levelingStats") == npc.portrait().contains("levelingStats"), "I18: a building would bring somebody a second time");
		h.succeed();
	}
}
