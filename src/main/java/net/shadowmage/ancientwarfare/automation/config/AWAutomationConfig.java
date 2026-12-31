package net.shadowmage.ancientwarfare.automation.config;

import net.shadowmage.ancientwarfare.automation.torque.TorqueTier;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import net.shadowmage.ancientwarfare.automation.item.SiteUpgrade;
import net.shadowmage.ancientwarfare.automation.site.WorkEnergy;
import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/** ancientwarfare-automation-server.toml and -client.toml */
public final class AWAutomationConfig {
	public static final ModConfigSpec SERVER;
	public static final ModConfigSpec CLIENT;
	public static final ModConfigSpec.BooleanValue BREAK_EVENTS;
	public static final ModConfigSpec.ConfigValue<List<? extends String>> ANIMAL_PICKUPS;
	public static final ModConfigSpec.BooleanValue KEEP_CHUNKS;
	public static final ModConfigSpec.IntValue TREE_LOGS;
	public static final ModConfigSpec.IntValue TREE_SPACING;
	public static final ModConfigSpec.BooleanValue SHOW_AREAS;
	public static final ModConfigSpec.BooleanValue LEGACY_EFFICIENCY;
	public static final ModConfigSpec.DoubleValue MOST_EFFICIENCY;
	public static final ModConfigSpec.DoubleValue ENERGY_MULTIPLIER;
	public static final ModConfigSpec.DoubleValue CREATE_STRESS;
	public static final ModConfigSpec.IntValue MAIL_BLOCK;
	public static final ModConfigSpec.IntValue MAIL_DIMENSION;
	public static final ModConfigSpec.DoubleValue TORQUE_RATE;
	public static final ModConfigSpec.IntValue TORQUE_SYNC;
	public static final ModConfigSpec.BooleanValue TORQUE_SEND;
	public static final ModConfigSpec.BooleanValue TORQUE_ANIMATIONS;
	public static final Map<TorqueTier, ModConfigSpec.DoubleValue> TORQUE_KEPT = new EnumMap<>(TorqueTier.class);
	public static final Map<TorqueTier, ModConfigSpec.DoubleValue> TORQUE_FLOW = new EnumMap<>(TorqueTier.class);
	public static final Map<TorqueTier, ModConfigSpec.DoubleValue> TORQUE_WHEEL = new EnumMap<>(TorqueTier.class);
	public static final ModConfigSpec.DoubleValue STIRLING;
	public static final ModConfigSpec.DoubleValue WATER_WHEEL;
	public static final ModConfigSpec.DoubleValue HAND_CRANK;
	public static final ModConfigSpec.DoubleValue WINDMILL;
	public static final Map<SiteUpgrade, ModConfigSpec.DoubleValue> EFFICIENCY = new EnumMap<>(SiteUpgrade.class);

