package net.shadowmage.ancientwarfare.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.access.Access;
import net.shadowmage.ancientwarfare.core.access.Verdict;
import net.shadowmage.ancientwarfare.core.crafting.ResearchRecipe;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.legacy.OldVehicles;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.config.AWVehicleConfig;
import net.shadowmage.ancientwarfare.vehicle.data.Ballistics;
import net.shadowmage.ancientwarfare.vehicle.data.Stats;
import net.shadowmage.ancientwarfare.vehicle.data.VehicleData;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Bay;
import net.shadowmage.ancientwarfare.vehicle.entity.Missile;
import net.shadowmage.ancientwarfare.vehicle.entity.Shooter;
import net.shadowmage.ancientwarfare.vehicle.entity.Vehicle;
import net.shadowmage.ancientwarfare.vehicle.menu.VehicleMenu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class VehicleGameTests {
	private static final String WIDE = "gametest/wide";

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new GameTestAssertException(message);
		}
	}

	private static Item item(String name) {
		return BuiltInRegistries.ITEM.getOptional(AncientWarfareVehicle.id(name)).orElseThrow(() -> new GameTestAssertException("no item " + name));
	}

	static VehicleData data(String kind, int level) {
		return new VehicleData(AncientWarfareVehicle.id(kind), level, Optional.empty());
	}

	private static Vehicle put(GameTestHelper h, String kind, double x, double y, double z, float yaw) {
		Vehicle v = Vehicle.create(h.getLevel(), data(kind, 1));
		Vec3 at = h.absoluteVec(new Vec3(x, y, z));
		v.moveTo(at.x, at.y, at.z, yaw, 0);
		h.getLevel().addFreshEntity(v);
		return v;
	}

	private static void floor(GameTestHelper h) {
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
				h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
			}
		}
	}

	/** Nothing may lie about for the next test. */
	private static void done(GameTestHelper h) {
		h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, h.getBounds().inflate(8), e -> e instanceof ItemEntity || e instanceof Vehicle || e instanceof Missile).forEach(net.minecraft.world.entity.Entity::discard);
		h.succeed();
	}

	private static int lying(GameTestHelper h, Item item) {
		return h.getLevel().getEntitiesOfClass(ItemEntity.class, h.getBounds().inflate(2)).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	/** 21 kinds in five materials, 186 recipes, and everything they name exists. */
	@GameTest(template = WIDE)
	public static void allOfOldVehiclesAreThere(GameTestHelper h) {
		List<String> wrong = new ArrayList<>();
		check(Vehicles.AMMUNITION.all().size() == 51 && Vehicles.KINDS.all().size() == 21 && Vehicles.UPGRADES.all().size() == 10 && Vehicles.MATERIALS.all().size() == 2, Vehicles.KINDS.all().keySet() + " " + Vehicles.UPGRADES.all().keySet());
		Vehicles.KINDS.all().forEach((id, kind) -> {
			if (kind.levels() != 5) {
				wrong.add(id + " has " + kind.levels() + " materials");
			}
			List<ResourceLocation> named = new ArrayList<>(kind.ammunition());
			named.addAll(kind.oversized());
			named.addAll(kind.upgrades());
			named.addAll(kind.engineers().ammunition());
			if (kind.weapon() != null) {
				for (var sound : new Vehicles.Sound[] {kind.weapon().fire(), kind.weapon().reloading()}) {
					if (sound != null && !BuiltInRegistries.SOUND_EVENT.containsKey(sound.sound())) {
						wrong.add(id + " sounds like " + sound.sound());
					}
				}
			}
			named.stream().filter(i -> !BuiltInRegistries.ITEM.containsKey(i)).forEach(i -> wrong.add(id + " takes " + i));
			kind.upgrades().stream().filter(i -> Vehicles.UPGRADES.get(i) == null).forEach(i -> wrong.add(i + " does nothing"));
			for (int level = 0; level < 5; level++) {
				Vehicle v = Vehicle.create(h.getLevel(), new VehicleData(id, level, Optional.of(7.0F)));
				Vec3 at = h.absoluteVec(new Vec3(8, 3, 8));
				v.moveTo(at.x, at.y, at.z, 30, 0);
				CompoundTag saved = new CompoundTag();
				v.save(saved);
				Vehicle again = (Vehicle) EntityType.create(saved, h.getLevel()).orElseThrow();
				if (!again.id().equals(id) || again.materialLevel() != level || again.health() != 7 || again.getBbWidth() != kind.width() || again.getBbHeight() != kind.height() || again.getYRot() != 30) {
					wrong.add(id + " " + level + " came back as " + again.id() + " " + again.materialLevel() + " " + again.health() + " " + again.getBbWidth());
				}
			}
		});
		var recipes = h.getLevel().getRecipeManager().getRecipes().stream().filter(r -> r.value() instanceof ResearchRecipe rr && rr.counted() != null).toList();
		check(recipes.size() == 186, recipes.size() + " recipes");
		long made = recipes.stream().map(r -> r.value().getResultItem(h.getLevel().registryAccess()).get(AncientWarfareVehicle.DATA.get())).filter(d -> d != null && Vehicles.KINDS.get(d.kind()) != null).distinct().count();
		check(made == 105, made + " vehicles can be made");
		check(wrong.isEmpty(), wrong.toString());
		done(h);
	}

	/** After enough time each is as fast as its file says, and never faster. */
	@GameTest(template = WIDE)
	public static void speedsAreThoseOfOld(GameTestHelper h) {
		float ahead = 0;
		float back = 0;
		float turn = 0;
		for (int i = 0; i < 600; i++) {
			ahead = Vehicle.rolling(ahead, 1, 0.2F, true);
			back = Vehicle.rolling(back, -1, 0.2F, true);
			turn = Vehicle.turning(turn, 1, 1.5F);
		}
		check(ahead > 0.195F && ahead <= 0.2F && back < -0.117F && back >= -0.12F && turn > 1.45F && turn <= 1.5F, ahead + " " + back + " " + turn);
		for (int i = 0; i < 120; i++) {
			ahead = Vehicle.rolling(ahead, 0, 0.2F, true);
			turn = Vehicle.turning(turn, 0, 1.5F);
		}
		check(ahead == 0 && turn == 0, "does not stop");
		check(Vehicle.rolling(0, 1, 0, true) == 0, "a stand drives");
		// Armor makes heavy, iron bearings make fast.
		Vehicles.Kind kind = Vehicles.KINDS.get(AncientWarfareVehicle.id("catapult_mobile"));
		Stats plain = Stats.of(kind, 1, List.of());
		Stats more = Stats.of(kind, 1, List.of(Vehicles.UPGRADES.get(AncientWarfareVehicle.id("armor_iron")), Vehicles.UPGRADES.get(AncientWarfareVehicle.id("vehicle_upgrade_speed"))));
		check(plain.drag() == 1 && more.drag() < 1 && more.speed() > plain.speed() && more.general() == 7 && more.explosion() == 2.5F && plain.general() == 0, more.toString());
		done(h);
	}

	@GameTest(template = WIDE, batch = "vehicles_drive", timeoutTicks = 260)
	public static void playersDrive(GameTestHelper h) {
		floor(h);
		ServerPlayer player = EncounterGameTests.player(h, new BlockPos(3, 2, 2));
		ServerPlayer other = EncounterGameTests.player(h, new BlockPos(12, 2, 12));
		player.setItemInHand(InteractionHand.MAIN_HAND, AncientWarfareVehicle.stack(data("catapult_mobile", 1)));
		player.setYRot(0);
		player.setXRot(90);
		player.gameMode.useItem(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		List<Vehicle> put = h.getLevel().getEntitiesOfClass(Vehicle.class, h.getBounds());
		check(put.size() == 1 && player.getMainHandItem().isEmpty(), "not put down: " + player.getMainHandItem());
		Vehicle v = put.getFirst();
		v.interact(player, InteractionHand.MAIN_HAND);
		check(v.isSettingUp() && !player.isPassenger(), "used before it stands");
		h.runAtTickTime(110, () -> {
			h.setBlock(new BlockPos(3, 2, 6), Blocks.SHORT_GRASS);
			v.interact(player, InteractionHand.MAIN_HAND);
			check(!v.isSettingUp() && player.getVehicle() == v && v.driver() == player && v.getControllingPassenger() == null, "nobody sits on it");
			v.interact(other, InteractionHand.MAIN_HAND);
			check(!other.isPassenger(), "two on one seat");
			v.steer(other, -1, 0, 0, 0);
			v.steer(player, 1, 0, 0, 0);
		});
		double[] from = {0};
		h.runAtTickTime(112, () -> from[0] = v.getZ());
		h.runAtTickTime(180, () -> {
			double way = v.getZ() - from[0];
			check(way > 3 && Math.abs(v.getX() - h.absoluteVec(new Vec3(3.5, 0, 0)).x) < 0.3, "drove " + way);
			check(Math.abs(player.getZ() - v.getZ()) < 2 && player.getY() > v.getY(), "the driver stays behind");
			h.assertBlockPresent(Blocks.DIRT, new BlockPos(3, 1, 5));
			check(!h.getBlockState(new BlockPos(3, 2, 6)).is(Blocks.SHORT_GRASS), "grass still stands");
			v.steer(player, 0, 1, 0, 0);
		});
		h.runAtTickTime(220, () -> {
			check(v.getYRot() > 10 && !player.getAbilities().mayfly, "turned to " + v.getYRot());
			player.stopRiding();
			check(h.getLevel().noCollision(player) && !v.getBoundingBox().intersects(player.getBoundingBox()), "gets off into something");
			done(h);
		});
	}

	@GameTest(template = WIDE, batch = "vehicles_sail", timeoutTicks = 200)
	public static void boatsFloat(GameTestHelper h) {
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				boolean rim = x == 0 || z == 0 || x == 15 || z == 15;
				for (int y = 0; y < 4; y++) {
					h.setBlock(new BlockPos(x, y, z), rim || y == 0 ? Blocks.STONE : Blocks.WATER);
				}
			}
		}
		Vehicle boat = put(h, "boat_transport", 5, 4.2, 4, 0);
		ServerPlayer player = EncounterGameTests.player(h, new BlockPos(5, 5, 4));
		double water = h.absoluteVec(new Vec3(0, 3.9, 0)).y;
		h.runAtTickTime(60, () -> {
			check(boat.getY() < water && boat.getBoundingBox().maxY > water, "floats at " + (boat.getY() - water));
			player.startRiding(boat);
			boat.steer(player, 1, 0, 0, 0);
		});
		h.runAtTickTime(115, () -> {
			check(boat.getZ() > h.absoluteVec(new Vec3(0, 0, 6)).z && boat.getY() < water && boat.getBoundingBox().maxY > water, "sailed to " + (boat.getZ() - h.absoluteVec(Vec3.ZERO).z));
			done(h);
		});
	}

	@GameTest(template = WIDE, batch = "vehicles_window")
	public static void bayTakesWhatBelongsThere(GameTestHelper h) {
		floor(h);
		Vehicle v = put(h, "catapult_stand", 5, 2, 5, 0);
		ServerPlayer player = EncounterGameTests.player(h, new BlockPos(5, 2, 8));
		player.setShiftKeyDown(true);
		v.interact(player, InteractionHand.MAIN_HAND);
		check(player.containerMenu instanceof VehicleMenu, "no window");
		VehicleMenu menu = (VehicleMenu) player.containerMenu;
		Item[] things = {item("ammo_stone_shot_10"), item("vehicle_upgrade_power"), item("armor_iron"), Items.DIRT, item("ammo_ballista_bolt")};
		for (int i = 0; i < things.length; i++) {
			player.getInventory().setItem(i, new ItemStack(things[i], 5));
			menu.clicked(27 + i, 0, ClickType.QUICK_MOVE, player);
		}
		int armor = v.kind().bay(Bay.ARMOR);
		check(v.bay(Bay.AMMUNITION).getStackInSlot(0).getCount() == 5 && v.bay(Bay.UPGRADE).getStackInSlot(0).getCount() == 1 && v.bay(Bay.ARMOR).getStackInSlot(0).getCount() == 1, "bays: " + v.bay(Bay.UPGRADE).getStackInSlot(0));
		check(player.getInventory().getItem(2).getCount() == 5 - armor && player.getInventory().getItem(3).getCount() == 5 && player.getInventory().getItem(4).getCount() == 5, "took dirt or bolts: " + player.getInventory().items);
		check(v.stats().general() == 7 * armor && v.stats().launchSpeed() > v.kind().weapon().launchSpeed(), "upgrades do nothing: " + v.stats());
		// Armor helps against what it is made for.
		v.setHealth(1000);
		float full = v.health();
		v.hurt(h.getLevel().damageSources().generic(), 10);
		check(Math.abs(full - 10 * (1 - 0.07F * armor) - v.health()) < 0.01F && !v.hurt(h.getLevel().damageSources().generic(), 10), "hurt: " + v.health());
		float left = v.health();
		check(menu.clickMenuButton(player, VehicleMenu.PACK) && v.isRemoved() && player.containerMenu == player.inventoryMenu, "not packed up");
		check(lying(h, things[0]) == 5 && lying(h, things[2]) == armor, "lost something: " + lying(h, things[0]) + " " + lying(h, things[2]));
		ItemStack packed = h.getLevel().getEntitiesOfClass(ItemEntity.class, h.getBounds().inflate(2)).stream().map(ItemEntity::getItem).filter(s -> s.is(AncientWarfareVehicle.SPAWNER.get())).findFirst().orElse(ItemStack.EMPTY);
		check(new VehicleData(AncientWarfareVehicle.id("catapult_stand"), 1, Optional.of(left)).equals(packed.get(AncientWarfareVehicle.DATA.get())), "packed up as " + packed.getComponents());
		done(h);
	}

	/** The cart holds a lot; what it holds lies there when it breaks, and it stays even if its file is gone. */
	@GameTest(template = WIDE, batch = "vehicles_alone")
	public static void nothingIsLost(GameTestHelper h) {
		floor(h);
		Vehicle cart = put(h, "chest_cart", 5, 2, 5, 0);
		int size = cart.bay(Bay.STORAGE).getSlots();
		check(size == cart.kind().bay(Bay.STORAGE) && size > 27, "holds " + size);
		for (int i = 0; i < size; i++) {
			cart.bay(Bay.STORAGE).insertItem(i, new ItemStack(Items.EMERALD, 2), false);
		}
		CompoundTag saved = new CompoundTag();
		cart.save(saved);
		Map<ResourceLocation, JsonElement> files = new HashMap<>();
		Vehicles.KINDS.source().forEach((id, text) -> files.put(id, JsonParser.parseString(text)));
		Map<ResourceLocation, JsonElement> without = new HashMap<>(files);
		without.remove(AncientWarfareVehicle.id("chest_cart"));
		Vehicles.KINDS.load(without, new ArrayList<>());
		Vehicle orphan;
		try {
			orphan = (Vehicle) EntityType.create(saved, h.getLevel()).orElseThrow();
			check(orphan.bay(Bay.STORAGE).getSlots() == size && orphan.stats().speed() == 0, "without its file it holds " + orphan.bay(Bay.STORAGE).getSlots());
		}
		finally {
			Vehicles.KINDS.load(files, new ArrayList<>());
		}
		check(orphan.kind().bay(Bay.STORAGE) == size && orphan.stats().speed() > 0, "its file is back, but not for it");
		cart.hurt(h.getLevel().damageSources().explosion(null, null), 100_000);
		check(cart.isRemoved() && lying(h, Items.EMERALD) == 2 * size && lying(h, AncientWarfareVehicle.SPAWNER.get()) == 0, lying(h, Items.EMERALD) + " of " + 2 * size);
		done(h);
	}

	@GameTest(template = WIDE, batch = "vehicles_claims")
	public static void claimedLandIsLeftAlone(GameTestHelper h) {
		floor(h);
		Vehicle v = put(h, "ballista_mobile", 5, 2, 5, 0);
		Player player = EncounterGameTests.player(h, new BlockPos(5, 2, 9));
		Access.register("tests", (Access.Claims) (l, pos, owner, action) -> Verdict.DENY);
		try {
			v.interact(player, InteractionHand.MAIN_HAND);
			check(!player.isPassenger(), "sits on it in the land of others");
			ItemStack stack = AncientWarfareVehicle.stack(data("ballista_mobile", 1));
			player.setItemInHand(InteractionHand.MAIN_HAND, stack);
			player.setXRot(90);
			stack.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
			check(h.getLevel().getEntitiesOfClass(Vehicle.class, h.getBounds()).size() == 1 && !player.getMainHandItem().isEmpty(), "put down in the land of others");
		}
		finally {
			Access.register("tests", (Access.Claims) null);
		}
		v.interact(player, InteractionHand.MAIN_HAND);
		check(player.getVehicle() == v, "not even at home");
		done(h);
	}

	@GameTest(template = WIDE, batch = "vehicles_alone")
	public static void brokenFilesAreNamed(GameTestHelper h) {
		Map<ResourceLocation, JsonElement> files = new HashMap<>();
		String good = "{\"material\":\"ancientwarfarevehicle:wood\",\"weapon\":{\"mechanism\":\"ram\",\"pitch\":[0,0]}}";
		files.put(AncientWarfareVehicle.id("good"), JsonParser.parseString(good));
		files.put(AncientWarfareVehicle.id("word"), JsonParser.parseString("{\"material\":\"ancientwarfarevehicle:wood\",\"wieght\":3}"));
		files.put(AncientWarfareVehicle.id("number"), JsonParser.parseString("{\"material\":\"ancientwarfarevehicle:wood\",\"speed\":4000}"));
		files.put(AncientWarfareVehicle.id("way"), JsonParser.parseString(good.replace("ram", "sling")));
		files.put(AncientWarfareVehicle.id("none"), JsonParser.parseString("{}"));
		Map<ResourceLocation, JsonElement> before = new HashMap<>();
		Vehicles.KINDS.source().forEach((id, text) -> before.put(id, JsonParser.parseString(text)));
		List<String> errors = new ArrayList<>();
		try {
			Vehicles.KINDS.load(files, errors);
			check(Vehicles.KINDS.all().size() == 1 && errors.size() == 4 && errors.stream().anyMatch(e -> e.contains("wieght")) && errors.stream().anyMatch(e -> e.contains("sling")), errors.toString());
		}
		finally {
			Vehicles.KINDS.load(before, new ArrayList<>());
		}
		done(h);
	}

	// ---- weapons

	private static Vehicle loaded(GameTestHelper h, String kind, String ammunition, int count, double x, double y, double z, float yaw) {
		Vehicle v = put(h, kind, x, y, z, yaw);
		v.bay(Bay.AMMUNITION).setStackInSlot(0, new ItemStack(item(ammunition), count));
		return v;
	}

	/** The speeds that the search of 1.12.2 finds, the ones that really get there, and a shot that comes down where it should. */
	@GameTest(template = WIDE, batch = "vehicles_range", timeoutTicks = 200)
	public static void shotsFlyAsFarAsOnceUponATime(GameTestHelper h) {
		float[][] old = {{20, 0, 20, 15.057F}, {40, 0, 70, 15.918F}, {60, 5, 70, 28.403F}, {80, -6, 20, 31.506F}, {25, 3, 45, 15.943F}};
		for (float[] o : old) {
			float once = Ballistics.legacySpeed(o[0], o[1], o[2], 100);
			float now = Ballistics.speed(o[0], o[1], o[2], false, 100);
			double far = Ballistics.reach(now, o[1], o[2], false, 999);
			check(Math.abs(once - o[3]) < 0.01F && Math.abs(far - o[0]) < 0.1, "at " + o[0] + " and " + o[1] + " under " + o[2] + ": " + once + ", and " + now + " reaches " + far);
		}
		check(Ballistics.speed(200, 0, 20, false, 30) < 0, "reaches everything");
		for (float speed : new float[] {20, 42}) {
			float[] angles = Ballistics.angles(15, 1, speed);
			check(angles[0] < angles[1] && Math.abs(Ballistics.reach(speed, 1, angles[1], false, 99) - 15) < 0.7, "angles " + angles[0] + " " + angles[1]);
		}
		floor(h);
		Vec3 from = h.absoluteVec(new Vec3(2.5, 2.5, 8.5));
		// 90 degrees is west for a yaw that grows clockwise from south, so -90 is east
		Missile m = Missile.shoot(h.getLevel(), AncientWarfareVehicle.id("ammo_ballista_bolt"), from, -90, 60, 10, null, null);
		double far = Ballistics.reach(10, -0.5, 60, false, 99);
		h.runAtTickTime(80, () -> {
			check(m.stuck() && Math.abs(m.getX() - from.x - far) < 0.3 && Math.abs(m.getZ() - from.z) < 0.01, "came down " + (m.getX() - from.x) + " away, not " + far);
			h.getLevel().setBlockAndUpdate(m.blockPosition().below(), Blocks.AIR.defaultBlockState());
		});
		h.runAtTickTime(100, () -> {
			check(m.getY() < from.y - 1, "hangs in the air: " + (m.getY() - from.y) + " " + m.stuck() + " " + m.getDeltaMovement() + " in " + h.getLevel().getBlockState(m.blockPosition().below()));
			CompoundTag saved = new CompoundTag();
			m.save(saved);
			check(((Missile) EntityType.create(saved, h.getLevel()).orElseThrow()).kind() == m.kind(), "forgets what it is");
			done(h);
		});
	}

	@GameTest(template = WIDE, batch = "vehicles_ballista", timeoutTicks = 300)
	public static void ballistaHitsWhatItAimsAt(GameTestHelper h) {
		floor(h);
		Settings.set(AWVehicleConfig.ACCURACY, false);
		Vehicle v = loaded(h, "ballista_stand_turret", "ammo_ballista_bolt", 2, 2.5, 2, 8.5, -90);
		v.bay(Bay.AMMUNITION).setStackInSlot(3, new ItemStack(item("ammo_ballista_bolt_iron"), 1));
		ServerPlayer player = EncounterGameTests.player(h, new BlockPos(1, 2, 13));
		player.startRiding(v);
		var golem = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(12, 2, 11));
		float[] health = {golem.getHealth()};
		check(v.armament.ready() && v.ammunitionCount() == 2, "not loaded: " + v.armament.selected());
		check(v.armament.aimAt(golem.getEyePosition().subtract(0, 0.8, 0)), "cannot reach it");
		h.runAtTickTime(40, () -> {
			check(v.armament.settled() && v.turret() > 10 && v.armament.fire() && !v.armament.fire(), "turned " + v.turret());
		});
		h.runAtTickTime(60, () -> {
			check(golem.getHealth() == health[0] - 18 && v.ammunitionCount() == 1 && golem.getLastHurtByMob() == player, "health " + golem.getHealth() + ", left " + v.ammunitionCount());
			check(!v.armament.ready(), "needs no time");
			v.armament.choose(1);
			check(v.armament.selected().getPath().equals("ammo_ballista_bolt_iron") && v.ammunitionCount() == 1, "chose " + v.armament.selected());
			health[0] = golem.getHealth();
		});
		h.runAtTickTime(70 + v.stats().reload(), () -> check(v.armament.ready() && v.armament.fire(), "does not load again"));
		h.runAtTickTime(95 + v.stats().reload(), () -> {
			check(golem.getHealth() == health[0] - 30 && v.ammunitionCount() == 0 && !v.armament.ready(), "iron: " + golem.getHealth());
			CompoundTag saved = new CompoundTag();
			player.stopRiding();
			v.save(saved);
			Vehicle again = (Vehicle) EntityType.create(saved, h.getLevel()).orElseThrow();
			check(Math.abs(again.turret() - v.turret()) < 0.01F && Math.abs(again.pitch() - v.pitch()) < 0.01F, "forgets its aim");
			done(h);
		});
	}

	@AfterBatch(batch = "vehicles_ballista")
	public static void straysAgain(net.minecraft.server.level.ServerLevel level) {
		Settings.set(AWVehicleConfig.ACCURACY, true);
	}

	/** Each kind does what it did, and nothing at all where its shooter may not. */
	@GameTest(template = WIDE, batch = "vehicles_impact", timeoutTicks = 400)
	public static void shotsDoWhatTheyDidWhereTheyMay(GameTestHelper h) {
		ServerPlayer player = EncounterGameTests.player(h, new BlockPos(1, 2, 1));
		String[] kinds = {"ammo_stone_shot_45", "ammo_explosive_shot_45", "ammo_flame_shot_45", "ammo_napalm_shot_45", "ammo_iron_shot_25"};
		Runnable wall = () -> {
			floor(h);
			for (int x = 0; x < 16; x++) {
				for (int z = 0; z < 16; z++) {
					for (int y = 2; y < 8; y++) {
						h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
					}
				}
			}
		};
		for (int i = 0; i < kinds.length; i++) {
			String kind = kinds[i];
			h.runAtTickTime(5 + i * 60, () -> {
				wall.run();
				Access.register("tests", (Access.Claims) (l, pos, owner, action) -> Verdict.DENY);
				Missile.shoot(h.getLevel(), AncientWarfareVehicle.id(kind), h.absoluteVec(new Vec3(8.5, 6, 8.5)), 0, -90, 20, player, null);
			});
			h.runAtTickTime(30 + i * 60, () -> {
				Access.register("tests", (Access.Claims) null);
				check(changed(h) == 0, kind + " changed " + changed(h) + " blocks in the land of others");
				Missile.shoot(h.getLevel(), AncientWarfareVehicle.id(kind), h.absoluteVec(new Vec3(8.5, 6, 8.5)), 0, -90, 20, player, null);
			});
			h.runAtTickTime(55 + i * 60, () -> check(changed(h) > 0, kind + " does nothing"));
		}
		h.runAtTickTime(5 + kinds.length * 60, () -> {
			wall.run();
			done(h);
		});
	}

	private static int changed(GameTestHelper h) {
		int n = 0;
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				n += h.getBlockState(new BlockPos(x, 1, z)).is(Blocks.GRASS_BLOCK) || h.getBlockState(new BlockPos(x, 1, z)).is(Blocks.DIRT) ? 0 : 1;
				n += h.getBlockState(new BlockPos(x, 2, z)).isAir() ? 0 : 1;
			}
		}
		return n;
	}

	/** All 51, once on the ground and once on a creature. Those with a blow deal it. */
	@GameTest(template = WIDE, batch = "vehicles_all", timeoutTicks = 1200)
	public static void everyKindLands(GameTestHelper h) {
		List<ResourceLocation> kinds = List.copyOf(Vehicles.AMMUNITION.all().keySet());
		Settings.set(AWVehicleConfig.BREAK_BLOCKS, false);
		Settings.set(AWVehicleConfig.FIRES, false);
		List<String> wrong = new ArrayList<>();
		ServerPlayer player = EncounterGameTests.player(h, new BlockPos(1, 2, 1));
		for (int i = 0; i < kinds.size(); i++) {
			ResourceLocation id = kinds.get(i);
			Missile[] shot = new Missile[2];
			net.minecraft.world.entity.animal.IronGolem[] golem = new net.minecraft.world.entity.animal.IronGolem[1];
			h.runAtTickTime(2 + i * 20, () -> {
				floor(h);
				golem[0] = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(4, 2, 4));
				shot[0] = Missile.shoot(h.getLevel(), id, h.absoluteVec(new Vec3(4.5, 7.5, 4.5)), 0, -90, 20, player, null);
				shot[1] = Missile.shoot(h.getLevel(), id, h.absoluteVec(new Vec3(12.5, 7.5, 12.5)), 0, -90, 20, player, null);
			});
			h.runAtTickTime(20 + i * 20, () -> {
				boolean rocket = shot[0].kind().rocket();
				if (!rocket && (!shot[0].isRemoved() || shot[1].isRemoved() == shot[1].kind().stays())) {
					wrong.add(id + " is still in the air");
				}
				float hurt = golem[0].getMaxHealth() - golem[0].getHealth();
				if (!rocket && hurt < shot[1].kind().damage() - 0.01F) {
					wrong.add(id + " took " + hurt);
				}
				h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, h.getBounds().inflate(8), e -> e instanceof Missile || e instanceof ItemEntity || e == golem[0]).forEach(net.minecraft.world.entity.Entity::discard);
			});
		}
		h.runAtTickTime(10 + kinds.size() * 20, () -> {
			Settings.set(AWVehicleConfig.BREAK_BLOCKS, true);
			Settings.set(AWVehicleConfig.FIRES, true);
			check(kinds.size() == 51 && wrong.isEmpty(), wrong.toString());
			done(h);
		});
	}

	/** Shots that become many, rockets that fly by themselves, and the giant that throws three at once. */
	@GameTest(template = WIDE, batch = "vehicles_many", timeoutTicks = 420)
	public static void someShotsAreMany(GameTestHelper h) {
		floor(h);
		ServerPlayer player = EncounterGameTests.player(h, new BlockPos(1, 2, 1));
		Vehicle catapult = loaded(h, "catapult_stand", "ammo_pebble_shot_10", 3, 3, 2, 8, 0);
		Vehicle giant = loaded(h, "trebuchet_giant", "ammo_stone_shot_10", 5, 9, 2, 8, 0);
		Vehicle hwacha = loaded(h, "hwacha", "ammo_hwacha_rocket", 40, 14, 2, 3, 0);
		int[] most = new int[3];
		for (Vehicle v : List.of(catapult, giant, hwacha)) {
			check(v.armament.fire(), v.id() + " does not fire");
		}
		h.onEachTick(() -> {
			List<Missile> all = h.getLevel().getEntitiesOfClass(Missile.class, h.getBounds().inflate(120));
			most[0] = Math.max(most[0], (int) all.stream().filter(m -> m.kind().damage() == 5).count());
			most[1] = Math.max(most[1], (int) all.stream().filter(m -> m.kind().weight() == 10).count());
			most[2] = Math.max(most[2], (int) all.stream().filter(m -> m.kind().rocket()).count());
		});
		h.runAtTickTime(260, () -> {
			check(most[0] == 10 && most[1] == 3 && most[2] == 36, most[0] + " pebbles, " + most[1] + " stones, " + most[2] + " rockets");
			check(catapult.ammunitionCount() == 2 && giant.ammunitionCount() == 2 && hwacha.ammunitionCount() == 4, "left: " + catapult.ammunitionCount() + " " + giant.ammunitionCount() + " " + hwacha.ammunitionCount());
			h.getLevel().getEntitiesOfClass(Missile.class, h.getBounds().inflate(200)).forEach(Missile::discard);
			Missile.shoot(h.getLevel(), AncientWarfareVehicle.id("ammo_cluster_shot_15"), h.absoluteVec(new Vec3(8.5, 6, 13.5)), 0, -90, 20, player, null);
		});
		h.runAtTickTime(264, () -> {
			int pieces = h.getLevel().getEntitiesOfClass(Missile.class, h.getBounds().inflate(20)).size();
			check(pieces == 15, pieces + " pieces of a cluster");
			done(h);
		});
	}

	@GameTest(template = WIDE, batch = "vehicles_ram", timeoutTicks = 600)
	public static void ramsBreakDoors(GameTestHelper h) {
		floor(h);
		Settings.set(AWVehicleConfig.RAM_CHANCE, 100);
		Vehicle ram = put(h, "battering_ram", 8, 2, 5, 0);
		ServerPlayer player = EncounterGameTests.player(h, new BlockPos(1, 2, 1));
		player.startRiding(ram);
		List<BlockPos> front = ram.armament.rammed();
		front.forEach(p -> h.getLevel().setBlockAndUpdate(p, Blocks.OAK_PLANKS.defaultBlockState()));
		h.getLevel().setBlockAndUpdate(front.getFirst(), Blocks.BEDROCK.defaultBlockState());
		var cow = EntityType.COW.create(h.getLevel());
		cow.setNoAi(true);
		cow.setNoGravity(true);
		cow.noPhysics = true;
		cow.moveTo(front.get(6).getBottomCenter());
		h.getLevel().addFreshEntity(cow);
		float health = cow.getHealth();
		Access.register("tests", (Access.Claims) (l, pos, owner, action) -> Verdict.DENY);
		check(ram.armament.fire(), "does not ram");
		h.runAtTickTime(70, () -> {
			Access.register("tests", (Access.Claims) null);
			check(h.getLevel().getBlockState(front.get(1)).is(Blocks.OAK_PLANKS) && cow.getHealth() < health, "rammed the house of others; cow " + cow.getHealth());
		});
		h.runAtTickTime(75 + ram.stats().reload(), () -> check(ram.armament.fire(), "rams only once"));
		h.runAtTickTime(140 + ram.stats().reload(), () -> {
			check(front.stream().skip(1).allMatch(p -> h.getLevel().getBlockState(p).isAir()) && h.getLevel().getBlockState(front.getFirst()).is(Blocks.BEDROCK), "did not break the door");
			done(h);
		});
	}

	@AfterBatch(batch = "vehicles_ram")
	public static void ramsAreWeakAgain(net.minecraft.server.level.ServerLevel level) {
		Settings.set(AWVehicleConfig.RAM_CHANCE, 20);
	}

	// ---- engineers

	/** One of the empire, on a turret nobody has loaded: he finds it, sits down, turns and hits, and spares his own. */
	@GameTest(template = WIDE, batch = "vehicles_crew", timeoutTicks = 700)
	public static void engineersOfFactionsManTheirEngines(GameTestHelper h) {
		floor(h);
		Vehicle v = put(h, "ballista_stand_turret", 3, 2, 3, 180); // looks away
		FactionNpc engineer = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.SIEGE_ENGINEER).get(), new BlockPos(9, 2, 3));
		engineer.join("empire");
		FactionNpc comrade = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get(), new BlockPos(3, 2, 12));
		comrade.join("empire");
		comrade.setNoAi(true);
		var zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 13));
		zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(300);
		zombie.setHealth(300);
		h.runAtTickTime(200, () -> check(engineer.getVehicle() == v && v.driver() == engineer, "sits on " + engineer.getVehicle()));
		h.runAtTickTime(650, () -> {
			check(zombie.getHealth() < 290 && v.ammunitionCount() == 0, "the zombie has " + zombie.getHealth() + ", turned to " + v.getYRot() + " and " + v.turret());
			check(comrade.getHealth() == comrade.getMaxHealth(), "shot a comrade");
			check(Shooter.of(h.getLevel(), engineer).spares(comrade) && !Shooter.of(h.getLevel(), engineer).spares(zombie), "friend and foe");
			zombie.discard();
			done(h);
		});
	}

	/** A hired one shoots where the baton points, uses up what is loaded, gets off when he is sent away, and comes back. */
	@GameTest(template = WIDE, batch = HiredGameTests.BATCH, timeoutTicks = 900)
	public static void hiredEngineersObey(GameTestHelper h) {
		floor(h);
		ServerPlayer player = EncounterGameTests.player(h, new BlockPos(1, 2, 1));
		Vehicle v = loaded(h, "ballista_stand_turret", "ammo_ballista_bolt", 3, 4, 2, 4, 0);
		HiredNpc npc = HiredGameTests.hire(h, HiredKind.SIEGE_ENGINEER, Owner.of(player), new BlockPos(6, 2, 2));
		npc.setFood(100_000);
		h.setBlock(new BlockPos(7, 2, 13), Blocks.STONE);
		h.runAtTickTime(100, () -> {
			check(npc.getVehicle() == v, "does not sit down");
			npc.obey(CommandBatonItem.Mode.ATTACK, h.absolutePos(new BlockPos(7, 2, 13)), null);
		});
		h.runAtTickTime(480, () -> {
			check(v.ammunitionCount() < 3 && npc.getVehicle() == v, v.ammunitionCount() + " bolts left");
			npc.obey(CommandBatonItem.Mode.CLEAR, null, null);
			npc.obey(CommandBatonItem.Mode.MOVE, h.absolutePos(new BlockPos(12, 2, 4)), null);
		});
		h.runAtTickTime(600, () -> {
			check(npc.position().distanceTo(h.absoluteVec(new Vec3(12.5, 2, 4.5))) < 4 || npc.getVehicle() == null, "stays where he sits");
			npc.obey(CommandBatonItem.Mode.CLEAR, null, null);
		});
		h.runAtTickTime(800, () -> {
			ServerPlayer stranger = EncounterGameTests.player(h, new BlockPos(13, 2, 1));
			stranger.setInvulnerable(false);
			boolean before = h.getLevel().getServer().isPvpAllowed();
			h.getLevel().getServer().setPvpAllowed(false);
			boolean spared = Shooter.of(h.getLevel(), npc).spares(stranger);
			h.getLevel().getServer().setPvpAllowed(before);
			check(spared, "hurts players where players may not fight");
			check(npc.getVehicle() == v, "does not come back");
			npc.setFood(0);
		});
		h.runAtTickTime(820, () -> {
			check(npc.getVehicle() == null, "works hungry");
			npc.discard();
			done(h);
		});
	}

	/** The 438 of the old buildings: each says which it is, and looks where it looked. */
	@GameTest(template = WIDE, batch = "vehicles_buildings", timeoutTicks = 200)
	public static void enginesOfOldBuildingsAreKnown(GameTestHelper h) throws java.io.IOException {
		var server = h.getLevel().getServer();
		int[] n = new int[3];
		Map<String, Integer> kinds = new java.util.TreeMap<>();
		BuildingDefinition tower = null;
		for (BuildingDefinition b : Buildings.all().values()) {
			if (!b.id().getNamespace().equals("ancientwarfare")) {
				continue;
			}
			int before = n[0];
			for (int i = 0; i < Buildings.pieceCount(b); i++) {
				for (var t : Buildings.piece(server, b, i).raw().getList("entities", 10)) {
					CompoundTag nbt = ((CompoundTag) t).getCompound("nbt");
					if (!nbt.getString("id").equals(OldVehicles.ID)) {
						continue;
					}
					n[0]++;
					check(OldVehicles.is(nbt), "not as recorded in " + b.id());
					CompoundTag now = OldVehicles.convert(nbt);
					n[1] += now.getList("Passengers", 10).size();
					kinds.merge(now.getString("kind"), 1, Integer::sum);
					Vehicle v = (Vehicle) EntityType.create(now, h.getLevel()).orElseThrow();
					check(Vehicles.KINDS.get(v.id()) != null && v.health() > 0 && v.materialLevel() < 5, v.id() + " in " + b.id());
					for (Bay bay : Bay.values()) {
						for (int s = 0; s < v.bay(bay).getSlots(); s++) {
							n[2] += v.bay(bay).getStackInSlot(s).isEmpty() ? 0 : 1;
						}
					}
				}
			}
			net.minecraft.core.Vec3i size = b.tiles() == null ? null : b.tiles().size();
			if (n[0] - before == 1 && Buildings.pieceCount(b) == 1 && (tower == null || size.getX() * size.getZ() < tower.tiles().size().getX() * tower.tiles().size().getZ())) {
				tower = b;
			}
		}
		check(n[0] == 438 && n[1] == 11 && n[2] > 0 && kinds.get("ancientwarfarevehicle:ballista_stand_turret") == 204, n[0] + " vehicles, " + n[1] + " on them, " + n[2] + " piles, " + kinds);
		check(tower != null, "no small one");
		// One of them for real, turned by a quarter.
		BlockPos at = h.absolutePos(new BlockPos(8, 1, 8)).offset(0, 0, 30_000); // where nobody builds
		EncounterGameTests.wake(h, at, 48);
		float[] yaw = new float[2];
		for (int i = 0; i < 2; i++) {
			var r = BuildingResolver.resolve(tower, Buildings.piece(server, tower, 0).raw(), ReplacementContext.NONE);
			BuildingPlacer.place(h.getLevel(), r, new BuildingPlacer.Spot(at, i == 0 ? net.minecraft.world.level.block.Rotation.NONE : net.minecraft.world.level.block.Rotation.CLOCKWISE_90, net.minecraft.world.level.block.Mirror.NONE), null);
			List<Vehicle> there = h.getLevel().getEntitiesOfClass(Vehicle.class, new net.minecraft.world.phys.AABB(at).inflate(40));
			check(there.size() == 1, there.size() + " stand in " + tower.id());
			yaw[i] = there.getFirst().getYRot();
			there.getFirst().discard();
		}
		check(Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw[1] - yaw[0] - 90)) < 0.1F, "turned from " + yaw[0] + " to " + yaw[1]);
		done(h);
	}

	/** 20 engines with their engineers and 40 soldiers, half against half, far from everything: what it costs is written into the log. */
	@GameTest(template = WIDE, batch = "vehicles_battle", timeoutTicks = 900)
	public static void aLargeBattle(GameTestHelper h) {
		BlockPos middle = h.absolutePos(new BlockPos(8, 1, 8)).offset(0, 0, 40_000);
		EncounterGameTests.wake(h, middle, 64);
		var level = h.getLevel();
		BlockPos ground = new BlockPos(middle.getX(), level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, middle.getX(), middle.getZ()), middle.getZ());
		String[] engines = {"ballista_stand_turret", "cannon_stand_turret", "catapult_mobile_turret", "ballista_mobile", "trebuchet_stand"};
		List<net.minecraft.world.entity.Entity> all = new ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			String faction = side < 0 ? "elf" : "orc";
			for (int i = 0; i < 10; i++) {
				Vehicle v = Vehicle.create(level, data(engines[i % 5], 2));
				v.moveTo(ground.getX() + i * 6 - 27, ground.getY(), ground.getZ() + side * 35, side < 0 ? 0 : 180, 0);
				level.addFreshEntity(v);
				all.add(v);
				for (int k = 0; k < 3; k++) {
					FactionNpc npc = AncientWarfareNpc.PEOPLE.get(k == 0 ? NpcRole.SIEGE_ENGINEER : NpcRole.SOLDIER).get().create(level);
					npc.join(faction);
					npc.moveTo(v.getX() + k, ground.getY(), v.getZ() - side * (k == 0 ? 0 : 5 + k));
					npc.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE).setBaseValue(120);
					level.addFreshEntity(npc);
					all.add(npc);
					if (k == 0) {
						npc.startRiding(v);
					}
				}
			}
		}
		int[] shots = new int[1];
		long[] time = new long[3];
		h.onEachTick(() -> {
			shots[0] = Math.max(shots[0], level.getEntitiesOfClass(Missile.class, new net.minecraft.world.phys.AABB(ground).inflate(100)).size());
			long took = level.getServer().getTickTimesNanos()[(int) ((level.getServer().getTickCount() + 99) % 100)];
			time[0] += took;
			time[1]++;
			time[2] = Math.max(time[2], took);
		});
		h.runAtTickTime(800, () -> {
			long alive = all.stream().filter(e -> e instanceof FactionNpc && e.isAlive()).count();
			net.shadowmage.ancientwarfare.core.AncientWarfareCore.LOG.info("AW BATTLE {} of 60 people and {} of 20 engines left, {} shots in the air at most, {} ms a tick, {} at most", alive, all.stream().filter(e -> e instanceof Vehicle && e.isAlive()).count(),
					shots[0], time[0] / time[1] / 10_000 / 100.0, time[2] / 10_000 / 100.0);
			check(shots[0] > 0 && alive < 60, "nobody fights: " + alive);
			level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(ground).inflate(200), e -> !(e instanceof Player)).forEach(net.minecraft.world.entity.Entity::discard);
			check(time[0] / time[1] < 50_000_000L, "too slow");
			done(h);
		});
	}

	private VehicleGameTests() {}
}
