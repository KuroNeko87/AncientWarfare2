package net.shadowmage.ancientwarfare.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.AncientWarfareCore;
import net.shadowmage.ancientwarfare.core.access.Integration;
import net.shadowmage.ancientwarfare.core.replace.ReplacementContext;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import net.shadowmage.ancientwarfare.core.replace.Replacements;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.structure.encounter.SpellCasting;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;

/** Spells of Spell Engine. Without that mod these pass at once and say so in the log. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class SpellGameTests {
	private static final String EMPTY = "gametest/wide";

	private static boolean missing(GameTestHelper h, String mod) {
		if (net.neoforged.fml.ModList.get().isLoaded(mod)) {
			return false;
		}
		AncientWarfareCore.LOG.info("Not run without {}: {}", mod, h.testInfo.getTestName());
		h.succeed();
		return true;
	}

	private static Mob golem(GameTestHelper h, BlockPos at) {
		Mob mob = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, at);
		mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0D);
		mob.setHealth(1000.0F);
		return mob;
	}

	private static FactionNpc caster(GameTestHelper h, String spell, BlockPos at) {
		FactionNpc npc = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get(), at);
		npc.join("empire");
		npc.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0D);
		CompoundTag s = new CompoundTag();
		s.putString("id", spell);
		s.putInt("level", 3);
		s.putInt("cooldown", 40);
		ListTag list = new ListTag();
		list.add(s);
		SpellCasting.equip(npc, list);
		return npc;
	}

	/** One flies, one spreads around the caster as long as he keeps it up. A comrade who stands in it is not hurt. */
	@GameTest(template = EMPTY, batch = "spell_engine", timeoutTicks = 300)
	public static void casterUsesSpellEngine(GameTestHelper h) {
		if (missing(h, "spell_engine")) {
			return;
		}
		FactionNpc far = caster(h, "awtest:spark", new BlockPos(1, 1, 2));
		Mob one = golem(h, new BlockPos(13, 1, 2));
		FactionNpc near = caster(h, "awtest:ring", new BlockPos(3, 1, 11));
		Mob two = golem(h, new BlockPos(7, 1, 11));
		Mob bystander = golem(h, new BlockPos(3, 1, 8));
		FactionNpc comrade = caster(h, "awtest:none", new BlockPos(3, 1, 13));
		comrade.setNoAi(true);
		h.onEachTick(() -> {
			far.setTarget(one);
			near.setTarget(two);
		});
		h.succeedWhen(() -> {
			check(Integration.SPELL_ENGINE.failure() == null, "failed: " + Integration.SPELL_ENGINE.failure());
			check(one.getHealth() < one.getMaxHealth(), "the spark did not hit");
			check(two.getHealth() < two.getMaxHealth() - 7.0F, "the ring did not hit twice: " + two.getHealth());
			check(comrade.getHealth() == comrade.getMaxHealth(), "a comrade was hurt by " + comrade.getLastDamageSource());
			check(bystander.getHealth() == bystander.getMaxHealth(), "a bystander was hurt");
			List.of(far, near, one, two, comrade, bystander).forEach(Entity::discard);
		});
	}

	/** Whatever spells there are, none may break the caster. */
	@GameTest(template = EMPTY, batch = "all_spells", timeoutTicks = 200)
	public static void everySpellCanBeCast(GameTestHelper h) {
		if (missing(h, "spell_engine")) {
			return;
		}
		FactionNpc npc = caster(h, "awtest:none", new BlockPos(3, 1, 7));
		npc.setNoAi(true);
		Mob target = golem(h, new BlockPos(9, 1, 7));
		Registry<?> all = h.getLevel().registryAccess().registryOrThrow(ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("spell")));
		List<String> broken = new ArrayList<>();
		int cast = 0;
		for (ResourceLocation id : all.keySet()) {
			SpellCasting.Provider p = SpellCasting.provider(id);
			if (p == null) {
				continue;
			}
			Object state = p.start(npc, target, id, 3);
			if (state != null) {
				cast++;
				for (int left = p.castTime(id, 3); left >= 0; left--) {
					if (!p.tick(npc, target, id, 3, left, state)) {
						broken.add(id.toString());
						break;
					}
				}
				p.finish(npc, id, 3, state, false);
			}
		}
		check(broken.isEmpty() && Integration.SPELL_ENGINE.failure() == null, "broken: " + broken);
		check(cast >= 3, "only " + cast + " of " + all.size());
		AncientWarfareCore.LOG.info("{} of {} spells of Spell Engine were cast", cast, all.size());
		if (net.neoforged.fml.ModList.get().isLoaded("wizards") && !Integration.IRONS_SPELLS.active()) {
			var r = Replacements.resolve(ReplacementType.SPELL, ResourceLocation.parse("ebwizardry:firebolt"), ReplacementContext.NONE);
			check(!r.empty() && r.id().toString().equals("wizards:fire_scorch"), "an old spell becomes " + r);
		}
		h.runAfterDelay(100, () -> {
			h.getLevel().getEntities((Entity) null, new net.minecraft.world.phys.AABB(npc.blockPosition()).inflate(40.0D), e -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().matches("spell_engine|wizards")).forEach(Entity::discard);
			npc.discard();
			target.discard();
			h.succeed();
		});
	}
}
