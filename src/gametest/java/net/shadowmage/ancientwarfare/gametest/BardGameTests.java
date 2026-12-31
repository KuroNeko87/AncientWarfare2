package net.shadowmage.ancientwarfare.gametest;

import net.minecraft.server.players.ServerOpListEntry;
import net.shadowmage.ancientwarfare.core.replace.ReplacementType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.shadowmage.ancientwarfare.core.access.Owner;
import net.shadowmage.ancientwarfare.npc.AncientWarfareNpc;
import net.shadowmage.ancientwarfare.npc.entity.FactionNpc;
import net.shadowmage.ancientwarfare.npc.entity.HiredKind;
import net.shadowmage.ancientwarfare.npc.entity.HiredNpc;
import net.shadowmage.ancientwarfare.npc.entity.Npc;
import net.shadowmage.ancientwarfare.npc.entity.NpcRole;
import net.shadowmage.ancientwarfare.npc.entity.Songs;
import net.shadowmage.ancientwarfare.npc.menu.NpcMenu;
import net.shadowmage.ancientwarfare.npc.trade.TradeLists;
import net.shadowmage.ancientwarfare.structure.legacy.AwsTemplate;
import net.shadowmage.ancientwarfare.structure.legacy.LegacyConverter;

import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.check;
import static net.shadowmage.ancientwarfare.gametest.EncounterGameTests.player;

/** B1 of docs/plans/M5.md: what bards play, when, and who decides it. */
@GameTestHolder("ancientwarfare")
@PrefixGameTestTemplate(false)
public class BardGameTests {
	private static final String EMPTY = "gametest/wide";

	private static Songs.Song song(String note, float seconds) {
		return new Songs.Song("minecraft:block.note_block." + note, seconds, 10);
	}

