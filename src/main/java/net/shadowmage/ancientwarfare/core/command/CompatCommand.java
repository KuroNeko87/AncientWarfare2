package net.shadowmage.ancientwarfare.core.command;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import net.shadowmage.ancientwarfare.core.config.AWCompatConfig;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule;
import net.shadowmage.ancientwarfare.core.replace.ReplacementRule.Option;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** /aw compat ... Shows which replacement rules can work with the mods that are installed right now. */
public final class CompatCommand {
	private static final DynamicCommandExceptionType FAILED = new DynamicCommandExceptionType(m -> Component.literal(String.valueOf(m)));

	private CompatCommand() {}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("aw").requires(s -> s.hasPermission(2)).then(Commands.literal("compat")
				.then(Commands.literal("list").executes(CompatCommand::list))
				.then(Commands.literal("status").executes(CompatCommand::status))
				.then(Commands.literal("validate").executes(CompatCommand::validate))
				.then(Commands.literal("report").executes(CompatCommand::report))
				.then(Commands.literal("reload").requires(s -> s.hasPermission(3)).executes(CompatCommand::reload))));
	}

	private static List<Option> options(ReplacementRule rule) {
		List<Option> all = new ArrayList<>(rule.options());
		if (rule.fallback() != null) {
			all.add(rule.fallback());
		}
		return all;
	}

	private static void say(CommandContext<CommandSourceStack> c, Component line) {
		c.getSource().sendSuccess(() -> line, false);
	}

	/** Every mod that rules draw from. */
	private static int list(CommandContext<CommandSourceStack> c) {
		Map<String, int[]> mods = new TreeMap<>();
		for (ReplacementRule rule : Replacements.all()) {
			for (Option option : options(rule)) {
				int[] n = mods.computeIfAbsent(option.id().getNamespace(), m -> new int[2]);
				n[0]++;
				n[1] += rule.type().exists(option.id()) && AWCompatConfig.allowed(option) ? 1 : 0;
			}
		}
		mods.forEach((mod, n) -> {
			String state = !ModList.get().isLoaded(mod) ? "absent" : AWCompatConfig.DISABLED_MODS.get().contains(mod) ? "disabled" : "active";
			say(c, Component.translatable("commands.ancientwarfare.compat.mod." + state, mod, n[1], n[0]));
		});
		return mods.size();
	}

	private static int status(CommandContext<CommandSourceStack> c) {
		int real = 0;
		int fallback = 0;
		int empty = 0;
		List<ReplacementRule> rules = Replacements.all();
		for (ReplacementRule rule : rules) {
			if (rule.options().stream().anyMatch(o -> rule.type().exists(o.id()) && AWCompatConfig.allowed(o))) {
				real++;
			} else if (rule.fallback() != null) {
				fallback++;
			} else {
				empty++;
			}
		}
		say(c, Component.translatable("commands.ancientwarfare.compat.status", AWCompatConfig.mode().name(), rules.size(), real, fallback, empty));
		return rules.size();
	}

	/** Names that belong to an installed mod but do not exist there: a misspelling, or the mod changed. */
	private static List<String> broken() {
		List<String> out = new ArrayList<>();
		for (ReplacementRule rule : Replacements.all()) {
			for (Option option : options(rule)) {
				if (ModList.get().isLoaded(option.id().getNamespace()) && !rule.type().exists(option.id())) {
					out.add(rule.source() + " (" + rule.original() + "): " + rule.type().key() + " " + option.id());
				}
			}
			if (rule.fallback() != null && !rule.type().exists(rule.fallback().id())) {
				out.add(rule.source() + " (" + rule.original() + "): fallback " + rule.fallback().id());
			}
		}
		return out.stream().distinct().toList();
	}

	private static int validate(CommandContext<CommandSourceStack> c) {
		List<String> broken = broken();
		broken.stream().limit(30).forEach(b -> say(c, Component.translatable("commands.ancientwarfare.compat.broken", b)));
		say(c, Component.translatable("commands.ancientwarfare.compat.validated", Replacements.all().size(), broken.size()));
		return broken.size();
	}

	private static int report(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		JsonObject out = new JsonObject();
		JsonObject mods = new JsonObject();
		ModList.get().getMods().forEach(m -> mods.addProperty(m.getModId(), m.getVersion().toString()));
		out.add("mods", mods);
		JsonArray broken = new JsonArray();
		broken().forEach(broken::add);
		out.add("broken", broken);
		Map<String, Map<String, String>> found = new TreeMap<>();
		for (ReplacementRule rule : Replacements.all()) {
			List<ResourceLocation> ids = new ArrayList<>(options(rule).stream().map(Option::id).toList());
			ResourceLocation original = ResourceLocation.tryParse(rule.original());
			if (original != null) {
				ids.add(original);
			}
			for (ResourceLocation id : ids) {
				if (rule.type().exists(id)) {
					found.computeIfAbsent(rule.type().key(), t -> new TreeMap<>()).put(id.toString(), rule.type() == ReplacementType.ENTITY ? facts(id) : "installed");
				}
			}
		}
		found.forEach((type, ids) -> {
			JsonObject o = new JsonObject();
			ids.forEach(o::addProperty);
			out.add(type, o);
		});
		try {
			Path file = FMLPaths.GAMEDIR.get().resolve("aw_exports/reports/compat.json");
			Files.createDirectories(file.getParent());
			Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(out));
			say(c, Component.translatable("commands.ancientwarfare.compat.report", "aw_exports/reports/compat.json"));
			return 1;
		}
		catch (IOException e) {
			throw FAILED.create(e.getMessage());
		}
	}

	/** Base values without equipment, to judge whether a stand-in is as strong as the original. */
	private static String facts(ResourceLocation id) {
		EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(id);
		String size = type.getWidth() + "x" + type.getHeight();
		if (!DefaultAttributes.hasSupplier(type)) {
			return "no attributes, " + size;
		}
		@SuppressWarnings("unchecked") AttributeSupplier values = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
		return "health " + value(values, Attributes.MAX_HEALTH) + ", attack " + value(values, Attributes.ATTACK_DAMAGE) + ", armor " + value(values, Attributes.ARMOR)
				+ ", " + size + ", " + type.getCategory().getName() + (type.is(net.minecraftforge.common.Tags.EntityTypes.BOSSES) ? ", tagged boss" : "");
	}

	private static String value(AttributeSupplier values, Attribute attribute) {
		return values.hasAttribute(attribute) ? String.valueOf(values.getBaseValue(attribute)) : "-";
	}

	private static int reload(CommandContext<CommandSourceStack> c) {
		net.minecraft.server.commands.ReloadCommand.reloadPacks(c.getSource().getServer().getPackRepository().getSelectedIds(), c.getSource());
		return 1;
	}
}
