package net.shadowmage.ancientwarfare.structure.legacy;

import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.shadowmage.ancientwarfare.structure.block.DecorBlock;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties.Coffin;
import net.shadowmage.ancientwarfare.structure.block.DecorProperties.Totem;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

/** Blocks of this mod in old templates: what used to be in block entities is now mostly in the block state. */
final class OwnBlocks {
	private static final String NAMESPACE = "ancientwarfarestructure:";
	private static final Set<String> LOOT = Set.of("advanced_loot_chest", "loot_basket", "urn", "gravestone", "wooden_coffin", "stone_coffin");
	private static final Set<String> COLORED = Set.of("altar_candle", "altar_long_cloth", "altar_short_cloth");

	private static final String MACHINES = "ancientwarfareautomation:";

	/** What was one block with three kinds is three blocks now. @return the id today, or null if that block does not exist yet */
	@Nullable
	private static String machine(String name, @Nullable String tier) {
		for (String id : tier == null || tier.isEmpty() ? List.of(name, name + "_light", name + "_small") : List.of(name, name + "_" + tier)) {
			if (BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(id))) {
				return id;
			}
		}
		return null;
	}

	/** They pointed somewhere in the block entity and point there in the state now. Their energy and their fuel are not brought along. */
	private static Result machine(String name, AwsTemplate.Rule rule, CompoundTag state) {
		CompoundTag tag = rule.tag();
		String id = machine(name, state.getCompound("Properties").getString(name.endsWith("_storage") && !name.contains("flywheel") ? "size" : "tier"));
		int way = tag.contains("orientation") ? tag.getInt("orientation") : tag.getCompound("teData").contains("orientation") ? tag.getCompound("teData").getInt("orientation") : -1;
		var facing = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).getStateDefinition().getProperty("facing");
		String to = way < 0 ? "north" : Direction.from3DDataValue(way).getName();
		return new Result(LegacyStates.state(id, facing != null && facing.getValue(to).isPresent() ? Map.of("facing", to) : Map.of()), null);
	}

	record Result(CompoundTag state, @Nullable CompoundTag nbt) {}

	private OwnBlocks() {}

	static boolean handles(String name) {
		return name.startsWith(MACHINES) && machine(name, null) != null || name.equals(NAMESPACE + "structure_scanner_block") || name.startsWith(NAMESPACE) && BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(name));
	}

	static boolean recordedByMainBlock(AwsTemplate.Rule rule) {
		return Set.of("coffin", "totemPart").contains(rule.plugin()) && rule.tag().getBoolean("mainBlock");
	}

	static Result convert(String name, AwsTemplate.Rule rule, CompoundTag state, LegacyStates states, Consumer<CompoundTag> items, Consumer<String> note) {
		if (name.startsWith(MACHINES)) {
			return machine(name, rule, state);
		}
		String block = name.substring(NAMESPACE.length());
		CompoundTag tag = rule.tag();
		CompoundTag data = tag.getCompound("teData").copy();
		Map<String, String> properties = new TreeMap<>();
		CompoundTag recorded = state.getCompound("Properties");
		recorded.getAllKeys().forEach(k -> properties.put(k, recorded.getString(k)));
		if (tag.contains("facing", Tag.TAG_STRING)) { // the state beside it was recorded without looking at the block entity
			properties.put("facing", tag.getString("facing"));
		}
		CompoundTag nbt = null;
		if (Set.of("coffin", "totemPart").contains(rule.plugin()) && !tag.getBoolean("mainBlock")) {
			return new Result(LegacyStates.state("minecraft:air", Map.of()), null);
		}
		if (block.equals("gate_proxy")) { // the gate brings its own
			return new Result(LegacyStates.state("minecraft:air", Map.of()), null);
		}
		if (block.equals("structure_scanner_block")) {
			note.accept("a scanner its builder forgot left out");
			return new Result(LegacyStates.state("minecraft:air", Map.of()), null);
		}
		switch (block) {
			case "sound_block" -> {
				nbt = new CompoundTag();
				nbt.put("tuneData", data.getCompound("tuneData").copy());
				if (!data.getString("block").isEmpty()) {
					CompoundTag item = new CompoundTag();
					item.putString("id", data.getString("block"));
					item.putByte("Count", (byte) 1);
					item.putShort("Damage", (short) data.getInt("meta"));
					String now = states.item(item).getString("id"); // full blocks have the same id as their items
					nbt.put("disguise", LegacyStates.state(BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(now)) ? now : "minecraft:stone", Map.of()));
				}
			}
			case "advanced_spawner" -> {
				CompoundTag settings = data.getCompound("spawnerSettings");
				spawner(settings, states, items);
				properties.put("transparent", String.valueOf(settings.getBoolean("transparent")));
				nbt = new CompoundTag();
				nbt.put("spawnerSettings", settings);
			}
			case "wooden_coffin", "stone_coffin" -> {
				Coffin way = Coffin.valueOf(data.getString("direction").isEmpty() ? "NORTH" : data.getString("direction").toUpperCase(java.util.Locale.ROOT));
				properties.put("variant", data.getString("variant"));
				properties.put("piece", "0");
				if (block.equals("wooden_coffin")) {
					properties.put("upright", String.valueOf(data.getBoolean("upright")));
					properties.put("direction", way.getSerializedName());
				} else {
					properties.put("facing", way.getSerializedName().contains("_") ? "north" : way.getSerializedName());
				}
			}
			case "gravestone" -> properties.put("variant", String.valueOf(Math.max(1, data.getInt("variant"))));
			case "totem_part" -> properties.put("variant", Totem.values()[Math.floorMod(tag.getByte("variant"), Totem.values().length)].getSerializedName());
			case "stake" -> {
				boolean foot = "bottom".equals(properties.get("part"));
				properties.put("on_fire", String.valueOf(foot && data.getBoolean("burns"))); // the recorded state always says true
				String creature = data.getString("entityName");
				if (foot && !creature.isEmpty()) {
					nbt = new CompoundTag();
					nbt.putString("entityName", creature.startsWith("minecraft:") ? renamed(creature, states) : creature);
					nbt.putBoolean("entityOnFire", data.getBoolean("entityOnFire"));
				}
			}
			case "statue" -> {
				nbt = new CompoundTag();
				nbt.put("entityStatueInfo", data.getCompound("entityStatueInfo").copy());
			}
			case "decorative_flag", "protection_flag" -> {
				nbt = new CompoundTag();
				nbt.putString("name", data.getString("name"));
			}
			default -> {}
		}
		if (COLORED.contains(block)) {
			nbt = new CompoundTag();
			nbt.putInt("color", data.getBoolean("customColor") ? data.getInt("color") : dye(data.getInt("dyeColor")));
			for (String key : List.of("flameColor", "flameSmoke")) {
				if (data.contains(key)) {
					nbt.put(key, data.get(key).copy());
				}
			}
		}
		if (LOOT.contains(block)) {
			nbt = loot(data, states, items);
			if (data.getBoolean("open") || data.getBoolean("opening")) {
				nbt.putLong("openedAt", 0L);
			}
		}
		if (nbt != null) {
			nbt.putString("id", NAMESPACE + switch (block) {
				case "advanced_spawner", "advanced_loot_chest", "sound_block", "stake", "statue" -> block + "_tile";
				case "loot_basket" -> block;
				case "urn", "gravestone", "wooden_coffin", "stone_coffin" -> "urn_tile";
				case "decorative_flag", "protection_flag" -> "decorative_flag_tile";
				default -> "colored_tile";
			});
		} else if (Set.of("drafting_station").contains(block) && !data.getCompound("inputInventory").getList("Items", Tag.TAG_COMPOUND).isEmpty()) {
			note.accept("materials in a drafting station left out");
		}
		return new Result(state(name, properties), nbt);
	}

	/** Dye numbers ran backwards before 1.13. */
	private static int dye(int number) {
		return DyeColor.byId(15 - (number & 15)).getTextureDiffuseColor() & 0xFFFFFF;
	}

	/** Only properties and values the block has, so that nothing unknown ends up in a file. */
	private static CompoundTag state(String name, Map<String, String> properties) {
		Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(name));
		Map<String, String> kept = new TreeMap<>();
		properties.forEach((k, v) -> {
			var property = block.getStateDefinition().getProperty(k);
			if (property != null && property.getValue(v).isPresent()) {
				kept.put(k, v);
			}
		});
		return LegacyStates.state(name, kept);
	}

	static Map<BlockPos, CompoundTag> parts(CompoundTag state) {
		BlockState main = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), state);
		Map<BlockPos, CompoundTag> out = new java.util.LinkedHashMap<>();
		if (main.getBlock() instanceof DecorBlock decor) {
			decor.layout().parts(main).forEach((at, part) -> out.put(at, NbtUtils.writeBlockState(part)));
		}
		return out;
	}

	private static void spawner(CompoundTag settings, LegacyStates states, Consumer<CompoundTag> items) {
		for (Tag g : settings.getList("spawnGroups", Tag.TAG_COMPOUND)) {
			for (Tag s : ((CompoundTag) g).getList("settingsList", Tag.TAG_COMPOUND)) {
				CompoundTag entry = (CompoundTag) s;
				String id = entry.getString("entityId");
				if (id.startsWith("minecraft:")) {
					entry.putString("entityId", renamed(id, states));
				}
				if (entry.contains("customTag")) {
					entry.put("customTag", creature(id, entry.getCompound("customTag"), states, items));
				}
			}
		}
		items.accept(settings.getCompound("inventory"));
	}

	/** Several creatures got new names in 1.13 and 1.14. */
	private static String renamed(String id, LegacyStates states) {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", id);
		return states.entity(tag).getString("id");
	}

	private static CompoundTag creature(String id, CompoundTag data, LegacyStates states, Consumer<CompoundTag> items) {
		CompoundTag out = data.copy();
		LegacyConverter.SCAN_LEFTOVERS.forEach(out::remove);
		LegacyConverter.clean(out);
		if (id.startsWith("minecraft:") && !out.isEmpty()) {
			out.putString("id", id);
			out = states.entity(out);
			LegacyConverter.attributes(out);
		} else {
			LegacyConverter.names(out);
			items.accept(out);
			if (id.startsWith("ancientwarfarenpc:")) {
				LegacyConverter.attributes(out);
				if (!out.getBoolean("hasCustomEquipment")) {
					List.of("HandItems", "ArmorItems", "HandDropChances", "ArmorDropChances").forEach(out::remove);
				}
			}
		}
		out.remove("id");
		return out;
	}

	private static CompoundTag loot(CompoundTag data, LegacyStates states, Consumer<CompoundTag> items) {
		CompoundTag nbt = new CompoundTag();
		CompoundTag loot = data.getCompound("lootSettings").copy();
		String table = data.getString("LootTable");
		if (!loot.getBoolean("hasLoot") && !table.isEmpty() && !table.equals("minecraft:")) { // chests placed by hand kept their table where vanilla does
			loot.putBoolean("hasLoot", true);
			loot.putString("lootTableName", table);
			loot.putInt("lootRolls", Math.max(1, loot.getInt("lootRolls")));
		}
		if (!loot.getString("lootTableName").contains(":") || loot.getString("lootTableName").endsWith(":")) {
			loot.remove("lootTableName");
			loot.remove("hasLoot");
		}
		if (loot.getBoolean("spawnEntity")) {
			loot.put("entityNBT", creature(loot.getString("entity"), loot.getCompound("entityNBT"), states, items));
			if (loot.getString("entity").startsWith("minecraft:")) {
				loot.putString("entity", renamed(loot.getString("entity"), states));
			}
		}
		for (String flag : List.of("hasLoot", "splashPotion", "spawnEntity", "hasMessage")) {
			if (!loot.getBoolean(flag)) {
				loot.remove(flag);
			}
		}
		boolean used = loot.getBoolean("hasLoot") || loot.getBoolean("splashPotion") || loot.getBoolean("spawnEntity") || loot.getBoolean("hasMessage");
		if (used) {
			nbt.put("lootSettings", loot);
		}
		ListTag kept = data.getList("Items", Tag.TAG_COMPOUND).copy();
		if (!kept.isEmpty()) {
			nbt.put("Items", kept);
			items.accept(nbt);
		}
		return nbt;
	}
}
