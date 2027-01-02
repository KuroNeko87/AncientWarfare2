package net.shadowmage.ancientwarfare.structure.building;

import net.shadowmage.ancientwarfare.structure.worldgen.BiomeBlocks;
import net.minecraft.util.GsonHelper;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.shadowmage.ancientwarfare.core.access.Integration;
import net.shadowmage.ancientwarfare.core.config.AWCompatConfig;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule.Option;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.core.replace.Replacements.Resolution;
import net.shadowmage.ancientwarfare.core.replace.Replacements.Status;
import net.shadowmage.ancientwarfare.npc.trade.Offers;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.encounter.Encounter;
import net.shadowmage.ancientwarfare.structure.loot.LootSettings;
import net.shadowmage.ancientwarfare.structure.block.StatueBlockEntity;
import net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries;

import javax.annotation.Nullable;
import net.shadowmage.ancientwarfare.structure.legacy.OldVehicles;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Turns recorded structure NBT into NBT that only holds installed content. Reads registries and rules; never touches a world. */
public final class BuildingResolver {
	/** Marks block data that came out of a 1.12.2 template of a mod whose format may have changed. Only plain items are taken from it. */
	public static final String LEGACY = "aw_legacy";
	private static final ResourceLocation LOOT_CHEST = ResourceLocation.fromNamespaceAndPath("ancientwarfarestructure", "advanced_loot_chest");
	private static final Set<String> KEEP_ON_REPLACED_ENTITY = Set.of("Rotation", "CustomName", "CustomNameVisible", "PersistenceRequired");

	/** @param alternatives by position in the building: what else may stand there if the first choice cannot */
	public record Resolved(BuildingDefinition building, CompoundTag nbt, Vec3i size, Map<BlockPos, List<BlockState>> alternatives, PlacementReport report) {
		/** Why the current mode does not allow placing this, or null. */
		@Nullable
		public String refusal() {
			return BuildingResolver.refusal(report);
		}
	}

	@Nullable
	public static String refusal(PlacementReport report) {
		int unresolved = report.count(Status.UNRESOLVED);
		return switch (AWCompatConfig.mode()) {
			case PERMISSIVE -> null;
			case FALLBACK -> unresolved > 0 ? "unresolved" : null;
			case STRICT -> unresolved > 0 ? "unresolved" : report.count(Status.FALLBACK) + report.count(Status.PENDING) + report.count(Status.REMOVED) > 0 ? "strict" : null;
		};
	}

	private final BuildingDefinition building;
	private final ReplacementContext context;
	private final PlacementReport report = new PlacementReport();
	private final Map<ResourceLocation, ResourceLocation> biomeBlocks = new HashMap<>();

	private BuildingResolver(BuildingDefinition building, ReplacementContext context) {
		this.building = building;
		this.context = context;
	}

	public static Resolved resolve(BuildingDefinition building, CompoundTag raw, ReplacementContext context) {
		return new BuildingResolver(building, context).run(raw);
	}

