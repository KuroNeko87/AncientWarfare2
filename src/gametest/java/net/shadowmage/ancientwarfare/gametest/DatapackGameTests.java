package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.shadowmage.ancientwarfare.vehicle.AncientWarfareVehicle;
import net.shadowmage.ancientwarfare.vehicle.data.VehicleData;
import net.shadowmage.ancientwarfare.vehicle.data.Vehicles;
import net.shadowmage.ancientwarfare.vehicle.entity.Vehicle;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.automation.farm.Farming;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.core.research.ResearchGoals;
import net.shadowmage.ancientwarfare.npc.faction.Dialogue;
import net.shadowmage.ancientwarfare.npc.faction.Factions;
import net.shadowmage.ancientwarfare.npc.trade.TradeLists;
import net.shadowmage.ancientwarfare.structure.building.Buildings;
import net.shadowmage.ancientwarfare.structure.encounter.Encounters;
import net.shadowmage.ancientwarfare.structure.loot.LootPlans;
import net.shadowmage.ancientwarfare.structure.town.TownTypes;
import net.shadowmage.ancientwarfare.structure.worldgen.BiomeBlocks;
import net.shadowmage.ancientwarfare.structure.worldgen.TerritoryTypes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;

/** The example datapack that adds, changes and takes away one entry of every kind, switched on and off again in a running world. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class DatapackGameTests {
	private static final String PACK = "aw_changes";

	private DatapackGameTests() {}

	private static ResourceLocation aw(String path) {
		return ResourceLocation.fromNamespaceAndPath("ancientwarfare", path);
	}

	private static ResourceLocation npc(String path) {
		return ResourceLocation.fromNamespaceAndPath("ancientwarfarenpc", path);
	}

	private static ResourceLocation mine(String path) {
		return ResourceLocation.fromNamespaceAndPath(PACK, path);
	}

	/** In a finished server the tests are a mod of their own. */
	private static Path inJar() {
		for (String mod : List.of("awtests", "ancientwarfare")) {
			if (ModList.get().isLoaded(mod)) {
				Path path = ModList.get().getModFileById(mod).getFile().findResource("example_packs", PACK);
				if (Files.isDirectory(path)) {
					return path;
				}
			}
		}
		throw new IllegalStateException("the example is not with the tests");
	}

	private static CompletableFuture<Void> use(MinecraftServer server, boolean on) throws IOException {
		Path to = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve(PACK);
		if (on && !Files.exists(to)) {
			Path from = inJar();
			try (var files = Files.walk(from)) {
				for (Path f : (Iterable<Path>) files::iterator) {
					Path target = to.resolve(from.relativize(f).toString());
					if (Files.isDirectory(f)) {
						Files.createDirectories(target);
					} else {
						Files.copy(f, target);
					}
				}
			}
		}
		server.getPackRepository().reload();
		Collection<String> packs = new ArrayList<>(server.getPackRepository().getSelectedIds());
		packs.remove("file/" + PACK);
		if (on) {
			check(server.getPackRepository().getAvailableIds().contains("file/" + PACK), "the pack is not seen");
			packs.add("file/" + PACK);
		}
		return server.reloadResources(packs);
	}

	private static String lines(String faction) {
		StringBuilder all = new StringBuilder();
		for (int i = 0; i < 60; i++) {
			var line = Dialogue.line(faction, false, new UUID(0L, 0L), i);
			all.append(line == null ? "" : line.getString()).append('|');
		}
		return all.toString();
	}

	/** Everything the example touches, in words. */
	private static Map<String, String> state(MinecraftServer server) {
		Map<String, String> all = new TreeMap<>();
		var recipes = server.getRecipeManager();
		all.put("research", ResearchGoals.all().size() + " " + ResearchGoals.all().get(aw("invention")) + ResearchGoals.all().containsKey(aw("rocketry")) + ResearchGoals.all().containsKey(mine("beekeeping")) + ResearchGoals.all().containsKey(mine("rotation")));
		all.put("recipes", recipes.byKey(aw("core/iron_hammer")).isPresent() + " " + recipes.byKey(mine("candles")).isPresent() + recipes.byKey(mine("shafts")).isPresent() + recipes.byKey(aw("core/wooden_hammer")).get().value().getIngredients().size());
		all.put("trades", TradeLists.all().size() + " " + TradeLists.all().get(npc("simple_grocer")).offers().size() + TradeLists.all().containsKey(npc("nautical_ned")) + TradeLists.all().containsKey(mine("beekeeper")) + TradeLists.all().containsKey(mine("mechanic")));
		all.put("dialogue", lines("empire").contains("Have you seen my bees?") + lines("gnome"));
		all.put("farming", (Farming.crop(Blocks.SUGAR_CANE.defaultBlockState()) + " " + Farming.crop(Blocks.NETHER_WART.defaultBlockState()) + Farming.crop(Blocks.LILY_OF_THE_VALLEY.defaultBlockState())));
		all.put("replacements", Replacements.all().size() + " " + Replacements.resolve(ReplacementType.BLOCK, ResourceLocation.parse("ebwizardry:crystal_flower"), ReplacementContext.NONE).id());
		all.put("encounters", Encounters.all().containsKey(mine("patrol")) + " " + Encounters.all().containsKey(mine("drake")));
		all.put("loot", LootPlans.all().containsKey(mine("hive")) + " " + LootPlans.all().containsKey(mine("magic")));
		var biomes = server.registryAccess().registryOrThrow(Registries.BIOME);
		for (var biome : List.of(Biomes.JUNGLE, Biomes.SAVANNA, Biomes.TAIGA)) {
			Map<ResourceLocation, ResourceLocation> blocks = new HashMap<>();
			BiomeBlocks.addTo(blocks, biomes.getHolderOrThrow(biome));
			all.put("blocks of " + biome.location().getPath(), blocks.size() + " " + blocks.get(ResourceLocation.parse("minecraft:oak_log")));
		}
		all.put("territories", TerritoryTypes.get("brigand") + " " + TerritoryTypes.get("malice") + TerritoryTypes.get("meadow"));
		all.put("factions", Factions.all().size() + " " + Factions.all().containsKey("beekeepers") + Factions.all().containsKey("klown") + Factions.get("hobbit").startStanding());
		ResourceLocation meeting = aw("town_unique_norska/norska_town_gen_thing_meeting_place");
		all.put("buildings", Buildings.find(server, meeting).map(b -> b.title()).orElse("none") + " " + Buildings.find(server, mine("igloo")).isPresent() + Buildings.find(server, aw("mod_rats_lairs/empire_plague_infested_village")).isPresent());
		all.put("vehicles", Vehicles.KINDS.all().size() + " " + Vehicles.KINDS.all().containsKey(mine("race_cart")) + Vehicles.KINDS.all().containsKey(AncientWarfareVehicle.id("hwacha")) + Vehicles.KINDS.all().containsKey(mine("drill")));
		all.put("materials", Vehicles.MATERIALS.all().size() + "");
		all.put("ammunition", Vehicles.AMMUNITION.all().size() + " " + Vehicles.AMMUNITION.get(AncientWarfareVehicle.id("ammo_ballista_bolt_iron")).damage() + (Vehicles.AMMUNITION.get(AncientWarfareVehicle.id("ammo_arrow")) == null));
		all.put("upgrades", Vehicles.UPGRADES.all().size() + " " + (Vehicles.UPGRADES.get(AncientWarfareVehicle.id("armor_stone")) == null));
		Vehicle catapult = Vehicle.create(server.overworld(), new VehicleData(AncientWarfareVehicle.id("catapult_stand"), 0, java.util.Optional.empty()));
		all.put("what catapults take", catapult.bay(Vehicles.Bay.AMMUNITION).isItemValid(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FIRE_CHARGE)) + "");
		all.put("towns", TownTypes.usable().size() + " " + TownTypes.all().containsKey(mine("igloos")));
		return all;
	}

	@GameTest(template = "gametest/empty", batch = "datapack", timeoutTicks = 1200)
	public static void oneOfEverythingCanBeChanged(GameTestHelper h) throws Exception {
		MinecraftServer server = h.getLevel().getServer();
		Map<String, String> before = state(server);
		CompletableFuture<Void> on = use(server, true);
		List<CompletableFuture<Void>> off = new ArrayList<>();
		h.succeedWhen(() -> {
			check(on.isDone(), "still loading");
			if (off.isEmpty()) {
				Map<String, String> now = state(server);
				System.out.println("AW PACK before " + before + "\nAW PACK with   " + now);
				List<String> same = before.keySet().stream().filter(k -> before.get(k).equals(now.get(k))).toList();
				try {
					off.add(use(server, false)); // first of all, whatever comes of the rest
				}
				catch (IOException e) {
					throw new IllegalStateException(e);
				}
				wrong = same.isEmpty() ? "" : "not changed: " + same;
			}
			check(off.get(0).isDone(), "still loading");
			if (!wrong.isEmpty()) {
				h.fail(wrong, BlockPos.ZERO);
			}
			Map<String, String> after = state(server);
			check(after.equals(before), "the defaults are not back: " + after);
		});
	}

	private static String wrong = "";
}
