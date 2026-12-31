package net.shadowmage.ancientwarfare.structure.legacy;

import net.shadowmage.ancientwarfare.structure.library.LibraryWriter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.Replacements.Status;
import net.shadowmage.ancientwarfare.structure.building.BuildingExporter;
import net.shadowmage.ancientwarfare.structure.building.BuildingResolver;
import net.shadowmage.ancientwarfare.structure.building.PackWriter;
import net.shadowmage.ancientwarfare.structure.building.PlacementReport;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Converts every .aws file in aw_exports/legacy_input, and the trade lists if they lie there, into one datapack and writes a report of all that did not carry over. */
public final class BulkConverter {
	private static final AtomicBoolean RUNNING = new AtomicBoolean();

	public record Summary(int converted, int failed, int withNotes, String report) {}

	private BulkConverter() {}

	public static Path input() {
		return BuildingExporter.root().resolve("legacy_input");
	}

	/** Runs beside the game, because a full set takes minutes. {@code done} is called on the server thread with a result or an error. */
	public static void start(MinecraftServer server, String namespace, boolean overwrite, boolean library, BiConsumer<Summary, String> done) {
		if (!RUNNING.compareAndSet(false, true)) {
			done.accept(null, "a conversion is already running");
			return;
		}
		Thread thread = new Thread(() -> {
			Summary summary = null;
			String error = null;
			try {
				summary = run(server, namespace, overwrite, library);
			}
			catch (IOException | RuntimeException e) {
				AncientWarfareCore.LOG.error("Conversion stopped", e);
				error = String.valueOf(e.getMessage());
			}
			finally {
				RUNNING.set(false);
			}
			Summary s = summary;
			String e = error;
			server.execute(() -> done.accept(s, e));
		}, "Ancient Warfare template conversion");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		thread.start();
	}

