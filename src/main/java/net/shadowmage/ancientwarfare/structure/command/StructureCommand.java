package net.shadowmage.ancientwarfare.structure.command;

import net.shadowmage.ancientwarfare.structure.library.Libraries;
import net.shadowmage.ancientwarfare.structure.init.AWStructureComponents;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.TemplateMirrorArgument;
import net.minecraft.commands.arguments.TemplateRotationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.Replacements.Status;
import net.shadowmage.ancientwarfare.structure.building.BuildJobs;
import net.shadowmage.ancientwarfare.structure.building.BuildPlan;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.BuildingExporter;
import net.shadowmage.ancientwarfare.structure.building.BuildingPlacer;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.building.Materials;
import net.shadowmage.ancientwarfare.structure.building.PlacementReport;
import net.shadowmage.ancientwarfare.structure.building.Survey;
import net.shadowmage.ancientwarfare.structure.config.AWStructureConfig;
import net.shadowmage.ancientwarfare.structure.item.StructureScannerItem;
import net.shadowmage.ancientwarfare.structure.legacy.BulkConverter;
import net.shadowmage.ancientwarfare.structure.network.AWStructureNetwork;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/** /aw structure ... The same steps as the tools, for the console and for scripts. */
public final class StructureCommand {
	private static final DynamicCommandExceptionType UNKNOWN = new DynamicCommandExceptionType(id -> Component.translatable("message.ancientwarfarestructure.unknown", id));
	private static final DynamicCommandExceptionType FAILED = new DynamicCommandExceptionType(m -> Component.literal(String.valueOf(m)));
	private static final SimpleCommandExceptionType NO_SELECTION = new SimpleCommandExceptionType(Component.translatable("message.ancientwarfarestructure.hold_scanner"));
	/** Undo history for commands run without a player. */
	private static final UUID CONSOLE = new UUID(0L, 0L);

	private StructureCommand() {}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("aw").requires(s -> s.hasPermission(2)).then(Commands.literal("structure")
				.then(Commands.literal("list").executes(StructureCommand::list))
				.then(Commands.literal("packs").executes(StructureCommand::packs))
				.then(Commands.literal("validate").then(id().executes(StructureCommand::validate)))
				.then(Commands.literal("materials").then(id().executes(StructureCommand::materials)))
				.then(Commands.literal("place").then(id().then(Commands.argument("pos", BlockPosArgument.blockPos())
						.executes(c -> place(c, Rotation.NONE, Mirror.NONE))
						.then(Commands.argument("rotation", TemplateRotationArgument.templateRotation())
								.executes(c -> place(c, TemplateRotationArgument.getRotation(c, "rotation"), Mirror.NONE))
								.then(Commands.argument("mirror", TemplateMirrorArgument.templateMirror())
										.executes(c -> place(c, TemplateRotationArgument.getRotation(c, "rotation"), TemplateMirrorArgument.getMirror(c, "mirror"))))))))
				.then(Commands.literal("preview").then(id().then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(StructureCommand::preview))))
				.then(Commands.literal("jobs").executes(StructureCommand::jobs).then(Commands.literal("cancel").executes(StructureCommand::cancel)))
				.then(Commands.literal("undo").executes(StructureCommand::undo))
				.then(Commands.literal("export").executes(StructureCommand::export))
				.then(Commands.literal("convert").requires(s -> s.hasPermission(4)).then(Commands.argument("namespace", StringArgumentType.word())
						.executes(c -> convert(c, false, false))
						.then(Commands.literal("library").executes(c -> convert(c, true, true)))
						.then(Commands.argument("overwrite", BoolArgumentType.bool()).executes(c -> convert(c, BoolArgumentType.getBool(c, "overwrite"), false)))))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> id() {
		return Commands.argument("id", ResourceLocationArgument.id())
				.suggests((c, b) -> SharedSuggestionProvider.suggestResource(Buildings.ids(c.getSource().getServer()), b));
	}

