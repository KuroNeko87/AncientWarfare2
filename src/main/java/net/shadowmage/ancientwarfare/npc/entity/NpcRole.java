package net.shadowmage.ancientwarfare.npc.entity;

import javax.annotation.Nullable;

/** The kinds of faction NPC. The names are those of 1.12.2, also in entity ids: "faction.soldier.elite". */
public enum NpcRole {
	SOLDIER("soldier", Way.MELEE), SOLDIER_ELITE("soldier.elite", Way.MELEE), ARCHER("archer", Way.BOW), ARCHER_ELITE("archer.elite", Way.BOW), CAVALRY("cavalry", Way.MELEE), MOUNTED_ARCHER("mounted_archer", Way.BOW),
	LEADER("leader", Way.MELEE), LEADER_ELITE("leader.elite", Way.MELEE), PRIEST("priest", Way.POTIONS), SPELLCASTER("spellcaster", Way.SPELLS), SIEGE_ENGINEER("siege_engineer", Way.SIEGE),
	BARD("bard", Way.NONE), TRADER("trader", Way.NONE), CIVILIAN_FEMALE("civilian.female", Way.NONE), CIVILIAN_MALE("civilian.male", Way.NONE);

	public enum Way { NONE, MELEE, BOW, POTIONS, SPELLS, SIEGE }

	private final String key;
	public final Way way;

	NpcRole(String key, Way way) {
		this.key = key;
		this.way = way;
	}

	public String key() {
		return key;
	}

	public boolean mounted() {
		return this == CAVALRY || this == MOUNTED_ARCHER;
	}

	@Nullable
	public static NpcRole byName(String key) {
		for (NpcRole role : values()) {
			if (role.key.equals(key)) {
				return role;
			}
		}
		return null;
	}
}
