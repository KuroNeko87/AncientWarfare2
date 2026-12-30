package net.shadowmage.ancientwarfare.npc.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.TreeMap;

/**
 * Experience, as in 1.12.2: a level of its own for each trade an NPC has practised, which makes it better at that trade, and a general one,
 * which makes it healthier. Going from one level to the next takes (level + 3) squared points.
 */
public final class NpcLevels {
	private static final class Skill {
		private int xp;
		private int level;
	}

	private final Map<String, Skill> skills = new TreeMap<>();
	private final Skill general = new Skill();

	private static int needed(int level) {
		return (level + 3) * (level + 3);
	}

	private static void rise(Skill skill, int points, int highest) {
		skill.xp = (int) Math.min(Integer.MAX_VALUE, (long) skill.xp + points);
		while (skill.level < highest && skill.xp >= needed(skill.level)) {
			skill.xp -= needed(skill.level);
			skill.level++;
		}
		if (skill.level >= highest) {
			skill.xp = Math.min(skill.xp, needed(skill.level)); // does not pile up for the day the limit is raised
		}
	}

	/** @return true if a level was gained */
	boolean add(String trade, int points, int highest) {
		Skill skill = skills.computeIfAbsent(trade, t -> new Skill());
		int before = skill.level + general.level;
		rise(skill, points, highest);
		rise(general, points, highest);
		return skill.level + general.level > before;
	}

	public int level() {
		return general.level;
	}

	public int level(String trade) {
		Skill skill = skills.get(trade);
		return skill == null ? 0 : skill.level;
	}

	/** 0 to 100 on the way to the next level in this trade. */
	public int progress(String trade) {
		Skill skill = skills.get(trade);
		return skill == null ? 0 : Mth.clamp(skill.xp * 100 / needed(skill.level), 0, 100);
	}

	boolean empty() {
		return skills.isEmpty() && general.xp == 0 && general.level == 0;
	}

	CompoundTag save() {
		CompoundTag tag = new CompoundTag();
		tag.putInt("xp", general.xp);
		tag.putInt("level", general.level);
		ListTag list = new ListTag();
		skills.forEach((trade, skill) -> {
			CompoundTag t = new CompoundTag();
			t.putString("type", trade);
			t.putInt("xp", skill.xp);
			t.putInt("level", skill.level);
			list.add(t);
		});
		tag.put("entryList", list);
		return tag;
	}

	void load(CompoundTag tag) {
		skills.clear();
		general.xp = Math.max(0, tag.getInt("xp"));
		general.level = Math.max(0, tag.getInt("level"));
		for (Tag t : tag.getList("entryList", Tag.TAG_COMPOUND)) {
			CompoundTag s = (CompoundTag) t;
			Skill skill = new Skill();
			skill.xp = Math.max(0, s.getInt("xp"));
			skill.level = Math.max(0, s.getInt("level"));
			skills.put(s.getString("type"), skill);
		}
	}
}
