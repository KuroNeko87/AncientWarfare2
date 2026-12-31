package net.shadowmage.ancientwarfare.structure.legacy;

import net.minecraft.core.RegistryAccess;
import net.shadowmage.ancientwarfare.structure.gate.GateType;
import net.shadowmage.ancientwarfare.structure.gate.GateEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.nbt.NbtUtils;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.datafixers.DataFixer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Turns a 1.12.2 template into structure NBT plus a building definition. Content of other mods keeps its old ID and data, so nothing is
 * decided or lost here: replacement rules act when the building is placed, and can still change later.
 */
public final class LegacyConverter {
	private static final Map<String, String> POTTED = Map.ofEntries(
			Map.entry("minecraft:red_flower:0", "poppy"), Map.entry("minecraft:red_flower:1", "blue_orchid"), Map.entry("minecraft:red_flower:2", "allium"),
			Map.entry("minecraft:red_flower:3", "azure_bluet"), Map.entry("minecraft:red_flower:4", "red_tulip"), Map.entry("minecraft:red_flower:5", "orange_tulip"),
			Map.entry("minecraft:red_flower:6", "white_tulip"), Map.entry("minecraft:red_flower:7", "pink_tulip"), Map.entry("minecraft:red_flower:8", "oxeye_daisy"),
			Map.entry("minecraft:yellow_flower:0", "dandelion"), Map.entry("minecraft:sapling:0", "oak_sapling"), Map.entry("minecraft:sapling:1", "spruce_sapling"),
			Map.entry("minecraft:sapling:2", "birch_sapling"), Map.entry("minecraft:sapling:3", "jungle_sapling"), Map.entry("minecraft:sapling:4", "acacia_sapling"),
			Map.entry("minecraft:sapling:5", "dark_oak_sapling"), Map.entry("minecraft:red_mushroom:0", "red_mushroom"),
			Map.entry("minecraft:brown_mushroom:0", "brown_mushroom"), Map.entry("minecraft:cactus:0", "cactus"), Map.entry("minecraft:deadbush:0", "dead_bush"),
			Map.entry("minecraft:tallgrass:2", "fern"));
	private static final String[] SKULLS = {"skeleton", "wither_skeleton", "zombie", "player", "creeper", "dragon"};
	/** World state of a creature at the moment it was scanned. */
	static final List<String> SCAN_LEFTOVERS = List.of("Pos", "Motion", "Dimension", "PortalCooldown", "FallDistance", "Air", "Fire", "OnGround", "UUID",
			"UUIDMost", "UUIDLeast", "HurtTime", "HurtByTimestamp", "DeathTime", "UpdateBlocked", "ForgeCaps", "Leash", "Leashed", "TileX", "TileY", "TileZ",
			"HomePosX", "HomePosY", "HomePosZ", "WorldUUIDMost", "WorldUUIDLeast");

	/** {@code notes} lists everything that is not carried over one to one. */
	public record Result(BuildingDefinition building, CompoundTag nbt, Map<String, Integer> notes, Set<String> foreign) {}

	private final AwsTemplate template;
	private final LegacyStates states;
	private final Map<String, Integer> notes = new TreeMap<>();
	private final Set<String> foreign = new TreeSet<>();
	private final Map<Integer, Converted> rules = new HashMap<>();
	private final Map<CompoundTag, Map<CompoundTag, CompoundTag>> joined = new HashMap<>();
	private final List<Placed> entities = new ArrayList<>();
	private final Map<BlockPos, Converted> added = new HashMap<>();
	public final BuildingDefinition building;

	/** Some mods keep Minecraft from upgrading old creatures. Their names, equipment and settings would be wrong, and nothing would say so. */
	public static boolean upgradeWorks(DataFixer fixer) {
		CompoundTag old = new CompoundTag();
		old.putString("id", "minecraft:zombie_pigman");
		return new LegacyStates(fixer).entity(old).getString("id").equals("minecraft:zombified_piglin");
	}

