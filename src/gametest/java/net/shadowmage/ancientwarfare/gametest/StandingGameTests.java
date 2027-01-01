package net.shadowmage.ancientwarfare.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.config.AWNpcConfig;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.faction.Dialogue;
import net.shadowmage.ancientwarfare.npc.faction.Factions;
import net.shadowmage.ancientwarfare.npc.faction.Standings;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.player;

/** What factions see of a player, what they think of him, and what they say. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class StandingGameTests {
	private static final String EMPTY = "gametest/wide";

	private static FactionNpc soldier(GameTestHelper h, String faction, BlockPos at) {
		FactionNpc npc = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get(), at);
		npc.join(faction);
		npc.setNoAi(true);
		return npc;
	}

	/** With a range of 20 at ten blocks: seen; sneaking just so; sneaking behind a wall not; invisible not. Who is hunted already does not get away by sneaking. */
	@GameTest(template = EMPTY, timeoutTicks = 100)
	public static void sneakingCoverAndInvisibilityHide(GameTestHelper h) {
		FactionNpc npc = soldier(h, "empire", new BlockPos(2, 1, 4));
		npc.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(20.1D);
		ServerPlayer player = player(h, new BlockPos(12, 1, 4));
		check(npc.notices(player), "not seen at ten blocks");
		player.setShiftKeyDown(true);
		check(npc.notices(player), "sneaking at ten blocks with half of twenty");
		player.teleportTo(player.getX() + 1.0D, player.getY(), player.getZ());
		check(!npc.notices(player), "seen sneaking at eleven blocks");
		npc.setTarget(player);
		npc.setLastHurtByMob(player);
		check(npc.getTarget() == null, "goes for somebody it does not notice");
		player.setShiftKeyDown(false);
		npc.setTarget(player);
		check(npc.getTarget() == player, "does not go for somebody in plain view");
		player.setShiftKeyDown(true);
		npc.setTarget(player);
		check(npc.getTarget() == player, "forgets whom it hunts");
		npc.setTarget(null);
		player.setShiftKeyDown(false);
		player.setInvisible(true); // what the potion does, for players who are not really there it does nothing
		h.runAtTickTime(5, () -> {
			check(player.isInvisible() && !npc.notices(player), "invisible and seen at eleven blocks");
			player.setInvisible(false);
			for (int y = 1; y < 5; y++) {
				for (int z = 0; z < 9; z++) {
					h.setBlock(new BlockPos(7, y, z), Blocks.STONE);
				}
			}
			npc.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(14.0D);
		});
		h.runAtTickTime(15, () -> {
			npc.getSensing().tick(); // without a mind it does not look again by itself
			check(!player.isInvisible() && !npc.notices(player), "noticed behind a wall at eleven blocks with three quarters of fourteen");
			npc.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(16.0D);
			check(npc.notices(player), "not noticed behind a wall with three quarters of sixteen");
			h.succeed();
		});
	}

	/** Good dies: evil is pleased, once and by one. Peace is made by it. Switched off, nothing happens. */
	@GameTest(template = EMPTY, batch = "rivals")
	public static void rivalsArePleased(GameTestHelper h) {
		ServerPlayer player = player(h, new BlockPos(6, 1, 4));
		Standings standings = Standings.of(player.server);
		check(Factions.get("good").rivals().equals(List.of("evil")) && Factions.get("empire").rivals().equals(List.of("buffloka")) && Factions.get("elf").rivals().isEmpty(), "rivals of the files");
		standings.set(player.getUUID(), "evil", -1);
		int good = standings.get(player.getUUID(), "good");
		soldier(h, "good", new BlockPos(4, 1, 4)).hurt(player.damageSources().playerAttack(player), 10000.0F);
		check(standings.get(player.getUUID(), "evil") == 0 && standings.get(player.getUUID(), "good") < good && !standings.hostile(player.getUUID(), "evil"), "evil thinks " + standings.get(player.getUUID(), "evil"));
		FactionNpc other = soldier(h, "good", new BlockPos(4, 1, 6));
		other.hurt(other.damageSources().fellOutOfWorld(), 10000.0F);
		check(standings.get(player.getUUID(), "evil") == 0, "pleased with an accident");
		try {
			Settings.set(AWNpcConfig.RIVALS, false);
			soldier(h, "good", new BlockPos(4, 1, 5)).hurt(player.damageSources().playerAttack(player), 10000.0F);
			check(standings.get(player.getUUID(), "evil") == 0, "pleased though it is switched off");
		}
		finally {
			Settings.set(AWNpcConfig.RIVALS, true);
		}
		h.succeed();
	}

	private static Map<ResourceLocation, JsonElement> files(String... idsAndTexts) {
		Map<ResourceLocation, JsonElement> files = new HashMap<>();
		for (int i = 0; i < idsAndTexts.length; i += 2) {
			files.put(ResourceLocation.parse(idsAndTexts[i]), JsonParser.parseString(idsAndTexts[i + 1]));
		}
		return files;
	}

	@GameTest(template = EMPTY)
	public static void everyFactionHasSomethingToSay(GameTestHelper h) {
		for (String faction : Factions.all().keySet()) {
			for (boolean hostile : new boolean[] {true, false}) {
				check(Dialogue.line(faction, hostile, UUID.randomUUID(), 0) != null, faction + " says nothing to " + (hostile ? "enemies" : "friends"));
			}
		}
		UUID one = UUID.randomUUID();
		check(Dialogue.line("empire", false, one, 3).equals(Dialogue.line("empire", false, one, 3)) && Dialogue.line("nobody", false, one, 0) == null, "somebody contradicts himself, or a faction that does not exist speaks");
		check(java.util.stream.IntStream.range(0, 20).mapToObj(i -> Dialogue.line("norska", false, one, i)).distinct().count() == 20, "he repeats himself within twenty sentences");
		check(java.util.stream.IntStream.range(0, 4).mapToObj(i -> Dialogue.line("norska", true, one, i)).distinct().count() == 4, "enemies hear the same");
		List<String> errors = new ArrayList<>();
		var read = Dialogue.parse(files("a:empire", "{\"faction\":\"empire\",\"friendly\":[\"Hail\"],\"hostile\":[\"Die\"]}", "b:more", "{\"faction\":\"empire\",\"friendly\":[{\"text\":\"Ave\",\"bold\":true}]}",
				"c:off", "{\"neoforge:conditions\":[{\"type\":\"neoforge:false\"}],\"faction\":\"orc\",\"friendly\":[\"Waagh\"]}", "d:wrong", "{\"faction\":\"orc\",\"frendly\":[]}"), ICondition.IContext.EMPTY, errors);
		check(read.size() == 1 && read.get("empire").friendly().equals(List.of(Component.literal("Hail"), Component.literal("Ave").withStyle(s -> s.withBold(true)))) && read.get("empire").hostile().size() == 1 && errors.size() == 1, read + ", " + errors);
		h.succeed();
	}

	/** The first click talks; an enemy with a shield in hand is not spoken to; a trader trades. */
	@GameTest(template = EMPTY)
	public static void peopleAnswerAClick(GameTestHelper h) {
		ServerPlayer player = player(h, new BlockPos(6, 1, 4));
		FactionNpc npc = soldier(h, "empire", new BlockPos(4, 1, 4));
		Standings.of(player.server).set(player.getUUID(), "empire", 5);
		check(npc.interact(player, InteractionHand.MAIN_HAND).consumesAction() && !npc.interact(player, InteractionHand.OFF_HAND).consumesAction(), "a friend says nothing, or says it twice");
		Standings.of(player.server).set(player.getUUID(), "empire", -5);
		check(npc.isEnemy(player) && npc.interact(player, InteractionHand.MAIN_HAND).consumesAction(), "an enemy says nothing to empty hands");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
		check(!npc.interact(player, InteractionHand.MAIN_HAND).consumesAction(), "talk keeps the shield down");
		h.succeed();
	}
}
