package net.shadowmage.ancientwarfare.core.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.shadowmage.ancientwarfare.core.research.ResearchData;
import net.shadowmage.ancientwarfare.core.research.ResearchGoal;
import net.shadowmage.ancientwarfare.core.research.ResearchGoals;

import java.util.UUID;

/** /awresearch add|remove|fill|clear|list, for operators. Also works on offline players. */
public final class ResearchCommand {
	private static final DynamicCommandExceptionType UNKNOWN = new DynamicCommandExceptionType(id -> Component.translatable("commands.ancientwarfare.research.unknown_goal", id));

	private ResearchCommand() {}

	private interface Action {
		boolean run(MinecraftServer server, ResearchData data, UUID id, ResourceLocation goal);
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("awresearch").requires(s -> s.hasPermission(2))
				.then(Commands.literal("add").then(players().then(goal().executes(c -> change(c, goalOf(c), (s, d, id, g) -> d.complete(s, id, g))))))
				.then(Commands.literal("remove").then(players().then(goal().executes(c -> change(c, goalOf(c), (s, d, id, g) -> d.forget(s, id, g))))))
				.then(Commands.literal("fill").then(players().executes(c -> change(c, null, (s, d, id, g) -> {
					boolean any = false;
					for (ResourceLocation each : ResearchGoals.all().keySet()) {
						any |= d.complete(s, id, each);
					}
					return any;
				}))))
				.then(Commands.literal("clear").then(players().executes(c -> change(c, null, (s, d, id, g) -> {
					d.clear(s, id);
					return true;
				}))))
				.then(Commands.literal("list").then(players().executes(ResearchCommand::list))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, GameProfileArgument.Result> players() {
		return Commands.argument("player", GameProfileArgument.gameProfile());
	}

	private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> goal() {
		return Commands.argument("goal", ResourceLocationArgument.id()).suggests((c, b) -> SharedSuggestionProvider.suggestResource(ResearchGoals.all().keySet(), b));
	}

	private static ResourceLocation goalOf(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ResourceLocation id = ResourceLocationArgument.getId(context, "goal");
		if (!ResearchGoals.all().containsKey(id)) {
			throw UNKNOWN.create(id);
		}
		return id;
	}

	private static int change(CommandContext<CommandSourceStack> context, ResourceLocation goal, Action action) throws CommandSyntaxException {
		MinecraftServer server = context.getSource().getServer();
		ResearchData data = ResearchData.get(server);
		int changed = 0;
		for (GameProfile profile : GameProfileArgument.getGameProfiles(context, "player")) {
			boolean done = action.run(server, data, profile.getId(), goal);
			changed += done ? 1 : 0;
			context.getSource().sendSuccess(() -> done
					? Component.translatable("commands.ancientwarfare.research.changed", profile.getName(), data.entry(profile.getId()).completed().size())
					: Component.translatable("commands.ancientwarfare.research.unchanged", profile.getName()), true);
		}
		return changed;
	}

	private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ResearchData data = ResearchData.get(context.getSource().getServer());
		int total = 0;
		for (GameProfile profile : GameProfileArgument.getGameProfiles(context, "player")) {
			var completed = data.entry(profile.getId()).completed();
			total += completed.size();
			context.getSource().sendSuccess(() -> Component.translatable("commands.ancientwarfare.research.list", profile.getName(), completed.size(),
					ResearchGoals.all().size(), ComponentUtils.formatList(completed, ResearchGoal::name)), false);
		}
		return total;
	}
}
