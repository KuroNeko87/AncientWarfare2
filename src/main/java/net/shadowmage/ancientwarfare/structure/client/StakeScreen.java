package net.shadowmage.ancientwarfare.structure.client;

import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

/** Who is tied to a stake, and what burns. */
class StakeScreen extends SettingsScreen {
	StakeScreen(BlockSettings settings) {
		super("stake", settings);
	}

	@Override
	void form() {
		caption(0, "spawner.creature");
		choice(104, 184, "spawner.creature", "stake.nobody", tag.getString("creature"), SpawnerScreen.creatures(), id -> tag.putString("creature", id));
		if (!tag.getString("creature").isEmpty()) {
			button(292, 18, net.minecraft.network.chat.Component.literal("x"), () -> {
				tag.putString("creature", "");
				rebuildWidgets();
			});
		}
		next(20);
		toggle(0, 153, "stake.on_fire", tag, "onFire", false);
		toggle(157, 153, "stake.burns", tag, "burns", false);
		next(20);
	}
}
