package net.shadowmage.ancientwarfare.structure.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import java.io.IOException;
import java.util.Comparator;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Rotation;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.town.TownType;
import net.shadowmage.ancientwarfare.structure.town.TownTypes;
import net.shadowmage.ancientwarfare.structure.town.Towns;
import net.shadowmage.ancientwarfare.structure.worldgen.Catalog;
import net.shadowmage.ancientwarfare.structure.worldgen.Site;
import net.shadowmage.ancientwarfare.structure.worldgen.Territories;
import net.shadowmage.ancientwarfare.structure.worldgen.WorldGenerator;

/** /aw worldgen: what comes into the world by itself, where, and why not. */
public final class WorldgenCommand {
	private static final String TEXT = "commands.ancientwarfarestructure.worldgen.";
	private static final DynamicCommandExceptionType NOT_HERE = new DynamicCommandExceptionType(why -> Component.translatable(TEXT + "not_here", why));
	private static final DynamicCommandExceptionType UNKNOWN = new DynamicCommandExceptionType(id -> Component.translatable(TEXT + "unknown", id));

	private WorldgenCommand() {}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("aw").requires(s -> s.hasPermission(2)).then(Commands.literal("worldgen").requires(s -> s.hasPermission(AWStructureConfig.PERMISSION_LEVEL.get()))
				.then(Commands.literal("list").executes(WorldgenCommand::list))
				.then(Commands.literal("here").executes(WorldgenCommand::here))
				.then(Commands.literal("stats").executes(WorldgenCommand::stats))
				.then(Commands.literal("towns").executes(WorldgenCommand::towns))
				.then(Commands.literal("town").then(Commands.argument("town", ResourceLocationArgument.id())
						.suggests((c, b) -> SharedSuggestionProvider.suggestResource(TownTypes.all().keySet(), b))
						.then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> town(c, 0))
								.then(Commands.argument("chunks", IntegerArgumentType.integer(4, 33)).executes(c -> town(c, IntegerArgumentType.getInteger(c, "chunks")))))))
				.then(Commands.literal("build").then(Commands.argument("building", ResourceLocationArgument.id())
						.suggests((c, b) -> SharedSuggestionProvider.suggestResource(Catalog.get().territories().values().stream().flatMap(l -> l.stream().map(Catalog.Candidate::id)), b))
						.then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(WorldgenCommand::build))))));
	}

	private static void say(CommandContext<CommandSourceStack> c, String key, Object... args) {
		MutableComponent line = Component.translatable(TEXT + key, args);
		c.getSource().sendSuccess(() -> line, false);
	}

	private static int list(CommandContext<CommandSourceStack> c) {
		Map<String, java.util.List<Catalog.Candidate>> all = Catalog.get().territories();
		say(c, WorldGenerator.on(c.getSource().getLevel()) ? "on" : "off", all.values().stream().mapToInt(java.util.List::size).sum(), all.size());
		c.getSource().sendSuccess(() -> Component.literal(String.join(", ", all.entrySet().stream().map(e -> e.getKey() + " " + e.getValue().size()).toList())), false);
		return all.size();
	}

	private static int towns(CommandContext<CommandSourceStack> c) {
		ServerLevel level = c.getSource().getLevel();
		Towns towns = Towns.of(level);
		java.util.Set<ResourceLocation> usable = TownTypes.usable().stream().map(TownType::id).collect(java.util.stream.Collectors.toSet());
		say(c, Towns.on(level) ? "towns" : "towns_off", String.join(", ", TownTypes.all().keySet().stream().map(id -> usable.contains(id) ? id.toString() : "(" + id + ")").toList()));
		BlockPos here = BlockPos.containing(c.getSource().getPosition());
		towns.all().stream().sorted(Comparator.comparingDouble(t -> Math.hypot(t.x() - here.getX(), t.z() - here.getZ()))).limit(10)
				.forEach(t -> say(c, "town_at", t.type().toString(), t.x(), t.box().minY() + 4, t.z()));
		say(c, "town_stats", towns.statistics.chosen, towns.all().size(), String.join(", ", towns.statistics.refused.entrySet().stream()
				.map(e -> e.getKey().name().toLowerCase(java.util.Locale.ROOT) + " " + e.getValue()).toList()), towns.statistics.slowest / 1_000_000);
		if (towns.doing() != null) {
			String doing = towns.doing();
			say(c, "town_doing", doing);
		}
		return towns.all().size();
	}

	private static int town(CommandContext<CommandSourceStack> c, int chunks) throws CommandSyntaxException {
		ResourceLocation id = ResourceLocationArgument.getId(c, "town");
		TownType type = TownTypes.all().get(id);
		if (type == null) {
			throw UNKNOWN.create(id);
		}
		BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
		if (chunks > 0 && chunks < type.minSize()) {
			throw NOT_HERE.create(Component.translatable(TEXT + "town_small", type.minSize()));
		}
		if (!Towns.of(c.getSource().getLevel()).force(c.getSource().getLevel(), type, pos, chunks > 0 ? chunks : type.minSize())) {
			throw NOT_HERE.create(Component.translatable(TEXT + "town_busy"));
		}
		say(c, "town_begun", id.toString(), pos.getX(), pos.getZ());
		return 1;
	}

	private static int here(CommandContext<CommandSourceStack> c) {
		ServerLevel level = c.getSource().getLevel();
		BlockPos pos = BlockPos.containing(c.getSource().getPosition());
		Territories.Territory t = Territories.of(level).at(pos.getX() >> 4, pos.getZ() >> 4);
		if (t == null) {
			say(c, "nobody");
			return 0;
		}
		say(c, "here", t.name, t.id, t.size(), t.used(), t.used() + t.left(), Mth.floor(t.centerX()), Mth.floor(t.centerZ()));
		return t.size();
	}

	private static int stats(CommandContext<CommandSourceStack> c) {
		WorldGenerator.Statistics s = WorldGenerator.statistics(c.getSource().getLevel());
		int built = s.built.values().stream().mapToInt(i -> i).sum();
		say(c, "stats", s.chunks, s.chosen, built, s.nothing, s.slowest / 1_000_000L);
		s.refused.forEach((why, n) -> say(c, "refused", Component.translatable(TEXT + "why." + why.key()), n));
		s.built.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())).limit(10).forEach(e -> c.getSource().sendSuccess(() -> Component.literal(e.getValue() + " " + e.getKey()), false));
		return built;
	}

	private static int build(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ResourceLocation id = ResourceLocationArgument.getId(c, "building");
		BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
		Catalog.Candidate candidate = Catalog.get().territories().values().stream().flatMap(java.util.List::stream).filter(x -> x.id().equals(id)).findFirst().orElseThrow(() -> UNKNOWN.create(id));
		Site.Refusal why;
		try {
			why = WorldGenerator.force(c.getSource().getLevel(), candidate, pos, Rotation.getRandom(c.getSource().getLevel().random));
		}
		catch (IOException e) {
			throw NOT_HERE.create(e.getMessage());
		}
		if (why != null) {
			throw NOT_HERE.create(Component.translatable(TEXT + "why." + why.key()));
		}
		say(c, "building", candidate.building().title());
		return 1;
	}
}
