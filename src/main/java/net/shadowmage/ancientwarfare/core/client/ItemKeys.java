package net.shadowmage.ancientwarfare.core.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import net.shadowmage.ancientwarfare.core.api.KeyItem;
import net.shadowmage.ancientwarfare.core.network.AWNetwork;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** The five keys for special functions: Z, X, C, V and B, as in 1.12.2. They do nothing, and get in nobody's way, unless the hand holds something that listens. */
public final class ItemKeys {
	private static final IKeyConflictContext HOLDING = new IKeyConflictContext() {
		@Override
		public boolean isActive() {
			Minecraft mc = Minecraft.getInstance();
			return mc.screen == null && mc.player != null && (mc.player.getMainHandItem().getItem() instanceof KeyItem || mc.player.getOffhandItem().getItem() instanceof KeyItem);
		}

		@Override
		public boolean conflicts(IKeyConflictContext other) {
			return this == other;
		}
	};
	public static final List<KeyMapping> ALL = List.of(key(1, GLFW.GLFW_KEY_Z), key(2, GLFW.GLFW_KEY_X), key(3, GLFW.GLFW_KEY_C), key(4, GLFW.GLFW_KEY_V), key(5, GLFW.GLFW_KEY_B));

	private ItemKeys() {}

	private static KeyMapping key(int number, int key) {
		return new KeyMapping("keybind.awCore.alt.item.use." + number, HOLDING, InputConstants.Type.KEYSYM, key, "keybind.category.awCore");
	}

	/** What the player calls the key. */
	public static Component name(int key) {
		return ALL.get(key - 1).getTranslatedKeyMessage();
	}

	static void tick(Player player) {
		for (int i = 0; i < ALL.size(); i++) {
			while (ALL.get(i).consumeClick()) {
				for (InteractionHand hand : InteractionHand.values()) {
					ItemStack stack = player.getItemInHand(hand);
					if (stack.getItem() instanceof KeyItem item && item.listensTo(stack, i + 1)) {
						PacketDistributor.sendToServer(new AWNetwork.ItemKey(i + 1));
						break;
					}
				}
			}
		}
	}
}