	private Resolved run(CompoundTag raw) {
		if (context.biome() != null) {
			for (BuildingDefinition.Palette palette : building.palettes()) {
				if (palette.biomes().stream().anyMatch(b -> matches(b))) {
					palette.blocks().forEach(biomeBlocks::putIfAbsent);
				}
			}
			if (GsonHelper.getAsBoolean(building.worldgen(), "swap_biome_blocks", false)) {
				BiomeBlocks.addTo(biomeBlocks, context.biome());
			}
		}
		Vec3i size = Buildings.size(raw);
		ListTag palette = raw.getList("palette", Tag.TAG_COMPOUND);
		TemplateBuilder out = new TemplateBuilder(size);
		Map<BlockPos, List<BlockState>> alternatives = new HashMap<>();
		CompoundTag[] kept = new CompoundTag[palette.size()]; // almost every block is one of a few unchanged states
		BlockState[] keptStates = new BlockState[palette.size()];
		java.util.BitSet free = new java.util.BitSet();
		List<Pending> wide = new ArrayList<>();
		for (Tag t : raw.getList("blocks", Tag.TAG_COMPOUND)) {
			CompoundTag block = (CompoundTag) t;
			BlockPos pos = TemplateBuilder.pos(block);
			int index = block.getInt("state");
			if (kept[index] != null) {
				if (keptStates[index].isAir()) {
					free.set(cell(pos, size));
				}
				out.block(pos, kept[index], block.contains("nbt") ? contents(block.getCompound("nbt"), keptStates[index], true) : null);
				continue;
			}
			CompoundTag state = palette.getCompound(index);
			ResourceLocation id = ResourceLocation.tryParse(state.getString("Name"));
			if (id == null) {
				report.add(Status.UNRESOLVED, "block", state.getString("Name"), "");
				continue;
			}
			id = biomeBlocks.getOrDefault(id, id);
			Map<String, String> properties = properties(state);
			if (id.equals(LOOT_CHEST) && plainLoot(block.getCompound("nbt"))) {
				CompoundTag chest = new CompoundTag();
				chest.putString("LootTable", block.getCompound("nbt").getCompound("lootSettings").getString("lootTableName"));
				BlockState vanilla = state(ResourceLocation.parse("chest"), properties, Map.of());
				out.block(pos, NbtUtils.writeBlockState(vanilla), contents(chest, vanilla, true));
				report.note("plain loot chests handed over to Lootr");
				continue;
			}
			Resolution r = Replacements.resolve(ReplacementType.BLOCK, id, properties, context, pos);
			if (r.status() == Status.KEPT) {
				keptStates[index] = state(id, properties, Map.of());
				kept[index] = NbtUtils.writeBlockState(keptStates[index]);
				if (keptStates[index].isAir()) {
					free.set(cell(pos, size));
				}
				out.block(pos, kept[index], block.contains("nbt") ? contents(block.getCompound("nbt"), keptStates[index], true) : null);
				continue;
			}
			if (r.empty()) {
				report.add(r.status(), "block", id.toString(), "");
				out.block(pos, NbtUtils.writeBlockState(Blocks.AIR.defaultBlockState()), null);
				if (block.contains("nbt")) {
					report.note("contents of " + id + " left out");
				}
				continue;
			}
			CompoundTag nbt = block.contains("nbt") ? block.getCompound("nbt") : null;
			if (!r.option().extra().isEmpty()) {
				wide.add(new Pending(pos, id, properties, r, nbt)); // needs to know its neighbours first
				continue;
			}
			place(out, alternatives, pos, id, properties, r, r.option(), 0, nbt);
		}
		for (Pending p : wide) {
			placeWide(out, alternatives, p, free, size);
		}
		for (Tag t : raw.getList("entities", Tag.TAG_COMPOUND)) {
			CompoundTag entity = (CompoundTag) t;
			ListTag at = entity.getList("pos", Tag.TAG_DOUBLE);
			CompoundTag nbt = entity(entity.getCompound("nbt"), BlockPos.containing(at.getDouble(0), at.getDouble(1), at.getDouble(2)));
			if (nbt != null) {
				out.entity(at.getDouble(0), at.getDouble(1), at.getDouble(2), nbt);
			}
		}
		return new Resolved(building, out.build(), size, alternatives, report);
	}

	/** Lootr takes over vanilla chests only, and a chest with one table and nothing else loses nothing by becoming one. */
	private static boolean plainLoot(CompoundTag nbt) {
		if (!AWStructureConfig.LOOTR_HANDOVER.get() || !Integration.LOOTR.active() || !nbt.getList("Items", Tag.TAG_COMPOUND).isEmpty()) {
			return false;
		}
		LootSettings loot = new LootSettings();
		loot.read(nbt);
		return loot.plain();
	}

