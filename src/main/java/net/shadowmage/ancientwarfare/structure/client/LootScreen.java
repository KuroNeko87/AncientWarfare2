package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

/** What a loot chest, basket, urn, coffin or gravestone holds and does. */
class LootScreen extends SettingsScreen {
	private static final String[] SOURCES = {"none", "table", "plan"};

	LootScreen(BlockSettings settings) {
		super("loot", settings);
	}

	@Override
	void form() {
		int source = tag.contains("plan") ? 2 : tag.getBoolean("hasLoot") ? 1 : 0;
		cycle(0, 310, "loot.source", SOURCES, source, i -> {
			tag.putBoolean("hasLoot", i == 1);
			tag.remove("plan");
			if (i == 2) {
				tag.putString("plan", "");
			}
		});
		next(20);
		if (source == 1) {
			choice(8, 220, "loot.table", "settings.choose", tag.getString("lootTableName"), settings.first(), id -> tag.putString("lootTableName", id));
			if (tag.getInt("lootRolls") < 1) {
				tag.putInt("lootRolls", 1);
			}
			caption(232, "loot.rolls");
			number(270, 40, tag, "lootRolls");
			next(20);
		} else if (source == 2) {
			choice(8, 302, "loot.plan", "settings.choose", tag.getString("plan"), settings.second(), id -> tag.putString("plan", id));
			next(20);
		}
		next(6);
		toggle(0, 310, "loot.potion", tag, "splashPotion", true);
		next(20);
		if (tag.getBoolean("splashPotion")) {
			ListTag effects = list(tag, "effects");
			for (int i = 0; i < effects.size(); i++) {
				CompoundTag effect = effects.getCompound(i);
				choice(8, 150, "loot.effect", "settings.choose", effect.getString("RegistryName"), BuiltInRegistries.MOB_EFFECT.keySet().stream().map(ResourceLocation::toString).sorted().toList(),
						id -> effect.putString("RegistryName", id));
				caption(162, "loot.seconds");
				box(196, 34, String.valueOf(effect.getInt("Duration") / 20), 5, v -> effect.putInt("Duration", v.isEmpty() ? 0 : Integer.parseInt(v) * 20)).setFilter(v -> v.matches("\\d{0,5}"));
				caption(234, "loot.level");
				box(262, 26, String.valueOf(effect.getByte("Amplifier") + 1), 3, v -> effect.putByte("Amplifier", (byte) Math.max(0, Math.min(127, v.isEmpty() ? 0 : Integer.parseInt(v) - 1))))
						.setFilter(v -> v.matches("\\d{0,3}"));
				remove(292, effects, i);
				next(20);
			}
			button(8, 120, text("loot.add_effect"), () -> {
				CompoundTag effect = new CompoundTag();
				effect.putString("RegistryName", "minecraft:poison");
				effect.putInt("Duration", 200);
				effects.add(effect);
				rebuildWidgets();
			});
			next(20);
		}
		next(6);
		toggle(0, 310, "loot.creature", tag, "spawnEntity", true);
		next(20);
		if (tag.getBoolean("spawnEntity")) {
			choice(8, 150, "spawner.creature", "settings.choose", tag.getString("entity"), SpawnerScreen.creatures(), id -> tag.putString("entity", id));
			data(162, 148, tag, "entityNBT");
			next(20);
		}
		next(6);
		toggle(0, 310, "loot.message", tag, "hasMessage", true);
		next(20);
		if (tag.getBoolean("hasMessage")) {
			box(8, 302, tag.getString("playerMessage"), 1024, s -> tag.putString("playerMessage", s));
			next(20);
		}
	}
}
