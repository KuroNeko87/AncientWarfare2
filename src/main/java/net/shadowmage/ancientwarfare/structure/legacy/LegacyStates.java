package net.shadowmage.ancientwarfare.structure.legacy;

import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.DSL;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.fixes.BlockStateData;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Vanilla's own upgrade from 1.12.2, applied to single states, items and entities. */
final class LegacyStates {
	private static final int V1_12_2 = 1343;
	private static final int V1_20_1 = 3465;
	/** Just after "the flattening", when block names and states got their modern form. */
	private static final int FLATTENED = 1451;
	private static final String NEEDS_CHUNK = "%%FILTER_ME%%";
	private static final Map<String, String> RENAMED = Map.of("false", "none", "true", "low");

	private final DataFixer fixer;
	/** Templates repeat the same few hundred states, items and block entities thousands of times. */
	private final Map<CompoundTag, CompoundTag> blocks = new HashMap<>();
	private final Map<CompoundTag, CompoundTag> items = new HashMap<>();
	private final Map<CompoundTag, Optional<CompoundTag>> blockEntities = new HashMap<>();
	private final int current = SharedConstants.getCurrentVersion().getDataVersion().getVersion();

	LegacyStates(DataFixer fixer) {
		this.fixer = fixer;
	}

	private CompoundTag fix(DSL.TypeReference type, CompoundTag tag, int from) {
		return (CompoundTag) fixer.update(type, new Dynamic<Tag>(NbtOps.INSTANCE, tag), from, current).getValue();
	}

	/**
	 * Vanilla's upgrade does nothing for a block entity on its own, and with some mods installed not for a creature either (it only logs an
	 * error). Both work inside a structure file, which is also the path vanilla itself uses for old structures.
	 */
	private CompoundTag insideFile(CompoundTag blockEntity, @Nullable CompoundTag entity, int from) {
		CompoundTag block = new CompoundTag();
		block.putInt("state", 0);
		block.put("pos", ints(0, 0, 0));
		block.put("nbt", blockEntity.copy());
		ListTag blocks = new ListTag();
		blocks.add(block);
		ListTag palette = new ListTag();
		palette.add(state("minecraft:air", Map.of()));
		ListTag entities = new ListTag();
		if (entity != null) {
			CompoundTag e = new CompoundTag();
			e.put("nbt", entity.copy());
			entities.add(e);
		}
		if (from == V1_12_2) {
			OldItems.separateAll(blocks);
			OldItems.separateAll(entities);
		}
		CompoundTag file = new CompoundTag();
		file.put("size", ints(1, 1, 1));
		file.put("palette", palette);
		file.put("blocks", blocks);
		file.put("entities", entities);
		CompoundTag fixed = (CompoundTag) fixer.update(References.STRUCTURE, new Dynamic<Tag>(NbtOps.INSTANCE, file), from, current).getValue();
		return (entity == null ? fixed.getList("blocks", Tag.TAG_COMPOUND) : fixed.getList("entities", Tag.TAG_COMPOUND)).getCompound(0).getCompound("nbt").copy();
	}

	private static CompoundTag chest() {
		CompoundTag chest = new CompoundTag();
		chest.putString("id", "minecraft:chest");
		return chest;
	}

	/** @return empty if 1.12.2 vanilla did not have this block entity */
	Optional<CompoundTag> blockEntity(CompoundTag old) {
		return blockEntities.computeIfAbsent(old.copy(), tag -> {
			try {
				return Optional.of(insideFile(tag.copy(), null, V1_12_2));
			}
			catch (RuntimeException e) {
				return Optional.empty();
			}
		}).map(CompoundTag::copy);
	}

	/** For a block entity put together by hand in the form of 1.20.1. */
	CompoundTag since1201(CompoundTag blockEntity) {
		return insideFile(blockEntity, null, V1_20_1);
	}

	CompoundTag entity(CompoundTag old) {
		return insideFile(chest(), old, V1_12_2);
	}

	CompoundTag item(CompoundTag old) {
		CompoundTag known = items.get(old);
		if (known == null) {
			CompoundTag chest = chest();
			ListTag list = new ListTag();
			list.add(old.copy());
			chest.put("Items", list);
			known = insideFile(chest, null, V1_12_2).getList("Items", Tag.TAG_COMPOUND).getCompound(0);
			OldItems.settle(known, this::item);
			items.put(old.copy(), known);
		}
		return known.copy();
	}

