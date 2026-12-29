package net.shadowmage.ancientwarfare.npc.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** ancientwarfare-npc-server.toml */
public final class AWNpcConfig {
	public static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.BooleanValue VANILLA_DROP_CHANCE;
	public static final ForgeConfigSpec.DoubleValue STANDING_FACTOR;
	public static final ForgeConfigSpec.BooleanValue FIGHT_MONSTERS;
	public static final ForgeConfigSpec.BooleanValue FIGHT_FACTIONS;
	public static final ForgeConfigSpec.BooleanValue BETTER_COMBAT;
	public static final ForgeConfigSpec.IntValue MIN_INTERVAL;
	public static final ForgeConfigSpec.IntValue MIN_WINDUP;
	public static final ForgeConfigSpec.IntValue BLOCKED_PAUSE;
	public static final ForgeConfigSpec.DoubleValue MELEE_REACH;
	public static final ForgeConfigSpec.IntValue HOME_RANGE;
	public static final ForgeConfigSpec.IntValue REVENGE_SECONDS;
	public static final ForgeConfigSpec.IntValue ALARM_RANGE;
	public static final ForgeConfigSpec.BooleanValue FIREPROOF_DEMONS;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.push("npcs");
		VANILLA_DROP_CHANCE = b.comment("NPCs drop what they carry as rarely as zombies do. Off: always.").define("vanilla_equipment_drop_chance", true);
		HOME_RANGE = b.comment("How far NPCs go from the place where they came into the world.").defineInRange("home_range", 30, 4, 256);
		FIGHT_MONSTERS = b.comment("NPCs attack the creatures their faction dislikes (its \"targets\" tag), not only players and other factions.").define("fight_creatures", true);
		FIGHT_FACTIONS = b.comment("NPCs attack members of enemy factions.").define("fight_other_factions", true);
		FIREPROOF_DEMONS = b.comment("Fire and lava do nothing to people of the demon faction.").define("demons_immune_to_fire", true);
		ALARM_RANGE = b.comment("Members of a faction within this range help one that is attacked.").defineInRange("alarm_range", 24, 0, 128);
		REVENGE_SECONDS = b.comment("How long a faction hunts a player who killed one of them nearby, whatever it thought of the player before.").defineInRange("revenge_seconds", 300, 0, 86400);
		BETTER_COMBAT = b.comment("With Better Combat installed, NPCs swing weapons as it does for players: its animations, sounds, reach and damage of each swing,",
				"a moment of wind-up, and wide swings that hit several enemies. Off: they fight as without that mod.").define("use_better_combat", true);
		MIN_INTERVAL = b.comment("With Better Combat, an NPC waits at least this many ticks from one blow to the next, however fast its weapon is. 1: the pace of the weapon, 12 for a sword.").defineInRange("better_combat_min_interval", 20, 1, 200);
		BLOCKED_PAUSE = b.comment("With Better Combat, an NPC whose blow is stopped by a shield needs this many ticks more before the next one. Better Combat keeps your shield down",
				"for most of the time after your own swing, so without this pause you could either block or strike, but not both.").defineInRange("better_combat_blocked_pause", 10, 0, 200);
		MIN_WINDUP = b.comment("With Better Combat, a blow of an NPC lands at least this many ticks after it starts. A shield needs 5 ticks to work, so with 8 you can still raise it when you see the blow coming.")
				.defineInRange("better_combat_min_windup", 8, 1, 100);
		MELEE_REACH = b.comment("Added to the reach of NPCs in hand-to-hand combat, in blocks.").defineInRange("melee_reach_modifier", 0.0D, -10.0D, 10.0D);
		b.pop();
		b.push("standing");
		STANDING_FACTOR = b.comment("Multiplies every change of standing. 0: opinions never change.").defineInRange("change_factor", 1.0D, 0.0D, 100.0D);
		b.pop();
		SPEC = b.build();
	}

	private AWNpcConfig() {}
}
