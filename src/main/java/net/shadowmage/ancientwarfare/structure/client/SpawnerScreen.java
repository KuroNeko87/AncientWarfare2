package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.network.BlockSettings;

import java.util.List;

/** An encounter file, or the settings a 1.12.2 spawner had. */
class SpawnerScreen extends SettingsScreen {
	private static final String[] REDSTONE = {"ignore", "powered", "pulse"};

	SpawnerScreen(BlockSettings settings) {
		super("spawner", settings);
	}

	/** Everything alive, by name. */
	static List<String> creatures() {
		return BuiltInRegistries.ENTITY_TYPE.stream().filter(DefaultAttributes::hasSupplier).map(BuiltInRegistries.ENTITY_TYPE::getKey).filter(id -> !AWStructureConfig.lists(AWStructureConfig.EXCLUDED_ENTITIES, id)).map(ResourceLocation::toString).sorted().toList();
	}

	@Override
	void form() {
		CompoundTag s = child(tag, "settings");
		String encounter = tag.getString("encounter");
		caption(0, "spawner.encounter");
		choice(104, 184, "spawner.encounter", "spawner.own", encounter, settings.first(), id -> tag.putString("encounter", id));
		if (!encounter.isEmpty()) {
			button(292, 18, net.minecraft.network.chat.Component.literal("x"), () -> {
				tag.putString("encounter", "");
				rebuildWidgets();
			});
		}
		next(20);
		toggle(0, 153, "spawner.transparent", s, "transparent", false);
		if (!encounter.isEmpty()) {
			next(20);
			return;
		}
		toggle(157, 153, "spawner.light", s, "lightSensitive", false);
		next(20);
		cycle(0, 153, "spawner.redstone", REDSTONE, !s.getBoolean("respondToRedstone") ? 0 : s.getBoolean("redstoneMode") ? 2 : 1, i -> {
			s.putBoolean("respondToRedstone", i > 0);
			s.putBoolean("redstoneMode", i == 2);
		});
		toggle(157, 153, "spawner.creative", s, "debugMode", false);
		next(20);
		if (!s.contains("ignoreFriends")) {
			s.putBoolean("ignoreFriends", true);
		}
		toggle(0, 310, "spawner.friends", s, "ignoreFriends", false);
		next(20);
		String[][] rows = {{"playerRange", "spawnRange"}, {"maxNearbyMonsters", "mobRange"}, {"spawnDelay", "spawnYOffset"}, {"minDelay", "maxDelay"}, {"xpToDrop", ""}};
		for (String[] row : rows) {
			numberRow(0, 153, "spawner." + row[0], s, row[0]);
			if (!row[1].isEmpty()) {
				numberRow(157, 153, "spawner." + row[1], s, row[1]);
			}
			next(20);
		}
		ListTag groups = list(s, "spawnGroups");
		for (int g = 0; g < groups.size(); g++) {
			CompoundTag group = groups.getCompound(g);
			next(6);
			caption(0, text("spawner.group", g + 1));
			numberRow(157, 131, "spawner.weight", group, "groupWeight");
			remove(292, groups, g);
			next(20);
			ListTag creatures = list(group, "settingsList");
			if (!creatures.isEmpty()) {
				caption(178, "spawner.from");
				caption(214, "spawner.below");
				caption(250, "spawner.total");
				next(14);
			}
			for (int i = 0; i < creatures.size(); i++) {
				CompoundTag creature = creatures.getCompound(i);
				choice(8, 166, "spawner.creature", "spawner.creature", creature.getString("entityId"), creatures(), id -> creature.putString("entityId", id));
				number(178, 34, creature, "minToSpawn");
				number(214, 34, creature, "maxToSpawn").setTooltip(Tooltip.create(text("spawner.below.tip")));
				number(250, 38, creature, "remainingSpawnCount").setTooltip(Tooltip.create(text("spawner.total.tip")));
				remove(292, creatures, i);
				next(20);
				CompoundTag custom = child(creature, "customTag");
				choice(8, 90, "marker.faction_choice", "spawner.no_faction", custom.getString("factionName"), settings.second(), name -> {
					if (name.isEmpty()) {
						custom.remove("factionName");
					} else {
						custom.putString("factionName", name);
					}
				});
				data(102, 186, creature, "customTag");
				next(24);
			}
			button(8, 120, text("spawner.add_creature"), () -> {
				CompoundTag creature = new CompoundTag();
				creature.putString("entityId", "minecraft:zombie");
				creature.putInt("minToSpawn", 1);
				creature.putInt("maxToSpawn", 4);
				creature.putInt("remainingSpawnCount", -1);
				creatures.add(creature);
				rebuildWidgets();
			});
			next(20);
		}
		next(6);
		button(0, 120, text("spawner.add_group"), () -> {
			CompoundTag group = new CompoundTag();
			group.putInt("groupWeight", 1);
			groups.add(group);
			rebuildWidgets();
		});
		next(20);
	}
}
