package net.shadowmage.ancientwarfare.core.config;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule.Option;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

/** How missing content is handled. Rules themselves are datapack files. */
public final class AWCompatConfig {
	public enum Mode {
		/** Refuse to place a building if anything has no real replacement. */
		STRICT,
		/** Use the fallback named in the rule. Refuse only when no rule covers something. */
		FALLBACK,
		/** Always place; leave out what nothing covers and list it. */
		PERMISSIVE
	}

	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.EnumValue<Mode> MODE;
	public static final ForgeConfigSpec.BooleanValue FUNCTIONAL_WAYSTONES;
	public static final ForgeConfigSpec.BooleanValue FUNCTIONAL_ENCHANTING;
	public static final ForgeConfigSpec.BooleanValue VALUABLE_BLOCKS;
	public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DISABLED_MODS;
	public static final ForgeConfigSpec.ConfigValue<List<? extends String>> OVERRIDES;
	public static final ForgeConfigSpec.ConfigValue<List<? extends String>> WEIGHTS;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.push("replacements");
		MODE = b.comment("What to do with content from mods that are not installed.",
				"STRICT: refuse a building unless everything has a real replacement.",
				"FALLBACK: also accept each rule's fallback block or creature. Refuse only if no rule covers something.",
				"PERMISSIVE: always place, leave out what no rule covers, and list it.").defineEnum("mode", Mode.FALLBACK);
		FUNCTIONAL_WAYSTONES = b.comment("Allow working waystones in placed buildings. If false, the rule's next choice or fallback is used.")
				.define("functional_waystones", true);
		FUNCTIONAL_ENCHANTING = b.comment("Allow working enchanting and spell-inscription blocks in placed buildings.").define("functional_enchanting", true);
		VALUABLE_BLOCKS = b.comment("Allow ore, gold piles and similar valuable blocks as replacements.").define("valuable_blocks", true);
		DISABLED_MODS = b.comment("Mod ids whose blocks, items and creatures are never used as replacements. Example: [\"iceandfire\"]")
				.defineListAllowEmpty(List.of("disabled_mods"), List::of, o -> o instanceof String);
		OVERRIDES = b.comment("Replacements that beat every datapack rule, as \"type original=replacement\".",
				"Example: [\"block ebwizardry:crystal_flower=minecraft:blue_orchid\"]")
				.defineListAllowEmpty(List.of("overrides"), List::of, o -> o instanceof String s && parse(s) != null);
		WEIGHTS = b.comment("How often a replacement is chosen, as \"replacement=weight\" for every rule or \"original>replacement=weight\" for one. 0 means never.",
				"The strong ones in the built-in rules, with the weight they have there. The other choices of their rules add up to 90.")
				.defineListAllowEmpty(List.of("weights"), () -> List.of("primitivemobs:haunted_tool>legendary_monsters:haunted_guard=10", "primitivemobs:skeleton_warrior>grimoireofgaia:bone_knight=10"),
						o -> o instanceof String s && weight(s) != null);
		b.pop();
		SPEC = b.build();
	}

	private AWCompatConfig() {}

	public static Mode mode() {
		return SPEC.isLoaded() ? MODE.get() : Mode.FALLBACK;
	}

	public static boolean allowed(Option option) {
		if (!SPEC.isLoaded()) {
			return true;
		}
		return !DISABLED_MODS.get().contains(option.id().getNamespace()) && switch (option.feature()) {
			case "waystone" -> FUNCTIONAL_WAYSTONES.get();
			case "enchanting" -> FUNCTIONAL_ENCHANTING.get();
			case "valuable" -> VALUABLE_BLOCKS.get();
			default -> true;
		};
	}

	private record Weight(@Nullable ResourceLocation original, ResourceLocation replacement, int weight) {}

	@Nullable
	private static Weight weight(String text) {
		String[] sides = text.split("=", 2);
		String[] ids = sides[0].split(">", 2);
		ResourceLocation original = ids.length == 2 ? ResourceLocation.tryParse(ids[0].trim()) : null;
		ResourceLocation replacement = ResourceLocation.tryParse(ids[ids.length - 1].trim());
		if (sides.length != 2 || replacement == null || ids.length == 2 && original == null || !sides[1].trim().matches("\\d{1,6}")) {
			return null;
		}
		return new Weight(original, replacement, Integer.parseInt(sides[1].trim()));
	}

	/** The weight of a choice after the server's changes. A line for one original beats a line for all. */
	public static int weight(ResourceLocation original, Option option) {
		int result = option.weight();
		boolean exact = false;
		if (SPEC.isLoaded()) {
			for (String line : WEIGHTS.get()) {
				Weight w = weight(line);
				if (w != null && w.replacement.equals(option.id()) && (original.equals(w.original) || w.original == null && !exact)) {
					result = w.weight;
					exact |= w.original != null;
				}
			}
		}
		return result;
	}

	private record Override(ReplacementType type, ResourceLocation original, ResourceLocation replacement) {}

	@Nullable
	private static Override parse(String text) {
		String[] typeAndRest = text.trim().split("\\s+", 2);
		String[] ids = typeAndRest.length == 2 ? typeAndRest[1].split("=", 2) : new String[0];
		if (ids.length != 2) {
			return null;
		}
		ResourceLocation from = ResourceLocation.tryParse(ids[0].trim());
		ResourceLocation to = ResourceLocation.tryParse(ids[1].trim());
		try {
			return from == null || to == null ? null : new Override(ReplacementType.byKey(typeAndRest[0]), from, to);
		}
		catch (IllegalArgumentException e) {
			return null;
		}
	}

	@Nullable
	public static Option override(ReplacementType type, ResourceLocation id) {
		if (!SPEC.isLoaded()) {
			return null;
		}
		for (String line : OVERRIDES.get()) {
			Override o = parse(line);
			if (o != null && o.type == type && o.original.equals(id)) {
				return new Option(o.replacement, 1, Map.of(), Map.of(), Map.of(), "", List.of(), false);
			}
		}
		return null;
	}
}
