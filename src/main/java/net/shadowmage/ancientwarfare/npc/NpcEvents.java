package net.shadowmage.ancientwarfare.npc;

import net.minecraft.util.Mth;
import net.shadowmage.ancientwarfare.npc.faction.Dialogue;
import net.shadowmage.ancientwarfare.npc.person.People;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.Npc;
import net.shadowmage.ancientwarfare.npc.faction.Factions;
import net.shadowmage.ancientwarfare.npc.faction.Standings;
import net.shadowmage.ancientwarfare.npc.item.CommandBatonItem;
import net.shadowmage.ancientwarfare.npc.menu.NpcMenu;
import net.shadowmage.ancientwarfare.npc.network.Views;
import net.shadowmage.ancientwarfare.npc.trade.TradeLists;

@EventBusSubscriber(modid = AncientWarfareNpc.MOD_ID)
public final class NpcEvents {
	private NpcEvents() {}

	@SubscribeEvent
	public static void addReloadListeners(AddReloadListenerEvent event) {
		event.addListener(new Factions(event.getConditionContext()));
		event.addListener(new TradeLists(event.getConditionContext()));
		event.addListener(new Dialogue(event.getConditionContext()));
	}

	@SubscribeEvent
	public static void serverStopped(ServerStoppedEvent event) {
		Factions.clear();
		People.clear();
		TradeLists.clear();
		Dialogue.clear();
	}

	/** Experience for whoever killed, by hand or from afar. */
	@SubscribeEvent
	public static void died(LivingDeathEvent event) {
		if (event.getSource().getEntity() instanceof Npc npc && npc != event.getEntity() && !npc.level().isClientSide) {
			npc.killed(event.getEntity());
		}
	}

	/** Creatures that go for players on sight also go for NPCs who would fight them. */
	@SubscribeEvent
	public static void joined(EntityJoinLevelEvent event) {
		if (event.getLevel().isClientSide || !(event.getEntity() instanceof PathfinderMob mob) || mob instanceof Npc) {
			return;
		}
		mob.targetSelector.getAvailableGoals().stream().filter(g -> g.getGoal() instanceof NearestAttackableTargetGoal<?>).mapToInt(WrappedGoal::getPriority).min()
				.ifPresent(priority -> mob.targetSelector.addGoal(priority + 1, new NearestAttackableTargetGoal<>(mob, Npc.class, 10, true, false, e -> AWNpcConfig.HUNTED.get() && e instanceof Npc npc && npc.isEnemy(mob))));
	}

	@SubscribeEvent
	public static void tick(PlayerTickEvent.Post event) {
		if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 11) {
			Views.tell(player);
		}
	}

	/** With a baton in the hand a creature is pointed at, not mounted, milked or traded with. */
	@SubscribeEvent
	public static void point(PlayerInteractEvent.EntityInteract event) {
		if (event.getItemStack().getItem() instanceof CommandBatonItem) {
			event.setCanceled(true);
			event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
			if (event.getEntity() instanceof ServerPlayer player) {
				CommandBatonItem.point(player, event.getItemStack(), new EntityHitResult(event.getTarget()));
			}
		}
	}

	/** Operators in creative mode change what people of factions carry. */
	@SubscribeEvent
	public static void dress(PlayerInteractEvent.EntityInteract event) {
		if (!event.isCanceled() && event.getTarget() instanceof FactionNpc npc && event.getHand() == InteractionHand.MAIN_HAND && event.getItemStack().isEmpty() && event.getEntity().isSecondaryUseActive()
				&& event.getEntity().getAbilities().instabuild) {
			event.setCanceled(true);
			event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
			if (event.getEntity() instanceof ServerPlayer player) {
				NpcMenu.open(player, npc);
			}
		}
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
				})).then(Commands.literal("add").then(Commands.argument("value", IntegerArgumentType.integer(-100_000, 100_000)).executes(c -> {
					ServerPlayer player = EntityArgument.getPlayer(c, "player");
					String faction = StringArgumentType.getString(c, "faction");
					int value = Mth.clamp(Standings.of(player.server).get(player.getUUID(), faction), -1_000_000_000, 1_000_000_000) + IntegerArgumentType.getInteger(c, "value");
					Standings.of(player.server).set(player.getUUID(), faction, value);
					c.getSource().sendSuccess(() -> Component.translatable("commands.ancientwarfarenpc.standing", player.getDisplayName(), faction, value), true);
					return value;
				})))))).then(Commands.literal("set_all").then(Commands.argument("player", EntityArgument.player()).then(Commands.argument("value", IntegerArgumentType.integer()).executes(c -> {
					ServerPlayer player = EntityArgument.getPlayer(c, "player");
					int value = IntegerArgumentType.getInteger(c, "value");
					Factions.all().keySet().forEach(f -> Standings.of(player.server).set(player.getUUID(), f, value));
					c.getSource().sendSuccess(() -> Component.translatable("commands.ancientwarfarenpc.standing.all", player.getDisplayName(), value), true);
					return Factions.all().size();
				}))))));
	}
}
