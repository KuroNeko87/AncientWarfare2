package net.shadowmage.ancientwarfare.structure.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.structure.conquest.Conquest;
import net.shadowmage.ancientwarfare.structure.conquest.StructureRecords;
import net.shadowmage.ancientwarfare.structure.encounter.AdvancedSpawnerBlockEntity;
import net.shadowmage.ancientwarfare.structure.encounter.Encounter;
import net.shadowmage.ancientwarfare.structure.encounter.Encounters;
import net.shadowmage.ancientwarfare.structure.encounter.SpawnerScheduler;
import net.shadowmage.ancientwarfare.structure.loot.LootContainer;
import net.shadowmage.ancientwarfare.structure.loot.LootPlans;

import java.util.concurrent.atomic.AtomicInteger;

/** /aw encounter ..., /aw loot ... and /aw conquest: looking at spawners and containers, and setting them. */
public final class EncounterCommand {
	private static final SimpleCommandExceptionType NOT_A_SPAWNER = new SimpleCommandExceptionType(Component.translatable("commands.ancientwarfarestructure.not_a_spawner"));
	private static final SimpleCommandExceptionType NOT_A_CONTAINER = new SimpleCommandExceptionType(Component.translatable("commands.ancientwarfarestructure.not_a_container"));

	private EncounterCommand() {}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("aw").requires(s -> s.hasPermission(2))
				.then(Commands.literal("encounter")
						.then(Commands.literal("list").executes(EncounterCommand::list))
						.then(Commands.literal("validate").executes(EncounterCommand::validate))
						.then(Commands.literal("stats").executes(EncounterCommand::stats))
						.then(Commands.literal("info").then(pos().executes(EncounterCommand::info)))
						.then(Commands.literal("restart").then(pos().executes(c -> {
							spawner(c).restart();
							return say(c, Component.translatable("commands.ancientwarfarestructure.restarted"));
						})))
						.then(Commands.literal("trigger").then(pos().executes(c -> {
							int n = spawner(c).activate(c.getSource().getLevel(), c.getSource().getLevel().getGameTime());
							say(c, Component.translatable("commands.ancientwarfarestructure.triggered", n));
							return n;
						})))
						.then(Commands.literal("set").then(pos().then(Commands.argument("encounter", ResourceLocationArgument.id())
								.suggests((c, b) -> SharedSuggestionProvider.suggestResource(Encounters.all().keySet(), b)).executes(EncounterCommand::set)))))
				.then(Commands.literal("loot")
						.then(Commands.literal("info").then(pos().executes(c -> say(c, container(c).loot().describe()))))
						.then(Commands.literal("set").then(pos()
								.then(Commands.literal("table").then(Commands.argument("id", ResourceLocationArgument.id()).executes(c -> loot(c, false))))
								.then(Commands.literal("plan").then(Commands.argument("id", ResourceLocationArgument.id())
										.suggests((c, b) -> SharedSuggestionProvider.suggestResource(LootPlans.all().keySet(), b)).executes(c -> loot(c, true)))))))
				.then(Commands.literal("conquest").executes(EncounterCommand::conquest)));
	}

	private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, net.minecraft.commands.arguments.coordinates.Coordinates> pos() {
		return Commands.argument("pos", BlockPosArgument.blockPos());
	}

	private static int say(CommandContext<CommandSourceStack> c, Component line) {
		c.getSource().sendSuccess(() -> line, false);
		return 1;
	}

	private static AdvancedSpawnerBlockEntity spawner(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		if (c.getSource().getLevel().getBlockEntity(BlockPosArgument.getLoadedBlockPos(c, "pos")) instanceof AdvancedSpawnerBlockEntity spawner) {
			return spawner;
		}
		throw NOT_A_SPAWNER.create();
	}

	private static LootContainer container(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		if (c.getSource().getLevel().getBlockEntity(BlockPosArgument.getLoadedBlockPos(c, "pos")) instanceof LootContainer container) {
			return container;
		}
		throw NOT_A_CONTAINER.create();
	}

	private static int list(CommandContext<CommandSourceStack> c) {
		Encounters.all().forEach((id, e) -> say(c, Component.literal("  " + id + " (" + e.entries().size() + ")")));
		return say(c, Component.translatable("commands.ancientwarfarestructure.encounters", Encounters.all().size(), LootPlans.all().size()));
	}

	/** @return problems: creatures nothing stands in for, and missing loot tables */
	private static int validate(CommandContext<CommandSourceStack> c) {
		AtomicInteger problems = new AtomicInteger();
		Encounters.all().forEach((id, e) -> {
			for (Encounter.Entry entry : e.entries()) {
				if (Replacements.resolve(ReplacementType.ENTITY, entry.entity(), ReplacementContext.NONE).empty()) {
					problems.incrementAndGet();
					say(c, Component.translatable("commands.ancientwarfarestructure.missing", id.toString(), entry.entity().toString()));
				}
			}
		});
		LootPlans.all().forEach((id, plan) -> plan.pools().forEach(pool -> pool.stream().filter(t -> t.table() != null).forEach(t -> {
			if (Replacements.resolve(ReplacementType.LOOT_TABLE, t.table(), ReplacementContext.NONE).empty()) {
				problems.incrementAndGet();
				say(c, Component.translatable("commands.ancientwarfarestructure.missing", id.toString(), t.table().toString()));
			}
		})));
		say(c, Component.translatable("commands.ancientwarfarestructure.checked", problems.get()));
		return problems.get();
	}

	private static int stats(CommandContext<CommandSourceStack> c) {
		int[] s = SpawnerScheduler.stats(c.getSource().getLevel());
		say(c, Component.translatable("commands.ancientwarfarestructure.spawners", s[0], s[1]));
		return s[0];
	}

	private static int info(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		spawner(c).describe().forEach(line -> say(c, line));
		return 1;
	}

	private static int set(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ResourceLocation id = ResourceLocationArgument.getId(c, "encounter");
		AdvancedSpawnerBlockEntity spawner = spawner(c);
		CompoundTag settings = new CompoundTag();
		settings.putBoolean("transparent", spawner.legacySettings().getBoolean("transparent"));
		spawner.configure(id, settings);
		return say(c, Component.translatable("commands.ancientwarfarestructure.encounter_set", id.toString()));
	}

	private static int loot(CommandContext<CommandSourceStack> c, boolean plan) throws CommandSyntaxException {
		BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
		ResourceLocation id = ResourceLocationArgument.getId(c, "id");
		CompoundTag tag = new CompoundTag();
		if (plan) {
			tag.putString("plan", id.toString());
		} else {
			tag.putBoolean("hasLoot", true);
			tag.putString("lootTableName", id.toString());
			tag.putInt("lootRolls", 1);
		}
		container(c).loot().set(tag);
		c.getSource().getLevel().getBlockEntity(pos).setChanged();
		return say(c, Component.translatable("commands.ancientwarfarestructure.loot_set", id.toString()));
	}

	/** What still defends the building around the caller. */
	private static int conquest(CommandContext<CommandSourceStack> c) {
		ServerLevel level = c.getSource().getLevel();
		StructureRecords.Entry entry = StructureRecords.of(level).at(BlockPos.containing(c.getSource().getPosition()));
		if (entry == null) {
			return say(c, Component.translatable("message.ancientwarfarestructure.no_building_here")) - 1;
		}
		Conquest.Defence d = Conquest.defence(level, entry.box);
		say(c, Component.translatable("commands.ancientwarfarestructure.conquest", entry.building.toString(), entry.claimed() ? entry.ownerName() : "-", d.creatures().size(), d.spawners().size(), d.resistance()));
		return d.resistance();
	}
}
