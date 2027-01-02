package net.shadowmage.ancientwarfare.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.data.Stats;
import net.shadowmage.ancientwarfare.vehicle.data.VehicleData;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Bay;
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

	private static int lying(GameTestHelper h, Item item) {
		return h.getLevel().getEntitiesOfClass(ItemEntity.class, h.getBounds().inflate(2)).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	/** 21 kinds in five materials, 186 recipes, and everything they name exists. */
	@GameTest(template = WIDE)
	public static void allOfOldVehiclesAreThere(GameTestHelper h) {
		List<String> wrong = new ArrayList<>();
		check(Vehicles.KINDS.all().size() == 21 && Vehicles.UPGRADES.all().size() == 10 && Vehicles.MATERIALS.all().size() == 2, Vehicles.KINDS.all().keySet() + " " + Vehicles.UPGRADES.all().keySet());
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
		h.succeed();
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
		h.succeed();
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
			v.steer(other, -1, 0);
			v.steer(player, 1, 0);
		});
		double[] from = {0};
		h.runAtTickTime(112, () -> from[0] = v.getZ());
		h.runAtTickTime(180, () -> {
			double way = v.getZ() - from[0];
			check(way > 3 && Math.abs(v.getX() - h.absoluteVec(new Vec3(3.5, 0, 0)).x) < 0.3, "drove " + way);
			check(Math.abs(player.getZ() - v.getZ()) < 2 && player.getY() > v.getY(), "the driver stays behind");
			h.assertBlockPresent(Blocks.DIRT, new BlockPos(3, 1, 5));
			check(!h.getBlockState(new BlockPos(3, 2, 6)).is(Blocks.SHORT_GRASS), "grass still stands");
			v.steer(player, 0, 1);
		});
		h.runAtTickTime(220, () -> {
			check(v.getYRot() > 10 && !player.getAbilities().mayfly, "turned to " + v.getYRot());
			player.stopRiding();
			check(h.getLevel().noCollision(player) && !v.getBoundingBox().intersects(player.getBoundingBox()), "gets off into something");
			h.succeed();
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
			boat.steer(player, 1, 0);
		});
		h.runAtTickTime(115, () -> {
			check(boat.getZ() > h.absoluteVec(new Vec3(0, 0, 6)).z && boat.getY() < water && boat.getBoundingBox().maxY > water, "sailed to " + (boat.getZ() - h.absoluteVec(Vec3.ZERO).z));
			h.succeed();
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
		h.succeed();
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
		h.succeed();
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
		h.succeed();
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
		h.succeed();
	}

	private VehicleGameTests() {}
}
