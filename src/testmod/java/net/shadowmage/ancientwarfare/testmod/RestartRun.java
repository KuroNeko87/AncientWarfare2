package net.shadowmage.ancientwarfare.testmod;

import net.shadowmage.ancientwarfare.npc.item.Wanted;
import net.shadowmage.ancientwarfare.npc.item.Route;
import net.shadowmage.ancientwarfare.core.item.BackpackItem;
import net.shadowmage.ancientwarfare.core.init.AWCoreRegistries;
import net.shadowmage.ancientwarfare.core.api.TorqueTile;
import net.shadowmage.ancientwarfare.automation.mail.PostOffice;
import net.shadowmage.ancientwarfare.automation.mail.MailboxBlockEntity;
import net.shadowmage.ancientwarfare.automation.mail.Mailboxes;
import net.shadowmage.ancientwarfare.automation.warehouse.StorageBlockEntity;
import net.shadowmage.ancientwarfare.automation.warehouse.Storages;
import net.shadowmage.ancientwarfare.automation.torque.FlywheelBlockEntity;
import net.shadowmage.ancientwarfare.automation.torque.TorqueTier;
import net.shadowmage.ancientwarfare.automation.torque.Machines;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.Direction;
import net.shadowmage.ancientwarfare.automation.mine.QuarryBlockEntity;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.AncientWarfareAutomation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.npc.item.NpcComponents;
import net.shadowmage.ancientwarfare.npc.item.NpcContractItem;
import net.shadowmage.ancientwarfare.npc.person.People;
import net.shadowmage.ancientwarfare.npc.town.TownHallBlockEntity;

import java.util.List;
import java.util.UUID;

/**
 * -Dawtest.only=restart, twice on the same world. The first time it leaves four people behind: one in the world, one in a contract, one waiting for a priest,
 * and the priest, with a baton that knows them. The second time it looks for them. A quarry far away keeps its chunk loaded
 * and digs on after the restart, though nobody is there. Beside them are a full storage block, mail that is still under way, a flywheel, and a courier with goods. Each run ends with the line that the other tests end with.
 */
final class RestartRun {
	private static final BlockPos PLACE = new BlockPos(3208, -60, 3208);
	private static final Owner OWNER = new Owner(UUID.nameUUIDFromBytes("restart".getBytes()), "restart");
	private static final BlockPos QUARRY = new BlockPos(6408, -55, 6408);
	private static ServerLevel level;
	private static int wait;

	private RestartRun() {}

	static void start(ServerLevel in) {
		level = in;
		wait = 0;
		// Nothing of the place is loaded yet, so the copy is judged by what was saved alone.
		if (People.of(in.getServer()).body(OWNER.id()) == null && !in.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("restart.txt").toFile().exists()) {
			in.setChunkForced(200, 200, true);
			in.setChunkForced(400, 400, true); // until the quarry does it
		}
	}

	private static HiredNpc hire(HiredKind kind, int x, String name) {
		HiredNpc npc = NpcContractItem.hire(level, NpcContractItem.of(kind), PLACE.offset(x, 0, 2), OWNER);
		npc.setCustomName(Component.literal(name));
		npc.addExperience(500);
		npc.setNoAi(true);
		return npc;
	}

	private static MailboxBlockEntity mailbox(int x) {
		BlockPos pos = PLACE.offset(x, 0, -6);
		if (!(level.getBlockEntity(pos) instanceof MailboxBlockEntity)) {
			level.setBlockAndUpdate(pos, Mailboxes.MAILBOX.get().defaultBlockState());
		}
		return (MailboxBlockEntity) level.getBlockEntity(pos);
	}

	static void tick() {
		if (level == null) {
			return;
		}
		wait++;
		java.nio.file.Path file = level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("restart.txt");
		try {
			if (java.nio.file.Files.exists(file) ? look(java.nio.file.Files.readAllLines(file)) : prepare(file)) {
				end(null);
			}
		}
		catch (Exception | AssertionError e) {
			end(e);
		}
	}

	private static void end(Throwable problem) {
		if (problem != null) {
			problem.printStackTrace();
			System.out.println("restart failed! " + problem.getMessage());
		}
		System.out.println("AWTEST DONE: 1 tests, " + (problem == null ? 0 : 1) + " failed");
		level.getServer().halt(false);
		level = null;
	}

	private static void check(boolean right, String otherwise) {
		if (!right) {
			throw new AssertionError(otherwise);
		}
	}

