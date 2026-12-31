package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.core.access.Relation;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.api.FactionPeople;
import net.shadowmage.ancientwarfare.npc.api.OtherPeople;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.faction.Standings;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.player;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.absent;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.hire;
import static net.shadowmage.ancientwarfare.gametest.HiredGameTests.tough;

/** What other mods may ask about factions, and creatures of other mods that serve a player. A husk stands in for them. The numbers are those of docs/hired-people.md. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class FriendOrFoeGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final String BATCH = HiredGameTests.BATCH;
	private static final Map<UUID, UUID> SERVES = new ConcurrentHashMap<>();

	private static Husk servant(GameTestHelper h, UUID owner, BlockPos at) {
		OtherPeople.register("tests", e -> SERVES.get(e.getUUID()));
		Husk husk = h.spawn(EntityType.HUSK, at);
		husk.setNoAi(true);
		tough(husk);
		SERVES.put(husk.getUUID(), owner);
		return husk;
	}

	private static FactionNpc soldier(GameTestHelper h, String faction, BlockPos at) {
		FactionNpc npc = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get(), at);
		npc.join(faction);
		return npc;
	}

	/** F1: below 0, at 0, at once; for a deed; nobody has to be online. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void whatAFactionThinks(GameTestHelper h) {
		UUID player = UUID.randomUUID();
		FactionNpc npc = soldier(h, "empire", new BlockPos(4, 1, 4));
		npc.setNoAi(true);
		Standings standings = Standings.of(h.getLevel().getServer());
		check(FactionPeople.factionOf(npc).equals(Optional.of("empire")), "F1: faction");
		for (int standing : new int[] {-1, 0, -50, 50}) {
			standings.set(player, "empire", standing);
			check(FactionPeople.hostile(npc, player) == standing < 0, "F1: at " + standing);
		}
		HiredNpc hired = hire(h, HiredKind.COMBAT, new Owner(player, ""), new BlockPos(2, 1, 2));
		check(FactionPeople.factionOf(hired).isEmpty() && !FactionPeople.hostile(hired, player), "F1: a hired soldier is of a faction");
		npc.hurt(hired.damageSources().mobAttack(hired), 1.0F);
		check(FactionPeople.hostile(npc, player) && standings.get(player, "empire") == 50, "F1: not after him for a deed");
		FactionNpc trader = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.TRADER).get(), new BlockPos(7, 1, 7));
		trader.join("orc");
		standings.set(player, "orc", -5);
		check(FactionPeople.hostile(trader, player), "F1: a trader of an enemy");
		h.succeed();
	}

	/** F2, F3: factions meet a servant like the player, both ways; a kill counts for the player; peace ends the fight. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 400)
	public static void factionsMeetServants(GameTestHelper h) {
		UUID player = UUID.randomUUID();
		Standings standings = Standings.of(h.getLevel().getServer());
		standings.set(player, "empire", -10);
		Husk husk = servant(h, player, new BlockPos(6, 1, 4));
		FactionNpc npc = soldier(h, "empire", new BlockPos(3, 1, 4));
		npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		check(npc.isEnemy(husk), "F2: no enemy");
		int[] step = {0};
		h.onEachTick(() -> {
			if (step[0] == 0 && husk.getHealth() < husk.getMaxHealth()) {
				check(npc.getTarget() == husk, "F2: not his target");
				standings.set(player, "empire", 10);
				check(!npc.isEnemy(husk), "F2: still an enemy after peace");
				step[0] = h.getTick() > 0 ? (int) h.getTick() : 1;
			} else if (step[0] > 0 && h.getTick() == step[0] + 45) {
				check(npc.getTarget() == null, "F2: fights on after peace");
				npc.setNoAi(true);
				DamageSource blow = husk.damageSources().mobAttack(husk);
				npc.hurt(blow, 1.0F);
				check(FactionPeople.hostile(npc, player), "F3: a blow of the servant is not the player's");
				int before = standings.get(player, "empire");
				npc.hurt(blow, 100000.0F);
				check(!npc.isAlive() && standings.get(player, "empire") < before, "F3: a kill does not count: " + standings.get(player, "empire"));
				husk.discard();
				h.succeed();
			}
		});
	}

	/** F4: medics heal the servants of friends and not those of strangers. */
	@GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 500)
	public static void medicsHealServants(GameTestHelper h) {
		Owner owner = absent();
		HiredNpc medic = hire(h, HiredKind.COMBAT, owner, new BlockPos(4, 1, 4));
		medic.setFood(6000);
		medic.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(BuiltInRegistries.ITEM.getTag(HiredKind.MEDIC_TOOLS).orElseThrow().get(0)));
		Husk mine = servant(h, owner.id(), new BlockPos(6, 1, 6));
		Husk stranger = servant(h, UUID.randomUUID(), new BlockPos(2, 1, 6));
		mine.setHealth(mine.getMaxHealth() / 2.0F);
		stranger.setHealth(stranger.getMaxHealth() / 4.0F);
		float before = stranger.getHealth();
		h.succeedWhen(() -> {
			check(stranger.getHealth() <= before, "F4: heals a stranger's");
			check(mine.getHealth() > mine.getMaxHealth() / 2.0F, "F4: does not heal his master's");
			mine.discard();
			stranger.discard();
		});
	}

	/** F5: between hired soldiers and servants of strangers the same rules hold as between players. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void strangersAndFriends(GameTestHelper h) {
		MinecraftServer server = h.getLevel().getServer();
		ServerPlayer owner = player(h, new BlockPos(1, 1, 1));
		UUID other = UUID.randomUUID();
		HiredNpc npc = hire(h, HiredKind.COMBAT, Owner.of(owner), new BlockPos(4, 1, 4));
		Husk mine = servant(h, owner.getUUID(), new BlockPos(6, 1, 4));
		Husk theirs = servant(h, other, new BlockPos(4, 1, 6));
		check(npc.isFriend(mine) && !npc.isEnemy(mine) && !npc.canAttack(mine), "F5: his master's servant");
		check(!npc.hurt(mine.damageSources().mobAttack(mine), 2.0F), "F5: hurt by his master's servant");
		check(!npc.isEnemy(theirs) && npc.canAttack(theirs), "F5: a stranger's, attack_strangers off");
		try {
			Settings.set(AWNpcConfig.ATTACK_STRANGERS, true);
			check(npc.isEnemy(theirs), "F5: a stranger's, attack_strangers on");
			server.setPvpAllowed(false);
			check(!npc.isEnemy(theirs) && !npc.canAttack(theirs) && !npc.hurt(theirs.damageSources().mobAttack(theirs), 2.0F), "F5: without fights between players");
		}
		finally {
			Settings.set(AWNpcConfig.ATTACK_STRANGERS, false);
			server.setPvpAllowed(true);
		}
		HiredGameTests.relate(Owner.of(owner), new Owner(other, ""), Relation.ALLY);
		check(npc.isFriend(theirs) && !npc.canAttack(theirs), "F5: an ally's");
		SERVES.remove(theirs.getUUID());
		check(npc.isEnemy(theirs), "F5: a husk that serves nobody is a monster again");
		mine.discard();
		theirs.discard();
		h.succeed();
	}

	/** F6: a function that throws counts as nobody's; others are asked nevertheless; the same name replaces, null removes. */
	@GameTest(template = EMPTY, batch = BATCH)
	public static void brokenFunctionsHarmNobody(GameTestHelper h) {
		UUID one = UUID.randomUUID();
		Husk husk = h.spawn(EntityType.HUSK, new BlockPos(4, 1, 4));
		husk.setNoAi(true);
		int[] asked = {0};
		try {
			OtherPeople.register("a test of trouble", e -> {
				asked[0]++;
				throw new IllegalStateException("on purpose, for a test");
			});
			check(OtherPeople.ownerOf(husk).isEmpty() && OtherPeople.ownerOf(husk).isEmpty() && asked[0] == 2, "F6: trouble");
			OtherPeople.register("another", e -> e == husk ? one : null);
			check(OtherPeople.ownerOf(husk).equals(Optional.of(one)), "F6: the next is not asked");
			OtherPeople.register("another", e -> null);
			check(OtherPeople.ownerOf(husk).isEmpty(), "F6: not replaced");
		}
		finally {
			OtherPeople.register("a test of trouble", null);
			OtherPeople.register("another", null);
		}
		int before = asked[0];
		OtherPeople.ownerOf(husk);
		check(asked[0] == before, "F6: not removed");
		husk.discard();
		h.succeed();
	}
}
