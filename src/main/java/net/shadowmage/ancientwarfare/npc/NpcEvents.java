package net.shadowmage.ancientwarfare.npc;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.shadowmage.ancientwarfare.npc.faction.Factions;
import net.shadowmage.ancientwarfare.npc.faction.Standings;
import net.shadowmage.ancientwarfare.npc.trade.TradeLists;

@Mod.EventBusSubscriber(modid = AncientWarfareNpc.MOD_ID)
public final class NpcEvents {
	private NpcEvents() {}

	@SubscribeEvent
	public static void addReloadListeners(AddReloadListenerEvent event) {
		event.addListener(new Factions(event.getConditionContext()));
		event.addListener(new TradeLists(event.getConditionContext()));
	}

	@SubscribeEvent
	public static void serverStopped(ServerStoppedEvent event) {
		Factions.clear();
		TradeLists.clear();
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> faction() {
		return Commands.argument("faction", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Factions.all().keySet(), b));
	}

	/** /aw faction list, get and set. */
	@SubscribeEvent
	public static void registerCommands(RegisterCommandsEvent event) {
		event.getDispatcher().register(Commands.literal("aw").requires(s -> s.hasPermission(2)).then(Commands.literal("faction")
				.then(Commands.literal("list").executes(c -> {
					c.getSource().sendSuccess(() -> Component.literal(String.join(", ", Factions.all().keySet())), false);
					return Factions.all().size();
				}))
				.then(Commands.literal("standing").then(Commands.argument("player", EntityArgument.player()).then(faction().executes(c -> {
					ServerPlayer player = EntityArgument.getPlayer(c, "player");
					String faction = StringArgumentType.getString(c, "faction");
					int value = Standings.of(player.server).get(player.getUUID(), faction);
					c.getSource().sendSuccess(() -> Component.translatable("commands.ancientwarfarenpc.standing", player.getDisplayName(), faction, value), false);
					return value;
				}).then(Commands.argument("value", IntegerArgumentType.integer()).executes(c -> {
					ServerPlayer player = EntityArgument.getPlayer(c, "player");
					String faction = StringArgumentType.getString(c, "faction");
					int value = IntegerArgumentType.getInteger(c, "value");
					Standings.of(player.server).set(player.getUUID(), faction, value);
					c.getSource().sendSuccess(() -> Component.translatable("commands.ancientwarfarenpc.standing", player.getDisplayName(), faction, value), true);
					return value;
				})))))));
	}
}
