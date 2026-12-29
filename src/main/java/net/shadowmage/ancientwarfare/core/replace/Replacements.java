package net.shadowmage.ancientwarfare.core.replace;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.config.AWCompatConfig;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule.Option;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Decides what stands in for content that is not installed. Rules come from data/&lt;namespace&gt;/aw_replacements/*.json.
 * Order: server config overrides, then rules by priority (higher first). A rule whose replacements are all unavailable uses its fallback.
 */
public class Replacements extends SimpleJsonResourceReloadListener {
	private static volatile Map<ReplacementType, List<ReplacementRule>> rules = Map.of();

	public enum Status {
		/** Installed, nothing changed. */
		KEPT,
		REPLACED,
		/** The rule's fallback was used. */
		FALLBACK,
		/** The rule says to leave the place empty. */
		REMOVED,
		/** Ancient Warfare content that this port does not have yet. */
		PENDING,
		/** Missing, and no rule covers it. */
		UNRESOLVED
	}

	/** {@code alternatives} are the other usable choices, best first, for when the first one cannot stand at its place. */
	public record Resolution(Status status, ResourceLocation original, @Nullable Option option, @Nullable ReplacementRule rule, List<Option> alternatives) {
		public ResourceLocation id() {
			return option == null ? original : option.id();
		}

		public boolean empty() {
			return option == null && status != Status.KEPT;
		}
	}

	private final ICondition.IContext conditions;

	public Replacements(ICondition.IContext conditions) {
		super(new Gson(), "aw_replacements");
		this.conditions = conditions;
	}

	public static List<ReplacementRule> all() {
		return rules.values().stream().flatMap(List::stream).toList();
	}

	public static void clear() {
		rules = Map.of();
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
		List<String> errors = new ArrayList<>();
		Map<ReplacementType, List<ReplacementRule>> loaded = parse(files, conditions, errors);
		errors.forEach(e -> AncientWarfareCore.LOG.error("Replacement rule {}", e));
		if (!errors.isEmpty() && !rules.isEmpty()) {
			AncientWarfareCore.LOG.error("Kept the previous replacement rules because of the errors above");
			return;
		}
		rules = loaded;
		AncientWarfareCore.LOG.info("Loaded {} replacement rules", all().size());
	}

	public static Map<ReplacementType, List<ReplacementRule>> parse(Map<ResourceLocation, JsonElement> files, ICondition.IContext conditions, List<String> errors) {
		Map<ReplacementType, List<ReplacementRule>> loaded = new EnumMap<>(ReplacementType.class);
		new TreeMap<>(files).forEach((id, json) -> {
			try {
				if (CraftingHelper.processConditions(GsonHelper.convertToJsonObject(json, "replacement file"), "conditions", conditions)) {
					ReplacementRule.parseFile(id, json).forEach(r -> loaded.computeIfAbsent(r.type(), t -> new ArrayList<>()).add(r));
				}
			}
			catch (RuntimeException e) {
				errors.add(id + ": " + e.getMessage());
			}
		});
		// Exact ids beat wildcards of the same priority; the sort is stable, so file order settles the rest.
		Comparator<ReplacementRule> order = Comparator.<ReplacementRule>comparingInt(r -> -r.priority())
				.thenComparing(r -> r.original().contains("*")).thenComparing(r -> -r.original().length());
		loaded.values().forEach(list -> list.sort(order));
		return loaded;
	}

	public static Resolution resolve(ReplacementType type, ResourceLocation id, ReplacementContext context) {
		return resolve(type, id, Map.of(), context, null);
	}

	/** @param at place inside the structure, for rules that choose separately for every block */
	public static Resolution resolve(ReplacementType type, ResourceLocation id, Map<String, String> properties, ReplacementContext context, @Nullable BlockPos at) {
		boolean present = type.exists(id);
		Option forced = AWCompatConfig.override(type, id);
		if (forced != null && type.exists(forced.id())) {
			return new Resolution(Status.REPLACED, id, forced, null, List.of());
		}
		for (ReplacementRule rule : rules.getOrDefault(type, List.of())) {
			if ((present && !rule.whenPresent()) || !rule.matches(id, properties) || !rule.when().test(context)) {
				continue;
			}
			List<Option> usable = new ArrayList<>(rule.options().stream().filter(o -> available(type, o) && AWCompatConfig.weight(id, o) > 0).toList());
			boolean hasFallback = rule.fallback() != null && available(type, rule.fallback());
			if (usable.isEmpty()) {
				if (rule.fallback() == null) {
					return new Resolution(Status.REMOVED, id, null, rule, List.of());
				}
				if (hasFallback) {
					return new Resolution(Status.FALLBACK, id, rule.fallback(), rule, List.of());
				}
				continue;
			}
			Option chosen = rule.pickFirst() ? usable.get(0) : weighted(id, usable, random(context, type, id, rule.perBlock() ? at : null));
			usable.remove(chosen);
			if (hasFallback) {
				usable.add(rule.fallback());
			}
			return new Resolution(Status.REPLACED, id, chosen, rule, List.copyOf(usable));
		}
		if (present) {
			return new Resolution(Status.KEPT, id, null, null, List.of());
		}
		return new Resolution(id.getNamespace().startsWith("ancientwarfare") ? Status.PENDING : Status.UNRESOLVED, id, null, null, List.of());
	}

	private static boolean available(ReplacementType type, Option option) {
		return type.exists(option.id()) && option.modsLoaded() && AWCompatConfig.allowed(option);
	}

	/** Same seed, origin and id give the same answer whatever order things are asked in. */
	private static RandomSource random(ReplacementContext context, ReplacementType type, ResourceLocation id, @Nullable BlockPos at) {
		long seed = context.seed() * 31L + context.origin().asLong();
		seed = seed * 0x9E3779B97F4A7C15L + (type.key() + id).hashCode();
		seed = seed * 0x9E3779B97F4A7C15L + (at == null ? 0L : at.asLong() + 1L);
		return RandomSource.create(seed ^ (seed >>> 32));
	}

	private static Option weighted(ResourceLocation original, List<Option> options, RandomSource random) {
		int left = random.nextInt(options.stream().mapToInt(o -> AWCompatConfig.weight(original, o)).sum());
		for (Option option : options) {
			left -= AWCompatConfig.weight(original, option);
			if (left < 0) {
				return option;
			}
		}
		throw new IllegalStateException();
	}
}