	public static Result convert(AwsTemplate template, ResourceLocation id, DataFixer fixer) {
		LegacyConverter converter = new LegacyConverter(template, id, new LegacyStates(fixer));
		CompoundTag nbt = converter.piece(BlockPos.ZERO, template.size(), "", 0);
		return new Result(converter.building, nbt, converter.notes, converter.foreign);
	}

	/** Reads all rules once; blocks are then produced piece by piece. */
	LegacyConverter(AwsTemplate template, ResourceLocation id, LegacyStates states) {
		this.template = template;
		this.states = states;
		this.building = definition(id);
		template.problems().forEach(this::note);
		template.blocks().forEach((n, rule) -> {
			try {
				rules.put(n, block(rule));
			}
			catch (RuntimeException e) {
				note("rule " + n + " (" + rule.plugin() + ") failed: " + e);
			}
		});
		template.entities().forEach(this::entity);
		fillParts();
		turnVines();
	}

	/** Totems and coffins were recorded only by their main block; the rest of them is added here, over whatever was recorded in its place. */
	private void fillParts() {
		Map<Integer, Map<BlockPos, CompoundTag>> large = new HashMap<>();
		template.blocks().forEach((n, rule) -> {
			Converted c = rules.get(n);
			if (c != null && OwnBlocks.recordedByMainBlock(rule)) {
				large.put(n, OwnBlocks.parts(c.state));
			}
		});
		if (large.isEmpty()) {
			return;
		}
		Vec3i size = template.size();
		for (BlockPos at : BlockPos.betweenClosed(0, 0, 0, size.getX() - 1, size.getY() - 1, size.getZ() - 1)) {
			Map<BlockPos, CompoundTag> parts = large.get((int) template.ruleAt(at.getX(), at.getY(), at.getZ()));
			if (parts != null) {
				parts.forEach((offset, state) -> {
					BlockPos to = at.offset(offset);
					if (to.getX() < 0 || to.getY() < 0 || to.getZ() < 0 || to.getX() >= size.getX() || to.getY() >= size.getY() || to.getZ() >= size.getZ()) {
						note("part of " + state.getString("Name") + " reaches out of the template and was left out");
					} else {
						added.put(to, new Converted(state, null));
					}
				});
			}
		}
	}

	private static final List<String> SIDES = List.of("north", "east", "south", "west");

	private Converted at(BlockPos pos) {
		Vec3i size = template.size();
		if (pos.getX() < 0 || pos.getY() < 0 || pos.getZ() < 0 || pos.getX() >= size.getX() || pos.getY() >= size.getY() || pos.getZ() >= size.getZ()) {
			return null;
		}
		Converted extra = added.isEmpty() ? null : added.get(pos);
		return extra != null ? extra : rules.get((int) template.ruleAt(pos.getX(), pos.getY(), pos.getZ()));
	}