	/** Says now what will come out of a spawner later. Nothing is decided here. */
	private void spawner(CompoundTag settings) {
		for (Encounter.Entry entry : Encounter.legacy(settings).entries()) {
			Resolution r = Replacements.resolve(ReplacementType.ENTITY, entry.entity(), Map.of(), context, null);
			switch (r.status()) {
				case KEPT -> {}
				case PENDING -> report.note("spawner waits for " + entry.entity());
				case UNRESOLVED -> report.note("spawner stays empty: no rule covers " + entry.entity());
				default -> report.note("spawner of " + entry.entity() + (r.empty() ? " stays empty by its rule" : " brings something else"));
			}
		}
	}

	private static int cell(BlockPos pos, Vec3i size) {
		return (pos.getY() * size.getZ() + pos.getZ()) * size.getX() + pos.getX();
	}

	private static boolean inside(BlockPos pos, Vec3i size) {
		return pos.getX() >= 0 && pos.getY() >= 0 && pos.getZ() >= 0 && pos.getX() < size.getX() && pos.getY() < size.getY() && pos.getZ() < size.getZ();
	}

	private record Pending(BlockPos pos, ResourceLocation id, Map<String, String> properties, Resolution resolution, @Nullable CompoundTag nbt) {}

	private boolean matches(String biome) {
		return biome.startsWith("#")
				? context.biome().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BIOME, ResourceLocation.parse(biome.substring(1))))
				: context.biome().is(ResourceLocation.parse(biome));
	}

	private void place(TemplateBuilder out, Map<BlockPos, List<BlockState>> alternatives, BlockPos pos, ResourceLocation from, Map<String, String> properties,
			Resolution r, Option option, int skip, @Nullable CompoundTag nbt) {
		BlockState state = state(option, properties);
		boolean fallback = r.rule() != null && option == r.rule().fallback();
		if (!option.id().equals(from)) { // the same block in its new form is nothing to report
			report.add(fallback ? Status.FALLBACK : Status.REPLACED, "block", from.toString(), option.id().toString());
		}
		List<BlockState> rest = new ArrayList<>();
		r.alternatives().stream().skip(skip).filter(o -> o.extra().isEmpty()).forEach(o -> rest.add(state(o, properties)));
		alternatives.put(pos, rest);
		CompoundTag kept = null;
		if (nbt != null) {
			if (r.rule() != null && r.rule().discardContents()) {
				report.note("contents of " + from + " left out by its rule");
			} else {
				boolean sameBlock = option.id().equals(from) && !nbt.getBoolean(LEGACY);
				kept = contents(nbt, state, sameBlock);
			}
		}
		out.block(pos, NbtUtils.writeBlockState(state), kept);
	}

	/** A replacement that fills several blocks goes in only where the recorded building has air for all of it. */
	private void placeWide(TemplateBuilder out, Map<BlockPos, List<BlockState>> alternatives, Pending p, java.util.BitSet free, Vec3i size) {
		Option option = p.resolution.option();
		BlockState main = state(option, p.properties);
		boolean turns = main.hasProperty(BlockStateProperties.HORIZONTAL_FACING);
		Direction first = turns ? main.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
		Direction facing = first;
		for (int i = 0; i < (turns && option.anyFacing() ? 4 : 1); i++, facing = facing.getClockWise()) {
			Map<BlockPos, BlockState> extra = new LinkedHashMap<>();
			for (ReplacementRule.Extra e : option.extra()) {
				BlockPos at = p.pos.relative(facing.getClockWise(), e.offset().getX()).above(e.offset().getY()).relative(facing, e.offset().getZ());
				BlockState other = state(e.block() == null ? option.id() : e.block(), p.properties, e.properties());
				extra.put(at, turns ? facing(other, facing) : other);
			}
			if (extra.keySet().stream().allMatch(at -> inside(at, size) && free.get(cell(at, size)))) {
				extra.keySet().forEach(at -> free.clear(cell(at, size)));
				extra.forEach((at, state) -> out.block(at, NbtUtils.writeBlockState(state), null));
				report.add(Status.REPLACED, "block", p.id.toString(), option.id().toString());
				if (p.nbt != null) {
					report.note("contents of " + p.id + " left out");
				}
				out.block(p.pos, NbtUtils.writeBlockState(turns ? facing(main, facing) : main), null);
				return;
			}
		}
		List<Option> rest = p.resolution.alternatives();
		for (int i = 0; i < rest.size(); i++) {
			if (rest.get(i).extra().isEmpty()) {
				report.note("no room for " + option.id() + " in place of " + p.id);
				place(out, alternatives, p.pos, p.id, p.properties, p.resolution, rest.get(i), i + 1, p.nbt);
				return;
			}
		}
		report.add(Status.UNRESOLVED, "block", p.id.toString(), option.id() + " has no room");
	}

	private static BlockState facing(BlockState state, Direction facing) {
		return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing) : state;
	}

	public static BlockState state(Option option, Map<String, String> old) {
		Map<String, String> set = new LinkedHashMap<>();
		option.propertyMap().forEach((property, values) -> {
			Map<String, String> mapped = values.get(old.get(property));
			if (mapped != null) {
				set.putAll(mapped);
			}
		});
		set.putAll(option.properties());
		return state(option.id(), old, set);
	}

	/** Default state, plus every old property that still exists with a valid value, plus {@code set}. */
	private static BlockState state(ResourceLocation id, Map<String, String> old, Map<String, String> set) {
		Block block = BuiltInRegistries.BLOCK.get(id);
		BlockState state = block.defaultBlockState();
		for (Map<String, String> source : List.of(old, set)) {
			for (Map.Entry<String, String> e : source.entrySet()) {
				Property<?> property = block.getStateDefinition().getProperty(e.getKey());
				if (property != null) {
					state = with(state, property, e.getValue());
				}
			}
		}
		return state;
	}

	private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
		return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
	}

	static Map<String, String> properties(CompoundTag state) {
		Map<String, String> out = new LinkedHashMap<>();
		CompoundTag properties = state.getCompound("Properties");
		properties.getAllKeys().forEach(k -> out.put(k, properties.getString(k)));
		return out;
	}

	/** Block entity data for the final block. Data of another block is never copied; items are, if the new block holds items. */
	@Nullable
	private CompoundTag contents(CompoundTag nbt, BlockState state, boolean sameBlock) {
		if (sameBlock && !nbt.getBoolean(LEGACY)) {
			CompoundTag copy = nbt.copy();
			name(copy);
			walk(copy);
			if (state.is(AWStructureRegistries.BUILDING_MARKER.get()) && copy.getString("faction").isEmpty()) {
				copy.putString("faction", building.faction()); // the same tower may belong to anybody
			}
			if (state.is(AWStructureRegistries.STAKE.get())) {
				figure(copy, "entityName");
			} else if (state.is(AWStructureRegistries.STATUE.get())) {
				figure(copy.getCompound(StatueBlockEntity.POSE), "statueEntityName");
			}
			if (copy.contains("spawnerSettings")) {
				spawner(copy.getCompound("spawnerSettings"));
			}
			return copy;
		}
		String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
		ListTag items = nbt.getList("Items", Tag.TAG_COMPOUND);
		String loot = nbt.getString("LootTable");
		if (state.getBlock() instanceof EntityBlock e && e.newBlockEntity(BlockPos.ZERO, state) instanceof Container container) {
			CompoundTag kept = new CompoundTag();
			ListTag fit = new ListTag();
			for (Tag t : items) {
				CompoundTag item = (CompoundTag) t;
				if ((item.getByte("Slot") & 255) < container.getContainerSize()) {
					fit.add(item.copy());
				} else {
					report.note(item.getString("id") + " did not fit in " + name);
				}
			}
			if (!fit.isEmpty()) {
				kept.put("Items", fit);
			}
			if (!loot.isEmpty()) {
				kept.putString("LootTable", loot);
			}
			walk(kept);
			return kept;
		}
		if (!items.isEmpty() || !loot.isEmpty()) {
			report.note("items left out: " + name + " cannot hold them");
		} else if (nbt.getAllKeys().stream().anyMatch(k -> !Set.of(LEGACY, "id", "Items", "ForgeCaps", "ForgeData").contains(k))) {
			report.note("old settings of " + (nbt.contains("id") ? nbt.getString("id") : name) + " left out");
		}
		return null;
	}

	/** Somebody else is shown if the creature does not exist here, or nobody. */
	private void figure(CompoundTag tag, String key) {
		ResourceLocation id = tag.getString(key).isEmpty() ? null : StatueBlockEntity.creature(tag.getString(key));
		Resolution r = id == null ? null : Replacements.resolve(ReplacementType.ENTITY, id, context);
		if (r != null && r.status() != Status.KEPT) {
			record("entity", id, r);
			if (r.empty()) {
				tag.remove(key);
			} else {
				tag.putString(key, r.id().toString());
			}
		}
	}

	/** A name as plain text, as command blocks had it before 1.13, would stop the whole building. */
	private static void name(CompoundTag nbt) {
		String name = nbt.getString("CustomName");
		if (!name.isEmpty()) {
			try {
				net.minecraft.network.chat.Component.Serializer.fromJson(name, RegistryAccess.EMPTY);
			}
			catch (RuntimeException e) {
				nbt.putString("CustomName", net.minecraft.network.chat.Component.Serializer.toJson(net.minecraft.network.chat.Component.literal(name), RegistryAccess.EMPTY));
			}
		}
	}

	/** Resolves every item, loot table and spawner creature anywhere inside the data. */
	private void walk(CompoundTag tag) {
		for (String key : List.copyOf(tag.getAllKeys())) {
			Tag value = tag.get(key);
			if (key.endsWith("LootTable") && value instanceof StringTag text) {
				ResourceLocation table = ResourceLocation.tryParse(text.getAsString());
				if (table == null || table.getPath().isEmpty()) {
					tag.remove(key);
					continue;
				}
				Resolution r = Replacements.resolve(ReplacementType.LOOT_TABLE, table, context);
				if (r.status() == Status.KEPT) {
					continue;
				}
				if (r.empty() && building.lootTable() != null) {
					report.add(Status.FALLBACK, "loot_table", table.toString(), building.lootTable().toString());
					tag.putString(key, building.lootTable().toString());
				} else {
					record("loot_table", table, r);
					if (r.empty()) {
						tag.remove(key);
					} else {
						tag.putString(key, r.id().toString());
					}
				}
			} else if (value instanceof CompoundTag child) {
				if (key.equals("tradeList")) { // a price must never lose one of its items
					Offers.resolve(child, this::item, offer -> report.note("an offer of a trader is closed: not all of its items exist"));
					continue;
				}
				if (key.equals("SpawnData") || key.equals("data")) {
					CompoundTag spawned = child.getCompound("entity");
					if (spawned.contains("id")) {
						CompoundTag resolved = entity(spawned, BlockPos.ZERO);
						if (resolved == null) {
							tag.remove(key);
						} else {
							child.put("entity", resolved);
						}
						continue;
					}
				}
				if (item(child)) {
					walk(child);
				} else {
					tag.remove(key);
				}
			} else if (value instanceof ListTag list && list.getElementType() == Tag.TAG_COMPOUND) {
				boolean fixedSlots = key.equals("ArmorItems") || key.equals("HandItems");
				for (int i = list.size() - 1; i >= 0; i--) {
					CompoundTag entry = list.getCompound(i);
					boolean holds = entry.contains("item", Tag.TAG_COMPOUND); // a place in a container that is itself an item
					if (item(entry)) {
						walk(entry);
						if (holds && !entry.contains("item")) {
							list.remove(i);
						}
					} else if (fixedSlots) {
						list.set(i, new CompoundTag());
					} else {
						list.remove(i);
					}
				}
			}
		}
	}

	/** @return false if this is an item that has to go */
	private boolean item(CompoundTag tag) {
		if (!tag.contains("id", Tag.TAG_STRING) || !tag.contains("count", Tag.TAG_ANY_NUMERIC) && !tag.contains("components", Tag.TAG_COMPOUND)) {
			return true;
		}
		ResourceLocation id = ResourceLocation.tryParse(tag.getString("id"));
		if (id == null) {
			return false;
		}
		if (nameless(tag) && tag.getString("id").equals("minecraft:book")) {
			id = ResourceLocation.withDefaultNamespace("book");
		}
		Resolution r = Replacements.resolve(ReplacementType.ITEM, id, net.shadowmage.ancientwarfare.core.item.ItemData.settings(tag.getCompound("components")), context, null);
		if (r.status() == Status.KEPT) {
			return true;
		}
		if (r.empty()) {
			record("item", id, r);
			return false;
		}
		if (r.id().equals(id)) {
			return true;
		}
		record("item", id, r);
		tag.putString("id", r.id().toString());
		tag.remove("components"); // enchantments and settings of another item do not carry over
		return true;
	}

	/**
	 * Enchantments of other mods were only numbers in 1.12.2, and Minecraft made "null" of them, with which the whole item would not load. The item
	 * stays, without them. @return whether it had one
	 */
	private boolean nameless(CompoundTag item) {
		CompoundTag components = item.getCompound("components");
		boolean found = false;
		for (String kind : List.of("minecraft:enchantments", "minecraft:stored_enchantments")) {
			CompoundTag levels = components.getCompound(kind).getCompound("levels");
			if (levels.contains("null") || levels.contains("minecraft:null")) {
				levels.remove("null");
				levels.remove("minecraft:null");
				found = true;
				report.note("an enchantment that 1.12.2 only had as a number is gone from " + item.getString("id"));
				if (levels.isEmpty()) {
					components.remove(kind);
					if (item.getString("id").equals("minecraft:enchanted_book")) {
						item.putString("id", "minecraft:book");
					}
				}
			}
		}
		return found;
	}

	private void record(String type, ResourceLocation id, Resolution r) {
		// A missing item or loot table is reported but does not stop a building from being placed.
		if (r.status() == Status.UNRESOLVED) {
			report.note(type + " " + id + " left out: no rule covers it");
		} else {
			report.add(r.status(), type, id.toString(), r.empty() ? "" : r.id().toString());
		}
	}

	@Nullable
	private CompoundTag entity(CompoundTag nbt, BlockPos at) {
		ResourceLocation id = ResourceLocation.tryParse(nbt.getString("id"));
		if (id == null || nbt.getString("id").isEmpty()) {
			report.add(Status.UNRESOLVED, "entity", nbt.getString("id"), "");
			return null;
		}
		Resolution r = Replacements.resolve(ReplacementType.ENTITY, id, Map.of(), context, at);
		if (r.empty()) {
			report.add(r.status(), "entity", id.toString(), "");
			return null;
		}
		CompoundTag out;
		if (r.id().equals(id) && OldVehicles.is(nbt)) {
			out = OldVehicles.convert(nbt);
		} else if (r.status() == Status.KEPT || r.id().equals(id) && !nbt.getBoolean(LEGACY)) {
			out = nbt.copy();
			out.remove(LEGACY);
		} else {
			if (r.id().equals(id)) {
				report.note("old settings of creature " + id + " left out");
			} else {
				report.add(r.status(), "entity", id.toString(), r.id().toString());
			}
			out = new CompoundTag();
			KEEP_ON_REPLACED_ENTITY.stream().filter(nbt::contains).forEach(k -> out.put(k, nbt.get(k).copy()));
			out.putString("id", r.id().toString());
			if (r.option() != null && !r.option().faction().isEmpty()) {
				out.putString("factionName", r.option().faction());
			}
		}
		if (out.getAllKeys().size() > 1) {
			String kept = out.getString("id");
			walk(out);
			out.putString("id", kept);
		}
		return out;
	}
}
