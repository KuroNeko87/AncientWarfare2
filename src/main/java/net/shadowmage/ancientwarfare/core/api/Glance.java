package net.shadowmage.ancientwarfare.core.api;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.function.Consumer;

/** A block entity or creature that says a few words about itself to whoever looks at it, in a mod that shows such things. */
public interface Glance {
	/** Only on the server. Says nothing that this player could not find out by other means: numbers and work are for those who may use it. */
	void glance(Player who, Consumer<Component> say);

	static Component line(String key, Object... values) {
		return Component.translatable("glance.ancientwarfare." + key, values);
	}

	static void owner(Owned thing, Consumer<Component> say) {
		if (thing.owner() != null && !thing.owner().name().isEmpty()) {
			say.accept(line("owner", thing.owner().name()));
		}
	}
}