	/** Blocks of other mods get the benefit of the doubt. */
	private static boolean holds(@Nullable Converted block) {
		String name = block == null ? "minecraft:air" : block.state.getString("Name");
		ResourceLocation id = ResourceLocation.tryParse(name);
		return !name.equals("minecraft:air") && (id == null || !BuiltInRegistries.BLOCK.containsKey(id)
				|| Block.isShapeFullBlock(BuiltInRegistries.BLOCK.get(id).defaultBlockState().getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)));
	}

	private static Set<String> sides(@Nullable Converted block) {
		if (block == null || !block.state.getString("Name").equals("minecraft:vine")) {
			return Set.of();
		}
		CompoundTag p = block.state.getCompound("Properties");
		return SIDES.stream().filter(s -> p.getString(s).equals("true")).collect(java.util.stream.Collectors.toSet());
	}

	private boolean hangs(BlockPos pos, String side) {
		return holds(at(pos.relative(Direction.byName(side)))) || sides(at(pos.above())).contains(side);
	}

	private static Set<String> turned(Set<String> sides, int turns) {
		return sides.stream().map(s -> SIDES.get((SIDES.indexOf(s) + turns) % 4)).collect(java.util.stream.Collectors.toSet());
	}

	/**
	 * Some templates were scanned by a version that turned vines once too often, so that they float beside their trunk. A vine that has nothing to
	 * hold on to as recorded is turned if it then fits; from the top down, because vines hang on vines.
	 */
	private void turnVines() {
		Set<Integer> vines = new java.util.HashSet<>();
		rules.forEach((n, c) -> {
			if (!sides(c).isEmpty() && !c.state.getCompound("Properties").getString("up").equals("true")) {
				vines.add(n);
			}
		});
		if (vines.isEmpty()) {
			return;
		}
		Vec3i size = template.size();
		List<BlockPos> loose = new ArrayList<>();
		int[] fits = new int[4];
		for (int y = size.getY() - 1; y >= 0; y--) {
			for (int z = 0; z < size.getZ(); z++) {
				for (int x = 0; x < size.getX(); x++) {
					if (vines.contains((int) template.ruleAt(x, y, z))) {
						BlockPos pos = new BlockPos(x, y, z);
						loose.add(pos);
						Set<String> sides = sides(at(pos));
						for (int turns = 1; turns < 4; turns++) {
							fits[turns] += turned(sides, turns).stream().allMatch(s -> holds(at(pos.relative(Direction.byName(s))))) ? 1 : 0;
						}
					}
				}
			}
		}
		List<Integer> order = java.util.stream.Stream.of(1, 3, 2).sorted(java.util.Comparator.comparingInt((Integer t) -> -fits[t])).toList();
		int count = 0;
		for (BlockPos pos : loose) {
			Set<String> sides = sides(at(pos));
			if (sides.stream().anyMatch(s -> hangs(pos, s))) {
				continue;
			}
			for (int turns : order) {
				Set<String> now = turned(sides, turns);
				if (now.stream().allMatch(s -> hangs(pos, s))) {
					Map<String, String> properties = new HashMap<>();
					SIDES.forEach(s -> properties.put(s, String.valueOf(now.contains(s))));
					properties.put("up", "false");
					added.put(pos, new Converted(LegacyStates.state("minecraft:vine", properties), null));
					count++;
					break;
				}
			}
		}
		if (count > 0) {
			notes.merge("vine turned to where it fits", count, Integer::sum);
		}
	}

	/** Lower-case words separated by underscores, from names such as "CovenMushroomVillage". */
	public static String cleanName(String name) {
		String snake = name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
		return snake.isEmpty() ? "unnamed" : snake.substring(0, Math.min(60, snake.length()));
	}

	private record Converted(CompoundTag state, @Nullable CompoundTag nbt, boolean tall) {
		private Converted(CompoundTag state, @Nullable CompoundTag nbt) {
			this(state, nbt, Set.of("upper", "lower").contains(state.getCompound("Properties").getString("half")) && state.getString("Name").startsWith("minecraft:"));
		}
	}

	private record Placed(double x, double y, double z, CompoundTag nbt) {}

	public Vec3i size() {
		return template.size();
	}

	Map<String, Integer> notes() {
		return notes;
	}

	/** @param name the piece as named by {@link TemplateBuilder#pieceAt}, or empty for the whole building */
	public CompoundTag piece(BlockPos corner, Vec3i size, String name, int tile) {
		boolean keepTerrain = Boolean.parseBoolean(template.validation().getOrDefault("preserveBlocks", "false"));
		Converted air = new Converted(LegacyStates.state("minecraft:air", Map.of()), null);
		TemplateBuilder out = new TemplateBuilder(size);
		for (int y = 0; y < size.getY(); y++) {
			for (int z = 0; z < size.getZ(); z++) {
				for (int x = 0; x < size.getX(); x++) {
					int n = template.ruleAt(corner.getX() + x, corner.getY() + y, corner.getZ() + z);
					Converted block = added.isEmpty() ? null : added.get(new BlockPos(corner.getX() + x, corner.getY() + y, corner.getZ() + z));
					block = block == null ? rules.get(n) : block;
					if (block == null) {
						if (n != 0) {
							note("block uses rule " + n + ", which is missing or unreadable");
						}
						if (keepTerrain) {
							continue; // the old builder left the world alone here
						}
						block = air;
					}
					CompoundTag state = block.state;
					if (block.tall) {
						CompoundTag current = state;
						int at = corner.getY() + y + (state.getCompound("Properties").getString("half").equals("upper") ? -1 : 1);
						Converted other = at < 0 || at >= template.size().getY() ? null : rules.get((int) template.ruleAt(corner.getX() + x, at, corner.getZ() + z));
						if (other != null && other.tall) {
							state = joined.computeIfAbsent(block.state, k -> new HashMap<>()).computeIfAbsent(other.state, k -> LegacyStates.joinHalves(current, k));
						}
					}
					out.block(new BlockPos(x, y, z), state, block.nbt == null ? null : block.nbt.copy());
				}
			}
		}
		for (Placed e : entities) {
			if (name.isEmpty() || TemplateBuilder.pieceAt(e.x, e.y, e.z, template.size(), tile).equals(name)) {
				out.entity(e.x - corner.getX(), e.y - corner.getY(), e.z - corner.getZ(), e.nbt);
			}
		}
		return out.build();
	}

	private void note(String text) {
		notes.merge(text, 1, Integer::sum);
	}

	private Converted block(AwsTemplate.Rule rule) {
		CompoundTag tag = rule.tag();
		CompoundTag recorded = tag.getCompound("blockState");
		CompoundTag state = states.block(recorded);
		String name = state.getString("Name");
		if (OwnBlocks.handles(name)) {
			OwnBlocks.Result own = OwnBlocks.convert(name, rule, state, states, this::items, this::note);
			return new Converted(own.state(), own.nbt());
		}
		if (!name.startsWith("minecraft:")) {
			foreign.add(name);
			CompoundTag nbt = tag.getCompound("teData").copy();
			for (String key : List.of("orientation", "variant", "mainBlock", "facing")) { // kept by some old plugins beside the block entity
				if (tag.contains(key) && !nbt.contains(key)) {
					nbt.put(key, tag.get(key).copy());
				}
			}
			clean(nbt);
			if (!nbt.isEmpty()) {
				nbt.putBoolean(BuildingResolver.LEGACY, true);
				names(nbt);
				items(nbt);
			}
			return new Converted(state, nbt.isEmpty() ? null : nbt);
		}
		ResourceLocation id = ResourceLocation.tryParse(name);
		if (!rule.plugin().equals("vanillaSkull") && (id == null || !BuiltInRegistries.BLOCK.containsKey(id))) {
			note("vanilla block without a modern form: " + recorded);
		}
		return switch (rule.plugin()) {
			case "bed" -> new Converted(rename(state, color(tag.getInt("bedColor")) + "_bed"), null);
			case "vanillaSkull" -> skull(tag, state);
			case "banner" -> banner(tag, state);
			case "vanillaFlowerPot" -> new Converted(pot(tag, recorded), null);
			case "vanillaSign" -> sign(tag, state);
			case "blockTile" -> {
				if (name.equals("minecraft:note_block")) { // the note moved from the block entity into the block
					yield new Converted(LegacyStates.state(name, Map.of("note", String.valueOf(tag.getCompound("teData").getByte("note") % 25))), null);
				}
				yield new Converted(state, container(tag, blockEntity(tag)));
			}
			default -> new Converted(state, container(tag, blockEntity(tag)));
		};
	}

	/** Item stacks are upgraded even inside data whose own format is unknown. */
	private void items(CompoundTag tag) {
		for (String key : List.copyOf(tag.getAllKeys())) {
			if (tag.get(key) instanceof CompoundTag child) {
				tag.put(key, stack(child));
			} else if (tag.get(key) instanceof ListTag list && list.getElementType() == Tag.TAG_COMPOUND) {
				for (int i = 0; i < list.size(); i++) {
					list.set(i, stack(list.getCompound(i)));
				}
			}
		}
	}

	private CompoundTag stack(CompoundTag tag) {
		if (tag.contains("id", Tag.TAG_STRING) && tag.contains("Count", Tag.TAG_ANY_NUMERIC)) {
			return states.item(tag);
		}
		items(tag);
		return tag;
	}

	/** Names were plain text before 1.13. Minecraft's own upgrade only knows its own creatures. */
	static void names(CompoundTag nbt) {
		String name = nbt.getString("CustomName");
		if (!name.isEmpty() && !name.startsWith("{") && !name.startsWith("\"")) {
			nbt.putString("CustomName", net.minecraft.network.chat.Component.Serializer.toJson(net.minecraft.network.chat.Component.literal(name), RegistryAccess.EMPTY));
		} else if (nbt.contains("CustomName") && name.isEmpty()) {
			nbt.remove("CustomName");
		}
		nbt.getList("Passengers", Tag.TAG_COMPOUND).forEach(t -> names((CompoundTag) t));
	}

	static void clean(CompoundTag nbt) {
		for (String key : List.copyOf(nbt.getAllKeys())) {
			String lower = key.toLowerCase(Locale.ROOT);
			if (lower.contains("owner") || lower.contains("uuid") || Set.of("x", "y", "z", "ForgeCaps", "ForgeData").contains(key)) {
				nbt.remove(key);
			}
		}
	}

	@Nullable
	private CompoundTag blockEntity(CompoundTag rule) {
		CompoundTag old = rule.getCompound("teData").copy();
		clean(old);
		if (old.isEmpty()) {
			return null;
		}
		if (!old.contains("id")) {
			note("block entity without an id: " + rule.getCompound("blockState").getString("blockName"));
			return null;
		}
		CompoundTag fixed = states.blockEntity(old).orElse(null);
		if (fixed == null) {
			note("block entity data of " + old.getString("id") + " has no modern form and was left out");
			return null;
		}
		fixed.remove("Lock");
		if (!fixed.getString("Command").isEmpty()) {
			fixed.remove("Command");
			fixed.remove("LastOutput");
			note("command of a command block left out");
		}
		return fixed;
	}

	/** Old chests could name a loot level or keep their items beside the block entity. */
	@Nullable
	private CompoundTag container(CompoundTag rule, @Nullable CompoundTag nbt) {
		if (nbt == null) {
			return null;
		}
		if (rule.getInt("lootLevel") > 0) {
			nbt.remove("Items");
			nbt.putString("LootTable", "minecraft:chests/simple_dungeon");
			note("old loot level " + rule.getInt("lootLevel") + " became the dungeon loot table");
		} else if (rule.getBoolean("legacyFeatures") && !nbt.contains("Items") && rule.contains("inventoryData")) {
			ListTag list = new ListTag();
			for (Tag t : rule.getCompound("inventoryData").getList("inventoryContents", Tag.TAG_COMPOUND)) {
				CompoundTag item = ((CompoundTag) t).copy();
				item.putByte("Slot", (byte) item.getInt("slot"));
				item.remove("slot");
				list.add(states.item(item));
			}
			if (!list.isEmpty()) {
				nbt.put("Items", list);
			}
		}
		if (nbt.getString("LootTable").equals("minecraft:")) {
			nbt.remove("LootTable");
		}
		return nbt;
	}

	private static CompoundTag rename(CompoundTag state, String name) {
		CompoundTag out = state.copy();
		out.putString("Name", "minecraft:" + name);
		return out;
	}

	private static String color(int id) {
		return DyeColor.byId(id).getName();
	}

	private static CompoundTag properties(CompoundTag rule) {
		return rule.getCompound("blockState").getCompound("properties");
	}

	private Converted skull(CompoundTag rule, CompoundTag state) {
		CompoundTag nbt = rule.getCompound("teData");
		int type = nbt.getByte("SkullType");
		String kind = type >= 0 && type < SKULLS.length ? SKULLS[type] : "skeleton";
		String end = kind.endsWith("skeleton") ? "_skull" : "_head";
		String facing = properties(rule).getString("facing");
		CompoundTag owner = null;
		if (nbt.contains("Owner")) {
			note("skin of a player head left out");
		}
		if (facing.equals("up") || facing.isEmpty()) {
			return new Converted(LegacyStates.state("minecraft:" + kind + end, Map.of("rotation", String.valueOf(rule.getInt("skullRotation") & 15))), owner);
		}
		return new Converted(LegacyStates.state("minecraft:" + kind + "_wall" + end, Map.of("facing", facing)), owner);
	}

	/** Banner colours were stored backwards before 1.13. */
	private Converted banner(CompoundTag rule, CompoundTag state) {
		CompoundTag old = rule.getCompound("teData");
		CompoundTag properties = properties(rule);
		String color = color(15 - (old.getInt("Base") & 15));
		CompoundTag nbt = new CompoundTag();
		nbt.putString("id", "minecraft:banner");
		ListTag patterns = new ListTag();
		for (Tag t : old.getList("Patterns", Tag.TAG_COMPOUND)) {
			CompoundTag p = ((CompoundTag) t).copy();
			p.putInt("Color", 15 - (p.getInt("Color") & 15));
			patterns.add(p);
		}
		if (!patterns.isEmpty()) {
			nbt.put("Patterns", patterns);
		}
		boolean wall = rule.getCompound("blockState").getString("blockName").contains("wall");
		return new Converted(wall ? LegacyStates.state("minecraft:" + color + "_wall_banner", Map.of("facing", properties.getString("facing")))
				: LegacyStates.state("minecraft:" + color + "_banner", Map.of("rotation", properties.getString("rotation"))), states.since1201(nbt));
	}

	private CompoundTag pot(CompoundTag rule, CompoundTag recorded) {
		String item = rule.getString("itemName");
		if (item.isEmpty() || item.equals("minecraft:air")) {
			return LegacyStates.state("minecraft:flower_pot", Map.of());
		}
		String plant = POTTED.get(item + ":" + rule.getInt("itemMeta"));
		if (plant == null) {
			note("empty flower pot in place of one with " + item);
			return LegacyStates.state("minecraft:flower_pot", Map.of());
		}
		return LegacyStates.state("minecraft:potted_" + plant, Map.of());
	}

	private Converted sign(CompoundTag rule, CompoundTag state) {
		CompoundTag properties = properties(rule);
		boolean wall = rule.getCompound("blockState").getString("blockName").contains("wall") || properties.contains("facing");
		CompoundTag nbt = new CompoundTag();
		nbt.putString("id", "minecraft:sign");
		CompoundTag front = new CompoundTag();
		ListTag messages = new ListTag();
		for (int i = 0; i < 4; i++) {
			messages.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(rule.getString("signContents" + i).replaceAll("(\u00a7r)+$", "")), RegistryAccess.EMPTY)));
		}
		front.put("messages", messages);
		front.putString("color", "black");
		front.putBoolean("has_glowing_text", false);
		nbt.put("front_text", front);
		return new Converted(wall ? LegacyStates.state("minecraft:oak_wall_sign", Map.of("facing", properties.getString("facing")))
				: LegacyStates.state("minecraft:oak_sign", Map.of("rotation", properties.contains("rotation") ? properties.getString("rotation") : String.valueOf(rule.getInt("rotation") & 15))), nbt);
	}

	/**
	 * Keeps the base values of vanilla attributes under their modern names. Modifiers were rolled when the scanned creature spawned, and other
	 * mods' attributes mean nothing without them. Done here because vanilla's rename does not run with every set of mods.
	 */
	static void attributes(CompoundTag nbt) {
		ListTag kept = new ListTag();
		boolean upgraded = nbt.contains("attributes");
		for (Tag t : nbt.getList(upgraded ? "attributes" : "Attributes", Tag.TAG_COMPOUND)) {
			String name = ((CompoundTag) t).getString(upgraded ? "id" : "Name").replace("minecraft:", "").replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
			ResourceLocation id = ResourceLocation.tryParse(name);
			if (id != null && BuiltInRegistries.ATTRIBUTE.containsKey(id)) {
				CompoundTag a = new CompoundTag();
				a.putString("id", "minecraft:" + name);
				a.putDouble("base", ((CompoundTag) t).getDouble(upgraded ? "base" : "Base"));
				kept.add(a);
			}
		}
		nbt.remove("Attributes");
		nbt.remove("attributes");
		if (!kept.isEmpty()) {
			nbt.put("attributes", kept);
		}
	}

	/** 1.12.2 packed x, y and z in a different order. */
	private static BlockPos position(long packed) {
		return new BlockPos((int) (packed >> 38), (int) (packed << 26 >> 52), (int) (packed << 38 >> 38));
	}

	private static BlockPos corner(CompoundTag pos) {
		return new BlockPos(pos.getInt("x"), pos.getInt("y"), pos.getInt("z"));
	}

	private void entity(AwsTemplate.Rule rule) {
		CompoundTag tag = rule.tag();
		BlockPos at = position(tag.getLong("position"));
		CompoundTag nbt;
		double x = at.getX() + 0.5D;
		double y = at.getY();
		double z = at.getZ() + 0.5D;
		if (rule.plugin().equals("awGate")) {
			BlockPos first = corner(tag.getCompound("pos1")).offset(at);
			BlockPos second = corner(tag.getCompound("pos2")).offset(at);
			BoundingBox box = BoundingBox.fromCorners(first, second);
			x = (box.minX() + box.maxX() + 1) / 2.0D;
			y = box.minY();
			z = (box.minZ() + box.maxZ() + 1) / 2.0D;
			Vec3 middle = new Vec3(x, y, z);
			nbt = new CompoundTag();
			nbt.putString("id", "ancientwarfarestructure:aw_gate");
			nbt.putString("gate", GateType.byName(tag.getString("gateType")).key());
			nbt.put("a", GateEntity.list(Vec3.atCenterOf(first).subtract(middle)));
			nbt.put("b", GateEntity.list(Vec3.atCenterOf(second).subtract(middle)));
			nbt.putString("facing", Direction.from3DDataValue(tag.getByte("orientation")).getName());
			nbt.putString("faction", tag.getString("owner").toLowerCase(java.util.Locale.ROOT));
		} else {
			String id = tag.getString("mobID");
			if (id.isEmpty()) {
				note("entity rule " + rule.number() + " (" + rule.plugin() + ") has no creature id");
				return;
			}
			nbt = tag.getCompound("entityData").copy();
			SCAN_LEFTOVERS.forEach(nbt::remove);
			clean(nbt);
			nbt.putString("id", id);
			if (id.equals("minecraft:item") || id.equals("minecraft:xp_orb")) {
				note("loose " + id + " left out");
				return;
			}
			if (id.startsWith("minecraft:")) {
				nbt = states.entity(nbt);
				attributes(nbt);
			} else {
				foreign.add(id);
				nbt.putBoolean(BuildingResolver.LEGACY, true);
				names(nbt);
				items(nbt);
			}
			ListTag rotation = new ListTag();
			rotation.add(net.minecraft.nbt.FloatTag.valueOf(tag.getFloat("rotation")));
			rotation.add(net.minecraft.nbt.FloatTag.valueOf(0.0F));
			nbt.put("Rotation", rotation);
			x = at.getX() + tag.getFloat("xOffset");
			y = at.getY() + tag.getFloat("yOffset");
			z = at.getZ() + tag.getFloat("zOffset");
		}
		entities.add(new Placed(x, y, z, nbt));
	}

	/** Slips in the names of territories. */
	private static final Map<String, String> TERRITORIES = Map.of("sawmpruins", "swampruins", "ruin", "ruins", "orcruined,ruins", "orcruined");

	private BuildingDefinition definition(ResourceLocation id) {
		Map<String, String> v = template.validation();
		int depth = Math.max(0, Math.min(64, integer(v, "fill", 0)));
		JsonObject worldgen = new JsonObject();
		worldgen.addProperty("comment", "Recorded from the 1.12.2 template");
		text(worldgen, v, "type", "terrain");
		number(worldgen, v, "selectionWeight", "weight");
		number(worldgen, v, "clusterValue", "cluster_value");
		number(worldgen, v, "minDuplicateDistance", "min_duplicate_distance");
		number(worldgen, v, "leveling", "leveling");
		number(worldgen, v, "border", "border");
		number(worldgen, v, "minWaterDepth", "min_water_depth");
		number(worldgen, v, "maxWaterDepth", "max_water_depth");
		if (!v.getOrDefault("territoryName", "").isBlank()) {
			String territory = v.get("territoryName").trim().toLowerCase(java.util.Locale.ROOT);
			worldgen.addProperty("territory", TERRITORIES.getOrDefault(territory, territory));
		}
		number(worldgen, v, "minGenerationHeight", "min_height");
		if (integer(v, "maxGenerationHeight", 0) > integer(v, "minGenerationHeight", 0)) { // seven buildings have 0 for both and never came
			number(worldgen, v, "maxGenerationHeight", "max_height");
		}
		number(worldgen, v, "minGenDepth", "min_depth");
		number(worldgen, v, "maxGenDepth", "max_depth");
		number(worldgen, v, "minOverfill", "min_cover");
		number(worldgen, v, "minFlyingHeight", "flying_height");
		number(worldgen, v, "fill", "fill");
		flag(worldgen, v, "preserveBlocks", "keep_terrain");
		if (!template.mods().isEmpty()) {
			JsonArray mods = new JsonArray();
			template.mods().forEach(mods::add);
			worldgen.add("mods", mods);
		}
		String replace = v.getOrDefault("biomeReplacement", "").trim();
		if (!replace.isEmpty() && !replace.equals("minecraft:")) {
			worldgen.addProperty("set_biome", replace);
		}
		flag(worldgen, v, "worldGenEnabled", "enabled");
		flag(worldgen, v, "unique", "unique");
		flag(worldgen, v, "blockSwap", "swap_biome_blocks");
		flag(worldgen, v, "preventNaturalHostileSpawns", "prevent_hostile_spawns");
		list(worldgen, v, "biomeList", Boolean.parseBoolean(v.getOrDefault("biomeWhiteList", "false")) ? "legacy_biomes" : "legacy_excluded_biomes");
		if (v.getOrDefault("biomeWhiteList", "true").equals("false") && !worldgen.has("legacy_excluded_biomes")) {
			worldgen.add("legacy_excluded_biomes", new JsonArray()); // everywhere
		}
		list(worldgen, v, "biomeGroupList", "legacy_biome_groups");
		list(worldgen, v, "dimensionList", Boolean.parseBoolean(v.getOrDefault("dimensionWhiteList", "false")) ? "legacy_dimensions" : "legacy_excluded_dimensions");
		Vec3i size = template.size();
		Vec3i offset = template.offset();
		return new BuildingDefinition(id, id, null, template.name().isEmpty() ? id.getPath() : template.name(), v.getOrDefault("structureAuthor", ""),
				"legacy", v.getOrDefault("territoryName", ""), 0,
				new BuildingDefinition.Entrance(new BlockPos(clamp(offset.getX(), size.getX()), clamp(offset.getY(), size.getY()), clamp(offset.getZ(), size.getZ())), Direction.SOUTH),
				List.of(), Boolean.parseBoolean(v.getOrDefault("survival", "false")), new BuildingDefinition.Foundation(depth, null), List.of(), null, worldgen);
	}

	private static int clamp(int value, int size) {
		return Math.max(0, Math.min(size - 1, value));
	}

	private static int integer(Map<String, String> v, String key, int fallback) {
		try {
			return Integer.parseInt(v.getOrDefault(key, String.valueOf(fallback)));
		}
		catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static void text(JsonObject json, Map<String, String> v, String from, String to) {
		if (!v.getOrDefault(from, "").isEmpty()) {
			json.addProperty(to, v.get(from));
		}
	}

	private static void number(JsonObject json, Map<String, String> v, String from, String to) {
		if (v.containsKey(from)) {
			json.addProperty(to, integer(v, from, 0));
		}
	}

	private static void flag(JsonObject json, Map<String, String> v, String from, String to) {
		if (v.containsKey(from)) {
			json.addProperty(to, Boolean.parseBoolean(v.get(from)));
		}
	}

	private static void list(JsonObject json, Map<String, String> v, String from, String to) {
		JsonArray list = new JsonArray();
		for (String s : v.getOrDefault(from, "").split(",")) {
			if (!s.isBlank()) {
				list.add(s.trim());
			}
		}
		if (!list.isEmpty()) {
			json.add(to, list);
		}
	}
}
