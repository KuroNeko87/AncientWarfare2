package net.shadowmage.ancientwarfare.vehicle.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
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

	private static int sentTo;
	private static AWVehicleNetwork.Steer sent = new AWVehicleNetwork.Steer(0, 0);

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

	static void tick() {
		Vehicle vehicle = driven();
		if (vehicle == null) {
			sentTo = 0;
			return;
		}
		AWVehicleNetwork.Steer now = new AWVehicleNetwork.Steer(between(REVERSE, FORWARD), between(LEFT, RIGHT));
		if (sentTo != vehicle.getId() || !now.equals(sent)) {
			sentTo = vehicle.getId();
			sent = now;
			PacketDistributor.sendToServer(now);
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
