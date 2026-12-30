package net.shadowmage.ancientwarfare.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.bettercombat.logic.WeaponRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.combat.MeleeAction;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.item.LongWeaponItem;

import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** Weapons and blows. The same tests run with and without Better Combat and expect what fits. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class CombatGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final boolean BETTER_COMBAT = ModList.get().isLoaded("bettercombat");

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new net.minecraft.gametest.framework.GameTestAssertException(message);
		}
	}

	private static ItemStack item(String id) {
		return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
	}

	private static FactionNpc soldier(GameTestHelper h, BlockPos at, String weapon, String other) {
		FactionNpc npc = AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get().create(h.getLevel());
		BlockPos p = h.absolutePos(at);
		npc.moveTo(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, 0.0F, 0.0F);
		npc.setCustomEquipment();
		npc.join("empire");
		npc.setItemSlot(EquipmentSlot.MAINHAND, item(weapon));
		npc.setItemSlot(EquipmentSlot.OFFHAND, item(other));
		h.getLevel().addFreshEntity(npc);
		return npc;
	}

	/** Not loaded without the mod. */
	private static class Registry {
		private static boolean twoHanded(ItemStack stack) {
			var attributes = WeaponRegistry.getAttributes(stack);
			check(attributes != null && attributes.attacks() != null && attributes.attacks().length > 0, "Better Combat does not know " + stack);
			return attributes.isTwoHanded();
		}
	}

	@GameTest(template = EMPTY)
	public static void everyWeaponTellsBetterCombatHowItIsSwung(GameTestHelper h) throws Exception {
		int found = 0;
		for (var weapon : AncientWarfareNpc.items().filter(LongWeaponItem.class::isInstance).toList()) {
			ResourceLocation id = BuiltInRegistries.ITEM.getKey(weapon);
			var file = h.getLevel().getServer().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "weapon_attributes/" + id.getPath() + ".json"));
			check(file.isPresent(), "no entry for " + id);
			try (var in = new InputStreamReader(file.get().open())) {
				JsonObject json = JsonParser.parseReader(in).getAsJsonObject();
				JsonObject said = json.getAsJsonObject("attributes");
				check(!said.has("attack_range") && said.get("range_bonus").getAsDouble() == 0.0D, id + " has another reach with Better Combat");
				double[] reach = {3.0D};
				new ItemStack(weapon).forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (a, m) -> reach[0] += a.is(Attributes.ENTITY_INTERACTION_RANGE) ? m.amount() : 0.0D);
				check(Math.abs(reach[0] - ((LongWeaponItem) weapon).reach()) < 1.0E-6D, id + " reaches " + reach[0]);
			}
			if (BETTER_COMBAT) {
				boolean twoHanded = Registry.twoHanded(new ItemStack(weapon));
				check(!twoHanded || !id.getPath().matches(".*(spear|lance|cleaver|macuahuitl)"), id + " cannot be used with a shield");
			}
			found++;
		}
		check(found == 28, "weapons: " + found);
		h.succeed();
	}

	private static Mob dummy(GameTestHelper h, EntityType<? extends Mob> type, double x, double z) {
		Mob mob = h.spawnWithNoFreeWill(type, new BlockPos(0, 1, 0));
		mob.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(x, 1.0D, z)));
		mob.setNoAi(true);
		mob.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		return mob;
	}

	/** One whole blow in a moment. */
	private static MeleeAction.Report blow(FactionNpc npc, Mob target) {
		int before = npc.melee().blows;
		for (int i = 0; i < 100 && npc.melee().blows == before; i++) {
			npc.melee().tick(target, npc.melee().inReach(target));
		}
		check(npc.melee().blows == before + 1, npc.getMainHandItem() + " does not reach " + target);
		MeleeAction.Report old = npc.melee().last;
		for (int i = 0; i < 60 && npc.melee().last == old && BETTER_COMBAT; i++) {
			npc.melee().tick(target, npc.melee().inReach(target));
		}
		return npc.melee().last;
	}

	@GameTest(template = EMPTY)
	public static void weaponsAreSwungAsBetterCombatSays(GameTestHelper h) {
		String[][] arms = {{"ancientwarfarenpc:iron_spear", "ancientwarfarenpc:iron_shield"}, {"minecraft:iron_sword", "minecraft:iron_sword"}, {"ancientwarfarenpc:sickle", "ancientwarfarenpc:sickle"}, {"ancientwarfarenpc:giant_club", "minecraft:air"}};
		for (String[] pair : arms) {
			FactionNpc npc = soldier(h, new BlockPos(3, 1, 3), pair[0], pair[1]);
			npc.setNoAi(true);
			Mob target = dummy(h, EntityType.IRON_GOLEM, 3.5D, 5.0D);
			boolean dual = pair[0].equals(pair[1]);
			for (int i = 0; i < 6; i++) {
				MeleeAction.Report report = blow(npc, target);
				check(report.hit().contains(target), pair[0] + " misses");
				check(BETTER_COMBAT ? report.animation() != null && report.windup() > 0 && report.windup() < report.interval() : report.animation() == null && report.windup() == 0, pair[0] + ": " + report);
				check(report.offHand() == (BETTER_COMBAT && dual && i % 2 == 1), pair[0] + " with the wrong hand, blow " + i);
				check(npc.getMainHandItem().is(item(pair[0]).getItem()) && npc.getOffhandItem().is(item(pair[1]).getItem()), "the hands got mixed up");
			}
			npc.discard();
			target.discard();
		}
		h.succeed();
	}

	/** With Better Combat a wide swing hits every enemy in it. It never hits comrades or those who are no enemies. */
	@GameTest(template = EMPTY)
	public static void wideSwingsHitEnemiesOnly(GameTestHelper h) {
		FactionNpc npc = soldier(h, new BlockPos(3, 1, 3), "minecraft:iron_sword", "minecraft:air");
		FactionNpc comrade = soldier(h, new BlockPos(3, 1, 3), "minecraft:air", "minecraft:air");
		comrade.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(4.5D, 1.0D, 4.6D)));
		npc.setNoAi(true);
		comrade.setNoAi(true);
		Mob first = dummy(h, EntityType.HUSK, 3.5D, 5.0D);
		Mob second = dummy(h, EntityType.HUSK, 2.7D, 4.9D);
		Mob cow = dummy(h, EntityType.COW, 4.0D, 5.2D);
		MeleeAction.Report report = blow(npc, first);
		check(report.hit().contains(first) && report.hit().contains(second) == BETTER_COMBAT && report.hit().size() == (BETTER_COMBAT ? 2 : 1), "hit: " + report.hit());
		check(comrade.getHealth() == comrade.getMaxHealth() && cow.getHealth() == cow.getMaxHealth(), "a bystander was hurt");
		List.of(npc, comrade, first, second, cow).forEach(net.minecraft.world.entity.Entity::discard);
		h.succeed();
	}

	@GameTest(template = EMPTY)
	public static void weaponsOfNpcsDoWhatTheyDoForPlayers(GameTestHelper h) {
		FactionNpc npc = soldier(h, new BlockPos(3, 1, 3), "ancientwarfarenpc:ice_spear", "minecraft:air");
		npc.setNoAi(true);
		Mob target = dummy(h, EntityType.IRON_GOLEM, 3.5D, 5.0D);
		npc.doHurtTarget(target);
		check(target.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN) && target.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN), "the ice spear does not freeze");
		target.invulnerableTime = 0;
		npc.setItemSlot(EquipmentSlot.MAINHAND, item("ancientwarfarenpc:death_scythe"));
		npc.doHurtTarget(target);
		check(target.hasEffect(net.minecraft.world.effect.MobEffects.WITHER), "the death scythe does not wither");
		check(item("ancientwarfarenpc:giant_club").canDisableShield(new ItemStack(Items.SHIELD), target, npc), "the club does not break shields");
		npc.discard();
		target.discard();
		h.succeed();
	}

	/** The weapon gives the pace, as in 1.12.2: 1.6 blows a second with a sword, one with a spear. Better Combat slows the sword down, or no shield could stop it. */
	@GameTest(batch = "blowsKeepTheirPace", template = EMPTY, timeoutTicks = 260)
	public static void blowsKeepTheirPace(GameTestHelper h) {
		String[] weapons = {"minecraft:iron_sword", "ancientwarfarenpc:iron_spear"};
		int[] pace = {BETTER_COMBAT ? 20 : 12, 20};
		List<Runnable> checks = new ArrayList<>();
		for (int n = 0; n < 2; n++) {
			FactionNpc npc = soldier(h, new BlockPos(2 + n * 5, 1, 3), weapons[n], "minecraft:air");
			Mob target = dummy(h, EntityType.IRON_GOLEM, 2.5D + n * 5, 5.0D);
			target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0D);
			List<Long> hits = new ArrayList<>();
			float[] health = {target.getHealth()};
			int wanted = pace[n];
			h.onEachTick(() -> {
				npc.setTarget(target);
				if (target.getHealth() < health[0]) {
					hits.add(h.getTick());
					health[0] = target.getHealth();
				}
			});
			checks.add(() -> {
				check(hits.size() >= 7, npc.getMainHandItem() + " hits: " + hits);
				int slow = 0;
				for (int i = 1; i < 7; i++) {
					long gap = hits.get(i) - hits.get(i - 1);
					check(gap >= wanted && gap <= wanted * 2L, npc.getMainHandItem() + ", gap of " + gap + " ticks: " + hits);
					slow += gap > wanted + 2 ? 1 : 0;
				}
				check(slow <= 1, npc.getMainHandItem() + " hesitates: " + hits); // now and then somebody does once, BUG-M3B-02
				double expected = npc.getAttributeValue(Attributes.ATTACK_DAMAGE);
				double each = (target.getMaxHealth() - health[0]) / hits.size();
				check(each > expected * 0.9D && each < expected * 1.1D, "damage " + each + " instead of " + expected);
			});
		}
		h.succeedWhen(() -> checks.forEach(Runnable::run));
	}
}