	private static boolean prepare(java.nio.file.Path file) throws java.io.IOException {
		if (wait == 40) {
			level.setBlockAndUpdate(QUARRY, AncientWarfareAutomation.QUARRY.get().defaultBlockState());
			QuarryBlockEntity quarry = (QuarryBlockEntity) level.getBlockEntity(QUARRY);
			quarry.begin(OWNER, net.minecraft.core.Direction.SOUTH);
			quarry.improve(SiteUpgrade.QUARRY_CHUNK_LOADER);
		}
		if (wait == 40) {
			level.setBlockAndUpdate(PLACE.offset(-4, 0, -4), Machines.FLYWHEELS.get(TorqueTier.HEAVY).get().defaultBlockState());
			level.setBlockAndUpdate(PLACE.offset(-4, 1, -4), Machines.CONTROLLERS.get(TorqueTier.HEAVY).get().defaultBlockState());
		}
		if (wait > 60 && wait < 110 && level.getBlockEntity(PLACE.offset(-4, 1, -4)) instanceof TorqueTile controller) {
			for (Direction d : Direction.values()) {
				controller.addTorque(d, 50.0D);
			}
		}
		if (wait == 110) {
			mailbox(0).call("restart from");
			MailboxBlockEntity to = mailbox(4);
			to.call("restart to");
			mailbox(0).sendTo("restart to");
			mailbox(0).outgoing.setStackInSlot(0, new ItemStack(Items.EMERALD, 33));
			level.setBlockAndUpdate(PLACE.offset(-6, 0, 0), Storages.LARGE.get().defaultBlockState());
			((StorageBlockEntity) level.getBlockEntity(PLACE.offset(-6, 0, 0))).insert(new ItemStack(Items.WHEAT), 1700, false);
			HiredNpc courier = hire(HiredKind.COURIER, -3, "courier");
			ItemStack pack = new ItemStack(AWCoreRegistries.BACKPACKS.get(3).get());
			BackpackItem.handler(pack).insertItem(35, new ItemStack(Items.BREAD, 20), false);
			courier.setItemSlot(EquipmentSlot.MAINHAND, pack);
			ItemStack order = new ItemStack(AncientWarfareNpc.ROUTING_ORDER.get());
			order.set(NpcComponents.ROUTE, new Route(level.dimension().location(), List.of(new Route.Point(PLACE, Direction.UP, Route.Way.TAKE_MINIMUM, true, false, List.of(new Wanted(new ItemStack(Items.STONE), 3000, null))))));
			courier.setPaper(HiredNpc.ORDERS, order);
		}
		if (wait < 120) {
			return false;
		}
		PostOffice office = PostOffice.of(level.getServer());
		check(office.underWay(null, "restart to") == 1, "mail under way: " + office.underWay(null, "restart to"));
		double stored = ((FlywheelBlockEntity) level.getBlockEntity(PLACE.offset(-4, 0, -4))).energy();
		check(stored > 1000.0D, "the flywheel has " + stored);
		QuarryBlockEntity quarry = (QuarryBlockEntity) level.getBlockEntity(QUARRY);
		check(quarry.keptChunks().size() == 1, "the quarry keeps " + quarry.keptChunks());
		quarry.addEnergyFromWorker(3.0D); // it stops before it can use this
		level.setChunkForced(400, 400, false);
		level.setBlockAndUpdate(PLACE, AncientWarfareNpc.TOWN_HALL.get().defaultBlockState());
		TownHallBlockEntity hall = (TownHallBlockEntity) level.getBlockEntity(PLACE);
		hall.setOwner(OWNER);
		HiredNpc stays = hire(HiredKind.WORKER, 0, "stays");
		HiredNpc packed = hire(HiredKind.COMBAT, 2, "packed");
		HiredNpc fallen = hire(HiredKind.COMBAT, 4, "fallen");
		HiredNpc priest = hire(HiredKind.PRIEST, 6, "priest");
		ItemStack baton = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(AncientWarfareNpc.id("iron_command_baton")));
		baton.set(NpcComponents.BATON_GROUP, List.of(stays, packed, fallen).stream().map(n -> new CommandBatonItem.Member(n.person(), n.getName())).toList());
		ItemStack copy = NpcContractItem.of(HiredKind.WORKER);
		NpcContractItem.setPortrait(copy, stays.portrait());
		hall.call();
		fallen.hurt(fallen.damageSources().fellOutOfWorld(), 10000.0F);
		check(hall.fallen().size() == 1, "nobody is waiting for the priest");
		level.setBlockAndUpdate(PLACE.above(3), Blocks.CHEST.defaultBlockState());
		ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(PLACE.above(3));
		chest.setItem(0, packed.packUp());
		chest.setItem(1, baton);
		// The copy lies in a loaded place, far from the original.
		level.getChunk(0, 0);
		level.setBlockAndUpdate(new BlockPos(8, -50, 8), Blocks.CHEST.defaultBlockState());
		((ChestBlockEntity) level.getBlockEntity(new BlockPos(8, -50, 8))).setItem(0, copy);
		java.nio.file.Files.write(file, List.of(stays.person().toString(), stays.getUUID().toString(), packed.person().toString(), packed.getUUID().toString(), fallen.person().toString(), fallen.getUUID().toString(), priest.person().toString(),
				String.valueOf(stays.levels().level()), String.valueOf(stored)));
		level.setChunkForced(200, 200, false);
		System.out.println("AWRESTART prepared");
		return true;
	}

	private static boolean look(List<String> notes) {
		UUID stays = UUID.fromString(notes.get(0));
		UUID packed = UUID.fromString(notes.get(2));
		UUID fallen = UUID.fromString(notes.get(4));
		var server = level.getServer();
		if (wait == 1) {
			check(People.find(server, stays) == null && UUID.fromString(notes.get(1)).equals(People.of(server).body(stays)), "the one who stayed is not known as asleep");
			check(!People.hasBody(server, packed) && !People.hasBody(server, fallen), "the packed or the fallen one has a body");
			ItemStack copy = ((ChestBlockEntity) level.getBlockEntity(new BlockPos(8, -50, 8))).getItem(0);
			check(stays.equals(NpcContractItem.person(copy)), "the copied contract is not there");
			HiredNpc other = NpcContractItem.hire(level, copy, new BlockPos(8, -60, 8), OWNER);
			check(other != null && !stays.equals(other.person()), "the copy took the place of somebody asleep");
			other.discard();
			level.setChunkForced(200, 200, true);
		}
		if (wait < 80) {
			return false;
		}
		check(level.isLoaded(QUARRY) && !level.getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(400, 400)), "nothing kept the chunk of the quarry loaded");
		QuarryBlockEntity quarry = (QuarryBlockEntity) level.getBlockEntity(QUARRY);
		int dug = java.util.stream.IntStream.range(0, quarry.main.getSlots()).map(i -> quarry.main.getStackInSlot(i).getCount()).sum();
		check(dug == 3 && quarry.energy() == 0.0D, "the quarry dug " + dug + " blocks after the restart, energy " + quarry.energy());
		check(((StorageBlockEntity) level.getBlockEntity(PLACE.offset(-6, 0, 0))).count(new ItemStack(Items.WHEAT)) == 1700, "the storage block lost something");
		MailboxBlockEntity to = (MailboxBlockEntity) level.getBlockEntity(PLACE.offset(4, 0, -6));
		check(to.arrived.getStackInSlot(0).is(Items.EMERALD) && to.arrived.getStackInSlot(0).getCount() == 33 && PostOffice.of(server).underWay(null, "restart to") == 0, "the mail did not arrive: " + to.arrived.getStackInSlot(0));
		double was = Double.parseDouble(notes.get(8));
		double now = ((FlywheelBlockEntity) level.getBlockEntity(PLACE.offset(-4, 0, -4))).energy();
		check(now > was * 0.95D && now <= was + 400.0D, "the flywheel had " + was + " and has " + now);
		HiredNpc courier = level.getEntitiesOfClass(HiredNpc.class, new net.minecraft.world.phys.AABB(PLACE).inflate(12.0D), n -> n.kind() == HiredKind.COURIER).get(0);
		Route route = Route.read(courier.paper(HiredNpc.ORDERS));
		check(BackpackItem.handler(courier.getMainHandItem()).getStackInSlot(35).getCount() == 20 && route.points().size() == 1 && route.points().get(0).things().get(0).amount() == 3000 && route.points().get(0).way() == Route.Way.TAKE_MINIMUM, "the courier lost his goods or his order");
		int skill = Integer.parseInt(notes.get(7));
		HiredNpc same = People.find(server, stays);
		check(same != null && same.getUUID().toString().equals(notes.get(1)) && same.levels().level() == skill, "the one who stayed is another");
		ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(PLACE.above(3));
		check(CommandBatonItem.group(chest.getItem(1)).equals(List.of(stays, packed, fallen)), "the baton forgot somebody");
		HiredNpc out = NpcContractItem.hire(level, chest.getItem(0), PLACE.offset(2, 0, 2), OWNER);
		check(out != null && packed.equals(out.person()) && !out.getUUID().toString().equals(notes.get(3)) && out.levels().level() == skill, "somebody else came out of the contract");
		TownHallBlockEntity hall = (TownHallBlockEntity) level.getBlockEntity(PLACE);
		check(hall.fallen().size() == 1, "the town hall forgot the fallen");
		hall.revive(People.find(server, UUID.fromString(notes.get(6))));
		HiredNpc back = People.find(server, fallen);
		check(back != null && !back.getUUID().toString().equals(notes.get(5)) && back.levels().level() == skill && back.getName().getString().equals("fallen"), "somebody else was revived");
		System.out.println("AWRESTART found everybody");
		return true;
	}
}
