package net.shadowmage.ancientwarfare.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.structure.building.BuildingDefinition;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.building.TemplateBuilder;
import net.shadowmage.ancientwarfare.structure.library.CompactStructure;
import net.shadowmage.ancientwarfare.structure.library.Libraries;
import net.shadowmage.ancientwarfare.structure.library.LibraryConfig;
import net.shadowmage.ancientwarfare.structure.worldgen.Catalog;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;

/** The buildings that come with the mod, and what one may switch off. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class LibraryGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final ResourceLocation FORTRESS = ResourceLocation.parse("ancientwarfare:awnation_elf/elf_noldor_fortress");

	/** What a file says comes back, whole and in pieces, and damaged files are refused. */
	@GameTest(template = EMPTY)
	public static void compactFilesSayTheSame(GameTestHelper h) throws IOException {
		Vec3i size = new Vec3i(50, 7, 97);
		TemplateBuilder b = new TemplateBuilder(size);
		List<Block> blocks = List.of(Blocks.STONE, Blocks.AIR, Blocks.OAK_PLANKS, Blocks.CHEST);
		for (int i = 0; i < 50 * 7 * 97; i++) {
			int kind = i * 31 / 17 % 6; // 4 and 5: nothing is said about this place
			if (kind < 4) {
				CompoundTag nbt = new CompoundTag();
				nbt.putInt("n", i % 5);
				b.block(new BlockPos(i % 50, i / 50 / 97, i / 50 % 97), NbtUtils.writeBlockState(blocks.get(kind).defaultBlockState()), kind == 3 ? nbt : null);
			}
		}
		CompoundTag pig = new CompoundTag();
		pig.putString("id", "minecraft:pig");
		b.entity(49.5, 1, 96.25, pig);
		b.entity(-0.1, 2.5, 47.99, pig); // a painting hangs outside
		CompoundTag whole = b.build();
		CompactStructure.Writer writer = new CompactStructure.Writer(size);
		for (Map.Entry<String, CompoundTag> e : TemplateBuilder.split(whole, 48).entrySet()) {
			String[] at = e.getKey().split("_");
			writer.add(e.getValue(), new BlockPos(Integer.parseInt(at[0]) * 48, Integer.parseInt(at[1]) * 48, Integer.parseInt(at[2]) * 48));
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		writer.write(out);
		CompactStructure read = CompactStructure.read(new ByteArrayInputStream(out.toByteArray()));
		check(places(read.whole()).equals(places(whole)), "blocks");
		check(read.whole().getList("entities", 10).stream().collect(Collectors.toSet()).equals(whole.getList("entities", 10).stream().collect(Collectors.toSet())), "creatures");
		TemplateBuilder.split(whole, 48).forEach((name, piece) -> {
			String[] at = name.split("_");
			CompoundTag same = read.piece(new BlockPos(Integer.parseInt(at[0]) * 48, 0, Integer.parseInt(at[2]) * 48), Buildings.size(piece), 48);
			check(places(same).equals(places(piece)) && same.getList("entities", 10).equals(piece.getList("entities", 10)), "piece " + name);
		});
		for (int cut : new int[] {3, 40, out.size() / 2, out.size() - 1}) {
			try {
				CompactStructure.read(new ByteArrayInputStream(out.toByteArray(), 0, cut));
				check(false, "half a file was read");
			}
			catch (IOException expected) {
				// as it should be
			}
		}
		h.succeed();
	}

	private static Map<BlockPos, List<Object>> places(CompoundTag raw) {
		Map<BlockPos, List<Object>> out = new HashMap<>();
		raw.getList("blocks", 10).forEach(t -> {
			CompoundTag b = (CompoundTag) t;
			out.put(TemplateBuilder.pos(b), List.of(raw.getList("palette", 10).getCompound(b.getInt("state")), b.getCompound("nbt")));
		});
		return out;
	}

	@GameTest(template = EMPTY)
	public static void theOldBuildingsAreThere(GameTestHelper h) throws IOException {
		MinecraftServer server = h.getLevel().getServer();
		int listed = LibraryConfig.BUILT_IN.values().stream().flatMap(m -> m.values().stream()).mapToInt(i -> i).sum();
		long there = Buildings.all().keySet().stream().filter(id -> Libraries.packs().containsKey(id.withPath(id.getPath().split("/")[0])) && id.getNamespace().equals("ancientwarfare")).count();
		check(listed == 1471 && there == 1471, listed + " listed, " + there + " there");
		check(LibraryConfig.BUILT_IN.keySet().equals(Set.of("nations", "powers", "tribes", "wonders", "mod_lairs", "monsters", "ocean", "ruins", "survival", "towns")), "categories " + LibraryConfig.BUILT_IN.keySet());
		BuildingDefinition fortress = Buildings.find(server, FORTRESS).orElseThrow();
		check(fortress.category().equals("nations") && Buildings.fullSize(server, fortress).equals(new Vec3i(114, 94, 116)), "size");
		check(Buildings.pieceCount(fortress) == 3 * 2 * 3 && !Buildings.piece(server, fortress, 4).raw().getList("blocks", 10).isEmpty(), "pieces");
		long began = System.nanoTime();
		long slowest = 0;
		for (BuildingDefinition b : Buildings.all().values()) {
			if (b.id().getNamespace().equals("ancientwarfare")) {
				long at = System.nanoTime();
				CompactStructure blocks = Libraries.structure(server.getResourceManager(), b.id());
				check(blocks != null && blocks.size().equals(b.tiles().size()), "blocks of " + b.id());
				slowest = Math.max(slowest, System.nanoTime() - at);
			}
		}
		AncientWarfareCore.LOG.info("All buildings read in {} ms, the slowest in {} ms", (System.nanoTime() - began) / 1_000_000, slowest / 1_000_000);
		check(Catalog.get().territories().get("elf").stream().anyMatch(c -> c.id().equals(FORTRESS) && c.weight() == 4000), "it does not come into the world");
		h.succeed();
	}

	/** Writes down which files are opened, and adds the pack awlib:mill/odd that somebody else has made. */
	private static ResourceManager watched(ResourceManager real, Set<String> opened) {
		ResourceLocation other = ResourceLocation.parse("awlib:aw_library/ruins/mill.json");
		return (ResourceManager) Proxy.newProxyInstance(LibraryGameTests.class.getClassLoader(), new Class<?>[] {ResourceManager.class}, (proxy, method, args) -> {
			try {
				Object out = method.invoke(real, args);
				if (method.getName().equals("listResources")) {
					Map<ResourceLocation, Resource> all = new HashMap<>();
					((Map<?, ?>) out).forEach((id, r) -> all.put((ResourceLocation) id, new Resource(((Resource) r).source(), () -> {
						opened.add(id.toString());
						return ((Resource) r).open();
					})));
					Resource any = all.values().iterator().next();
					all.put(other, new Resource(any.source(), () -> {
						opened.add(other.toString());
						return new ByteArrayInputStream("{\"buildings\": {\"odd\": {\"title\": \"Odd\"}, \"even\": {}}}".getBytes(StandardCharsets.UTF_8));
					}));
					return all;
				}
				return out;
			}
			catch (InvocationTargetException e) {
				throw e.getCause();
			}
		});
	}

	private static Set<String> load(MinecraftServer server, Set<String> opened, Map<ResourceLocation, JsonElement> own) {
		opened.clear();
		Libraries.load(watched(server.getResourceManager(), opened), own);
		return own.keySet().stream().map(ResourceLocation::toString).collect(Collectors.toSet());
	}

	private static long count(Set<String> ids, Predicate<String> which) {
		return ids.stream().filter(which).count();
	}

	@SuppressWarnings("unchecked")
	private static <T> ModConfigSpec.ConfigValue<T> setting(String... path) {
		return (ModConfigSpec.ConfigValue<T>) LibraryConfig.SPEC.getValues().get(List.of(path));
	}

	/** What is switched off is not opened; what stands or is being built still finds its building. */
	@GameTest(template = EMPTY, batch = "library")
	public static void packsCanBeSwitchedOff(GameTestHelper h) throws IOException {
		MinecraftServer server = h.getLevel().getServer();
		Set<String> opened = new HashSet<>();
		ModConfigSpec.ConfigValue<Boolean> towns = setting("library", "categories", "towns");
		ModConfigSpec.ConfigValue<Boolean> elf = setting("library", "packs", "nations", "awnation_elf");
		try {
			Set<String> all = load(server, opened, new HashMap<>());
			check(all.size() == 1473 && opened.size() == 97, all.size() + " in " + opened.size() + " files");

			Settings.set(towns, false);
			Settings.set(elf, false);
			Settings.set(LibraryConfig.EXCLUDED, List.of("ancientwarfare:awwonders/*", "*:mill/odd"));
			Set<String> some = load(server, opened, new HashMap<>());
			check(some.size() == 1471 - 454 - 1 - 2 + 1 && some.contains("awlib:mill/even"), some.size() + " are left");
			check(count(opened, f -> f.contains("/towns/") || f.contains("awnation_elf")) == 0 && opened.size() == 97 - 27 - 1, "opened " + opened.size());
			check(!Libraries.packs().get(ResourceLocation.parse("ancientwarfare:awnation_elf")).on(), "said to be on");
			check(Libraries.find(server.getResourceManager(), FORTRESS).orElseThrow().title().equals("ElfNoldorFortress"), "what is being built has lost its description");
			check(Libraries.structure(server.getResourceManager(), FORTRESS).size().getX() == 114, "what is being built has lost its blocks");

			Settings.set(LibraryConfig.OWN, false);
			check(load(server, opened, new HashMap<>()).equals(Set.of("awlib:mill/even")) && opened.size() == 1, "all of ours off, opened " + opened);
			Settings.set(LibraryConfig.OTHERS_OFF, List.of("awlib:mill"));
			check(load(server, opened, new HashMap<>()).isEmpty() && opened.isEmpty(), "theirs off, opened " + opened);

			Settings.set(LibraryConfig.OWN, true);
			Settings.set(elf, true);
			Map<ResourceLocation, JsonElement> own = new HashMap<>(Map.of(FORTRESS, JsonParser.parseString("{\"title\": \"Mine\"}")));
			load(server, opened, own);
			check(own.get(FORTRESS).toString().contains("Mine"), "a datapack does not come first");
		}
		finally {
			Settings.set(towns, true);
			Settings.set(elf, true);
			Settings.set(LibraryConfig.OWN, true);
			Settings.set(LibraryConfig.EXCLUDED, List.of());
			Settings.set(LibraryConfig.OTHERS_OFF, List.of());
			Libraries.load(server.getResourceManager(), new HashMap<>());
		}
		h.succeed();
	}

	private static Optional<Catalog.Candidate> candidate() {
		return Catalog.get().territories().getOrDefault("elf", List.of()).stream().filter(c -> c.id().equals(FORTRESS)).findFirst();
	}

	@GameTest(template = EMPTY, batch = "library")
	public static void frequenciesCount(GameTestHelper h) {
		ModConfigSpec.ConfigValue<Double> nations = setting("frequency", "categories", "nations");
		ModConfigSpec.ConfigValue<Double> elf = setting("frequency", "packs", "nations", "awnation_elf");
		try {
			Settings.set(nations, 0.5D);
			Settings.set(elf, 3.0D);
			Settings.set(LibraryConfig.OTHER_FREQUENCIES, List.of("*:awnation_elf/elf_*=2", "awlib:mill = 9"));
			Settings.set(LibraryConfig.TERRITORY_FREQUENCIES, List.of("elf=0.25"));
			Catalog.clear();
			check(candidate().orElseThrow().weight() == 40 * 3 * 100, "weight " + candidate().get().weight());
			check(LibraryConfig.territory("elf") == 0.25D && LibraryConfig.territory("empire") == 1.0D, "territories");
			Settings.set(elf, 0.0D);
			Catalog.clear();
			check(candidate().isEmpty(), "0 is not never");
		}
		finally {
			Settings.set(nations, 1.0D);
			Settings.set(elf, 1.0D);
			Settings.set(LibraryConfig.OTHER_FREQUENCIES, List.of());
			Settings.set(LibraryConfig.TERRITORY_FREQUENCIES, List.of());
			Catalog.clear();
		}
		h.succeed();
	}
}
