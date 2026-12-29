package net.shadowmage.ancientwarfare.core.research;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One researcher's progress. IDs of goals that are not loaded are kept, so removing a datapack loses nothing. */
public class ResearchEntry {
	private String name = "";
	private final Set<ResourceLocation> completed = new LinkedHashSet<>();
	private final List<ResourceLocation> queue = new ArrayList<>();
	@Nullable
	private ResourceLocation current;
	private int progress;

	public String name() {return name;}

	void setName(String name) {this.name = name;}

	public Set<ResourceLocation> completed() {return completed;}

	public List<ResourceLocation> queue() {return queue;}

	@Nullable
	public ResourceLocation current() {return current;}

	public int progress() {return progress;}

	void setCurrent(@Nullable ResourceLocation goal, int progress) {
		this.current = goal;
		this.progress = progress;
	}

	/** Goals that can be queued now: known, queued and running research all count towards dependencies. */
	public List<ResearchGoal> available(Map<ResourceLocation, ResearchGoal> goals) {
		Set<ResourceLocation> known = new HashSet<>(completed);
		known.addAll(queue);
		if (current != null) {
			known.add(current);
		}
		return goals.values().stream().filter(g -> !known.contains(g.id()) && known.containsAll(g.dependencies())).toList();
	}

	/** Drops queued goals whose dependencies are no longer completed, running or queued before them. */
	void pruneQueue(Map<ResourceLocation, ResearchGoal> goals) {
		Set<ResourceLocation> known = new HashSet<>(completed);
		if (current != null) {
			known.add(current);
		}
		queue.removeIf(id -> {
			ResearchGoal goal = goals.get(id);
			if (goal != null && (known.contains(id) || !known.containsAll(goal.dependencies()))) {
				return true;
			}
			known.add(id);
			return false;
		});
	}

	public CompoundTag save() {
		CompoundTag tag = new CompoundTag();
		tag.putString("name", name);
		tag.put("completed", ids(completed));
		tag.put("queue", ids(queue));
		if (current != null) {
			tag.putString("current", current.toString());
			tag.putInt("progress", progress);
		}
		return tag;
	}

	public static ResearchEntry load(CompoundTag tag) {
		ResearchEntry entry = new ResearchEntry();
		entry.name = tag.getString("name");
		readIds(tag, "completed", entry.completed);
		readIds(tag, "queue", entry.queue);
		if (tag.contains("current")) {
			entry.current = ResourceLocation.tryParse(tag.getString("current"));
			entry.progress = tag.getInt("progress");
		}
		return entry;
	}

	private static ListTag ids(Collection<ResourceLocation> ids) {
		ListTag list = new ListTag();
		ids.forEach(id -> list.add(StringTag.valueOf(id.toString())));
		return list;
	}

	private static void readIds(CompoundTag tag, String key, Collection<ResourceLocation> into) {
		for (Tag t : tag.getList(key, Tag.TAG_STRING)) {
			ResourceLocation id = ResourceLocation.tryParse(t.getAsString());
			if (id != null) {
				into.add(id);
			}
		}
	}

	public void write(FriendlyByteBuf buf) {
		buf.writeNbt(save());
	}

	public static ResearchEntry read(FriendlyByteBuf buf) {
		CompoundTag tag = buf.readNbt();
		return tag == null ? new ResearchEntry() : load(tag);
	}
}
