package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.item.ItemData;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.trade.TradeLists;
import net.shadowmage.ancientwarfare.structure.encounter.EncounterMobs;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.snbt;

/** Who and what stands in for the mods of 1.12.2, alone and with today's mods: docs/plans/M6b.md. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class StandInGameTests {
	private static final String EMPTY = "gametest/wide";

	private static boolean has(String mod) {
		return ModList.get().isLoaded(mod);
	}

	private static String creature(String id) {
		return Replacements.resolve(ReplacementType.ENTITY, ResourceLocation.parse(id), ReplacementContext.NONE).id().toString();
	}

	private static String item(String id, String components) {
		return Replacements.resolve(ReplacementType.ITEM, ResourceLocation.parse(id), ItemData.settings(snbt(components)), ReplacementContext.NONE, null).id().toString();
	}

	private static List<Mob> come(GameTestHelper h, String id, BlockPos at) {
		check(Boolean.TRUE.equals(EncounterMobs.trap(h.getLevel(), ResourceLocation.parse(id), new CompoundTag(), h.absolutePos(at))), "nobody comes for " + id);
		return h.getLevel().getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(h.absolutePos(at)).inflate(1.5D));
	}

	/** Vampires of the mod where it is, the faction of vampires where not, whatever building they stand in. */
	@GameTest(template = EMPTY, batch = "stand_in")
	public static void vampiresStayVampires(GameTestHelper h) {
		List<Mob> came = come(h, "vampirism:vampire", new BlockPos(3, 1, 3));
		came.addAll(come(h, "dungeonmobs:dmvampire", new BlockPos(8, 1, 8)));
		check(came.size() == 2 && came.stream().allMatch(m -> has("vampirism") ? BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getNamespace().equals("vampirism")
				: m instanceof FactionNpc n && n.faction().equals("vampire")), "instead of vampires: " + came);
		check(came.stream().allMatch(m -> m.getMaxHealth() >= 15.0F), "vampires with the health of a fly: " + came.stream().map(LivingEntity::getMaxHealth).toList());
		came.forEach(Mob::discard);
		h.succeed();
	}

	/** Somebody ordinary never becomes an elite, with any mixture of mods. */
	@GameTest(template = EMPTY)
	public static void ordinaryEnemiesStayOrdinary(GameTestHelper h) {
		List<String> strong = new ArrayList<>();
		for (String id : List.of("primitivemobs:haunted_tool", "primitivemobs:skeleton_warrior", "primitivemobs:bewitched_tome", "mocreatures:rat", "mocreatures:wraith", "mod_lavacow:scarecrow",
				"mocreatures:silverskeleton", "dungeonmobs:dmghoul", "mod_lavacow:unburied", "iceandfire:dread_thrall", "eerieentities:cursed_armor", "twilightforest:skeleton_druid", "mocreatures:werewolf")) {
			for (int i = 0; i < 30; i++) { // where the choice is by weight, each place has its own
				Replacements.Resolution r = Replacements.resolve(ReplacementType.ENTITY, ResourceLocation.parse(id), Map.of(), ReplacementContext.NONE, new BlockPos(i * 7, i, i * 13));
				EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(r.id());
				if (!(type.create(h.getLevel()) instanceof LivingEntity living) || living.getMaxHealth() > 40.0F) {
					strong.add(id + " as " + r.id());
				}
			}
		}
		check(strong.isEmpty(), "not ordinary: " + new HashSet<>(strong));
		check(creature("iceandfire:if_troll").equals(has("iceandfire") ? "iceandfire:troll" : "minecraft:ravager") && creature("mocreatures:fireogre").equals(has("iceandfire") ? "iceandfire:troll" : "minecraft:ravager"), "trolls: " + creature("iceandfire:if_troll"));
		h.succeed();
	}

	/** A bottle is the bottle of what was in it, in a trade, in a chest and in loot. */
	@GameTest(template = EMPTY)
	public static void bottlesHoldWhatTheyHeld(GameTestHelper h) {
		boolean rustic = has("rustic");
		for (String[] kind : new String[][] {{"ale", "ale"}, {"wildberrywine", "wildberry_wine"}, {"oliveoil", "olive_oil"}, {"ironwine", "iron_wine"}}) {
			String asText = "{\"minecraft:custom_data\":\"{Fluid:{Amount:1000,FluidName:\\\"" + kind[0] + "\\\",Tag:{Quality:0.5f}}}\"}";
			String asData = "{\"minecraft:custom_data\":{Fluid:{Amount:1000,FluidName:\"" + kind[0] + "\"}}}";
			String wanted = rustic ? "rustic:fluid_bottle_" + kind[1] : kind[0].equals("oliveoil") ? "minecraft:honey_bottle" : "minecraft:beetroot_soup";
			check(item("rustic:fluid_bottle", asText).equals(wanted) && item("rustic:fluid_bottle", asData).equals(wanted), kind[0] + " is " + item("rustic:fluid_bottle", asText) + " and " + item("rustic:fluid_bottle", asData));
		}
		check(item("rustic:fluid_bottle", "{}").equals("minecraft:beetroot_soup") && item("rustic:log", "{}").equals(rustic ? "rustic:log_olive" : "minecraft:oak_log"), "without data, and logs that are apples");
		Set<String> loot = new HashSet<>();
		LootParams at = new LootParams.Builder(h.getLevel()).withParameter(LootContextParams.ORIGIN, h.absoluteVec(net.minecraft.world.phys.Vec3.ZERO)).create(LootContextParamSets.CHEST);
		for (int i = 0; i < 40; i++) {
			for (ItemStack stack : h.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse("ancientwarfare:chests/compat/rustic/rustic_shop_wine"))).getRandomItems(at)) {
				loot.add(BuiltInRegistries.ITEM.getKey(stack.getItem()) + (stack.getComponentsPatch().isEmpty() ? "" : " with data"));
			}
		}
		check(loot.contains(rustic ? "rustic:fluid_bottle_iron_wine" : "minecraft:beetroot_soup") && !loot.contains("minecraft:potion"), "the wine shop has " + loot);
		h.succeed();
	}

	/** How many offers of the original can be used. The rest waits for the siege engines. */
	@GameTest(template = EMPTY)
	public static void offersAreOpen(GameTestHelper h) {
		Set<String> closed = new HashSet<>();
		int open = 0;
		for (TradeLists.TradeList list : TradeLists.all().values()) {
			for (var offer : list.create(h.getLevel().registryAccess()).list()) {
				if (offer.usable()) {
					open++;
				} else {
					for (String id : offer.save(h.getLevel().registryAccess()).toString().split("id:\"")) {
						String name = id.split("\"")[0];
						ResourceLocation key = ResourceLocation.tryParse(name);
						if (key != null && name.contains(":") && !BuiltInRegistries.ITEM.containsKey(key) && Replacements.resolve(ReplacementType.ITEM, key, ReplacementContext.NONE).empty()) {
							closed.add(name);
						}
					}
				}
			}
		}
		AncientWarfareCore.LOG.info("{} offers are open; closed for want of {}", open, closed);
		check(closed.stream().allMatch(c -> c.startsWith("ancientwarfare") || c.startsWith("openglider:")), "closed for want of " + closed);
		h.succeed();
	}
}
