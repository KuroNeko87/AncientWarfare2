package net.shadowmage.ancientwarfare.structure.library;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;

/** ancientwarfare-library-common.toml: which packs of buildings are used, and how often their buildings come. One file for the whole game, because packs are read before a world's own settings. */
public final class LibraryConfig {
	public static final ModConfigSpec SPEC;
	public static final ModConfigSpec.BooleanValue OWN;
	public static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDED;
	public static final ModConfigSpec.ConfigValue<List<? extends String>> OTHERS_OFF;
	public static final ModConfigSpec.ConfigValue<List<? extends String>> OTHER_FREQUENCIES;
	public static final ModConfigSpec.ConfigValue<List<? extends String>> TERRITORY_FREQUENCIES;
	private static final Map<String, ModConfigSpec.BooleanValue> CATEGORIES = new HashMap<>();
	private static final Map<String, ModConfigSpec.BooleanValue> PACKS = new HashMap<>();
	private static final Map<String, ModConfigSpec.DoubleValue> CATEGORY_FREQUENCY = new HashMap<>();
	private static final Map<String, ModConfigSpec.DoubleValue> PACK_FREQUENCY = new HashMap<>();
	/** The packs in the mod itself, by category, from the list the converter has written. */
	public static final Map<String, Map<String, Integer>> BUILT_IN = builtIn();
	private static final String FREQUENCY = "\\s*[a-z0-9_.:*/-]+\\s*=\\s*[0-9]{1,4}(\\.[0-9]+)?\\s*";

	static {
		ModConfigSpec.Builder b = new ModConfigSpec.Builder();
		b.comment("What is switched off is not read at all. Buildings that stand already stay. Changes to this part take effect with /reload or when a world is loaded; the game need not be started again.").push("library");
		OWN = b.comment("The buildings that come with Ancient Warfare. Off: none of them, whatever is said below.").define("use_built_in_packs", true);
		EXCLUDED = list(b.comment("Single buildings that are not used, also of datapacks. Ids as in /aw structure list, or patterns with *: \"ancientwarfare:ocean_ships/*\", \"*dragon*\"."), "excluded_structures", "ancientwarfare:pack/name");
		OTHERS_OFF = list(b.comment("Packs of others that are not used, as namespace:pack, or patterns with *. /aw structure packs names them."), "disabled_other_packs", "namespace:pack");
		b.comment("Whole categories, also of packs of others that use the same names.").push("categories");
		BUILT_IN.forEach((category, packs) -> CATEGORIES.put(category, b.comment(packs.size() + " packs, " + packs.values().stream().mapToInt(i -> i).sum() + " buildings").define(category, true)));
		b.pop();
		b.comment("Single packs of Ancient Warfare.").push("packs");
		BUILT_IN.forEach((category, packs) -> {
			b.push(category);
			packs.forEach((pack, n) -> PACKS.put(pack, b.comment(n + " buildings").define(pack, true)));
			b.pop();
		});
		b.pop(2);
		b.comment("How often buildings are chosen, compared with the others that could stand in the same place. 2 is twice as often, 0 never. Category and pack are multiplied. Changes count at once, for new land.",
				"How many buildings there are at all is generation_chance in ancientwarfare-structure-server.toml.").push("frequency");
		OTHER_FREQUENCIES = list(b.comment("For packs of others and single buildings: \"namespace:pack=0.5\", \"ancientwarfare:pack/name=3\", also with *."), "others", "namespace:pack=1.0", FREQUENCY);
		TERRITORY_FREQUENCIES = list(b.comment("How many buildings a territory has, compared with what its file says: \"empire=0.5\". /aw worldgen list names them."), "territories", "empire=1.0", FREQUENCY);
		b.push("categories");
		BUILT_IN.keySet().forEach(category -> CATEGORY_FREQUENCY.put(category, b.defineInRange(category, 1.0D, 0.0D, 100.0D)));
		b.pop();
		b.push("packs");
		BUILT_IN.forEach((category, packs) -> {
			b.push(category);
			packs.keySet().forEach(pack -> PACK_FREQUENCY.put(pack, b.defineInRange(pack, 1.0D, 0.0D, 100.0D)));
			b.pop();
		});
		b.pop(2);
		SPEC = b.build();
	}

