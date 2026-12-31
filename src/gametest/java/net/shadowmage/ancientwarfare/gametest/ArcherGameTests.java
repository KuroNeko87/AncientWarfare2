package net.shadowmage.ancientwarfare.gametest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.faction.Standings;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.player;

/** A1 of docs/plans/M5.md: from how far archers shoot, how often, and what they do to their own side. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class ArcherGameTests {
	private static final String EMPTY = "gametest/wide";
	private static final int HIGH = 30;

	private static FactionNpc npc(GameTestHelper h, NpcRole role, BlockPos at) {
		FactionNpc npc = h.spawn(AncientWarfareNpc.PEOPLE.get(role).get(), at);
		npc.join("empire");
		return npc;
	}

	private static Mob target(GameTestHelper h, BlockPos at) {
		Mob mob = h.spawnWithNoFreeWill(EntityType.ZOMBIE, at);
		mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
		mob.setHealth(200.0F);
		return mob;
	}

	/** High above everything, where there is room: 45 blocks, from where he stands, one arrow every 45 ticks. A comrade in the way is not hurt. */
	@GameTest(template = EMPTY, batch = "archer_far", timeoutTicks = 500)
	public static void archersShootFar(GameTestHelper h) {
		List<BlockPos> floor = new ArrayList<>();
		for (BlockPos p : List.of(new BlockPos(2, HIGH, 4), new BlockPos(5, HIGH, 4), new BlockPos(47, HIGH, 4))) {
			EncounterGameTests.wake(h, h.absolutePos(p), 16);
			BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 0, 1)).forEach(q -> floor.add(q.immutable()));
		}
		floor.forEach(q -> h.setBlock(q, Blocks.STONE));
		FactionNpc archer = npc(h, NpcRole.ARCHER, new BlockPos(2, HIGH + 1, 4));
		archer.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(60.0D);
		FactionNpc comrade = npc(h, NpcRole.SOLDIER, new BlockPos(5, HIGH + 1, 4));
		comrade.setNoAi(true);
		Mob target = target(h, new BlockPos(47, HIGH + 1, 4));
		archer.setTarget(target);
		Vec3 from = archer.position();
		Set<Integer> seen = new HashSet<>();
		List<Long> shots = new ArrayList<>();
		h.onEachTick(() -> h.getLevel().getEntitiesOfClass(AbstractArrow.class, new AABB(archer.blockPosition()).inflate(6.0D), a -> a.getOwner() == archer).forEach(a -> {
			if (seen.add(a.getId())) {
				shots.add(h.getTick());
			}
		}));
		h.succeedWhen(() -> {
			check(shots.size() >= 4, "shots so far " + shots);
			check(IntStream.range(1, shots.size()).allMatch(i -> shots.get(i) - shots.get(i - 1) == 45), "ticks between shots " + shots);
			check(comrade.getHealth() == comrade.getMaxHealth(), "a comrade was hit");
			check(archer.position().distanceTo(from) < 1.0D && archer.getTarget() == target, "he left his place");
			comrade.discard(); // out of the line
			check(target.getHealth() < target.getMaxHealth(), "nothing arrives at 45 blocks after " + shots.size());
			List.of(archer, target).forEach(Entity::discard);
			floor.forEach(q -> h.setBlock(q, Blocks.AIR));
		});
	}

	/** With a range of five both kinds go nearer first; who shall stand his ground does not go. */
	@GameTest(template = EMPTY, batch = "archer_near", timeoutTicks = 300)
	public static void theRangeIsASetting(GameTestHelper h) {
		Settings.set(AWNpcConfig.ARCHER_RANGE, 5.0D);
		FactionNpc archer = npc(h, NpcRole.ARCHER, new BlockPos(1, 1, 2));
		Mob target = target(h, new BlockPos(13, 1, 2));
		archer.setTarget(target);
		HiredNpc hired = HiredGameTests.hire(h, HiredKind.COMBAT, HiredGameTests.absent(), new BlockPos(1, 1, 12));
		hired.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		hired.setStandGround(true);
		Mob other = target(h, new BlockPos(13, 1, 12));
		hired.setTarget(other);
		Vec3 post = hired.position();
		double[] nearest = {99.0D};
		h.onEachTick(() -> {
			if (target.getHealth() == target.getMaxHealth()) {
				nearest[0] = Math.min(nearest[0], archer.distanceTo(target));
			}
		});
		h.succeedWhen(() -> {
			check(target.getHealth() < target.getMaxHealth(), "not hit, nearest " + nearest[0]);
			check(nearest[0] <= 5.0D, "shot from " + nearest[0]);
			check(hired.position().subtract(post).horizontalDistance() < 1.0D && other.getHealth() == other.getMaxHealth(), "moved " + hired.position().distanceTo(post) + ", the target has " + other.getHealth() + " " + other.getLastDamageSource() + ", he aims at " + hired.getTarget());
			List.of(archer, target, hired, other).forEach(Entity::discard);
		});
	}

	@AfterBatch(batch = "archer_near")
	public static void end(ServerLevel level) {
		Settings.set(AWNpcConfig.ARCHER_RANGE, 60.0D);
	}

	/** Arrows and potions, also those of an owner; the good ones work. Strangers and enemies are hurt. */
	@GameTest(template = EMPTY)
	public static void nobodyHurtsHisOwnSide(GameTestHelper h) {
		FactionNpc thrower = npc(h, NpcRole.PRIEST, new BlockPos(2, 1, 2));
		FactionNpc comrade = npc(h, NpcRole.SOLDIER, new BlockPos(4, 1, 2));
		FactionNpc enemy = npc(h, NpcRole.SOLDIER, new BlockPos(6, 1, 2));
		enemy.join("icelord");
		ServerPlayer owner = player(h, new BlockPos(2, 1, 8));
		HiredNpc hired = HiredGameTests.hire(h, HiredKind.COMBAT, Owner.of(owner), new BlockPos(4, 1, 8));
		List.of(thrower, comrade, enemy, hired).forEach(n -> n.setNoAi(true));
		var magic = h.getLevel().damageSources();
		var poison = new net.minecraft.world.effect.MobEffectInstance(MobEffects.POISON, 100);
		var help = new net.minecraft.world.effect.MobEffectInstance(MobEffects.DAMAGE_BOOST, 100);
		check(!comrade.hurt(magic.indirectMagic(thrower, thrower), 2.0F) && !comrade.addEffect(poison, thrower) && comrade.addEffect(help, thrower), "comrade");
		check(enemy.addEffect(poison, thrower) && enemy.hurt(magic.indirectMagic(thrower, thrower), 2.0F), "enemy");
		check(!hired.hurt(magic.indirectMagic(owner, owner), 2.0F) && !hired.addEffect(poison, owner) && hired.addEffect(help, owner), "his own soldier");
		check(hired.hurt(magic.indirectMagic(thrower, thrower), 2.0F), "soldier of a player, hit by a faction");
		h.succeed();
	}

	/** Sets, adds, takes away, and all at once. */
	@GameTest(template = EMPTY)
	public static void standingCommands(GameTestHelper h) {
		ServerPlayer player = player(h, new BlockPos(2, 1, 2));
		var server = h.getLevel().getServer();
		var source = server.createCommandSourceStack().withSuppressedOutput();
		String who = player.getGameProfile().getName();
		Standings standings = Standings.of(server);
		server.getCommands().performPrefixedCommand(source, "aw faction standing " + who + " empire 12");
		server.getCommands().performPrefixedCommand(source, "aw faction standing " + who + " empire add -20");
		check(standings.get(player.getUUID(), "empire") == -8, "standing " + standings.get(player.getUUID(), "empire"));
		server.getCommands().performPrefixedCommand(source, "aw faction set_all " + who + " 7");
		check(standings.get(player.getUUID(), "empire") == 7 && standings.get(player.getUUID(), "evil") == 7, "not with all");
		h.succeed();
	}
}