	private static BuildingDefinition building(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ResourceLocation id = ResourceLocationArgument.getId(c, "id");
		return Buildings.find(c.getSource().getServer(), id).orElseThrow(() -> UNKNOWN.create(id.toString()));
	}

	private static BuildingResolver.Resolved resolve(CommandContext<CommandSourceStack> c, BlockPos at) throws CommandSyntaxException {
		BuildingDefinition building = building(c);
		try {
			return BuildingPlacer.resolve(c.getSource().getLevel(), building, at);
		}
		catch (IOException | RuntimeException e) {
			AncientWarfareCore.LOG.error("Could not read building {}", building.id(), e);
			throw FAILED.create(e.getMessage());
		}
	}

	private static void say(CommandContext<CommandSourceStack> c, Component line) {
		c.getSource().sendSuccess(() -> line, false);
	}

	private static int list(CommandContext<CommandSourceStack> c) {
		int buildings = Buildings.all().size();
		int all = Buildings.ids(c.getSource().getServer()).size();
		say(c, Component.translatable("commands.ancientwarfarestructure.list", buildings, all - buildings));
		Buildings.all().keySet().stream().limit(20).forEach(id -> say(c, Component.literal("  " + id)));
		return buildings;
	}

	/** Every pack of every library, by category, and whether it is used. */
	private static int packs(CommandContext<CommandSourceStack> c) {
		Libraries.byCategory().forEach((category, packs) -> say(c, Component.literal(category + ": ").append(Component.literal(String.join(", ", packs.stream()
				.map(p -> (p.id().getNamespace().equals(AncientWarfareCore.MOD_ID) ? p.id().getPath() : p.id().toString()) + (p.on() ? " " + p.buildings() : " -")).toList())))));
		int on = (int) Libraries.packs().values().stream().filter(Libraries.Pack::on).count();
		say(c, Component.translatable("commands.ancientwarfarestructure.packs", on, Libraries.packs().size(), Buildings.all().size()));
		return on;
	}

	/** @return number of blocks and creatures nothing covers, so 0 means fine */
	private static int validate(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		BuildingResolver.Resolved resolved = resolve(c, BlockPos.containing(c.getSource().getPosition()));
		say(c, Component.translatable("commands.ancientwarfarestructure.validate", resolved.building().id().toString(), resolved.size().toShortString(),
				resolved.report().count(Status.REPLACED), resolved.report().count(Status.FALLBACK), resolved.report().count(Status.PENDING),
				resolved.report().count(Status.UNRESOLVED)));
		resolved.report().chat(30).forEach(line -> say(c, line));
		return resolved.report().count(Status.UNRESOLVED);
	}

	private static int materials(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		try {
			Materials materials = Survey.of(c.getSource().getLevel(), building(c), BlockPos.containing(c.getSource().getPosition())).materials();
			materials.items().entrySet().stream().limit(40).forEach(e -> say(c, Component.literal("  " + e.getValue() + " ").append(new ItemStack(e.getKey()).getHoverName())));
			materials.unknown().forEach((block, n) -> say(c, Component.translatable("commands.ancientwarfarestructure.no_item", n, block)));
			say(c, Component.translatable("commands.ancientwarfarestructure.materials." + (materials.payable() ? "payable" : "unpayable")));
			return materials.items().size();
		}
		catch (IOException e) {
			throw FAILED.create(e.getMessage());
		}
	}

	private static UUID who(CommandContext<CommandSourceStack> c) {
		ServerPlayer player = c.getSource().getPlayer();
		return player == null ? CONSOLE : player.getUUID();
	}

