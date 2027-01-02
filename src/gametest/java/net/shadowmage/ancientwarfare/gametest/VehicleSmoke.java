package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.client.VehicleLooks;
import net.shadowmage.ancientwarfare.vehicle.data.VehicleData;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles.Bay;
import net.shadowmage.ancientwarfare.vehicle.entity.Missile;
import net.shadowmage.ancientwarfare.vehicle.entity.Vehicle;
import net.shadowmage.ancientwarfare.vehicle.menu.VehicleMenu;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static net.shadowmage.ancientwarfare.gametest.ClientSmoke.check;
import static net.shadowmage.ancientwarfare.gametest.ClientSmoke.shot;

/** Siege engines as a player sees them: all of them, their window, and the keys. */
final class VehicleSmoke {
	private static final List<String> ROWS = List.of("catapult_stand", "catapult_stand_turret", "catapult_mobile", "catapult_mobile_turret", "ballista_stand", "ballista_stand_turret", "ballista_mobile",
			"ballista_mobile_turret", "battering_ram", "cannon_stand", "cannon_stand_turret", "cannon_mobile", "hwacha", "chest_cart",
			"trebuchet_stand", "trebuchet_stand_turret", "trebuchet_mobile", "boat_ballista", "boat_catapult", "boat_transport", "trebuchet_giant");
	private static BlockPos home;
	private static double before;
	private static float yawBefore;

	private VehicleSmoke() {}

	static void look(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
		p.teleportTo(p.serverLevel(), home.getX() + x, home.getY() + y, home.getZ() + z, yaw, pitch);
	}

	static Vehicle put(ServerLevel level, String kind, int material, double x, double z, float yaw) {
		Vehicle v = Vehicle.create(level, new VehicleData(AncientWarfareVehicle.id(kind), material, Optional.empty()));
		v.moveTo(home.getX() + x, home.getY(), home.getZ() + z, yaw, 0);
		level.addFreshEntity(v);
		return v;
	}

	private static Vehicle mine(Minecraft mc) {
		return mc.player.getVehicle() instanceof Vehicle v ? v : null;
	}

	static void press(Minecraft mc, String name, boolean down) {
		KeyMapping key = Arrays.stream(mc.options.keyMappings).filter(k -> k.getName().equals("key.ancientwarfarevehicle." + name)).findFirst().orElseThrow(() -> new IllegalStateException("no key " + name));
		KeyMapping.set(key.getKey(), down);
		if (down) {
			KeyMapping.click(key.getKey());
		}
	}

