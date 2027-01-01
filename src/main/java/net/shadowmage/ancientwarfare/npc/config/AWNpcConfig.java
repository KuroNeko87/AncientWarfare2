package net.shadowmage.ancientwarfare.npc.config;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import net.shadowmage.ancientwarfare.npc.item.CoinItem;
import net.shadowmage.ancientwarfare.npc.trade.Money;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** ancientwarfare-npc-server.toml */
public final class AWNpcConfig {
	public static final ModConfigSpec SPEC;
	public static final ModConfigSpec.BooleanValue VANILLA_DROP_CHANCE;
	public static final ModConfigSpec.DoubleValue STANDING_FACTOR;
	public static final ModConfigSpec.BooleanValue FIGHT_MONSTERS;
	public static final ModConfigSpec.BooleanValue FIGHT_FACTIONS;
	public static final ModConfigSpec.IntValue MIN_INTERVAL;
	public static final ModConfigSpec.IntValue MIN_WINDUP;
	public static final ModConfigSpec.IntValue BLOCKED_PAUSE;
	public static final ModConfigSpec.DoubleValue MELEE_REACH;
	public static final ModConfigSpec.IntValue HOME_RANGE;
	public static final ModConfigSpec.IntValue REVENGE_SECONDS;
	public static final ModConfigSpec.BooleanValue TALK;
	public static final ModConfigSpec.BooleanValue TALK_ON;
	public static final ModConfigSpec.BooleanValue RIVALS;
	public static final ModConfigSpec.IntValue RIVAL_CHANGE;
	public static final ModConfigSpec.BooleanValue TELL_EACH;
	public static final ModConfigSpec.BooleanValue TELL_PEACE;
	public static final ModConfigSpec.DoubleValue SNEAKING;
	public static final ModConfigSpec.DoubleValue INVISIBLE;
	public static final ModConfigSpec.DoubleValue HIDDEN;
	public static final ModConfigSpec.IntValue ALARM_RANGE;
	public static final ModConfigSpec.DoubleValue ARCHER_RANGE;
	public static final ModConfigSpec.DoubleValue MOUNTED_ARCHER_RANGE;
	public static final ModConfigSpec.DoubleValue ARCHER_SPREAD;
	public static final ModConfigSpec.BooleanValue FIREPROOF_DEMONS;
	public static final ModConfigSpec.BooleanValue HUNTED;
	public static final ModConfigSpec.BooleanValue USE_SHIELDS;
	public static final ModConfigSpec.IntValue COMBAT_MAX_LEVEL;
	public static final ModConfigSpec.IntValue WORKER_MAX_LEVEL;
	public static final ModConfigSpec.IntValue XP_PER_ATTACK;
	public static final ModConfigSpec.IntValue XP_PER_KILL;
	public static final ModConfigSpec.IntValue XP_PER_TRADE;
	public static final ModConfigSpec.IntValue XP_PER_WORK;
	public static final ModConfigSpec.IntValue XP_PER_MOVE;
	public static final ModConfigSpec.IntValue WORK_TICKS;
	public static final ModConfigSpec.DoubleValue LEVEL_DAMAGE;
	public static final ModConfigSpec.BooleanValue ATTACK_STRANGERS;
	public static final ModConfigSpec.BooleanValue SOLDIERS_EAT;
	public static final ModConfigSpec.BooleanValue UPKEEP_ANYWHERE;
	public static final ModConfigSpec.IntValue FOOD_FACTOR;
	public static final ModConfigSpec.ConfigValue<List<? extends String>> FOOD_VALUES;
	public static final ModConfigSpec.IntValue ACTION_RANGE;
	public static final ModConfigSpec.IntValue TASK_RANGE;
	public static final ModConfigSpec.BooleanValue KEEP_EQUIPMENT;
	public static final ModConfigSpec.BooleanValue KEEP_ORDERS;
	public static final ModConfigSpec.BooleanValue PACK_CREATIVE_ONLY;
	public static final ModConfigSpec.IntValue TOWN_RANGE;
	public static final ModConfigSpec.IntValue TOWN_INTERVAL;

	public static final ModConfigSpec.ConfigValue<List<? extends String>> CLOCK_DIMENSIONS;
	public static final ModConfigSpec.EnumValue<Money.Provider> PROVIDER;
	/** In bronze coins of Numismatic Overhaul. */
	public static final Map<CoinItem.Metal, ModConfigSpec.IntValue> COIN_VALUES = new EnumMap<>(CoinItem.Metal.class);

