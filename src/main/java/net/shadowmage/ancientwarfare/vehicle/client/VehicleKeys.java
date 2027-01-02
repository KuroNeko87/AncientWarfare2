package net.shadowmage.ancientwarfare.vehicle.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.vehicle.config.AWVehicleConfig;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.entity.Vehicle;
import net.shadowmage.ancientwarfare.vehicle.network.AWVehicleNetwork;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** The keys of 1.12.2. They count only while one drives; what else lies on them does nothing meanwhile. */
public final class VehicleKeys {
	private record While(boolean armed) implements IKeyConflictContext {
		@Override
		public boolean isActive() {
			Vehicle v = driven();
			return v != null && Minecraft.getInstance().screen == null && (!armed || v.kind().weapon() != null);
		}

		@Override
		public boolean conflicts(IKeyConflictContext other) {
			return other instanceof While;
		}
	}

	private static final While DRIVING = new While(false);
	private static final While ARMED = new While(true);
	static final List<KeyMapping> ALL = new ArrayList<>();
	static final KeyMapping FORWARD = key("forward", GLFW.GLFW_KEY_W, DRIVING);
	static final KeyMapping REVERSE = key("reverse", GLFW.GLFW_KEY_S, DRIVING);
	static final KeyMapping LEFT = key("left", GLFW.GLFW_KEY_A, DRIVING);
	static final KeyMapping RIGHT = key("right", GLFW.GLFW_KEY_D, DRIVING);

	static final KeyMapping AIM_UP = key("aim_up", GLFW.GLFW_KEY_R, ARMED);
	static final KeyMapping AIM_DOWN = key("aim_down", GLFW.GLFW_KEY_F, ARMED);
	static final KeyMapping TURRET_LEFT = key("turret_left", GLFW.GLFW_KEY_Z, ARMED);
	static final KeyMapping TURRET_RIGHT = key("turret_right", GLFW.GLFW_KEY_X, ARMED);
	static final KeyMapping FIRE = key("fire", GLFW.GLFW_KEY_SPACE, ARMED);
	static final KeyMapping PREVIOUS = key("ammo_previous", GLFW.GLFW_KEY_T, ARMED);
	static final KeyMapping NEXT = key("ammo_next", GLFW.GLFW_KEY_G, ARMED);
	static final KeyMapping SELECT = key("ammo_select", GLFW.GLFW_KEY_V, ARMED);
	static final KeyMapping MOUSE_AIM = key("mouse_aim", GLFW.GLFW_KEY_C, ARMED);
	private static final double SIGHT = 140;

	private static int sentTo;
	private static AWVehicleNetwork.Steer sent = new AWVehicleNetwork.Steer(0, 0, 0, 0);
	/** What the look rests on, for the screen. */
	@Nullable
	static Vec3 target;

	private VehicleKeys() {}

	private static KeyMapping key(String name, int usual, While when) {
		KeyMapping key = new KeyMapping("key.ancientwarfarevehicle." + name, when, InputConstants.Type.KEYSYM, usual, "key.categories.ancientwarfarevehicle");
		ALL.add(key);
		return key;
	}

	/** What the player at this screen drives. */
	@Nullable
	static Vehicle driven() {
		LocalPlayer player = Minecraft.getInstance().player;
		return player != null && player.getVehicle() instanceof Vehicle v && v.driver() == player ? v : null;
	}

	private static int between(KeyMapping less, KeyMapping more) {
		return (more.isDown() ? 1 : 0) - (less.isDown() ? 1 : 0);
	}

	private static void act(KeyMapping key, AWVehicleNetwork.Deed deed) {
		while (key.consumeClick()) {
			PacketDistributor.sendToServer(new AWVehicleNetwork.Act(deed));
		}
	}

	/** The block or creature in the middle of the screen; of a creature a place a bit above its middle. */
	@Nullable
	private static Vec3 look(Vehicle vehicle) {
		LocalPlayer player = Minecraft.getInstance().player;
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1).scale(SIGHT));
		HitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		Vec3 to = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
		EntityHitResult creature = ProjectileUtil.getEntityHitResult(player.level(), player, eye, to, new AABB(eye, to).inflate(1), e -> e != vehicle && e.isPickable() && !e.isSpectator() && e.getVehicle() != vehicle, 0.3F);
		if (creature != null) {
			Entity e = creature.getEntity();
			return new Vec3(e.getX(), e.getY() + e.getBbHeight() * 0.65D, e.getZ());
		}
		return block.getType() == HitResult.Type.MISS ? null : to;
	}

	static void tick() {
		Vehicle vehicle = driven();
		if (vehicle == null) {
			sentTo = 0;
			target = null;
			return;
		}
		AWVehicleNetwork.Steer now = new AWVehicleNetwork.Steer(between(REVERSE, FORWARD), between(LEFT, RIGHT), between(AIM_DOWN, AIM_UP), between(TURRET_LEFT, TURRET_RIGHT));
		if (sentTo != vehicle.getId() || !now.equals(sent)) {
			sentTo = vehicle.getId();
			sent = now;
			PacketDistributor.sendToServer(now);
		}
		while (MOUSE_AIM.consumeClick()) {
			boolean on = !AWVehicleConfig.MOUSE_AIM.get();
			AWVehicleConfig.MOUSE_AIM.set(on);
			AWVehicleConfig.MOUSE_AIM.save();
			Minecraft.getInstance().player.displayClientMessage(Component.translatable("message.ancientwarfarevehicle.mouse_aim_" + (on ? "on" : "off")), true);
		}
		while (FIRE.consumeClick()) {
			if (vehicle.armament.next() == null && vehicle.kind().weapon().mechanism() != Vehicles.Mechanism.RAM) {
				Minecraft.getInstance().player.displayClientMessage(Component.translatable("message.ancientwarfarevehicle.no_ammunition"), true);
			} else {
				PacketDistributor.sendToServer(new AWVehicleNetwork.Act(AWVehicleNetwork.Deed.FIRE));
			}
		}
		act(NEXT, AWVehicleNetwork.Deed.NEXT);
		act(PREVIOUS, AWVehicleNetwork.Deed.PREVIOUS);
		act(SELECT, AWVehicleNetwork.Deed.LIST);
		Vehicles.Weapon weapon = vehicle.kind().weapon();
		if (weapon != null && weapon.mechanism() != Vehicles.Mechanism.RAM && AWVehicleConfig.MOUSE_AIM.get() && Minecraft.getInstance().screen == null) {
			target = look(vehicle);
			if (target != null && vehicle.tickCount % 3 == 0) {
				PacketDistributor.sendToServer(new AWVehicleNetwork.Aim(target));
			}
		} else {
			target = null;
		}
		for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
			if (!(other.getKeyConflictContext() instanceof While) && ALL.stream().anyMatch(k -> !k.isUnbound() && k.getKey().equals(other.getKey()) && k.getKeyConflictContext().isActive())) {
				while (other.consumeClick()) {
					// such as the chat, on the key for the next ammunition
				}
			}
		}
	}
}