	private static Summary run(MinecraftServer server, String namespace, boolean overwrite, boolean library) throws IOException {
		if (!namespace.matches("[a-z0-9_-]{1,48}") || namespace.equals("minecraft")) {
			throw new IOException("bad namespace " + namespace);
		}
		Files.createDirectories(input());
		List<Path> files;
		try (Stream<Path> walk = Files.walk(input())) {
			files = walk.filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".aws")).sorted().toList();
		}
		if (!files.isEmpty() && !LegacyConverter.upgradeWorks(server.getFixerUpper())) {
			throw new IOException("a mod here keeps Minecraft from upgrading old creatures, so they would come out wrong. Convert in an instance with only Ancient Warfare, then use the finished datapack here");
		}
		List<Path> towns;
		try (Stream<Path> walk = Files.walk(input())) {
			towns = walk.filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".awt")).sorted().toList();
		}
		int lists = Files.exists(input().resolve(LegacyTrades.FILE)) ? LegacyTrades.convert(input().resolve(LegacyTrades.FILE), BuildingExporter.root().resolve(namespace), namespace, server.getFixerUpper(), overwrite) : 0;
		if (files.isEmpty() && lists == 0 && towns.isEmpty()) {
			throw new IOException("put .aws or .awt files into " + BuildingExporter.root().getFileName() + "/legacy_input first");
		}
		Path pack = BuildingExporter.root().resolve(namespace);
		List<String> report = new ArrayList<>();
		report.add("file,building,size,status,replaced,fallback,removed,waiting_for_port,uncovered,details");
		Map<String, Integer> waiting = new TreeMap<>();
		Set<String> names = new HashSet<>();
		Map<String, ResourceLocation> byName = new HashMap<>(); // for towns: what is there already, then what is converted now
		net.shadowmage.ancientwarfare.structure.building.Buildings.all().values().forEach(b -> byName.put(b.title(), b.id()));
		int converted = 0;
		int failed = 0;
		int withNotes = 0;
		LegacyStates states = new LegacyStates(server.getFixerUpper());
		LibraryWriter libraries = new LibraryWriter(pack, namespace);
		for (Path file : files) {
			if (!server.isRunning()) {
				throw new IOException("the server stopped");
			}
			if ((converted + failed) % 100 == 0) {
				AncientWarfareCore.LOG.info("Converting templates: {} of {}", converted + failed, files.size());
			}
			String relative = input().relativize(file).toString().replace('\\', '/');
			String stem = file.getFileName().toString().replaceAll("(?i)\\.aws$", "");
			LibraryWriter.Place place = library ? LibraryWriter.place(input().relativize(file)) : null;
			String folder = place != null ? place.pack() + "/" : file.getParent().equals(input()) ? "" : LegacyConverter.cleanName(file.getParent().getFileName().toString()) + "/";
			String name = folder + LegacyConverter.cleanName(stem);
			for (int i = 2; !names.add(name); i++) {
				name = folder + LegacyConverter.cleanName(stem) + "_" + i;
			}
			ResourceLocation id = ResourceLocation.fromNamespaceAndPath(namespace, name);
			try {
				AwsTemplate template = AwsTemplate.parse(Files.readAllBytes(file));
				LegacyConverter converter = new LegacyConverter(template, id, states);
				byName.put(template.name(), id);
				if (library) {
					PlacementReport check = new PlacementReport();
					libraries.add(place, name.substring(folder.length()), converter, check);
					check.entries(Status.UNRESOLVED).forEach((k, n) -> converter.notes().merge("not covered: " + k, n, Integer::sum));
					withNotes += converter.notes().isEmpty() ? 0 : 1;
					converted++;
					report.add(String.join(",", csv(relative), id.toString(), csv(template.size().getX() + "x" + template.size().getY() + "x" + template.size().getZ()), "converted", "", "", "", "", String.valueOf(check.count(Status.UNRESOLVED)), csv(String.join("; ", converter.notes().keySet()))));
					continue;
				}
				PackWriter writer = new PackWriter(pack, id, template.size(), true, overwrite);
				PlacementReport check = new PlacementReport();
				for (Map.Entry<String, BlockPos> piece : writer.pieces().entrySet()) {
					Vec3i size = writer.tiled() ? PackWriter.pieceSize(template.size(), piece.getValue(), PackWriter.TILE) : template.size();
					CompoundTag nbt = converter.piece(piece.getValue(), size, piece.getKey(), PackWriter.TILE);
					check.addAll(BuildingResolver.resolve(converter.building, nbt, ReplacementContext.NONE).report());
					writer.piece(piece.getKey(), nbt);
				}
				writer.finish(converter.building);
				check.entries(Status.PENDING).forEach((k, n) -> waiting.merge(k, n, Integer::sum));
				List<String> details = new ArrayList<>();
				converter.notes().forEach((k, n) -> details.add(k + " (x" + n + ")"));
				check.entries(Status.UNRESOLVED).forEach((k, n) -> details.add("not covered: " + k + " (x" + n + ")"));
				check.notes().forEach((k, n) -> details.add(k + " (x" + n + ")"));
				withNotes += details.isEmpty() ? 0 : 1;
				converted++;
				report.add(String.join(",", csv(relative), id.toString(), csv(template.size().getX() + "x" + template.size().getY() + "x" + template.size().getZ()),
						check.count(Status.UNRESOLVED) > 0 ? "converted with uncovered content" : "converted", String.valueOf(check.count(Status.REPLACED)),
						String.valueOf(check.count(Status.FALLBACK)), String.valueOf(check.count(Status.REMOVED)), String.valueOf(check.count(Status.PENDING)),
						String.valueOf(check.count(Status.UNRESOLVED)), csv(String.join("; ", details))));
			}
			catch (IOException | RuntimeException e) {
				failed++;
				report.add(String.join(",", csv(relative), id.toString(), "", "FAILED", "", "", "", "", "", csv(String.valueOf(e))));
			}
		}
		if (library) {
			libraries.finish();
		}
		for (Path file : towns) {
			String relative = input().relativize(file).toString().replace('\\', '/');
			LegacyTowns town = new LegacyTowns(byName::get, states);
			try {
				ResourceLocation id = town.convert(file, pack, namespace, overwrite);
				converted++;
				withNotes += town.notes.isEmpty() ? 0 : 1;
				report.add(String.join(",", csv(relative), id.toString(), "town", "converted", "", "", "", "", "", csv(String.join("; ", town.notes))));
			}
			catch (IOException | RuntimeException e) {
				failed++;
				report.add(String.join(",", csv(relative), "", "town", "FAILED", "", "", "", "", "", csv(String.valueOf(e))));
			}
		}
		Path reports = BuildingExporter.root().resolve("reports");
		Files.createDirectories(reports);
		Path csv = reports.resolve("convert-" + namespace + ".csv");
		Files.writeString(csv, String.join("\n", report) + "\n", StandardCharsets.UTF_8);
		Files.writeString(reports.resolve("convert-" + namespace + "-waiting.txt"),
				waiting.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).map(e -> e.getValue() + "\t" + e.getKey())
						.collect(Collectors.joining("\n", "Ancient Warfare content the port does not have yet, by number of uses\n", "\n")), StandardCharsets.UTF_8);
		AncientWarfareCore.LOG.info("Converted {} templates and {} trade lists", converted, lists);
		return new Summary(converted, failed, withNotes, BuildingExporter.root().getFileName() + "/reports/" + csv.getFileName());
	}

	private static String csv(String text) {
		return text.matches("[^,\"\n]*") ? text : "\"" + text.replace("\"", "\"\"").replace("\n", " ") + "\"";
	}
}