	static {
		ModConfigSpec.Builder b = new ModConfigSpec.Builder();
		b.push("npcs");
		CLOCK_DIMENSIONS = b.comment("Dimensions where the sun stands still, but people go to bed by the clock of the overworld, as in 1.12.2 for the Twilight Forest.",
				"In all others without day and night, people work without sleep, in day and night shifts alike.").defineListAllowEmpty("dimensions_by_the_clock", List.of("twilightforest:twilight_forest"), () -> "minecraft:the_nether", o -> o instanceof String s && ResourceLocation.tryParse(s) != null);
		VANILLA_DROP_CHANCE = b.comment("NPCs drop what they carry as rarely as zombies do. Off: always.").define("vanilla_equipment_drop_chance", true);
		HOME_RANGE = b.comment("How far NPCs go from the place where they came into the world.").defineInRange("home_range", 30, 4, 256);
		FIGHT_MONSTERS = b.comment("NPCs attack the creatures their faction dislikes (its \"targets\" tag), not only players and other factions.").define("fight_creatures", true);
		FIGHT_FACTIONS = b.comment("NPCs attack members of enemy factions.").define("fight_other_factions", true);
		FIREPROOF_DEMONS = b.comment("Fire and lava do nothing to people of the demon faction.").define("demons_immune_to_fire", true);
		ALARM_RANGE = b.comment("Members of a faction within this range help one that is attacked.").defineInRange("alarm_range", 24, 0, 128);
		REVENGE_SECONDS = b.comment("How long a faction hunts a player who killed one of them nearby, whatever it thought of the player before.").defineInRange("revenge_seconds", 300, 0, 86400);
		MIN_INTERVAL = b.comment("With Better Combat, an NPC waits at least this many ticks from one blow to the next, however fast its weapon is. 1: the pace of the weapon, 12 for a sword.").defineInRange("better_combat_min_interval", 20, 1, 200);
		BLOCKED_PAUSE = b.comment("With Better Combat, an NPC whose blow is stopped by a shield needs this many ticks more before the next one. Better Combat keeps your shield down",
				"for most of the time after your own swing, so without this pause you could either block or strike, but not both.").defineInRange("better_combat_blocked_pause", 10, 0, 200);
		MIN_WINDUP = b.comment("With Better Combat, a blow of an NPC lands at least this many ticks after it starts. A shield needs 5 ticks to work, so with 8 you can still raise it when you see the blow coming.")
				.defineInRange("better_combat_min_windup", 8, 1, 100);
		MELEE_REACH = b.comment("Added to the reach of NPCs in hand-to-hand combat, in blocks.").defineInRange("melee_reach_modifier", 0.0D, -10.0D, 10.0D);
		ARCHER_RANGE = b.comment("From how far archers shoot, in blocks, also those of players. They have to notice somebody first, most of them at 35.").defineInRange("archer_range", 60.0D, 4.0D, 128.0D);
		MOUNTED_ARCHER_RANGE = b.comment("The same for archers on horses.").defineInRange("mounted_archer_range", 60.0D, 4.0D, 128.0D);
		ARCHER_SPREAD = b.comment("How far the arrows of factions go astray. 0: every arrow flies as aimed, 1: as in 1.12.2, 6: like those of a skeleton in normal difficulty. Hired archers get better with their level.")
				.defineInRange("archer_spread", 1.0D, 0.0D, 30.0D);
		HUNTED = b.comment("Creatures that attack players on sight also attack NPCs who would fight them, and workers and priests of players.").define("creatures_attack_npcs", true);
		USE_SHIELDS = b.comment("NPCs with a shield raise it for a second when somebody strikes at them or aims a bow, and not again for two seconds. An axe knocks it away.").define("use_shields", true);
		b.pop();
		b.comment("NPCs get better with experience: general levels give health, levels in a trade such as archer give damage. For NPCs of players and of factions.").push("experience");
		COMBAT_MAX_LEVEL = b.defineInRange("combat_max_level", 10, 0, 1000);
		WORKER_MAX_LEVEL = b.comment("Everybody who does not fight.").defineInRange("worker_max_level", 10, 0, 1000);
		XP_PER_ATTACK = b.comment("For each blow that hits.").defineInRange("xp_per_attack", 1, 0, 10000);
		XP_PER_KILL = b.defineInRange("xp_per_kill", 5, 0, 10000);
		XP_PER_TRADE = b.comment("For a trader, each time somebody buys.").defineInRange("xp_per_trade", 1, 0, 10000);
		XP_PER_WORK = b.comment("For a worker, each time energy is handed over to a work site.").defineInRange("xp_per_work", 1, 0, 10000);
		XP_PER_MOVE = b.comment("For a courier, for each stack moved.").defineInRange("xp_per_item_moved", 1, 0, 10000);
		LEVEL_DAMAGE = b.comment("Damage added for each level, as a part of the damage without levels. 0.05: half as much again at level 10.").defineInRange("damage_per_level", 0.05D, 0.0D, 10.0D);
		b.pop();
		b.comment("Soldiers, workers and priests of players. Who may command them is decided by teams, see [integrations] in ancientwarfare-core-server.toml.").push("hired");
		ATTACK_STRANGERS = b.comment("Soldiers attack players who are neither on their owner's team nor allies, and the people of such players, on sight. Never where fights between players are not allowed.",
				"Off: only when these started it or the owner orders it.").define("attack_strangers", true);
		SOLDIERS_EAT = b.comment("Soldiers need food like everybody else.").define("combat_npcs_require_food", true);
		UPKEEP_ANYWHERE = b.comment("Food can be fetched from any container. Off: only from a town hall.").define("allow_upkeep_any_inventory", true);
		FOOD_FACTOR = b.comment("How many ticks one point of nourishment feeds an NPC.").defineInRange("food_multiplier", 350, 0, 1000000);
		FOOD_VALUES = b.comment("How many ticks an item feeds an NPC, for items where the rule above does not fit. 0: not eaten.").defineListAllowEmpty(List.of("food_values"),
				() -> List.of("minecraft:apple=3000", "minecraft:mushroom_stew=4500", "minecraft:rotten_flesh=0", "minecraft:poisonous_potato=0", "minecraft:spider_eye=0"),
				o -> o instanceof String s && s.matches("[a-z0-9_.-]+:[a-z0-9_./-]+=\\d{1,8}"));
		ACTION_RANGE = b.comment("How near, in blocks, an NPC has to be to take food or lie down.").defineInRange("action_range", 3, 2, 16);
		WORK_TICKS = b.comment("How long a worker takes to hand over energy to a work site once, in ticks. More: slower.").defineInRange("work_ticks", 50, 1, 12000);
		TASK_RANGE = b.comment("Soldiers whom another mod has told to follow somebody or to stay at a post leave enemies alone who are farther from there than this, in blocks. 0: no limit.",
				"Does not count for orders to attack, for the baton, or without such a mod.").defineInRange("outside_task_range", 24, 0, 128);
		KEEP_EQUIPMENT = b.comment("Who dies near a town hall keeps the equipment for the day a priest brings them back. Off: it drops.").define("keep_equipment", false);
		KEEP_ORDERS = b.comment("The same for written orders.").define("keep_orders", true);
		PACK_CREATIVE_ONLY = b.comment("Only players in creative mode can put an NPC back into its contract.").define("pack_up_creative_only", false);
		TOWN_RANGE = b.comment("The farthest a town hall can be set to look for NPCs, in blocks.").defineInRange("town_hall_max_range", 100, 8, 256);
		TOWN_INTERVAL = b.comment("How often it looks, in ticks.").defineInRange("town_hall_ticks", 100, 20, 12000);
		b.pop();
		b.comment("How far off people of factions and of players notice somebody, as a part of their usual range. What applies is multiplied. Also counts for who sees a thief.").push("stealth");
		SNEAKING = b.comment("Who sneaks. Minecraft itself never lets it be more than 0.8.").defineInRange("sneaking", 0.5D, 0.0D, 1.0D);
		INVISIBLE = b.comment("Who is invisible. Minecraft itself makes it less still for those without armor.").defineInRange("invisible", 0.1D, 0.0D, 1.0D);
		HIDDEN = b.comment("Who is behind something, for instance when he shoots at them from there.").defineInRange("behind_cover", 0.75D, 0.0D, 1.0D);
		b.pop();
		b.push("standing");
		TALK = b.comment("People of factions say something when you click them. What, is in the files aw_dialogue.").define("dialogue", true);
		TALK_ON = b.comment("Everybody says something else with each click. Off: everybody has one sentence for life, as in 1.12.2.").define("dialogue_goes_on", true);
		RIVALS = b.comment("Killing somebody pleases the rivals of his faction, as its file says.").define("rivals", true);
		RIVAL_CHANGE = b.comment("By how much. Below 0 they resent it.").defineInRange("rival_change", 1, -1000, 1000);
		TELL_EACH = b.comment("Tell the player each time.").define("tell_rival_changes", false);
		TELL_PEACE = b.comment("Tell the player when a hostile faction becomes peaceful by it.").define("tell_rival_peace", true);
		STANDING_FACTOR = b.comment("Multiplies every change of standing. 0: opinions never change.").defineInRange("change_factor", 1.0D, 0.0D, 100.0D);
		b.pop();
		b.push("money");
		PROVIDER = b.comment("Whose coins the traders of factions take and give, and lie in loot. NUMISMATIC_OVERHAUL: bronze, silver, gold and the purse of that mod, worked out by the values below;",
				"coins of Ancient Warfare are still taken, and a click with them puts their value into the purse. Without that mod the coins of Ancient Warfare are used.",
				"Offers are saved in coins of Ancient Warfare either way, so this can be changed at any time. Traders of players ask what their owners wrote down.").defineEnum("provider", Money.Provider.ANCIENT_WARFARE);
		b.comment("What one coin of Ancient Warfare is worth in bronze coins of Numismatic Overhaul, of which 100 are a silver and 10000 a gold one. In the original 9 copper make a silver",
				"and 9 silver a gold coin. 0: this metal is no money there and stays as it is.").push("values");
		COIN_VALUES.put(CoinItem.Metal.COPPER, b.defineInRange("copper", 2, 0, 1_000_000));
		COIN_VALUES.put(CoinItem.Metal.SILVER, b.defineInRange("silver", 18, 0, 1_000_000));
		COIN_VALUES.put(CoinItem.Metal.GOLD, b.defineInRange("gold", 162, 0, 1_000_000));
		COIN_VALUES.put(CoinItem.Metal.ANCIENT, b.defineInRange("ancient", 0, 0, 1_000_000));
		b.pop();
		b.pop();
		SPEC = b.build();
	}

	private AWNpcConfig() {}
}