	private static int place(CommandContext<CommandSourceStack> c, Rotation rotation, Mirror mirror) throws CommandSyntaxException {
		BlockPos at = BlockPosArgument.getLoadedBlockPos(c, "pos");
		ServerLevel level = c.getSource().getLevel();
		BuildingDefinition building = building(c);
		BuildingPlacer.Spot spot = new BuildingPlacer.Spot(at, rotation, mirror);
		try {
			Vec3i size = Buildings.fullSize(level.getServer(), building);
			BuildingResolver.Resolved resolved = BuildingPlacer.large(size) ? null : resolve(c, at);
			PlacementReport report = resolved == null ? Survey.of(level, building, at).report() : resolved.report();
			String refusal = BuildingResolver.refusal(report);
			if (refusal != null) {
				report.chat(20).forEach(line -> say(c, line));
				c.getSource().sendFailure(Component.translatable("message.ancientwarfarestructure.refused." + refusal, report.count(Status.UNRESOLVED)));
				return 0;
			}
			if (!BuildingPlacer.fitsWorld(level, building, size, spot)) {
				throw FAILED.create(Component.translatable("message.ancientwarfarestructure.outside_world").getString());
			}
			if (resolved != null) {
				BuildingPlacer.place(level, resolved, spot, who(c));
			} else {
				BuildJobs.of(level).add(level, new BuildPlan(level, building, spot), who(c));
			}
			c.getSource().sendSuccess(() -> Component.translatable("message.ancientwarfarestructure." + (resolved != null ? "placed" : "queued"), building.title(), size.toShortString()), true);
			report.chat(20).forEach(line -> say(c, line));
			return 1;
		}
		catch (IOException e) {
			AncientWarfareCore.LOG.error("Could not read building {}", building.id(), e);
			throw FAILED.create(e.getMessage());
		}
	}

	private static int jobs(CommandContext<CommandSourceStack> c) {
		List<Component> lines = BuildJobs.of(c.getSource().getLevel()).describe();
		lines.forEach(line -> say(c, line));
		return lines.size();
	}

	private static int cancel(CommandContext<CommandSourceStack> c) {
		boolean stopped = BuildJobs.of(c.getSource().getLevel()).cancel(c.getSource().getLevel());
		say(c, Component.translatable("commands.ancientwarfarestructure." + (stopped ? "job_cancelled" : "job_not_stopped")));
		return stopped ? 1 : 0;
	}

	/** Loads the held builder tool, as if the block had been clicked. */
	private static int preview(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		BuildingDefinition building = building(c);
		ItemStack stack = new ItemStack(net.shadowmage.ancientwarfare.structure.init.AWStructureRegistries.STRUCTURE_BUILDER.get());
		stack.set(AWStructureComponents.BUILDING, building.id());
		net.shadowmage.ancientwarfare.structure.item.StructureBuilderItem.save(stack, player.level(),
				BuildingPlacer.Spot.facing(building, BlockPosArgument.getLoadedBlockPos(c, "pos"), player.getDirection(), Mirror.NONE));
		AWStructureNetwork.preview(player, stack);
		return 1;
	}

	private static int undo(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		Component said = BuildingPlacer.takeBack(c.getSource().getLevel(), who(c));
		c.getSource().sendSuccess(() -> said, true);
		return 1;
	}

	private static int export(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		ItemStack stack = player.getMainHandItem();
		BuildingExporter.Request request = stack.getItem() instanceof StructureScannerItem && StructureScannerItem.inDimension(stack, player.level())
				? StructureScannerItem.request(stack) : null;
		if (request == null) {
			throw NO_SELECTION.create();
		}
		BuildingExporter.Result result = BuildingExporter.export(player.serverLevel(), request);
		List<Component> lines = AWStructureNetwork.describe(result, true);
		lines.forEach(line -> say(c, line));
		return result.files();
	}

	private static int convert(CommandContext<CommandSourceStack> c, boolean overwrite, boolean library) {
		c.getSource().sendSuccess(() -> Component.translatable("commands.ancientwarfarestructure.converting"), true);
		BulkConverter.start(c.getSource().getServer(), StringArgumentType.getString(c, "namespace"), overwrite, library, (s, error) -> {
			if (error != null) {
				c.getSource().sendFailure(Component.literal(error));
			} else {
				c.getSource().sendSuccess(() -> Component.translatable("commands.ancientwarfarestructure.convert", s.converted(), s.failed(), s.withNotes(), s.report()), true);
			}
		});
		return 1;
	}


}