	static {
		final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
		BREAK_EVENTS = b.comment("Tell other mods each time a work site breaks a block, in the name of its owner, and leave the block if one of them objects;",
				"the same when it milks or shears an animal, and they may change what a quarry digs up.",
				"Claims of FTB Chunks and Open Parties and Claims are asked in any case.").define("fire_block_break_events", true);
		KEEP_CHUNKS = b.comment("Let chunk loaders, and the chunk loader upgrades of work sites, keep chunks loaded while nobody is near. Switched off, all of them let go within a second;",
				"switched on again, they go on.").define("chunk_loading", true);
		ANIMAL_PICKUPS = b.comment("What animal farms pick up from the ground of their area, items or #tags. What comes from an animal that the farm itself milks, shears or culls",
				"goes into its storage in any case.").defineListAllowEmpty("animal_farm_pickups", List.of("minecraft:leather", "minecraft:beef", "minecraft:cooked_beef", "minecraft:chicken", "minecraft:cooked_chicken", "minecraft:feather",
				"minecraft:egg", "#minecraft:wool", "minecraft:cooked_porkchop", "minecraft:porkchop", "#ancientwarfareautomation:animal_goods"), () -> "minecraft:egg", o -> o instanceof String s && ResourceLocation.tryParse(s.startsWith("#") ? s.substring(1) : s) != null);
		b.comment("Tree farms with Dynamic Trees.").push("dynamic_trees");
		TREE_LOGS = b.comment("Fell a tree already when it holds this many logs. 0: when it has stopped growing, which takes hours with the settings of that mod. An oak then holds two to five.").defineInRange("fell_from_logs", 0, 0, 1000);
		TREE_SPACING = b.comment("How many blocks a new seed keeps away from other trees and saplings. Its trees need room for their branches.").defineInRange("spacing", 4, 1, 16);
		b.pop();
		b.comment("What work costs. A work site pays base * (1 - efficiency) * multiplier for each thing it does; the base follows from energy_per_work_unit in",
				"ancientwarfare-core-server.toml. Changes count at once.").push("energy");
		ENERGY_MULTIPLIER = b.comment("Multiplies what all work sites pay. 2: everything takes twice the work. Not more than 3, because a site stores no more energy than that needs.").defineInRange("consumption_multiplier", 1.0D, 0.01D, 3.0D);
		MOST_EFFICIENCY = b.comment("The largest saving of all upgrades together, as a part of the cost. 0.35: the best tools and the best enchantment. Raise this too if you raise the values below.")
				.defineInRange("max_efficiency", 0.35D, 0.0D, WorkEnergy.LIMIT);
		LEGACY_EFFICIENCY = b.comment("Count as 1.12.2 did by mistake: an upgrade takes 0.05 to 0.25 units off a cost of 50, which is next to nothing.").define("legacy_efficiency", false);
		b.comment("What each upgrade saves, as a part of the cost. 0.25: a quarter.").push("efficiency");
		Map.of(SiteUpgrade.TOOL_QUALITY_1, 0.05D, SiteUpgrade.TOOL_QUALITY_2, 0.15D, SiteUpgrade.TOOL_QUALITY_3, 0.25D, SiteUpgrade.ENCHANTED_TOOLS_1, 0.05D, SiteUpgrade.ENCHANTED_TOOLS_2, 0.1D).entrySet().stream()
				.sorted(Map.Entry.comparingByKey()).forEach(e -> EFFICIENCY.put(e.getKey(), b.defineInRange(e.getKey().getSerializedName(), e.getValue(), 0.0D, WorkEnergy.LIMIT)));
		b.pop(2);
		b.comment("Only with the mod Create.").push("create");
		CREATE_STRESS = b.comment("Stress units for one unit of torque a tick, from Create to machines of this mod. 256: a small water wheel of Create is worth one of ours.").defineInRange("stress_per_torque", 256.0D, 1.0D, 1.0E6D);
		b.pop();
		b.comment("How long mail is under way, in ticks.").push("mail");
		MAIL_BLOCK = b.comment("For each block between the two mailboxes.").defineInRange("travel_time_per_block", 10, 0, 72000);
		MAIL_DIMENSION = b.comment("From one dimension to another, however far.").defineInRange("travel_time_per_dimension", 100, 0, 1728000);
		b.pop();
		b.comment("Shafts, junctions, distributors, flywheels and what drives them.").push("torque");
		TORQUE_RATE = b.comment("Forge Energy for one unit of torque, both ways. 0: machines of this mod and Forge Energy have nothing to do with each other.").defineInRange("forge_energy_per_torque", 10.0D, 0.0D, 10000.0D);
		TORQUE_SEND = b.comment("Tell clients how fast machines turn. Switched off, they stand still for everybody and work all the same.").define("send_updates", true);
		TORQUE_SYNC = b.comment("Tell them at most every so many ticks.").defineInRange("update_ticks", 5, 1, 200);
		b.comment("The part of its energy a machine still has a tick later. 1: nothing is lost. Flywheels lose a tenth of that.").push("kept_each_tick");
		tiers(b, TORQUE_KEPT, 1.0D, 0.9999D, 0.99995D, 0.99999D);
		b.pop();
		b.comment("What a machine passes on in a tick, and holds on each side.").push("transfer");
		tiers(b, TORQUE_FLOW, 1.0E6D, 32.0D, 192.0D, 1024.0D);
		b.pop();
		b.comment("What each block of a flywheel stores.").push("flywheel");
		tiers(b, TORQUE_WHEEL, 1.0E9D, 9600.0D, 14400.0D, 24000.0D);
		b.pop();
		b.comment("What generators make in a tick.").push("generators");
		STIRLING = b.comment("While it burns. It passes on 4 at most.").defineInRange("stirling_generator", 1.0D, 0.0D, 1.0E6D);
		WATER_WHEEL = b.comment("While it turns. It passes on 4 at most.").defineInRange("waterwheel_generator", 1.0D, 0.0D, 1.0E6D);
		WINDMILL = b.comment("For each block the sails are high.").defineInRange("windmill_generator", 1.0D, 0.0D, 1.0E6D);
		HAND_CRANK = b.comment("Multiplies what people bring to a hand cranked generator.").defineInRange("hand_cranked_generator", 1.0D, 0.0D, 1.0E6D);
		b.pop(2);
		SERVER = b.build();
		ModConfigSpec.Builder c = new ModConfigSpec.Builder();
		SHOW_AREAS = c.comment("Show the area of work sites while you hold a hammer, an upgrade or a work order.").define("render_work_bounds", true);
		TORQUE_ANIMATIONS = c.comment("Let torque machines turn. Switched off, they work all the same; for slow computers.").define("torque_animations", true);
		CLIENT = c.build();
	}

	private static void tiers(ModConfigSpec.Builder b, Map<TorqueTier, ModConfigSpec.DoubleValue> into, double most, double... values) {
		for (TorqueTier t : TorqueTier.values()) {
			into.put(t, b.defineInRange(t.key(), values[t.ordinal()], 0.0D, most));
		}
	}

	private AWAutomationConfig() {}
}
