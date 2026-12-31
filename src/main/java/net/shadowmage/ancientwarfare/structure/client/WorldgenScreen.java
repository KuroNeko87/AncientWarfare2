package net.shadowmage.ancientwarfare.structure.client;

import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.shadowmage.ancientwarfare.structure.worldgen.WorldgenForm;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Where the building at the scanner comes into the world by itself. */
class WorldgenScreen extends SettingsScreen {
	private static final String[] TERRAINS = {"ground", "island", "water", "underwater", "harbor", "lava", "underground", "sky"};
	private final ScannerScreen parent;
	private final Consumer<CompoundTag> done;

	WorldgenScreen(ScannerScreen parent, CompoundTag worldgen, Consumer<CompoundTag> done) {
		super("worldgen", worldgen.isEmpty() ? WorldgenForm.fresh() : worldgen.copy());
		this.parent = parent;
		this.done = done;
	}

	@Override
	void form() {
		toggle(0, 310, "worldgen.enabled", tag, "enabled", true);
		next(20);
		if (!tag.getBoolean("enabled")) {
			return;
		}
		String terrain = tag.getString("terrain");
		int at = Math.max(0, List.of(TERRAINS).indexOf(terrain));
		cycle(0, 153, "worldgen.terrain", TERRAINS, at, i -> tag.putString("terrain", TERRAINS[i]));
		caption(157, "worldgen.territory");
		box(220, 90, tag.getString("territory"), 64, s -> tag.putString("territory", s)).setTooltip(Tooltip.create(text("worldgen.territory.tip")));
		next(20);
		row("weight", "cluster_value");
		row("min_duplicate_distance", "min_distance_from_spawn");
		toggle(0, 153, "worldgen.unique", tag, "unique", false);
		toggle(157, 153, "worldgen.keep_terrain", tag, "keep_terrain", true);
		next(20);
		switch (terrain) {
			case "underground" -> {
				row("min_depth", "max_depth");
				row("min_cover", null);
			}
			case "sky" -> row("flying_height", null);
			case "water", "underwater", "island", "harbor", "lava" -> {
				row("min_water_depth", "max_water_depth");
				slope();
			}
			default -> slope();
		}
		row("min_height", "max_height");
		toggle(0, 153, "worldgen.prevent_hostile_spawns", tag, "prevent_hostile_spawns", false);
		toggle(157, 153, "worldgen.swap_biome_blocks", tag, "swap_biome_blocks", false);
		next(20);
		caption(0, "worldgen.set_biome");
		choice(157, 153, "worldgen.set_biome", "worldgen.set_biome.none", tag.getString("set_biome"), Stream.concat(Stream.of(""), biomes(false).stream()).toList(), id -> tag.putString("set_biome", id));
		next(26);
		toggle(0, 310, "worldgen.everywhere", tag, WorldgenForm.EVERYWHERE, true);
		next(20);
		if (!tag.getBoolean(WorldgenForm.EVERYWHERE)) {
			ids("biomes", biomes(true));
		}
		ids("excluded_biomes", biomes(true));
		ids("dimensions", minecraft.getConnection().levels().stream().map(l -> l.location().toString()).sorted().toList());
	}

	private void slope() {
		if (!tag.getBoolean("keep_terrain")) {
			row("leveling", "fill");
			row("border", null);
		}
	}

	private void row(String left, String right) {
		numberRow(0, 153, "worldgen." + left, tag, left);
		if (right != null) {
			numberRow(157, 153, "worldgen." + right, tag, right);
		}
		next(20);
	}

	private void ids(String key, List<String> all) {
		caption(0, "worldgen." + key);
		ListTag list = list(tag, key);
		button(190, 120, text("worldgen.add"), () -> {
			list.add(new CompoundTag());
			rebuildWidgets();
		});
		next(20);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag line = list.getCompound(i);
			choice(10, 278, "worldgen." + key, "settings.choose", line.getString("id"), all, id -> line.putString("id", id));
			remove(292, list, i);
			next(20);
		}
		next(4);
	}

	private List<String> biomes(boolean tags) {
		HolderLookup.RegistryLookup<net.minecraft.world.level.biome.Biome> biomes = minecraft.level.registryAccess().lookupOrThrow(Registries.BIOME);
		Stream<String> ids = biomes.listElementIds().map(k -> k.location().toString()).sorted();
		return tags ? Stream.concat(ids, biomes.listTagIds().map(t -> "#" + t.location()).sorted()).toList() : ids.toList();
	}

	@Override
	void save() {
		done.accept(tag);
		onClose();
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}