	private LibraryConfig() {}

	private static ModConfigSpec.ConfigValue<List<? extends String>> list(ModConfigSpec.Builder b, String name, String example) {
		return b.defineListAllowEmpty(List.of(name), List::of, () -> example, o -> o instanceof String);
	}

	private static ModConfigSpec.ConfigValue<List<? extends String>> list(ModConfigSpec.Builder b, String name, String example, String form) {
		return b.defineListAllowEmpty(List.of(name), List::of, () -> example, o -> o instanceof String s && s.matches(form));
	}

	private static Map<String, Map<String, Integer>> builtIn() {
		Map<String, Map<String, Integer>> out = new TreeMap<>();
		try (InputStream in = LibraryConfig.class.getResourceAsStream("/data/ancientwarfare/aw_library/packs.txt")) {
			if (in != null) {
				new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().filter(l -> !l.isBlank()).forEach(l -> {
					String[] p = l.trim().split("[/ ]");
					out.computeIfAbsent(p[0], k -> new TreeMap<>()).put(p[1], Integer.parseInt(p[2]));
				});
			}
		}
		catch (IOException e) {
			AncientWarfareCore.LOG.error("The list of built-in packs cannot be read", e);
		}
		return out;
	}

	private static boolean fits(String pattern, ResourceLocation id) {
		String p = pattern.trim();
		return p.equals(id.toString()) || p.contains("*") && ReplacementRule.glob(p).matcher(id.toString()).matches();
	}

	static boolean on(ResourceLocation pack, String category) {
		if (!SPEC.isLoaded()) {
			return true;
		}
		if (CATEGORIES.containsKey(category) && !CATEGORIES.get(category).get() || OTHERS_OFF.get().stream().anyMatch(p -> fits(p, pack))) {
			return false;
		}
		return !own(pack) || OWN.get() && PACKS.get(pack.getPath()).get();
	}

	private static boolean own(ResourceLocation pack) {
		return pack.getNamespace().equals(AncientWarfareCore.MOD_ID) && PACKS.containsKey(pack.getPath());
	}

	static boolean excluded(ResourceLocation building) {
		return SPEC.isLoaded() && EXCLUDED.get().stream().anyMatch(p -> fits(p, building));
	}

	/** Multiplies the weight of a building. */
	public static double frequency(ResourceLocation building) {
		if (!SPEC.isLoaded()) {
			return 1.0D;
		}
		int slash = building.getPath().indexOf('/');
		ResourceLocation pack = slash < 0 ? building : building.withPath(building.getPath().substring(0, slash));
		Libraries.Pack known = Libraries.packs().get(pack);
		double f = known != null && CATEGORY_FREQUENCY.containsKey(known.category()) ? CATEGORY_FREQUENCY.get(known.category()).get() : 1.0D;
		if (own(pack)) {
			f *= PACK_FREQUENCY.get(pack.getPath()).get();
		}
		for (String line : OTHER_FREQUENCIES.get()) {
			String[] p = line.split("=", 2);
			if (fits(p[0], building) || fits(p[0], pack)) {
				f *= Double.parseDouble(p[1].trim());
			}
		}
		return f;
	}

	/** Multiplies the chance of a building in a chunk. */
	public static double territory(String name) {
		double f = 1.0D;
		if (SPEC.isLoaded()) {
			for (String line : TERRITORY_FREQUENCIES.get()) {
				String[] p = line.split("=", 2);
				if (p[0].trim().equals(name) || p[0].contains("*") && ReplacementRule.glob(p[0].trim()).matcher(name).matches()) {
					f *= Double.parseDouble(p[1].trim());
				}
			}
		}
		return f;
	}
}