	private static ListTag ints(int... values) {
		ListTag list = new ListTag();
		for (int v : values) {
			list.add(IntTag.valueOf(v));
		}
		return list;
	}

	static CompoundTag state(String name, Map<String, String> properties) {
		CompoundTag out = new CompoundTag();
		out.putString("Name", name);
		if (!properties.isEmpty()) {
			CompoundTag p = new CompoundTag();
			properties.forEach(p::putString);
			out.put("Properties", p);
		}
		return out;
	}

	/** Other mods' blocks pass through unchanged; replacement rules deal with them when the building is placed. */
	CompoundTag block(CompoundTag blockState) {
		return blocks.computeIfAbsent(blockState.copy(), this::upgrade).copy();
	}

	private CompoundTag upgrade(CompoundTag blockState) {
		String name = blockState.getString("blockName");
		CompoundTag old = new CompoundTag();
		old.putString("Name", name.contains(":") ? name : "minecraft:" + name);
		CompoundTag properties = blockState.getCompound("properties");
		if (!properties.isEmpty()) {
			old.put("Properties", properties.copy());
		}
		if (!old.getString("Name").startsWith("minecraft:")) {
			return old;
		}
		// Vanilla upgrades doors with the whole chunk at hand; for a single half it returns a turned door. Their properties never changed.
		CompoundTag flat = old.getString("Name").endsWith("_door") ? null : flatten(old);
		if (flat == null) {
			String base = BlockStateData.upgradeBlock(old.getString("Name"));
			if (base.equals(NEEDS_CHUNK)) {
				base = old.getString("Name");
			}
			flat = new CompoundTag();
			flat.putString("Name", base);
			if (!properties.isEmpty()) {
				flat.put("Properties", properties.copy());
			}
		}
		if (old.getString("Name").equals("minecraft:vine")) {
			flat.getCompound("Properties").putString("up", properties.getString("up")); // vanilla always adds a vine to the ceiling
		}
		CompoundTag modern = fix(References.BLOCK_STATE, flat, FLATTENED);
		return tidy(modern, properties);
	}

	private static CompoundTag flatten(CompoundTag old) {
		Dynamic<?> result = BlockStateData.upgradeBlockStateTag(new Dynamic<Tag>(NbtOps.INSTANCE, old));
		// Vanilla marks blocks it can only upgrade with a whole chunk around them (beds, skulls, flower pots) with a made-up name.
		return result.getValue() == old || result.get("Name").asString("").equals(NEEDS_CHUNK) ? null : ((CompoundTag) result.getValue()).copy();
	}

	/** Keeps only properties that exist, and restores recorded connections the name-only upgrade does not know about. */
	private static CompoundTag tidy(CompoundTag state, CompoundTag recorded) {
		ResourceLocation id = ResourceLocation.tryParse(state.getString("Name"));
		if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) {
			return state;
		}
		Block block = BuiltInRegistries.BLOCK.get(id);
		CompoundTag kept = new CompoundTag();
		CompoundTag now = state.getCompound("Properties");
		for (Property<?> property : block.getStateDefinition().getProperties()) {
			String name = property.getName();
			String value = now.contains(name) ? now.getString(name) : recorded.getString(name);
			if (property.getValue(value).isEmpty()) {
				value = RENAMED.getOrDefault(value, "");
			}
			if (property.getValue(value).isPresent()) {
				kept.putString(name, value);
			}
		}
		CompoundTag out = new CompoundTag();
		out.putString("Name", state.getString("Name"));
		if (!kept.isEmpty()) {
			out.put("Properties", kept);
		}
		return out;
	}

	/** 1.12.2 kept half of a door's settings in each half, and a tall plant's kind only in the lower one. */
	static CompoundTag joinHalves(CompoundTag state, CompoundTag other) {
		CompoundTag p = state.getCompound("Properties");
		CompoundTag q = other.getCompound("Properties");
		boolean upper = p.getString("half").equals("upper");
		if (!q.getString("half").equals(upper ? "lower" : "upper")) {
			return state;
		}
		CompoundTag out = state.copy();
		if (p.contains("hinge")) {
			if (state.getString("Name").equals(other.getString("Name"))) {
				for (String key : upper ? new String[] {"facing", "open"} : new String[] {"hinge", "powered"}) {
					out.getCompound("Properties").putString(key, q.getString(key));
				}
			}
		} else if (upper && !q.contains("hinge")) {
			out.putString("Name", other.getString("Name"));
		}
		return out;
	}
}
