package net.shadowmage.ancientwarfare.structure.client;

import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

/** Whose gate it is and how much it can still take. */
class GateScreen extends SettingsScreen {
	GateScreen(BlockSettings settings) {
		super("gate", settings);
	}

	@Override
	void form() {
		caption(0, "gate.owner");
		box(110, 200, tag.getString("owner"), 16, s -> tag.putString("owner", s));
		next(20);
		caption(0, "marker.faction_choice");
		choice(110, 178, "marker.faction_choice", "spawner.no_faction", tag.getString("faction"), settings.second(), s -> tag.putString("faction", s));
		if (!tag.getString("faction").isEmpty()) {
			button(292, 18, net.minecraft.network.chat.Component.literal("x"), () -> {
				tag.putString("faction", "");
				rebuildWidgets();
			});
		}
		next(20);
		numberRow(0, 158, "gate.health", tag, "health");
		next(26);
		button(0, 310, text("gate.take_down"), () -> {
			tag.putBoolean("takeDown", true);
			save();
		});
		next(20);
	}
}