	private static void golem(Minecraft mc, java.util.function.Consumer<net.minecraft.world.entity.animal.IronGolem> what) {
		what.accept(mc.level.getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, new AABB(home).inflate(40)).getFirst());
	}

	private static ItemStack thing(String name, int count) {
		return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(AncientWarfareVehicle.id(name)), count);
	}

	private static void button(Minecraft mc, int which) {
		mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).skip(which).findFirst().orElseThrow().onPress();
	}

	/** @return true when finished */
	static boolean step(Minecraft mc, int t) {
		switch (t) {
			case 5 -> {
				mc.setScreen(null);
				ClientSmoke.server(mc, p -> {
					p.setGameMode(GameType.CREATIVE);
					p.getInventory().clearContent();
					p.getAbilities().flying = true;
					p.onUpdateAbilities();
					ServerLevel level = p.serverLevel();
					level.setDayTime(5000);
					home = p.blockPosition().offset(-120, 0, 60).atY(-60);
					look(p, 11, 6, -5, 0, 35);
				});
			}
			case 20 -> ClientSmoke.server(mc, p -> {
				for (int i = 0; i < ROWS.size(); i++) {
					boolean giant = ROWS.get(i).equals("trebuchet_giant");
					put(p.serverLevel(), ROWS.get(i), i % 5, giant ? 11 : i % 7 * 3.7, giant ? 24 : i / 7 * 6, 150);
				}
			});
			case 45 -> {
				List<Vehicle> there = mc.level.getEntitiesOfClass(Vehicle.class, new AABB(home).inflate(40));
				check(there.size() == 21 && there.stream().allMatch(v -> v.health() > 0), "the client sees 21 vehicles: " + there.size());
				check(VehicleLooks.count() == 21 && Vehicles.KINDS.all().values().stream().allMatch(k -> VehicleLooks.get(k.looks()) != null && VehicleLooks.get(k.looks()).textures().size() == 5), "each has its look");
				List<String> missing = new ArrayList<>();
				Vehicles.KINDS.all().values().forEach(k -> VehicleLooks.get(k.looks()).textures().stream().filter(r -> mc.getResourceManager().getResource(r).isEmpty()).forEach(r -> missing.add(r.toString())));
				check(missing.isEmpty(), "all pictures are there: " + missing);
				shot(mc, "200_vehicles");
				ClientSmoke.server(mc, p -> look(p, 11, 3, 8, 180, 25));
			}
			case 60 -> {
				shot(mc, "201_catapults");
				ClientSmoke.server(mc, p -> look(p, 11, 3, 1.5, 0, 20));
			}
			case 75 -> {
				shot(mc, "202_ballistae");
				ClientSmoke.server(mc, p -> look(p, 11, 4, 20, 180, 20));
			}
			case 90 -> {
				shot(mc, "203_boats");
				ClientSmoke.server(mc, p -> look(p, 11, 6, 8, 0, 0));
			}
			case 100 -> {
				shot(mc, "204_giant");
				ClientSmoke.server(mc, p -> {
					p.serverLevel().getEntitiesOfClass(Vehicle.class, new AABB(home).inflate(40)).forEach(Vehicle::discard);
					look(p, 2, 1, -3, 0, 20);
					Vehicle v = put(p.serverLevel(), "catapult_mobile", 2, 2, 4, 0);
					v.bay(Bay.AMMUNITION).setStackInSlot(0, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(AncientWarfareVehicle.id("ammo_stone_shot_10")), 12));
					v.bay(Bay.UPGRADE).setStackInSlot(0, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(AncientWarfareVehicle.id("vehicle_upgrade_speed"))));
					v.bay(Bay.ARMOR).setStackInSlot(1, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(AncientWarfareVehicle.id("armor_iron"))));
					put(p.serverLevel(), "chest_cart", 1, 6, 1, 30).bay(Bay.STORAGE).setStackInSlot(30, new ItemStack(Items.EMERALD, 7));
				});
			}
			case 112 -> ClientSmoke.server(mc, p -> VehicleMenu.open(p, p.serverLevel().getEntitiesOfClass(Vehicle.class, new AABB(home).inflate(20), v -> v.id().getPath().equals("catapult_mobile")).getFirst())); // not before the client knows it
			case 124 -> {
				VehicleMenu menu = mc.player.containerMenu instanceof VehicleMenu m ? m : null;
				check(menu != null && menu.vehicle != null && menu.vehicle.bay(Bay.AMMUNITION).getStackInSlot(0).getCount() == 12 && menu.vehicle.stats().general() == 7, "the window shows what it holds");
				shot(mc, "205_window");
				button(mc, 0);
			}
			case 128 -> {
				shot(mc, "206_stats");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					Vehicle cart = p.serverLevel().getEntitiesOfClass(Vehicle.class, new AABB(home).inflate(20), v -> v.id().getPath().equals("chest_cart")).getFirst();
					VehicleMenu.open(p, cart);
				});
			}
			case 140 -> {
				check(mc.player.containerMenu instanceof VehicleMenu m && m.pages() > 1, "the cart has pages");
				button(mc, 3);
			}
			case 142 -> {
				check(mc.player.containerMenu instanceof VehicleMenu m && m.page() == 1 && m.slots.stream().filter(s -> s.isActive() && s.getItem().is(Items.EMERALD)).count() == 1, "the second page shows what lies there");
				shot(mc, "207_cart");
				ClientSmoke.close(mc);
				ClientSmoke.server(mc, p -> {
					p.setGameMode(GameType.SURVIVAL);
					p.startRiding(p.serverLevel().getEntitiesOfClass(Vehicle.class, new AABB(home).inflate(20), v -> v.id().getPath().equals("catapult_mobile")).getFirst());
				});
			}
			case 155 -> {
				check(mine(mc) != null && mine(mc).driver() == mc.player, "sits on it");
				before = mc.player.getVehicle().getZ();
				shot(mc, "208_first_person");
				press(mc, "forward", true);
			}
			case 200 -> {
				check(mine(mc) != null && mine(mc).getZ() > before + 1.5 && mine(mc).motion() > 0.1F, "W drives it: " + (mc.player.getVehicle().getZ() - before));
				press(mc, "right", true);
				yawBefore = mc.player.getYRot();
			}
			case 230 -> {
				check(mine(mc) != null && mine(mc).getYRot() > 5 && mc.player.getYRot() > yawBefore + 5, "D turns it and who sits on it: " + mc.player.getVehicle().getYRot());
				press(mc, "forward", false);
				press(mc, "right", false);
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			}
			case 240 -> shot(mc, "209_driving");
			case 310 -> {
				check(mine(mc) != null && mine(mc).motion() == 0, "and it stops");
				mc.options.setCameraType(CameraType.FIRST_PERSON);
				ClientSmoke.server(mc, p -> {
					p.stopRiding();
					p.setGameMode(GameType.CREATIVE);
					Inventory in = p.getInventory();
					for (int i = 0; i < 9; i++) {
						in.setItem(i, AncientWarfareVehicle.stack(new VehicleData(AncientWarfareVehicle.id(ROWS.get(i * 2)), i % 5, i == 3 ? Optional.of(40.0F) : Optional.empty())));
					}
					in.selected = 3;
				});
			}
			case 325 -> {
				ResourceLocation id = mc.player.getInventory().getItem(3).get(AncientWarfareVehicle.DATA.get()).kind();
				check(mc.player.getInventory().getItem(3).getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, net.minecraft.world.item.TooltipFlag.NORMAL).size() >= 4, "the item says what it is: " + id);
				shot(mc, "210_items");
				ClientSmoke.server(mc, p -> {
					p.getInventory().clearContent();
					p.serverLevel().getEntitiesOfClass(Vehicle.class, new AABB(home).inflate(60)).forEach(Vehicle::discard);
				});
			}
			case 335 -> ClientSmoke.server(mc, p -> {
				look(p, 2, 0, 2, -60, 5);
				p.setGameMode(GameType.SURVIVAL);
				Vehicle v = put(p.serverLevel(), "ballista_stand_turret", 2, 2, 4, -40);
				v.bay(Bay.AMMUNITION).setStackInSlot(0, thing("ammo_ballista_bolt", 12));
				v.bay(Bay.AMMUNITION).setStackInSlot(1, thing("ammo_ballista_bolt_flame", 5));
				var golem = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(p.serverLevel());
				golem.setNoAi(true);
				golem.moveTo(home.getX() + 19, home.getY(), home.getZ() + 14, 120, 0);
				p.serverLevel().addFreshEntity(golem);
			});
			case 340 -> ClientSmoke.server(mc, p -> p.startRiding(p.serverLevel().getEntitiesOfClass(Vehicle.class, new AABB(home).inflate(20)).getFirst()));
			case 345 -> golem(mc, g -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, g.getBoundingBox().getCenter()));
			case 385 -> {
				check(mine(mc) != null && Math.abs(mine(mc).turret()) > 5 && mine(mc).ammunitionCount() == 12, "the weapon follows the look: " + (mine(mc) == null ? null : mine(mc).turret()));
				shot(mc, "211_aiming");
				press(mc, "fire", true);
				press(mc, "fire", false);
			}
			case 388 -> shot(mc, "212_shot");
			case 410 -> {
				golem(mc, g -> check(g.getHealth() < 100, "and hits: " + g.getHealth()));
				check(mine(mc).ammunitionCount() == 11, "one bolt less");
				press(mc, "ammo_next", true);
				press(mc, "ammo_next", false);
			}
			case 415 -> {
				check(mine(mc).armament.selected().getPath().equals("ammo_ballista_bolt_flame") && mine(mc).ammunitionCount() == 5, "G takes the next kind: " + mine(mc).armament.selected());
				check(mc.screen == null, "and T and F do not open anything");
				press(mc, "ammo_select", true);
				press(mc, "ammo_select", false);
			}
			case 425 -> {
				check(mc.screen != null && mc.screen.children().size() == 2, "V shows what is loaded: " + mc.screen);
				shot(mc, "213_choose");
				button(mc, 0);
			}
			case 430 -> {
				check(mc.screen == null && mine(mc).armament.selected().getPath().equals("ammo_ballista_bolt"), "a click chooses");
				ClientSmoke.server(mc, p -> {
					p.stopRiding();
					p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(home).inflate(60), e -> e instanceof Vehicle || e instanceof Missile || e instanceof net.minecraft.world.entity.animal.IronGolem).forEach(net.minecraft.world.entity.Entity::discard);
					p.setGameMode(GameType.CREATIVE);
					p.getAbilities().flying = true;
					p.onUpdateAbilities();
					look(p, -6, 5, 8, -90, 15);
					String[][] all = {{"catapult_stand", "ammo_cluster_shot_10"}, {"trebuchet_stand", "ammo_flame_shot_10"}, {"cannon_stand", "ammo_grape_shot_10"}, {"hwacha", "ammo_hwacha_rocket"}, {"trebuchet_giant", "ammo_explosive_shot_30"}};
					for (int i = 0; i < all.length; i++) {
						Vehicle v = put(p.serverLevel(), all[i][0], 1, i * 6, i == 4 ? 2 : 4, 0);
						v.bay(Bay.AMMUNITION).setStackInSlot(0, thing(all[i][1], 64));
					}
				});
			}
			case 440 -> ClientSmoke.server(mc, p -> p.serverLevel().getEntitiesOfClass(Vehicle.class, new AABB(home).inflate(60)).forEach(v -> check(v.armament.fire(), v.id().getPath() + " shoots")));
			case 452 -> shot(mc, "214_swinging");
			case 466 -> shot(mc, "215_flying");
			case 490 -> shot(mc, "216_landing");
			case 520 -> shot(mc, "217_after");
			case 521 -> ClientSmoke.server(mc, p -> p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(home).inflate(200), e -> e instanceof Vehicle || e instanceof Missile).forEach(net.minecraft.world.entity.Entity::discard));
			case 525 -> ClientSmoke.server(mc, p -> {
				look(p, -4, 3, 0, -45, 15);
				Object[][] crews = {{"ballista_stand_turret", 0, "empire"}, {"cannon_stand_turret", 4, "orc"}, {"catapult_mobile_turret", 8, "xoltec"}, {"trebuchet_stand", 13, "dwarf"}};
				for (Object[] crew : crews) {
					Vehicle v = put(p.serverLevel(), (String) crew[0], 1, (int) crew[1], 6, 0);
					FactionNpc npc = (FactionNpc) AncientWarfareNpc.PEOPLE.get(NpcRole.SIEGE_ENGINEER).get().create(p.serverLevel());
					npc.join((String) crew[2]);
					npc.moveTo(v.position());
					p.serverLevel().addFreshEntity(npc);
					npc.startRiding(v);
				}
			});
			case 560 -> {
				check(mc.level.getEntitiesOfClass(FactionNpc.class, new AABB(home).inflate(40)).stream().filter(n -> n.getVehicle() instanceof Vehicle).count() == 4, "engineers sit on their engines");
				shot(mc, "218_engineers");
				ClientSmoke.server(mc, p -> p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(home).inflate(60), e -> e instanceof Vehicle || e instanceof FactionNpc).forEach(net.minecraft.world.entity.Entity::discard));
			}
			case 565 -> {
				return true;
			}
			default -> {}
		}
		return false;
	}
}