	private static FactionNpc bard(GameTestHelper h, BlockPos at) {
		FactionNpc npc = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.BARD).get(), at);
		npc.join("empire");
		return npc;
	}

	/** Remembers what is played and when, from now on. */
	private static List<String> listen(GameTestHelper h, Npc npc, List<Long> times) {
		List<String> heard = new ArrayList<>();
		Songs.Song[] last = {npc.lastSong()};
		h.onEachTick(() -> {
			if (npc.lastSong() != last[0]) {
				last[0] = npc.lastSong();
				heard.add(last[0].sound().substring(last[0].sound().lastIndexOf('.') + 1));
				times.add(h.getTick());
			}
		});
		return heard;
	}

	/** Half a second of music and half a second of pause; the sound of a mod that is gone takes its time in silence. */
	@GameTest(template = EMPTY, timeoutTicks = 200)
	public static void songsComeInOrderWithTheirPause(GameTestHelper h) {
		FactionNpc npc = bard(h, new BlockPos(4, 1, 4));
		npc.setSongs(new Songs(false, false, 10, 10, List.of(song("harp", 0.5F), song("flute", 0.5F), new Songs.Song("gonemod:tune", 1.0F, 100), song("bell", 0.5F))));
		List<Long> times = new ArrayList<>();
		List<String> heard = listen(h, npc, times);
		h.succeedWhen(() -> {
			check(heard.size() >= 5, "so far " + heard);
			check(heard.subList(0, 5).equals(List.of("harp", "flute", "bell", "harp", "flute")), "order " + heard);
			List<Long> gaps = IntStream.range(1, 5).mapToObj(i -> times.get(i) - times.get(i - 1)).toList();
			check(gaps.equals(List.of(20L, 50L, 20L, 20L)), "ticks between songs " + gaps);
		});
	}

	/** Of three songs in thirty draws every one comes, and not always in the same order. */
	@GameTest(template = EMPTY, timeoutTicks = 500)
	public static void songsAtRandom(GameTestHelper h) {
		HiredNpc npc = HiredGameTests.hire(h, HiredKind.BARD, HiredGameTests.absent(), new BlockPos(4, 1, 4));
		npc.setSongs(new Songs(true, false, 0, 0, List.of(song("harp", 0.5F), song("flute", 0.5F), song("bell", 0.5F))));
		List<String> heard = listen(h, npc, new ArrayList<>());
		h.succeedWhen(() -> {
			check(heard.size() >= 15, "so far " + heard);
			check(Set.copyOf(heard).size() == 3, "not all of them: " + heard);
			check(IntStream.range(3, heard.size()).anyMatch(i -> !heard.get(i).equals(heard.get(i - 3))), "always the same order: " + heard);
		});
	}

	/** Alone in its batch, because players of other tests would be heard too. */
	@GameTest(template = EMPTY, batch = "bard_and_visitor", timeoutTicks = 200)
	public static void someWaitForAnAudience(GameTestHelper h) {
		FactionNpc npc = bard(h, new BlockPos(2, 1, 4));
		npc.setSongs(new Songs(false, true, 0, 0, List.of(song("harp", 0.5F))));
		ServerPlayer player = player(h, new BlockPos(2, 1, 4));
		player.teleportTo(npc.getX() + 24.0D, npc.getY(), npc.getZ());
		h.runAtTickTime(50, () -> {
			check(npc.lastSong() == null, "plays for nobody");
			player.teleportTo(npc.getX() + 12.0D, npc.getY(), npc.getZ());
		});
		h.runAtTickTime(65, () -> {
			check(npc.lastSong() != null, "does not play for a visitor");
			h.succeed();
		});
	}

	private static CompoundTag recorded() {
		CompoundTag tunes = new CompoundTag();
		tunes.putBoolean("random", true);
		tunes.putBoolean("playerEntry", true);
		tunes.putInt("minDelay", 100);
		tunes.putInt("maxDelay", 400);
		ListTag list = new ListTag();
		for (String name : new String[] {"minecraft:record.13", "gonemod:tune"}) {
			CompoundTag t = new CompoundTag();
			t.putString("name", name);
			t.putFloat("length", 180.0F);
			t.putInt("volume", 80);
			list.add(t);
		}
		tunes.put("entries", list);
		return tunes;
	}

	/** What 1.12.2 wrote is read, saved, and goes into a contract and out of it. Nonsense is brought within limits. */
	@GameTest(template = EMPTY)
	public static void songsAreKept(GameTestHelper h) {
		Songs expected = new Songs(true, true, 100, 400, List.of(new Songs.Song("minecraft:music_disc.13", 180.0F, 80), new Songs.Song("gonemod:tune", 180.0F, 80)));
		check(Songs.read(recorded()).equals(expected) && Songs.read(expected.save()).equals(expected), "read " + Songs.read(recorded()));
		for (Npc npc : List.of(bard(h, new BlockPos(4, 1, 4)), HiredGameTests.hire(h, HiredKind.BARD, HiredGameTests.absent(), new BlockPos(6, 1, 4)))) {
			CompoundTag saved = npc.saveWithoutId(new CompoundTag());
			saved.put("tuneData", recorded());
			npc.load(saved);
			check(expected.equals(npc.songs()), "loaded " + npc.songs());
			check(Songs.read(npc.saveWithoutId(new CompoundTag()).getCompound("tuneData")).equals(expected), "saved");
			if (npc instanceof HiredNpc hired) {
				check(Songs.read(hired.portrait().getCompound("tuneData")).equals(expected), "not in the contract");
			}
		}
		FactionNpc soldier = h.spawn(AncientWarfareNpc.PEOPLE.get(NpcRole.SOLDIER).get(), new BlockPos(8, 1, 4));
		check(soldier.songs() == null, "a soldier has songs");
		Songs wild = new Songs(false, false, -5, -9, Stream.generate(() -> new Songs.Song("x".repeat(300), Float.NaN, 99_999)).limit(500).toList());
		check(wild.minDelay() == 0 && wild.maxDelay() == 0 && wild.list().size() == Songs.MOST && wild.list().get(0).equals(new Songs.Song("", 5.0F, 300)), "limits: " + wild.minDelay() + " " + wild.maxDelay() + " " + wild.list().get(0));
		h.succeed();
	}

	/** Owners for their own, operators in creative mode for those of factions, nobody else. */
	@GameTest(template = EMPTY)
	public static void onlyThoseInChargeChooseSongs(GameTestHelper h) {
		ServerPlayer owner = player(h, new BlockPos(4, 1, 2));
		ServerPlayer stranger = player(h, new BlockPos(5, 1, 2));
		Songs songs = new Songs(false, false, 0, 0, List.of(song("harp", 1.0F)));
		HiredNpc npc = HiredGameTests.hire(h, HiredKind.BARD, Owner.of(owner), new BlockPos(4, 1, 4));
		NpcMenu menu = HiredGameTests.open(owner, npc);
		check(menu != null, "no window for the owner");
		menu.setSongs(stranger, songs);
		new NpcMenu(9, stranger.getInventory(), npc).setSongs(stranger, songs);
		check(npc.songs().list().isEmpty(), "a stranger chose the songs");
		menu.setSongs(owner, songs);
		check(npc.songs().equals(songs), "the owner could not");
		FactionNpc other = bard(h, new BlockPos(6, 1, 4));
		new NpcMenu(9, owner.getInventory(), other).setSongs(owner, songs);
		check(other.songs().list().isEmpty(), "a player in survival chose the songs of a faction");
		owner.setGameMode(GameType.CREATIVE);
		new NpcMenu(9, owner.getInventory(), other).setSongs(owner, songs);
		check(other.songs().list().isEmpty(), "creative mode alone was enough");
		var players = h.getLevel().getServer().getPlayerList();
		players.getOps().add(new ServerOpListEntry(owner.getGameProfile(), 2, false)); // the usual way gives no rights on a test server
		try {
			new NpcMenu(9, owner.getInventory(), other).setSongs(owner, songs);
		}
		finally {
			players.getOps().remove(owner.getGameProfile());
		}
		check(other.songs().equals(songs), "an operator could not");
		h.succeed();
	}

	/** Four items were one; what was saved or converted before finds them, and an old file says which it was. */
	@GameTest(template = EMPTY)
	public static void instrumentsAreFoundAgain(GameTestHelper h) throws Exception {
		var access = h.getLevel().registryAccess();
		for (String[] pair : new String[][] {{"ancientwarfarenpc:bard_instrument", "ancientwarfarenpc:bard_instrument_lute"}, {"ancientwarfare:backpack", "ancientwarfare:backpack_0"}}) {
			CompoundTag tag = new CompoundTag();
			tag.putString("id", pair[0]);
			tag.putInt("count", 1);
			String now = BuiltInRegistries.ITEM.getKey(ItemStack.parseOptional(access, tag).getItem()).toString();
			check(now.equals(pair[1]) && ReplacementType.ITEM.exists(ResourceLocation.parse(pair[0])), pair[0] + " is " + now);
		}
		check(bard(h, new BlockPos(4, 1, 4)).getMainHandItem().is(AncientWarfareNpc.INSTRUMENTS.get("lute").get()), "a bard without a lute");
		check(TradeLists.all().get(ResourceLocation.parse("ancientwarfarenpc:mg_zimba_mid_lvl02")).create(access).list().get(0).goods().get(0).is(AncientWarfareNpc.INSTRUMENTS.get("drum").get()), "the drum of a trader");
		ServerPlayer player = player(h, new BlockPos(4, 1, 2));
		AncientWarfareNpc.INSTRUMENTS.values().forEach(i -> {
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(i.get()));
			check(player.getMainHandItem().use(h.getLevel(), player, InteractionHand.MAIN_HAND).getResult() == InteractionResult.CONSUME, "no note from " + i.getId());
		});
		if (LegacyConverter.upgradeWorks(h.getLevel().getServer().getFixerUpper())) { // not beside some mods; the converter then refuses to work
			String text = "header:\nversion=2.11\nname=t\nmods=\nsize=1,1,1\noffset=0,0,0\n:endheader\nlayer: 0\n1\n:endlayer\nrule:\nplugin=vanillaBlocks\nnumber=1\ndata:\nJSON:{blockState:{blockName:\"minecraft:chest\",properties:{facing:\"north\"}},"
					+ "teData:{id:\"minecraft:chest\",Items:[{Slot:0b,id:\"ancientwarfarenpc:bard_instrument\",Count:1b,Damage:2s},{Slot:1b,id:\"ancientwarfare:backpack\",Count:1b,Damage:3s}]}}\n:enddata\n:endrule\n";
			var result = LegacyConverter.convert(AwsTemplate.parse(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)), ResourceLocation.parse("awtest:band"), h.getLevel().getServer().getFixerUpper());
			String file = result.nbt().getList("blocks", Tag.TAG_COMPOUND).toString();
			check(file.contains("bard_instrument_harp") && file.contains("backpack_3"), "converted: " + file);
		}
		h.succeed();
	}
}
